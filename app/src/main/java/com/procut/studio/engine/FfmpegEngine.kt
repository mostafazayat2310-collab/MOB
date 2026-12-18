package com.procut.studio.engine

import android.content.Context
import android.media.MediaMetadataRetriever
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import com.procut.studio.model.AudioSettings
import com.procut.studio.model.ExportSettings
import com.procut.studio.model.OverlayItem
import com.procut.studio.model.ProCutCatalog
import com.procut.studio.model.SfxClip
import com.procut.studio.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class MediaInfo(
    val durationSec: Float,
    val hasAudio: Boolean,
    val width: Int,
    val height: Int
)

object FfmpegEngine {

    fun probeMedia(path: String): MediaInfo {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            MediaInfo(
                durationSec = (durMs / 1000f).coerceAtLeast(0.5f),
                hasAudio = hasAudio,
                width = w,
                height = h
            )
        } catch (_: Exception) {
            MediaInfo(5f, true, 1080, 1920)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun fmt(v: Number): String = String.format(Locale.US, "%.3f", v.toDouble())
    private fun fmt2(v: Number): String = String.format(Locale.US, "%.2f", v.toDouble())
    private fun dbToLinear(db: Float): Double = 10.0.pow(db.toDouble() / 20.0)
    private fun escapeFilterPath(p: String): String =
        p.replace("\\", "/").replace(":", "\\:").replace("'", "\\'")

    private fun buildAtempoChain(speed: Float): List<String> {
        val list = mutableListOf<String>()
        var s = speed.coerceIn(0.25f, 4.0f)
        while (s > 2.0f) {
            list.add("atempo=2.0")
            s /= 2.0f
        }
        while (s < 0.5f) {
            list.add("atempo=0.5")
            s /= 0.5f
        }
        if (abs(s - 1.0f) > 0.005f) {
            list.add(String.format(Locale.US, "atempo=%.4f", s))
        }
        return list
    }

    private data class AudioChainResult(
        val filters: List<String>,
        val extraInputs: List<String>,
        val outLabel: String
    )

    private fun buildAudioChain(
        context: Context,
        a: AudioSettings,
        inLabel: String,
        outLabel: String,
        nextInputIndex: Int,
        durationSec: Float,
        speed: Float = 1.0f,
        skipLoudnorm: Boolean = false
    ): AudioChainResult {
        val extraInputs = mutableListOf<String>()
        val graphParts = mutableListOf<String>()
        val stage = mutableListOf<String>()

        stage.add("aformat=sample_rates=48000:channel_layouts=stereo")
        if (abs(speed - 1f) > 0.005f) stage.addAll(buildAtempoChain(speed))

        if (a.highPassHz > 15) stage.add("highpass=f=${a.highPassHz}:poles=2")
        if (a.lowPassHz in 1001..19499) stage.add("lowpass=f=${a.lowPassHz}:poles=2")

        if (a.denoiseStrength > 0) {
            val nr = (a.denoiseStrength * 0.45f).roundToInt().coerceIn(6, 80)
            stage.add("afftdn=nr=$nr:nf=-30:tn=1")
        }
        if (a.useNLMeans) {
            stage.add("anlmdn=s=0.001:p=0.004:r=0.01")
        }
        if (a.gateEnabled) {
            val th = dbToLinear(a.gateThresholdDb).coerceIn(0.0005, 0.9)
            stage.add(String.format(Locale.US, "agate=threshold=%.5f:ratio=6:attack=8:release=180:knee=2.5", th))
        }
        if (a.deEssAmount > 0) {
            val intensity = (a.deEssAmount / 100f).coerceIn(0.05f, 0.95f)
            stage.add("deesser=i=${fmt2(intensity)}:m=0.5:f=0.5:s=o")
        }

        val eqBands = listOf(
            Triple(80, a.eq80, 1.0),
            Triple(250, a.eq250, 1.1),
            Triple(1000, a.eq1000, 1.2),
            Triple(3500, a.eq3500, 1.1),
            Triple(10000, a.eq10000, 1.0)
        )
        for ((f, g, w) in eqBands) {
            if (abs(g) >= 0.2f) {
                stage.add(String.format(Locale.US, "equalizer=f=%d:t=q:w=%.1f:g=%.1f", f, w, g))
            }
        }

        if (a.compEnabled) {
            val th = dbToLinear(a.compThresholdDb).coerceIn(0.001, 0.9)
            val ratio = a.compRatio.coerceIn(1.2f, 20f)
            val makeup = max(1.0, dbToLinear(a.compMakeupDb))
            stage.add(String.format(Locale.US, "acompressor=threshold=%.5f:ratio=%.1f:attack=12:release=180:makeup=%.2f:knee=3", th, ratio, makeup))
        }

        if (abs(a.volume - 1f) > 0.01f) {
            stage.add("volume=${fmt(a.volume.coerceIn(0f, 4f))}")
        }

        var currentLabel = "${outLabel}_pre"
        graphParts.add("[$inLabel]${stage.joinToString(",")}[$currentLabel]")

        // True Stereo Convolution Reverb (IR .wav via afir) — boosted wet blend
        if (a.reverbEnabled && a.reverbMix > 0) {
            val irPath = AssetManagerHelper.resolveIrPath(context, a.irId, a.customIrPath)
                ?: throw IllegalStateException("ملف الريفيرب (IR) غير موجود: ${a.irId}")
            val irIdx = nextInputIndex + extraInputs.count { it == "-i" }
            extraInputs.add("-i")
            extraInputs.add(irPath)

            val wet = (a.reverbMix / 100f).coerceIn(0.02f, 0.92f)
            val dry = max(0.35f, 1.0f - wet * 0.55f)
            val preDelay = a.reverbPreDelayMs.coerceIn(0, 200)
            val dryL = "${outLabel}_dry"
            val revIn = "${outLabel}_ri"
            val revOut = "${outLabel}_ro"
            val irFmt = "${outLabel}_ir"
            val afterRev = "${outLabel}_rev"

            graphParts.add("[$irIdx:a]aformat=sample_rates=48000:channel_layouts=stereo[$irFmt]")
            graphParts.add("[$currentLabel]asplit=2[$dryL][$revIn]")
            val pd = if (preDelay > 0) "adelay=$preDelay|$preDelay," else ""
            graphParts.add("[$revIn]${pd}aformat=sample_rates=48000:channel_layouts=stereo[tmp_$revIn]")
            graphParts.add("[tmp_$revIn][$irFmt]afir=dry=1:wet=1:gtype=gn[$revOut]")
            graphParts.add("[$dryL][$revOut]amix=inputs=2:duration=longest:dropout_transition=0:weights='${fmt(dry)} ${fmt(wet * 2.15f)}':normalize=0[$afterRev]")
            currentLabel = afterRev
        }

        // Stereo Delay / Echo
        if (a.delayEnabled && a.delayMix > 0) {
            val dMs = a.delayMs.coerceIn(60, 900)
            val d2 = (dMs * 1.35f).roundToInt()
            val fb = (a.delayFeedback / 100f).coerceIn(0.05f, 0.75f)
            val mix = (a.delayMix / 100f).coerceIn(0.04f, 0.55f)
            val afterDelay = "${outLabel}_dly"
            graphParts.add("[$currentLabel]aecho=0.92:${fmt2(1f - mix * 0.25f)}:$dMs|$d2:${fmt2(fb)}|${fmt2(fb * 0.6f)}[$afterDelay]")
            currentLabel = afterDelay
        }

        val post = mutableListOf<String>()
        if (a.fadeIn > 0.05f) post.add("afade=t=in:st=0:d=${fmt2(a.fadeIn)}")
        if (a.fadeOut > 0.05f && durationSec > a.fadeOut + 0.1f) {
            post.add("afade=t=out:st=${fmt2(max(0f, durationSec - a.fadeOut))}:d=${fmt2(a.fadeOut)}")
        }
        if (a.loudnormTarget < 0 && !skipLoudnorm) {
            post.add("loudnorm=I=${a.loudnormTarget}:TP=-1.5:LRA=11")
        }
        if (a.limiterEnabled) {
            post.add("alimiter=limit=0.94:attack=5:release=60:level=disabled")
        }

        if (post.isNotEmpty()) {
            graphParts.add("[$currentLabel]${post.joinToString(",")}[$outLabel]")
        } else {
            graphParts.add("[$currentLabel]anull[$outLabel]")
        }
        return AudioChainResult(graphParts, extraInputs, outLabel)
    }

    private fun buildVideoFilters(clip: VideoClip, targetW: Int, targetH: Int): List<String> {
        val filters = mutableListOf<String>()
        val w = max(2, if (targetW % 2 == 0) targetW else targetW - 1)
        val h = max(2, if (targetH % 2 == 0) targetH else targetH - 1)

        if (abs(clip.speed - 1f) > 0.005f) {
            filters.add(String.format(Locale.US, "setpts=%.5f*PTS", 1f / clip.speed.coerceIn(0.25f, 4.0f)))
        }
        if (clip.fitMode == "cover") {
            filters.add("scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h")
        } else {
            filters.add("scale=$w:$h:force_original_aspect_ratio=decrease,pad=$w:$h:(ow-iw)/2:(oh-ih)/2:black")
        }
        if (clip.flipH) filters.add("hflip")
        if (clip.flipV) filters.add("vflip")

        val c = clip.color
        if (abs(c.brightness) > 0.005f || abs(c.contrast - 1f) > 0.005f || abs(c.saturation - 1f) > 0.005f || abs(c.gamma - 1f) > 0.005f) {
            filters.add("eq=brightness=${fmt(c.brightness)}:contrast=${fmt(c.contrast)}:saturation=${fmt(c.saturation)}:gamma=${fmt(c.gamma)}")
        }
        if (abs(c.warmth) > 0.01f) {
            filters.add("colorbalance=rm=${fmt2(c.warmth)}:gm=${fmt2(c.warmth * 0.15f)}:bm=${fmt2(-c.warmth)}")
        }
        if (c.vignette > 0.02f) {
            val angle = (c.vignette * 1.1f).coerceIn(0.15f, 1.4f)
            filters.add("vignette=angle=${fmt2(angle)}")
        }
        if (c.sharpen > 0.02f) {
            filters.add("unsharp=5:5:${fmt2(c.sharpen * 1.6f)}:5:5:0.0")
        }
        if (c.blur > 0.5f) {
            val r = c.blur.roundToInt().coerceIn(1, 25)
            filters.add("boxblur=$r:2")
        }
        filters.add("setsar=1")
        filters.add("format=yuv420p")
        return filters
    }

    private fun quoteArg(arg: String): String {
        val escaped = arg.replace("\"", "\\\"")
        return "\"$escaped\""
    }

    private fun hasEffects(a: AudioSettings): Boolean =
        a.presetId != "dry" || a.reverbEnabled || a.denoiseStrength > 0 || a.delayEnabled || a.compEnabled

    private fun mergeAudioSettings(clipAudio: AudioSettings, masterAudio: AudioSettings): AudioSettings {
        val clipUntouchedDry = !hasEffects(clipAudio)
        return if (clipUntouchedDry && hasEffects(masterAudio)) masterAudio else clipAudio
    }

    suspend fun exportAudioPreview(
        context: Context,
        inputPath: String,
        audioSettings: AudioSettings,
        startSec: Float = 0f,
        durationSec: Float = 12f,
        format: String = "wav",
        outputFile: File,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val args = mutableListOf("-y", "-hide_banner")
            if (startSec > 0f) args.addAll(listOf("-ss", fmt2(startSec)))
            if (durationSec > 0f) args.addAll(listOf("-t", fmt2(durationSec)))
            args.addAll(listOf("-i", inputPath))

            val chain = buildAudioChain(context, audioSettings, "0:a", "aout", 1, durationSec, 1.0f)
            args.addAll(chain.extraInputs)
            args.addAll(listOf("-filter_complex", chain.filters.joinToString(";"), "-map", "[aout]"))

            when (format.lowercase()) {
                "wav" -> args.addAll(listOf("-c:a", "pcm_s24le", "-ar", "48000"))
                "flac" -> args.addAll(listOf("-c:a", "flac", "-ar", "48000"))
                "aac", "m4a" -> args.addAll(listOf("-c:a", "aac", "-b:a", "256k", "-ar", "48000"))
                else -> args.addAll(listOf("-c:a", "libmp3lame", "-b:a", "320k", "-ar", "48000"))
            }
            args.add(outputFile.absolutePath)

            val cmd = args.joinToString(" ") { quoteArg(it) }
            File(context.filesDir, "last_export.log").writeText("AUDIO_CMD:\n$cmd\n")

            val totalMs = (durationSec * 1000).coerceAtLeast(1000f)
            FFmpegKitConfig.enableStatisticsCallback { stats ->
                val pct = ((stats.time / totalMs) * 100).toInt().coerceIn(0, 99)
                onProgress(pct)
            }
            val session = FFmpegKit.execute(cmd)
            if (ReturnCode.isSuccess(session.returnCode) && outputFile.exists()) {
                onProgress(100)
                Result.success(outputFile)
            } else {
                val tail = session.allLogsAsString.takeLast(900)
                File(context.filesDir, "last_export.log").appendText("\nFAILED:\n$tail\n")
                Result.failure(Exception("فشل معالجة الصوت: ${tail.takeLast(250)}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportVideoProject(
        context: Context,
        clips: List<VideoClip>,
        overlays: List<OverlayItem>,
        sfxClips: List<SfxClip>,
        masterAudio: AudioSettings,
        settings: ExportSettings,
        outputFile: File,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (clips.isEmpty()) return@withContext Result.failure(Exception("أضف فيديو أو صوّر مقطعاً أولاً."))
            val ratio = ProCutCatalog.ASPECT_RATIOS.firstOrNull { it.id == settings.aspectRatioId }
                ?: ProCutCatalog.ASPECT_RATIOS.first()
            val width = ratio.width
            val height = ratio.height

            val args = mutableListOf("-y", "-hide_banner")
            val graph = mutableListOf<String>()
            var nextIdx = 0
            val clipIdx = mutableListOf<Int>()

            for (clip in clips) {
                val trimDur = (clip.trimEndSec - clip.trimStartSec).coerceAtLeast(0.2f)
                if (clip.trimStartSec > 0f) args.addAll(listOf("-ss", fmt2(clip.trimStartSec)))
                args.addAll(listOf("-t", fmt2(trimDur)))
                args.addAll(listOf("-i", clip.path))
                clipIdx.add(nextIdx++)
            }

            val sfxIdx = mutableListOf<Int>()
            for (sfx in sfxClips) {
                args.addAll(listOf("-i", sfx.path))
                sfxIdx.add(nextIdx++)
            }

            val vLabels = mutableListOf<String>()
            val vDurations = mutableListOf<Float>()
            val aLabels = mutableListOf<String>()
            val extraInputs = mutableListOf<String>()
            fun countExtra() = extraInputs.count { it == "-i" }

            for (i in clips.indices) {
                val clip = clips[i]
                val idx = clipIdx[i]
                val dur = clip.effectiveDurationSec
                vDurations.add(dur)

                val vf = buildVideoFilters(clip, width, height)
                val vl = "v$i"
                graph.add("[$idx:v]${vf.joinToString(",")},fps=${settings.fps}[$vl]")
                vLabels.add(vl)

                if (clip.hasAudio && !clip.muted) {
                    val merged = mergeAudioSettings(clip.audio, masterAudio)
                    val chain = buildAudioChain(
                        context = context,
                        a = merged,
                        inLabel = "$idx:a",
                        outLabel = "va$i",
                        nextInputIndex = nextIdx + countExtra(),
                        durationSec = dur,
                        speed = clip.speed,
                        skipLoudnorm = true
                    )
                    graph.addAll(chain.filters)
                    extraInputs.addAll(chain.extraInputs)
                    aLabels.add("va$i")
                }
            }

            // Combine video clips with optional xfade
            var finalV = vLabels.first()
            var totalEstDur = vDurations.first()
            for (i in 1 until vLabels.size) {
                val prev = clips[i - 1]
                val tr = prev.transition
                val trDur = min(prev.transitionDurationSec, min(vDurations[i - 1], vDurations[i]) * 0.45f)
                val outV = "vjoin$i"
                if (tr != "none" && trDur >= 0.15f) {
                    val offset = max(0.05f, totalEstDur - trDur)
                    graph.add("[$finalV][${vLabels[i]}]xfade=transition=$tr:duration=${fmt2(trDur)}:offset=${fmt2(offset)}[$outV]")
                    totalEstDur = offset + vDurations[i]
                } else {
                    graph.add("[$finalV][${vLabels[i]}]concat=n=2:v=1:a=0[$outV]")
                    totalEstDur += vDurations[i]
                }
                finalV = outV
            }

            // Finite-duration Sticker Overlays (never hangs at 99%)
            for (i in overlays.indices) {
                val ov = overlays[i]
                if (!File(ov.path).exists()) continue
                val st = max(0f, ov.startSec)
                val en = st + max(0.2f, ov.durationSec)
                val ovMaxDur = max(1f, min(totalEstDur, en) + 0.5f)
                val ovInIdx = nextIdx + countExtra()
                extraInputs.addAll(listOf("-loop", "1", "-t", fmt2(ovMaxDur), "-i", ov.path))
                val ow = max(24, (width * ov.scale.coerceIn(0.06f, 1.2f)).roundToInt())
                val ovScaled = "ov_s$i"
                val ovOut = "v_ov$i"
                val alphaFilt = if (ov.opacity < 0.99f) ",format=rgba,colorchannelmixer=aa=${fmt2(ov.opacity.coerceIn(0.1f, 1f))}" else ""
                graph.add("[$ovInIdx:v]scale=$ow:-1$alphaFilt[$ovScaled]")
                graph.add("[$finalV][$ovScaled]overlay=x=(W-w)*${fmt(ov.x.coerceIn(0f, 1f))}:y=(H-h)*${fmt(ov.y.coerceIn(0f, 1f))}:eof_action=pass:shortest=0:enable='between(t,${fmt2(st)},${fmt2(en)})'[$ovOut]")
                finalV = ovOut
            }

            // Optional Subtitles burn-in (.srt / .ass)
            val subPath = settings.subtitlePath
            if (!subPath.isNullOrBlank() && File(subPath).exists()) {
                val esc = escapeFilterPath(subPath)
                if (subPath.lowercase().endsWith(".ass")) {
                    graph.add("[$finalV]ass='$esc'[vsub]")
                } else {
                    graph.add("[$finalV]subtitles='$esc':force_style='FontName=Arial,FontSize=20,PrimaryColour=&H00FFFFFF,OutlineColour=&H00000000,Outline=2,Alignment=2'[vsub]")
                }
                finalV = "vsub"
            }

            // SFX Clips mixing
            for (i in sfxClips.indices) {
                val sfx = sfxClips[i]
                val idx = sfxIdx[i]
                val delayMs = (sfx.startSec * 1000f).roundToInt().coerceAtLeast(0)
                val outL = "sfx$i"
                val delayFilt = if (delayMs > 0) ",adelay=$delayMs|$delayMs" else ""
                graph.add("[$idx:a]aformat=sample_rates=48000:channel_layouts=stereo,volume=${fmt2(sfx.volume)}$delayFilt[$outL]")
                aLabels.add(outL)
            }

            args.addAll(extraInputs)

            // Final Master Audio Mix + Loudnorm + Limiter
            var finalA: String? = null
            if (aLabels.size == 1) {
                finalA = "amaster"
                val targetLufs = if (masterAudio.loudnormTarget < 0) masterAudio.loudnormTarget else -14
                graph.add("[${aLabels.first()}]loudnorm=I=$targetLufs:TP=-1.5:LRA=11,alimiter=limit=0.95:attack=5:release=60:level=disabled[$finalA]")
            } else if (aLabels.size > 1) {
                finalA = "amaster"
                val targetLufs = if (masterAudio.loudnormTarget < 0) masterAudio.loudnormTarget else -14
                graph.add("${aLabels.joinToString("") { "[$it]" }}amix=inputs=${aLabels.size}:duration=longest:dropout_transition=0:normalize=0,loudnorm=I=$targetLufs:TP=-1.5:LRA=11,alimiter=limit=0.95:level=disabled[$finalA]")
            }

            args.addAll(listOf("-filter_complex", graph.joinToString(";"), "-map", "[$finalV]"))
            if (finalA != null) args.addAll(listOf("-map", "[$finalA]"))

            args.addAll(listOf("-c:v", "libx264", "-preset", "fast", "-crf", settings.crf.toString(), "-pix_fmt", "yuv420p"))
            if (finalA != null) {
                args.addAll(listOf("-c:a", "aac", "-b:a", settings.audioBitrate, "-ar", "48000", "-shortest"))
            }
            args.addAll(listOf("-movflags", "+faststart", outputFile.absolutePath))

            val cmd = args.joinToString(" ") { quoteArg(it) }
            File(context.filesDir, "last_export.log").writeText(
                "EXPORT_TIME: ${System.currentTimeMillis()}\n" +
                "MASTER_AUDIO: preset=${masterAudio.presetId}, reverb=${masterAudio.reverbEnabled}, mix=${masterAudio.reverbMix}, ir=${masterAudio.irId}\n" +
                "CMD:\n$cmd\n"
            )

            val totalMs = (totalEstDur * 1000f).coerceAtLeast(1000f)
            FFmpegKitConfig.enableStatisticsCallback { stats ->
                val pct = ((stats.time / totalMs) * 100).toInt().coerceIn(0, 99)
                onProgress(pct)
            }

            val session = FFmpegKit.execute(cmd)
            if (ReturnCode.isSuccess(session.returnCode) && outputFile.exists()) {
                onProgress(100)
                Result.success(outputFile)
            } else {
                val tail = session.allLogsAsString.takeLast(1200)
                File(context.filesDir, "last_export.log").appendText("\nFAILED:\n$tail\n")
                Result.failure(Exception("فشل التصدير: ${tail.takeLast(280)}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
