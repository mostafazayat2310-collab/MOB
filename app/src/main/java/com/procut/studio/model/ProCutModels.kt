package com.procut.studio.model

import java.util.UUID

data class IrRoom(
    val id: String,
    val file: String,
    val nameAr: String,
    val category: String,
    val rt60: String,
    val desc: String
)

data class AudioSettings(
    val presetId: String = "dry",
    val volume: Float = 1.0f,
    val fadeIn: Float = 0f,
    val fadeOut: Float = 0f,
    // Noise Reduction
    val denoiseStrength: Int = 0,          // 0..100 (FFmpeg afftdn)
    val useNLMeans: Boolean = false,
    val gateEnabled: Boolean = false,
    val gateThresholdDb: Float = -42f,
    val highPassHz: Int = 0,
    val lowPassHz: Int = 20000,
    // De-esser & 5-Band EQ
    val deEssAmount: Int = 0,              // 0..100
    val eq80: Float = 0f,
    val eq250: Float = 0f,
    val eq1000: Float = 0f,
    val eq3500: Float = 0f,
    val eq10000: Float = 0f,
    // Dynamics
    val compEnabled: Boolean = false,
    val compThresholdDb: Float = -18f,
    val compRatio: Float = 3.0f,
    val compMakeupDb: Float = 2.0f,
    val limiterEnabled: Boolean = true,
    val loudnormTarget: Int = 0,           // 0 = off, -14 YouTube/Reels, -16 Podcast
    // True Stereo Convolution Reverb (IR)
    val reverbEnabled: Boolean = false,
    val irId: String = "mosque_grand_dome",
    val customIrPath: String = "",
    val reverbMix: Int = 30,               // 0..100 %
    val reverbPreDelayMs: Int = 32,
    // Stereo Delay / Echo
    val delayEnabled: Boolean = false,
    val delayMs: Int = 320,
    val delayFeedback: Int = 25,           // 0..75 %
    val delayMix: Int = 14                 // 0..60 %
)

data class AudioPreset(
    val id: String,
    val nameAr: String,
    val icon: String,
    val desc: String,
    val params: AudioSettings
)

data class ColorSettings(
    val lookId: String = "natural",
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val gamma: Float = 1f,
    val warmth: Float = 0f,
    val vignette: Float = 0f,
    val sharpen: Float = 0f,
    val blur: Float = 0f
)

data class ColorLook(
    val id: String,
    val nameAr: String,
    val settings: ColorSettings
)

data class TransitionOption(
    val id: String,
    val nameAr: String
)

data class AspectRatioOption(
    val id: String,
    val nameAr: String,
    val width: Int,
    val height: Int
)

data class SfxAsset(
    val id: String,
    val file: String,
    val nameAr: String,
    val category: String
)

data class StickerAsset(
    val id: String,
    val file: String,
    val nameAr: String
)

data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val name: String,
    val durationSec: Float,
    val trimStartSec: Float = 0f,
    val trimEndSec: Float = durationSec,
    val speed: Float = 1.0f,
    val hasAudio: Boolean = true,
    val muted: Boolean = false,
    val fitMode: String = "cover",
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val transition: String = "none",
    val transitionDurationSec: Float = 0.6f,
    val color: ColorSettings = ColorSettings(),
    val audio: AudioSettings = AudioSettings()
) {
    val effectiveDurationSec: Float
        get() = ((trimEndSec - trimStartSec).coerceAtLeast(0.2f)) / speed.coerceIn(0.25f, 4.0f)
}

data class OverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val nameAr: String,
    val path: String,
    val startSec: Float = 0f,
    val durationSec: Float = 4f,
    val x: Float = 0.5f,          // 0..1 normalized
    val y: Float = 0.5f,          // 0..1 normalized
    val scale: Float = 0.28f,     // 0.08..0.9
    val opacity: Float = 1.0f
)

data class SfxClip(
    val id: String = UUID.randomUUID().toString(),
    val nameAr: String,
    val path: String,
    val startSec: Float = 0f,
    val volume: Float = 0.9f
)

data class ExportSettings(
    val aspectRatioId: String = "9:16",
    val fps: Int = 30,
    val crf: Int = 21,
    val audioBitrate: String = "256k",
    val subtitlePath: String? = null
)

object ProCutCatalog {

