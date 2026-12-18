package com.procut.studio.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.procut.studio.engine.AssetManagerHelper
import com.procut.studio.engine.FfmpegEngine
import com.procut.studio.engine.MediaStoreHelper
import com.procut.studio.model.AudioSettings
import com.procut.studio.model.ColorSettings
import com.procut.studio.model.ExportSettings
import com.procut.studio.model.OverlayItem
import com.procut.studio.model.ProCutCatalog
import com.procut.studio.model.SfxAsset
import com.procut.studio.model.SfxClip
import com.procut.studio.model.StickerAsset
import com.procut.studio.model.VideoClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab(val labelAr: String) {
    CAMERA("التصوير"),
    EDITOR("المونتاج"),
    AUDIO("الصوت"),
    EXPORT("التصدير")
}

data class ProCutUiState(
    val currentTab: AppTab = AppTab.CAMERA,
    val clips: List<VideoClip> = emptyList(),
    val selectedClipIndex: Int = 0,
    val overlays: List<OverlayItem> = emptyList(),
    val sfxClips: List<SfxClip> = emptyList(),
    val masterAudio: AudioSettings = ProCutCatalog.DEFAULT_AUDIO,
    val exportSettings: ExportSettings = ExportSettings(),
    val isExporting: Boolean = false,
    val exportProgress: Int = 0,
    val statusMessage: String? = null,
    val lastExportedFile: File? = null,
    val lastExportedUri: Uri? = null,
    val lastAudioPreviewFile: File? = null,
    val lastLogText: String = ""
) {
    val selectedClip: VideoClip?
        get() = clips.getOrNull(selectedClipIndex) ?: clips.firstOrNull()
}

class ProCutViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ProCutUiState())
    val state: StateFlow<ProCutUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            AssetManagerHelper.ensureAssetsExtracted(getApplication())
            refreshLog()
        }
    }

    fun selectTab(tab: AppTab) {
        _state.update { it.copy(currentTab = tab) }
    }

    fun clearMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun addVideoFile(file: File, jumpToEditor: Boolean = true) {
        val info = FfmpegEngine.probeMedia(file.absolutePath)
        val master = _state.value.masterAudio
        val newClip = VideoClip(
            path = file.absolutePath,
            name = file.name,
            durationSec = info.durationSec,
            trimStartSec = 0f,
            trimEndSec = info.durationSec,
            hasAudio = info.hasAudio,
            audio = master.copy()
        )
        _state.update { st ->
            val updated = st.clips + newClip
            st.copy(
                clips = updated,
                selectedClipIndex = updated.lastIndex,
                currentTab = if (jumpToEditor) AppTab.EDITOR else st.currentTab,
                statusMessage = "تم إضافة المقطع: ${file.name} (${String.format("%.1f", info.durationSec)} ثانية)"
            )
        }
    }

    fun importVideoFromUri(uri: Uri) {
        viewModelScope.launch {
            val file = MediaStoreHelper.copyUriToCache(getApplication(), uri, "clip")
            if (file != null) {
                addVideoFile(file, jumpToEditor = true)
            } else {
                _state.update { it.copy(statusMessage = "تعذر قراءة ملف الفيديو.") }
            }
        }
    }

    fun importSubtitleFromUri(uri: Uri) {
        viewModelScope.launch {
            val file = MediaStoreHelper.copyUriToCache(getApplication(), uri, "subs")
            if (file != null) {
                _state.update {
                    it.copy(
                        exportSettings = it.exportSettings.copy(subtitlePath = file.absolutePath),
                        statusMessage = "تم إضافة ملف الترجمة: ${file.name}"
                    )
                }
            }
        }
    }

    fun selectClip(index: Int) {
        _state.update { it.copy(selectedClipIndex = index.coerceIn(0, (it.clips.size - 1).coerceAtLeast(0))) }
    }

    fun removeClip(index: Int) {
        _state.update { st ->
            val list = st.clips.toMutableList()
            if (index in list.indices) list.removeAt(index)
            st.copy(clips = list, selectedClipIndex = st.selectedClipIndex.coerceAtMost((list.size - 1).coerceAtLeast(0)))
        }
    }

    fun updateSelectedClip(transform: (VideoClip) -> VideoClip) {
        _state.update { st ->
            val idx = st.selectedClipIndex
            if (idx !in st.clips.indices) return@update st
            val updated = st.clips.toMutableList()
            updated[idx] = transform(updated[idx])
            st.copy(clips = updated)
        }
    }

    fun updateColor(color: ColorSettings) {
        updateSelectedClip { it.copy(color = color) }
    }

    fun applyColorToAll(color: ColorSettings) {
        _state.update { st ->
            st.copy(
                clips = st.clips.map { it.copy(color = color) },
                statusMessage = "تم تطبيق الفلتر اللوني على كل المقاطع."
            )
        }
    }

    fun updateAudio(newAudio: AudioSettings) {
        _state.update { st ->
            val updatedClips = st.clips.mapIndexed { idx, clip ->
                if (idx == st.selectedClipIndex) clip.copy(audio = newAudio) else clip
            }
            st.copy(masterAudio = newAudio, clips = updatedClips)
        }
    }

    fun applyPreset(presetId: String) {
        val preset = ProCutCatalog.AUDIO_PRESETS.firstOrNull { it.id == presetId } ?: return
        updateAudio(preset.params.copy())
        _state.update { it.copy(statusMessage = "تم اختيار بريست: ${preset.nameAr}") }
    }

    fun applyAudioToAllClips() {
        _state.update { st ->
            val master = st.masterAudio
            st.copy(
                clips = st.clips.map { it.copy(audio = master.copy()) },
                statusMessage = "✅ تم تطبيق إعدادات الصوت على كل المقاطع بنجاح!"
            )
        }
    }

    fun addSticker(asset: StickerAsset) {
        val path = AssetManagerHelper.resolveStickerPath(getApplication(), asset.file) ?: return
        val totalDur = _state.value.clips.sumOf { it.effectiveDurationSec.toDouble() }.toFloat().coerceAtLeast(4f)
        val item = OverlayItem(
            nameAr = asset.nameAr,
            path = path,
            startSec = 0f,
            durationSec = minOf(4f, totalDur)
        )
        _state.update { it.copy(overlays = it.overlays + item, statusMessage = "تم إضافة ستيكر: ${asset.nameAr} (اسحبه على الشاشة)") }
    }

    fun updateOverlayPosition(id: String, x: Float, y: Float) {
        _state.update { st ->
            st.copy(overlays = st.overlays.map {
                if (it.id == id) it.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f)) else it
            })
        }
    }

    fun removeOverlay(id: String) {
        _state.update { st -> st.copy(overlays = st.overlays.filterNot { it.id == id }) }
    }

    fun addSfx(asset: SfxAsset) {
        val path = AssetManagerHelper.resolveSfxPath(getApplication(), asset.file) ?: return
        val sfx = SfxClip(nameAr = asset.nameAr, path = path, startSec = 0f, volume = 0.85f)
        _state.update { it.copy(sfxClips = it.sfxClips + sfx, statusMessage = "تم إضافة مؤثر صوتي: ${asset.nameAr}") }
    }

    fun removeSfx(id: String) {
        _state.update { st -> st.copy(sfxClips = st.sfxClips.filterNot { it.id == id }) }
    }

    fun updateExportSettings(settings: ExportSettings) {
        _state.update { it.copy(exportSettings = settings) }
    }

    fun generateAudioPreview() {
        val clip = _state.value.selectedClip
        if (clip == null) {
            _state.update { it.copy(statusMessage = "أضف فيديو أو صوّر مقطعاً أولاً لمعاينة الصوت.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, exportProgress = 0, statusMessage = "جارٍ تجهيز معاينة الصوت بالريفيرب...") }
            val outFile = File(getApplication<Application>().cacheDir, "procut_audio_preview.wav")
            val dur = minOf(15f, clip.effectiveDurationSec)
            val res = FfmpegEngine.exportAudioPreview(
                context = getApplication(),
                inputPath = clip.path,
                audioSettings = _state.value.masterAudio,
                startSec = clip.trimStartSec,
                durationSec = dur,
                format = "wav",
                outputFile = outFile,
                onProgress = { p -> _state.update { it.copy(exportProgress = p) } }
            )
            refreshLog()
            res.fold(
                onSuccess = { f ->
                    _state.update {
                        it.copy(
                            isExporting = false,
                            exportProgress = 100,
                            lastAudioPreviewFile = f,
                            statusMessage = "✅ جاهز! استمع للصوت المعالج الآن."
                        )
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(isExporting = false, statusMessage = e.message ?: "خطأ في المعاينة") }
                }
            )
        }
    }

    fun exportAudioOnly(format: String) {
        val clip = _state.value.selectedClip
        if (clip == null) {
            _state.update { it.copy(statusMessage = "أضف مقطعاً أولاً لتصدير الصوت.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, exportProgress = 0, statusMessage = "جارٍ تصدير الصوت ($format)...") }
            val ext = format.lowercase()
            val outFile = File(getApplication<Application>().cacheDir, "ProCut_Audio_${System.currentTimeMillis()}.$ext")
            val res = FfmpegEngine.exportAudioPreview(
                context = getApplication(),
                inputPath = clip.path,
                audioSettings = _state.value.masterAudio,
                startSec = clip.trimStartSec,
                durationSec = clip.trimEndSec - clip.trimStartSec,
                format = ext,
                outputFile = outFile,
                onProgress = { p -> _state.update { it.copy(exportProgress = p) } }
            )
            refreshLog()
            res.fold(
                onSuccess = { f ->
                    val mime = when (ext) {
                        "wav" -> "audio/wav"
                        "flac" -> "audio/flac"
                        "aac", "m4a" -> "audio/mp4"
                        else -> "audio/mpeg"
                    }
                    val saved = MediaStoreHelper.saveAudioToMusic(getApplication(), f, f.name, mime)
                    _state.update {
                        it.copy(
                            isExporting = false,
                            exportProgress = 100,
                            lastExportedFile = f,
                            lastExportedUri = saved,
                            statusMessage = "✅ تم حفظ الصوت في مجلد Music/ProCutStudio"
                        )
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(isExporting = false, statusMessage = e.message ?: "خطأ في تصدير الصوت") }
                }
            )
        }
    }

    fun exportVideo() {
        val st = _state.value
        if (st.clips.isEmpty()) {
            _state.update { it.copy(statusMessage = "أضف فيديو أو صوّر مقطعاً أولاً.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, exportProgress = 0, statusMessage = "جارٍ تصدير الفيديو بكل التأثيرات...") }
            val outFile = File(getApplication<Application>().cacheDir, "ProCut_${System.currentTimeMillis()}.mp4")
            val res = FfmpegEngine.exportVideoProject(
                context = getApplication(),
                clips = st.clips,
                overlays = st.overlays,
                sfxClips = st.sfxClips,
                masterAudio = st.masterAudio,
                settings = st.exportSettings,
                outputFile = outFile,
                onProgress = { p -> _state.update { it.copy(exportProgress = p) } }
            )
            refreshLog()
            res.fold(
                onSuccess = { f ->
                    val uri = MediaStoreHelper.saveVideoToGallery(getApplication(), f, f.name)
                    _state.update {
                        it.copy(
                            isExporting = false,
                            exportProgress = 100,
                            lastExportedFile = f,
                            lastExportedUri = uri,
                            statusMessage = "✅ تم حفظ الفيديو في المعرض (Movies/ProCutStudio)!"
                        )
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(isExporting = false, statusMessage = e.message ?: "خطأ في التصدير") }
                }
            )
        }
    }

    fun refreshLog() {
        val f = File(getApplication<Application>().filesDir, "last_export.log")
        val text = if (f.exists()) f.readText().takeLast(3000) else "لا توجد سجلات تصدير بعد."
        _state.update { it.copy(lastLogText = text) }
    }
}
