package com.procut.studio.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.procut.studio.model.ExportSettings
import com.procut.studio.model.ProCutCatalog
import com.procut.studio.ui.ProCutUiState
import com.procut.studio.ui.theme.AccentEmerald
import com.procut.studio.ui.theme.AccentGold
import com.procut.studio.ui.theme.BgObsidian
import com.procut.studio.ui.theme.SurfaceElevated
import com.procut.studio.ui.theme.SurfaceSlate
import com.procut.studio.ui.theme.TextMuted

@Composable
fun ExportScreen(
    state: ProCutUiState,
    onUpdateSettings: (ExportSettings) -> Unit,
    onPickSubtitle: () -> Unit,
    onExportVideo: () -> Unit,
    onRefreshLog: () -> Unit
) {
    val context = LocalContext.current
    val s = state.exportSettings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("📐 مقاس الفيديو", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProCutCatalog.ASPECT_RATIOS.forEach { ratio ->
                        FilterChip(
                            selected = s.aspectRatioId == ratio.id,
                            onClick = { onUpdateSettings(s.copy(aspectRatioId = ratio.id)) },
                            label = { Text(ratio.nameAr, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("الإطارات في الثانية (FPS)", color = Color.White, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { f ->
                        FilterChip(
                            selected = s.fps == f,
                            onClick = { onUpdateSettings(s.copy(fps = f)) },
                            label = { Text("$f fps") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LabeledSlider("جودة الصورة (CRF - الأقل أعلى جودة)", s.crf.toFloat(), 16f..28f) {
                    onUpdateSettings(s.copy(crf = it.toInt()))
                }
                Spacer(Modifier.height(6.dp))
                Text("جودة الصوت (Bitrate)", color = Color.White, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("192k", "256k", "320k").forEach { br ->
                        FilterChip(
                            selected = s.audioBitrate == br,
                            onClick = { onUpdateSettings(s.copy(audioBitrate = br)) },
                            label = { Text(br) }
                        )
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("📝 دمج ترجمة (SRT / ASS)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = s.subtitlePath?.substringAfterLast('/') ?: "لم يتم اختيار ملف ترجمة",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onPickSubtitle, modifier = Modifier.fillMaxWidth()) {
                    Text("اختيار ملف ترجمة .SRT أو .ASS", color = Color.White)
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "عدد المقاطع: ${state.clips.size} • الستيكرات: ${state.overlays.size} • SFX: ${state.sfxClips.size}",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Text(
                    text = "الصوت: ${state.masterAudio.presetId} | ريفيرب: ${if (state.masterAudio.reverbEnabled) "مفعل (${state.masterAudio.reverbMix}%)" else "متوقف"}",
                    color = AccentEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onExportVideo,
                    enabled = !state.isExporting && state.clips.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (state.isExporting) "جارٍ التصدير... ${state.exportProgress}%" else "🚀 تصدير وحفظ في المعرض",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                if (state.isExporting) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { state.exportProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentEmerald
                    )
                }
                val exportedFile = state.lastExportedFile
                if (exportedFile != null && exportedFile.exists() && !state.isExporting) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportedFile)
                            val mime = if (exportedFile.name.endsWith(".mp4")) "video/mp4" else "audio/*"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة الملف المصدر"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📤 مشاركة آخر ملف مصدّر", color = AccentGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = SurfaceSlate), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("📋 سجل آخر عملية تصدير", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = onRefreshLog) { Text("تحديث", fontSize = 11.sp, color = Color.White) }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.lastLogText,
                    color = Color.LightGray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