    val IR_LIBRARY = listOf(
        IrRoom("mosque_grand_dome", "mosque_grand_dome.wav", "قبة المسجد الكبير (حرم)", "قرآن وتلاوة", "3.8s", "صدى واسع دافئ ونقي يبرز خشوع التلاوة بدون تشويش معدني"),
        IrRoom("quran_sacred_hall", "quran_sacred_hall.wav", "قاعة التلاوة المقدسة", "قرآن وتلاوة", "2.7s", "توازن مثالي بين وضوح مخارج الحروف وعمق القاعة"),
        IrRoom("cathedral_church", "cathedral_church.wav", "صدى الكنيسة / الكاتدرائية", "إنشاد وترانيم", "4.4s", "فضاء حجري مهيب وذيل مخملي طويل للإنشاد والابتهالات والترانيم"),
        IrRoom("inshad_warm_hall", "inshad_warm_hall.wav", "قاعة الإنشاد الدافئة", "إنشاد وترانيم", "3.2s", "ستيريو عريض دافئ يناسب الإنشاد الجماعي والمديح"),
        IrRoom("studio_plate_gold", "studio_plate_gold.wav", "بليت استوديو ذهبي (EMT)", "استوديو احترافي", "1.9s", "ريفيرب استوديو حريري كثيف لإعطاء الصوت لمعاناً إذاعياً"),
        IrRoom("vocal_chamber", "vocal_chamber.wav", "غرفة صوتية نقية", "استوديو احترافي", "1.4s", "قريب وطبيعي للتعليق الصوتي والخواطر والشعر"),
        IrRoom("studio_room_tight", "studio_room_tight.wav", "استوديو تسجيل طبيعي", "شروحات وبودكاست", "0.7s", "لمسة مكانية خفيفة جداً تكسر الجفاف بدون صدى واضح"),
        IrRoom("deep_sanctuary", "deep_sanctuary.wav", "محراب عميق (أتموسفير)", "مؤثرات خاشعة", "5.1s", "صدى روحي عميق وناعم للمقدمات والابتهالات المؤثرة")
    )

    val DEFAULT_AUDIO = AudioSettings()

