package com.procut.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.procut.studio.model.ColorSettings
import com.procut.studio.model.ProCutCatalog
import com.procut.studio.model.SfxAsset
import com.procut.studio.model.StickerAsset
import com.procut.studio.model.VideoClip
import com.procut.studio.ui.ProCutUiState
import com.procut.studio.ui.theme.AccentEmerald
import com.procut.studio.ui.theme.AccentGold
import com.procut.studio.ui.theme.AccentRed
import com.procut.studio.ui.theme.BgObsidian
import com.procut.studio.ui.theme.BorderSubtle
import com.procut.studio.ui.theme.SurfaceElevated
import com.procut.studio.ui.theme.SurfaceSlate
import com.procut.studio.ui.theme.TextMuted
import java.io.File
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    state: ProCutUiState,
    onPickVideo: () -> Unit,
    onSelectClip: (Int) -> Unit,
    onRemoveClip: (Int) -> Unit,
    onUpdateClip: ((VideoClip) -> VideoClip) -> Unit,
    onUpdateColor: (ColorSettings) -> Unit,
    onApplyColorAll: (ColorSettings) -> Unit,
    onAddSticker: (StickerAsset) -> Unit,
    onMoveOverlay: (String, Float, Float) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onAddSfx: (SfxAsset) -> Unit,
    onRemoveSfx: (String) -> Unit
) {
    val context = LocalContext.current
    val clip = state.selectedClip
    var activeTool by remember { mutableStateOf("filters") }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }
    LaunchedEffect(clip?.path) {
        if (clip != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(File(clip.path).toURI().toString()))
            exoPlayer.prepare()
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }
    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // Preview Player + Draggable Sticker Overlays
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val boxW = with(density) { maxWidth.toPx() }
            val boxH = with(density) { maxHeight.toPx() }

            if (clip != null) {
                AndroidView(
                    factory = {
                        PlayerView(it).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("لا يوجد فيديو بعد", color = TextMuted, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onPickVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد فيديو من المعرض", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Draggable Sticker Overlays
            state.overlays.forEach { ov ->
                val sizePx = (boxW * ov.scale).roundToInt().coerceIn(48, 220)
                val sizeDp = with(density) { sizePx.toDp() }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            val ox = ((boxW - sizePx) * ov.x).roundToInt()
                            val oy = ((boxH - sizePx) * ov.y).roundToInt()
                            IntOffset(ox, oy)
                        }
                        .size(sizeDp)
                        .pointerInput(ov.id, boxW, boxH) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val nx = ov.x + drag.x / (boxW - sizePx).coerceAtLeast(1f)
                                val ny = ov.y + drag.y / (boxH - sizePx).coerceAtLeast(1f)
                                onMoveOverlay(ov.id, nx, ny)
                            }
                        }
                ) {
                    AsyncImage(
                        model = File(ov.path),
                        contentDescription = ov.nameAr,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Timeline Clips Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            state.clips.forEachIndexed { idx, c ->
                val selected = idx == state.selectedClipIndex
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (selected) SurfaceElevated else SurfaceSlate),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.5.dp, if (selected) AccentEmerald else BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { onSelectClip(idx) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مقطع ${idx + 1} (${String.format("%.1f", c.effectiveDurationSec)}ث)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { onRemoveClip(idx) }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "حذف", tint = AccentRed, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            FilterChip(
                selected = false,
                onClick = onPickVideo,
                label = { Text("+ إضافة مقطع", fontSize = 12.sp) }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Tool Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tools = listOf(
                "filters" to "🎨 الفلاتر",
                "trim" to "✂️ القص والسرعة",
                "stickers" to "✨ الستيكرات",
                "sfx" to "🔊 مؤثرات SFX",
                "trans" to "🔁 الانتقالات"
            )
            tools.forEach { (id, label) ->
                FilterChip(
                    selected = activeTool == id,
                    onClick = { activeTool = id },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceSlate),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                when (activeTool) {
                    "filters" -> {
                        val c = clip?.color ?: ColorSettings()
                        Text("الفلاتر اللونية الجاهزة", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProCutCatalog.COLOR_LOOKS.forEach { look ->
                                FilterChip(
                                    selected = c.lookId == look.id,
                                    onClick = { onUpdateColor(look.settings) },
                                    label = { Text(look.nameAr, fontSize = 11.sp) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LabeledSlider("الإضاءة", c.brightness, -0.4f..0.4f) { onUpdateColor(c.copy(brightness = it)) }
                        LabeledSlider("التباين", c.contrast, 0.5f..1.8f) { onUpdateColor(c.copy(contrast = it)) }
                        LabeledSlider("التشبع", c.saturation, 0f..2f) { onUpdateColor(c.copy(saturation = it)) }
                        LabeledSlider("الدفء", c.warmth, -0.5f..0.5f) { onUpdateColor(c.copy(warmth = it)) }
                        LabeledSlider("تعتيم الأطراف", c.vignette, 0f..1f) { onUpdateColor(c.copy(vignette = it)) }
                        LabeledSlider("الحدة", c.sharpen, 0f..1f) { onUpdateColor(c.copy(sharpen = it)) }
                        LabeledSlider("التمويه (Blur)", c.blur, 0f..20f) { onUpdateColor(c.copy(blur = it)) }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { onApplyColorAll(c) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("تطبيق الفلتر اللوني على كل المقاطع", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }

                    "trim" -> {
                        if (clip == null) {
                            Text("اختر مقطع فيديو أولاً.", color = TextMuted)
                        } else {
                            Text("القص والسرعة والإطار", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.height(6.dp))
                            LabeledSlider("بداية المقطع (${String.format("%.1f", clip.trimStartSec)}ث)", clip.trimStartSec, 0f..(clip.trimEndSec - 0.3f).coerceAtLeast(0.3f)) { v ->
                                onUpdateClip { it.copy(trimStartSec = v) }
                            }
                            LabeledSlider("نهاية المقطع (${String.format("%.1f", clip.trimEndSec)}ث)", clip.trimEndSec, (clip.trimStartSec + 0.3f).coerceAtMost(clip.durationSec)..clip.durationSec.coerceAtLeast(0.5f)) { v ->
                                onUpdateClip { it.copy(trimEndSec = v) }
                            }
                            LabeledSlider("السرعة (${String.format("%.2f", clip.speed)}x)", clip.speed, 0.5f..2.5f) { v ->
                                onUpdateClip { it.copy(speed = v) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = clip.fitMode == "cover",
                                    onClick = { onUpdateClip { it.copy(fitMode = "cover") } },
                                    label = { Text("ملء الشاشة (Cover)") }
                                )
                                FilterChip(
                                    selected = clip.fitMode == "contain",
                                    onClick = { onUpdateClip { it.copy(fitMode = "contain") } },
                                    label = { Text("احتواء كامل (Contain)") }
                                )
                                IconButton(onClick = { onUpdateClip { it.copy(flipH = !it.flipH) } }) {
                                    Icon(Icons.Default.Flip, contentDescription = "قلب أفقي", tint = if (clip.flipH) AccentEmerald else Color.White)
                                }
                            }
                        }
                    }

                    "stickers" -> {
                        Text("الستيكرات المدمجة (اضغط للإضافة ثم اسحب على الفيديو)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProCutCatalog.STICKER_LIBRARY.forEach { st ->
                                Surface(
                                    color = SurfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.clickable { onAddSticker(st) }
                                ) {
                                    Text(
                                        text = st.nameAr,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        if (state.overlays.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            state.overlays.forEach { ov ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("• ${ov.nameAr}", color = Color.White, fontSize = 12.sp)
                                    IconButton(onClick = { onRemoveOverlay(ov.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "إزالة", tint = AccentRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    "sfx" -> {
                        Text("مؤثرات صوتية مدمجة (SFX)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProCutCatalog.SFX_LIBRARY.forEach { sfx ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onAddSfx(sfx) },
                                    label = { Text("+ ${sfx.nameAr}", fontSize = 11.sp) }
                                )
                            }
                        }
                        if (state.sfxClips.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            state.sfxClips.forEach { s ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("🔊 ${s.nameAr}", color = Color.White, fontSize = 12.sp)
                                    IconButton(onClick = { onRemoveSfx(s.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "إزالة", tint = AccentRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    "trans" -> {
                        Text("الانتقال بعد المقطع المحدد", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProCutCatalog.TRANSITIONS.forEach { tr ->
                                FilterChip(
                                    selected = clip?.transition == tr.id,
                                    onClick = { onUpdateClip { it.copy(transition = tr.id) } },
                                    label = { Text(tr.nameAr, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White, fontSize = 12.sp)
            Text(String.format("%.2f", value), color = AccentEmerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = AccentEmerald, activeTrackColor = AccentEmerald)
        )
    }
}
