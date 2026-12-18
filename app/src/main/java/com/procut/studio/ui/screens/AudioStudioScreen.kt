package com.procut.studio.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.procut.studio.model.AudioSettings
import com.procut.studio.model.ProCutCatalog
import com.procut.studio.ui.ProCutUiState
import com.procut.studio.ui.theme.AccentEmerald
import com.procut.studio.ui.theme.AccentGold
import com.procut.studio.ui.theme.BgObsidian
import com.procut.studio.ui.theme.BorderSubtle
import com.procut.studio.ui.theme.SurfaceElevated
import com.procut.studio.ui.theme.SurfaceSlate
import com.procut.studio.ui.theme.TextMuted
import java.io.File

@Composable
fun AudioStudioScreen(
    state: ProCutUiState,
    onApplyPreset: (String) -> Unit,
    onUpdateAudio: (AudioSettings) -> Unit,
    onApplyToAll: () -> Unit,
    onPreviewAudio: () -> Unit,
    onExportAudioOnly: (String) -> Unit
) {
    val a = state.masterAudio
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlayingPreview by remember { mutableStateOf(false) }

    LaunchedEffect(state.lastAudioPreviewFile) {
        val f = state.lastAudioPreviewFile ?: return@LaunchedEffect
        if (f.exists()) {
            try {
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(f.absolutePath)
                    prepare()
                    setOnCompletionListener { isPlayingPreview = false }
                    start()
                }
                isPlayingPreview = true
            } catch (_: Exception) {
                isPlayingPreview = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { mediaPlayer?.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Audio Badge
        val presetName = ProCutCatalog.AUDIO_PRESETS.firstOrNull { it.id == a.presetId }?.nameAr ?: "مخصص"
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AccentEmerald.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("🎙️ التأثير النشط الآن: $presetName", color = AccentEmerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    text = if (a.reverbEnabled) "الريفيرب مفعل (${a.reverbMix}%) • الغرفة: ${a.irId}" else "الريفيرب غير مفعل",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onApplyToAll,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("✅ تطبيق التأثير على الفيديو بالكامل", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onPreviewAudio,
                        enabled = !state.isExporting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("▶️ معاينة الصوت", color = Color.White, fontSize = 12.sp)
                    }
                    if (isPlayingPreview) {
                        OutlinedButton(
                            onClick = {
                                mediaPlayer?.stop()
                                isPlayingPreview = false
                            }
                        ) {
                            Text("إيقاف", color = AccentGold, fontSize = 12.sp)
                        }
                    }
                }
                if (state.isExporting) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { state.exportProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentEmerald
                    )
                    Text("${state.exportProgress}%", color = AccentEmerald, fontSize = 11.sp)
                }
            }
        }

        // Quick Presets
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("بريستات الصوت الجاهزة (مطابقة للكمبيوتر)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProCutCatalog.AUDIO_PRESETS.forEach { p ->
                        FilterChip(
                            selected = a.presetId == p.id,
                            onClick = { onApplyPreset(p.id) },
                            label = { Text("${p.icon} ${p.nameAr}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Convolution Reverb (IR)
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏛️ صدى حقيقي (Convolution Reverb IR)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Switch(
                        checked = a.reverbEnabled,
                        onCheckedChange = { onUpdateAudio(a.copy(reverbEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = AccentEmerald)
                    )
                }
                if (a.reverbEnabled) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProCutCatalog.IR_LIBRARY.forEach { room ->
                            FilterChip(
                                selected = a.irId == room.id,
                                onClick = { onUpdateAudio(a.copy(irId = room.id)) },
                                label = { Text("${room.nameAr} (${room.rt60})", fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LabeledSlider("نسبة الصدى (Mix %)", a.reverbMix.toFloat(), 5f..90f) {
                        onUpdateAudio(a.copy(reverbMix = it.toInt()))
                    }
                    LabeledSlider("التأخير المبدئي (Pre-Delay ms)", a.reverbPreDelayMs.toFloat(), 0f..180f) {
                        onUpdateAudio(a.copy(reverbPreDelayMs = it.toInt()))
                    }
                }
            }
        }

        // Stereo Delay / Echo
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔁 ديلاي / إيكو ستيريو (Delay)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Switch(
                        checked = a.delayEnabled,
                        onCheckedChange = { onUpdateAudio(a.copy(delayEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = AccentEmerald)
                    )
                }
                if (a.delayEnabled) {
                    LabeledSlider("الزمن (ms)", a.delayMs.toFloat(), 80f..800f) { onUpdateAudio(a.copy(delayMs = it.toInt())) }
                    LabeledSlider("الارتداد (Feedback %)", a.delayFeedback.toFloat(), 5f..70f) { onUpdateAudio(a.copy(delayFeedback = it.toInt())) }
                    LabeledSlider("المزج (Mix %)", a.delayMix.toFloat(), 5f..55f) { onUpdateAudio(a.copy(delayMix = it.toInt())) }
                }
            }
        }

        // Noise Reduction & Gate
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("🔇 عزل الضوضاء والبوابة الصوتية", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                LabeledSlider("عزل الضوضاء (AFFTDN)", a.denoiseStrength.toFloat(), 0f..100f) { onUpdateAudio(a.copy(denoiseStrength = it.toInt())) }
                LabeledSlider("فلتر الترددات المنخفضة (HPF Hz)", a.highPassHz.toFloat(), 0f..200f) { onUpdateAudio(a.copy(highPassHz = it.toInt())) }
                LabeledSlider("تنعيم حروف الصفير (De-Esser)", a.deEssAmount.toFloat(), 0f..100f) { onUpdateAudio(a.copy(deEssAmount = it.toInt())) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("بوابة الضوضاء (Noise Gate)", color = Color.White, fontSize = 12.sp)
                    Switch(checked = a.gateEnabled, onCheckedChange = { onUpdateAudio(a.copy(gateEnabled = it)) })
                }
            }
        }

        // 5-Band EQ & Dynamics
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("🎛️ إيكولايزر 5 نطاقات (EQ)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                LabeledSlider("80 Hz (عمق)", a.eq80, -10f..10f) { onUpdateAudio(a.copy(eq80 = it)) }
                LabeledSlider("250 Hz (دفء)", a.eq250, -10f..10f) { onUpdateAudio(a.copy(eq250 = it)) }
                LabeledSlider("1 kHz (وضوح)", a.eq1000, -10f..10f) { onUpdateAudio(a.copy(eq1000 = it)) }
                LabeledSlider("3.5 kHz (حضور)", a.eq3500, -10f..10f) { onUpdateAudio(a.copy(eq3500 = it)) }
                LabeledSlider("10 kHz (لمعة)", a.eq10000, -10f..10f) { onUpdateAudio(a.copy(eq10000 = it)) }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الكمبريسور (Compressor)", color = Color.White, fontSize = 12.sp)
                    Switch(checked = a.compEnabled, onCheckedChange = { onUpdateAudio(a.copy(compEnabled = it)) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الليمتر (Limiter)", color = Color.White, fontSize = 12.sp)
                    Switch(checked = a.limiterEnabled, onCheckedChange = { onUpdateAudio(a.copy(limiterEnabled = it)) })
                }
            }
        }

        // Export Audio Only
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("💾 تصدير الصوت فقط (استوديو الصوت)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("WAV", "MP3", "FLAC", "AAC").forEach { fmt ->
                        OutlinedButton(
                            onClick = { onExportAudioOnly(fmt) },
                            enabled = !state.isExporting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(fmt, color = AccentEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