    val AUDIO_PRESETS = listOf(
        AudioPreset(
            "dry", "الأصلي (بدون تأثير)", "•", "إبقاء الصوت كما هو بدون أي معالجة",
            DEFAULT_AUDIO.copy(presetId = "dry", limiterEnabled = false)
        ),
        AudioPreset(
            "quran_mosque", "قرآن كريم — قبة المسجد الكبير", "🕌", "دفء ووضوح مخارج الحروف مع ريفيرب قبة الحرم النقي",
            DEFAULT_AUDIO.copy(
                presetId = "quran_mosque", denoiseStrength = 35, gateEnabled = true, gateThresholdDb = -46f,
                highPassHz = 85, lowPassHz = 16500, deEssAmount = 35,
                eq80 = -2f, eq250 = 2.5f, eq1000 = -1f, eq3500 = 2.8f, eq10000 = 2.0f,
                compEnabled = true, compThresholdDb = -20f, compRatio = 2.6f, compMakeupDb = 2.5f,
                limiterEnabled = true, loudnormTarget = -14,
                reverbEnabled = true, irId = "mosque_grand_dome", reverbMix = 38, reverbPreDelayMs = 42
            )
        ),
        AudioPreset(
            "quran_hall", "تلاوة خاشعة — قاعة نقية", "📖", "تلاوة متزنة قريبة مع ذيل صدى هادئ ومريح للأذن",
            DEFAULT_AUDIO.copy(
                presetId = "quran_hall", denoiseStrength = 30, gateEnabled = true, gateThresholdDb = -48f,
                highPassHz = 80, lowPassHz = 17000, deEssAmount = 30,
                eq80 = -1.5f, eq250 = 2.0f, eq1000 = 0f, eq3500 = 2.2f, eq10000 = 1.5f,
                compEnabled = true, compThresholdDb = -19f, compRatio = 2.4f, compMakeupDb = 2.0f,
                limiterEnabled = true, loudnormTarget = -14,
                reverbEnabled = true, irId = "quran_sacred_hall", reverbMix = 28, reverbPreDelayMs = 30
            )
        ),
        AudioPreset(
            "inshad_cathedral", "إنشاد وابتهال — صدى كنيسة فخم", "🎙️", "صدى كنيسة عميق ونقي مع لمسة ديلاي ستيريو مخملية",
            DEFAULT_AUDIO.copy(
                presetId = "inshad_cathedral", denoiseStrength = 30, gateEnabled = true, gateThresholdDb = -45f,
                highPassHz = 90, lowPassHz = 16000, deEssAmount = 40,
                eq80 = -2f, eq250 = 2.8f, eq1000 = -1.2f, eq3500 = 3.0f, eq10000 = 2.5f,
                compEnabled = true, compThresholdDb = -21f, compRatio = 3.0f, compMakeupDb = 3.0f,
                limiterEnabled = true, loudnormTarget = -14,
                reverbEnabled = true, irId = "cathedral_church", reverbMix = 46, reverbPreDelayMs = 48,
                delayEnabled = true, delayMs = 360, delayFeedback = 26, delayMix = 14
            )
        ),
        AudioPreset(
            "inshad_warm", "إنشاد دافئ — قاعة حفلات", "✨", "ريفيرب قاعة إنشاد عريض ومثالي للمديح والأنشودة",
            DEFAULT_AUDIO.copy(
                presetId = "inshad_warm", denoiseStrength = 28, gateEnabled = true, gateThresholdDb = -44f,
                highPassHz = 85, lowPassHz = 17500, deEssAmount = 32,
                eq80 = -1.5f, eq250 = 2.2f, eq1000 = 0f, eq3500 = 2.5f, eq10000 = 2.2f,
                compEnabled = true, compThresholdDb = -18f, compRatio = 2.8f, compMakeupDb = 2.2f,
                limiterEnabled = true, loudnormTarget = -14,
                reverbEnabled = true, irId = "inshad_warm_hall", reverbMix = 34, reverbPreDelayMs = 34,
                delayEnabled = true, delayMs = 300, delayFeedback = 20, delayMix = 10
            )
        ),
        AudioPreset(
            "tutorial_denoise", "فيديو شرح — عزل ضوضاء احترافي", "🔇", "إزالة المراوح والتشويش مع Noise Gate وضغط إذاعي واضح",
            DEFAULT_AUDIO.copy(
                presetId = "tutorial_denoise", denoiseStrength = 68, gateEnabled = true, gateThresholdDb = -38f,
                highPassHz = 95, lowPassHz = 15000, deEssAmount = 35,
                eq80 = -4f, eq250 = 1.0f, eq1000 = 0.5f, eq3500 = 3.5f, eq10000 = 1.5f,
                compEnabled = true, compThresholdDb = -18f, compRatio = 4.0f, compMakeupDb = 3.5f,
                limiterEnabled = true, loudnormTarget = -14
            )
        ),
        AudioPreset(
            "podcast_pro", "بودكاست استوديو — صوت إذاعي", "🎧", "دفء إذاعي متماسك مع غرفة صوتية خفيفة جداً",
            DEFAULT_AUDIO.copy(
                presetId = "podcast_pro", denoiseStrength = 45, gateEnabled = true, gateThresholdDb = -40f,
                highPassHz = 85, lowPassHz = 16000, deEssAmount = 42,
                eq80 = -2f, eq250 = 3.0f, eq1000 = -1.0f, eq3500 = 2.8f, eq10000 = 1.8f,
                compEnabled = true, compThresholdDb = -20f, compRatio = 3.8f, compMakeupDb = 3.2f,
                limiterEnabled = true, loudnormTarget = -16,
                reverbEnabled = true, irId = "studio_room_tight", reverbMix = 10, reverbPreDelayMs = 8
            )
        ),
        AudioPreset(
            "deep_atmosphere", "محراب عميق — روحاني مؤثر", "🌙", "فضاء واسع عميق للمقدمات والخواطر الدينية",
            DEFAULT_AUDIO.copy(
                presetId = "deep_atmosphere", denoiseStrength = 35, gateEnabled = true, gateThresholdDb = -47f,
                highPassHz = 95, lowPassHz = 14500, deEssAmount = 40,
                eq80 = -2.5f, eq250 = 2.0f, eq1000 = -1.5f, eq3500 = 2.2f, eq10000 = 1.2f,
                compEnabled = true, compThresholdDb = -21f, compRatio = 2.5f, compMakeupDb = 2.5f,
                limiterEnabled = true, loudnormTarget = -14,
                reverbEnabled = true, irId = "deep_sanctuary", reverbMix = 52, reverbPreDelayMs = 60,
                delayEnabled = true, delayMs = 420, delayFeedback = 30, delayMix = 15
            )
        )
    )

