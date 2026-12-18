package com.procut.studio.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieEdit
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.procut.studio.ui.screens.AudioStudioScreen
import com.procut.studio.ui.screens.CameraScreen
import com.procut.studio.ui.screens.EditorScreen
import com.procut.studio.ui.screens.ExportScreen
import com.procut.studio.ui.theme.AccentEmerald
import com.procut.studio.ui.theme.BgObsidian
import com.procut.studio.ui.theme.SurfaceSlate
import com.procut.studio.ui.theme.TextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProCutApp(vm: ProCutViewModel = viewModel()) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val requiredPermissions = remember {
        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    }
    var hasCameraPermissions by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermissions = result.values.all { it }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) vm.importVideoFromUri(uri)
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) vm.importSubtitleFromUri(uri)
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = BgObsidian,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "ProCut Studio Mobile",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "تصوير • مونتاج • استوديو صوت IR",
                                color = AccentEmerald,
                                fontSize = 11.sp
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceSlate)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = SurfaceSlate) {
                    val items = listOf(
                        Triple(AppTab.CAMERA, "التصوير", Icons.Default.Videocam),
                        Triple(AppTab.EDITOR, "المونتاج", Icons.Default.MovieEdit),
                        Triple(AppTab.AUDIO, "الصوت", Icons.Default.GraphicEq),
                        Triple(AppTab.EXPORT, "التصدير", Icons.Default.SaveAlt)
                    )
                    items.forEach { (tab, label, icon) ->
                        NavigationBarItem(
                            selected = state.currentTab == tab,
                            onClick = { vm.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.Black,
                                selectedTextColor = AccentEmerald,
                                indicatorColor = AccentEmerald,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgObsidian)
                    .padding(innerPadding)
            ) {
                when (state.currentTab) {
                    AppTab.CAMERA -> CameraScreen(
                        hasPermissions = hasCameraPermissions,
                        onRequestPermissions = { permLauncher.launch(requiredPermissions) },
                        onVideoRecorded = { file -> vm.addVideoFile(file, jumpToEditor = true) },
                        onPickFromGallery = { videoPicker.launch("video/*") }
                    )

                    AppTab.EDITOR -> EditorScreen(
                        state = state,
                        onPickVideo = { videoPicker.launch("video/*") },
                        onSelectClip = vm::selectClip,
                        onRemoveClip = vm::removeClip,
                        onUpdateClip = vm::updateSelectedClip,
                        onUpdateColor = vm::updateColor,
                        onApplyColorAll = vm::applyColorToAll,
                        onAddSticker = vm::addSticker,
                        onMoveOverlay = vm::updateOverlayPosition,
                        onRemoveOverlay = vm::removeOverlay,
                        onAddSfx = vm::addSfx,
                        onRemoveSfx = vm::removeSfx
                    )

                    AppTab.AUDIO -> AudioStudioScreen(
                        state = state,
                        onApplyPreset = vm::applyPreset,
                        onUpdateAudio = vm::updateAudio,
                        onApplyToAll = vm::applyAudioToAllClips,
                        onPreviewAudio = vm::generateAudioPreview,
                        onExportAudioOnly = vm::exportAudioOnly
                    )

                    AppTab.EXPORT -> ExportScreen(
                        state = state,
                        onUpdateSettings = vm::updateExportSettings,
                        onPickSubtitle = { subtitlePicker.launch("*/*") },
                        onExportVideo = vm::exportVideo,
                        onRefreshLog = vm::refreshLog
                    )
                }
            }
        }
    }
}