    val COLOR_LOOKS = listOf(
        ColorLook("natural", "طبيعي", ColorSettings("natural", 0f, 1f, 1f, 1f, 0f, 0f, 0f)),
        ColorLook("cinematic_warm", "سينمائي دافئ", ColorSettings("cinematic_warm", -0.02f, 1.15f, 1.08f, 0.96f, 0.14f, 0.28f, 0.25f)),
        ColorLook("emerald_gold", "زمردي ذهبي (إسلامي)", ColorSettings("emerald_gold", 0.01f, 1.12f, 1.16f, 1.0f, 0.10f, 0.22f, 0.20f)),
        ColorLook("night_blue", "ليلي سينمائي", ColorSettings("night_blue", -0.04f, 1.18f, 0.92f, 0.94f, -0.18f, 0.35f, 0.20f)),
        ColorLook("vivid_reels", "ريلز حيوي", ColorSettings("vivid_reels", 0.03f, 1.14f, 1.28f, 1.02f, 0.04f, 0.08f, 0.35f)),
        ColorLook("bw_luxury", "أبيض وأسود فاخر", ColorSettings("bw_luxury", 0f, 1.24f, 0f, 0.98f, 0f, 0.32f, 0.30f)),
        ColorLook("vintage_film", "فيلم كلاسيك", ColorSettings("vintage_film", 0.02f, 0.95f, 0.78f, 1.05f, 0.16f, 0.38f, 0f))
    )

    val TRANSITIONS = listOf(
        TransitionOption("none", "بدون انتقال"),
        TransitionOption("fade", "تلاشي ناعم (Fade)"),
        TransitionOption("dissolve", "ذوبان (Dissolve)"),
        TransitionOption("wipeleft", "مسح لليسار"),
        TransitionOption("wiperight", "مسح لليمين"),
        TransitionOption("slideleft", "انزلاق لليسار"),
        TransitionOption("slideright", "انزلاق لليمين"),
        TransitionOption("circleopen", "فتح دائري"),
        TransitionOption("radial", "مسح دائري"),
        TransitionOption("smoothup", "انزلاق للأعلى"),
        TransitionOption("smoothdown", "انزلاق للأسفل"),
        TransitionOption("pixelize", "تكسير بكسلات")
    )

    val ASPECT_RATIOS = listOf(
        AspectRatioOption("9:16", "9:16 ريلز / تيك توك", 1080, 1920),
        AspectRatioOption("16:9", "16:9 يوتيوب / أفقي", 1920, 1080),
        AspectRatioOption("1:1", "1:1 مربع انستجرام", 1080, 1080),
        AspectRatioOption("4:5", "4:5 بوست طولي", 1080, 1350)
    )

    val SFX_LIBRARY = listOf(
        SfxAsset("whoosh", "whoosh.wav", "هواء سريع (Whoosh)", "انتقالات"),
        SfxAsset("swoosh_soft", "swoosh_soft.wav", "سويتش ناعم (Swoosh)", "انتقالات"),
        SfxAsset("pop", "pop.wav", "بوب لطيف (Pop)", "شروحات"),
        SfxAsset("click", "click.wav", "كليك ماوس (Click)", "شروحات"),
        SfxAsset("ding", "ding.wav", "رنة تنبيه (Ding)", "تنبيه"),
        SfxAsset("chime_warm", "chime_warm.wav", "جرس دافئ (Chime)", "روحاني"),
        SfxAsset("notification", "notification.wav", "إشعار (Notification)", "شروحات"),
        SfxAsset("sub_hit", "sub_hit.wav", "ضربة سينمائية (Sub Hit)", "سينمائي"),
        SfxAsset("shutter", "shutter.wav", "صوت كاميرا (Shutter)", "مؤثرات"),
        SfxAsset("rise_intro", "rise_intro.wav", "تصاعد مقدمة (Riser)", "سينمائي")
    )

    val STICKER_LIBRARY = listOf(
        StickerAsset("arrow_right", "arrow_right.png", "سهم يمين أحمر"),
        StickerAsset("arrow_left", "arrow_left.png", "سهم يسار أحمر"),
        StickerAsset("arrow_down", "arrow_down.png", "سهم لأسفل ذهبي"),
        StickerAsset("circle_focus", "circle_focus.png", "دائرة تركيز"),
        StickerAsset("check_mark", "check_mark.png", "علامة صح خضراء"),
        StickerAsset("cross_mark", "cross_mark.png", "علامة خطأ حمراء"),
        StickerAsset("warning_badge", "warning_badge.png", "تنبيه / مهم"),
        StickerAsset("subscribe_badge", "subscribe_badge.png", "زر اشتراك"),
        StickerAsset("like_badge", "like_badge.png", "إعجاب"),
        StickerAsset("bell_badge", "bell_badge.png", "جرس")
    )
}
