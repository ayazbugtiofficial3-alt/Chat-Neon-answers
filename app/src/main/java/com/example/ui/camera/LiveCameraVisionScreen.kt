package com.example.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.viewmodel.LiveCameraUiState
import java.util.concurrent.Executors

// ============================================================================
// LOCKED FEATURE: Sparkle Full-Screen Live Camera Vision + Fluid Wave + Search
// Preserved permanently across future Neon Chat updates.
// ============================================================================

@Composable
fun LiveCameraVisionScreen(
    state: LiveCameraUiState,
    onCameraFrame: (Bitmap) -> Unit,
    onToggleMic: () -> Unit,
    onInterruptAndAsk: () -> Unit,
    onToggleLens: () -> Unit,
    onToggleTorch: () -> Unit,
    onPermissionsUpdated: (hasCamera: Boolean, hasMic: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCameraFrame by rememberUpdatedState(onCameraFrame)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED)
        hasMicPermission = grants[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED)
        onPermissionsUpdated(hasCameraPermission, hasMicPermission)
    }

    LaunchedEffect(Unit) {
        hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasMicPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        onPermissionsUpdated(hasCameraPermission, hasMicPermission)

        if ((!hasCameraPermission || !hasMicPermission) && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            val missing = buildList {
                if (!hasCameraPermission) add(Manifest.permission.CAMERA)
                if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
            }
            if (missing.isNotEmpty()) {
                permissionLauncher.launch(missing.toTypedArray())
            }
        }
    }

    BackHandler(enabled = true) {
        onClose()
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(state.torchEnabled, state.useFrontCamera, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        runCatching {
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(!state.useFrontCamera && state.torchEnabled)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("live_camera_vision_screen")
    ) {
        if (hasCameraPermission) {
            val previewView = remember {
                PreviewView(context).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                }
            }
            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_camera_preview")
            )

            DisposableEffect(lifecycleOwner, state.useFrontCamera, hasCameraPermission) {
                var cameraProviderRef: ProcessCameraProvider? = null
                val providerFuture = ProcessCameraProvider.getInstance(context)
                val listener = Runnable {
                    try {
                        val provider = providerFuture.get()
                        cameraProviderRef = provider

                        val preview = Preview.Builder()
                            .build()
                            .also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }

                        val resolutionSelector = androidx.camera.core.resolutionselector.ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                androidx.camera.core.resolutionselector.ResolutionStrategy(
                                    android.util.Size(640, 480),
                                    androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()

                        val analysis = ImageAnalysis.Builder()
                            .setResolutionSelector(resolutionSelector)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { imageAnalysis ->
                                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    val bitmap = imageProxyToScaledBitmap(imageProxy, maxDimensionPx = 512)
                                    if (bitmap != null) {
                                        currentOnCameraFrame(bitmap)
                                    }
                                }
                            }

                        val desiredSelector = if (state.useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        val resolvedSelector = if (provider.hasCamera(desiredSelector)) {
                            desiredSelector
                        } else if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        } else {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        }

                        provider.unbindAll()
                        boundCamera = provider.bindToLifecycle(
                            lifecycleOwner,
                            resolvedSelector,
                            preview,
                            analysis
                        )
                    } catch (e: Exception) {
                        Log.e("LiveCameraVision", "Unable to start CameraX live stream", e)
                    }
                }

                providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))

                onDispose {
                    boundCamera = null
                    runCatching { cameraProviderRef?.unbindAll() }
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    analysisExecutor.shutdown()
                }
            }
        } else {
            // Friendly permission request overlay when CAMERA permission is not yet granted
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF090D16), Color(0xFF131126), Color(0xFF070A12))
                        )
                    )
                    .padding(24.dp)
                    .testTag("live_camera_permission_card")
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF151824).copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(NeonBlue, NeonPurple, NeonPink)))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Camera Permission",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Allow Camera & Microphone",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Neon Live Vision needs camera access to see objects in real time and microphone access to answer your spoken questions out loud.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCBD5E1),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.CAMERA,
                                        Manifest.permission.RECORD_AUDIO
                                    )
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("live_camera_grant_permission_button")
                        ) {
                            Text("Enable Live Camera", fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Open App Settings", color = Color.White)
                        }
                    }
                }
            }
        }

        // Top subtle vignette for crisp HUD contrast
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent)
                    )
                )
        )

        // Bottom subtle gradient behind wave + captions + controls
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(250.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.68f)
                        )
                    )
                )
        )

        // Full-width Glowing Colorful Fluid Wave Animation across the live screen
        LiveFluidWaveOverlay(
            isSpeaking = state.isSpeaking,
            isListening = state.isListening,
            isAnalyzing = state.isAnalyzing,
            audioRmsLevel = state.micRmsLevel,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )

        // Top Floating Status HUD & Camera Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                LiveStatusBadgePill(
                    statusText = state.statusBadge,
                    isAnalyzing = state.isAnalyzing
                )

                Spacer(modifier = Modifier.weight(1f))

                if (!state.useFrontCamera && hasCameraPermission) {
                    IconButton(
                        onClick = onToggleTorch,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            .testTag("live_camera_torch_button")
                    ) {
                        Icon(
                            imageVector = if (state.torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = if (state.torchEnabled) "Turn Flash Off" else "Turn Flash On",
                            tint = if (state.torchEnabled) Color(0xFFFACC15) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                if (hasCameraPermission) {
                    IconButton(
                        onClick = onToggleLens,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            .testTag("live_camera_flip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch Camera",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .testTag("live_camera_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Live Camera",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real-time recognized Object / Scene Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF0F172A).copy(alpha = 0.72f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.7f), NeonPurple.copy(alpha = 0.7f)))
                ),
                modifier = Modifier.testTag("live_camera_detected_label")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Detected Object",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.detectedLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom Spoken Answer & Google Search Grounding Captions + Controls
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Optional user voice question pill
            AnimatedVisibility(
                visible = state.lastUserTranscript.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NeonBlue.copy(alpha = 0.26f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .testTag("live_camera_user_transcript")
                ) {
                    Text(
                        text = "You: \"${state.lastUserTranscript}\"",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Live AI Voice Output + Google Search Grounding Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0B1020).copy(alpha = 0.76f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            NeonCyan.copy(alpha = 0.45f),
                            NeonPurple.copy(alpha = 0.45f),
                            NeonPink.copy(alpha = 0.45f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
                    .testTag("live_camera_caption_card")
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Neon Live AI",
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isSpeaking) "Speaking out loud" else if (state.isAnalyzing) "Identifying & searching..." else "Neon Live Vision",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = NeonCyan
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (state.groundingSources.isNotEmpty() || state.statusBadge.contains("SEARCH")) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Google Search",
                                        tint = Color(0xFF93C5FD),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Google Search",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFDBEAFE)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = state.errorNotice ?: state.aiResponseText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp
                        ),
                        color = if (state.errorNotice != null) Color(0xFFFCA5A5) else Color.White,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (state.groundingSources.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            state.groundingSources.forEach { source ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier.clickable {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(source.uri))
                                            )
                                        }
                                    }
                                ) {
                                    Text(
                                        text = source.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBAE6FD),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Controls Dock
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                // Mic Mute / Unmute
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.micEnabled) {
                                Color.White.copy(alpha = 0.16f)
                            } else {
                                Color(0xFFEF4444).copy(alpha = 0.30f)
                            }
                        )
                        .border(
                            1.dp,
                            if (state.micEnabled) Color.White.copy(alpha = 0.32f) else Color(0xFFFCA5A5),
                            CircleShape
                        )
                        .clickable {
                            if (!hasMicPermission) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            } else {
                                onToggleMic()
                            }
                        }
                        .testTag("live_camera_mic_button")
                ) {
                    Icon(
                        imageVector = if (state.micEnabled && hasMicPermission) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = if (state.micEnabled) "Mute Live Microphone" else "Unmute Live Microphone",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Center Glowing Orb: Ask Question Now / Scan Now
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(14.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(NeonCyan, NeonBlue, NeonPurple, NeonPink)
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        .clickable {
                            if (!hasMicPermission) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            } else {
                                onInterruptAndAsk()
                            }
                        }
                        .testTag("live_camera_ask_now_button")
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Default.GraphicEq else Icons.Default.AutoAwesome,
                        contentDescription = "Ask Question About Live View",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // End Live Camera Session
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .clickable(onClick = onClose)
                        .testTag("live_camera_end_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "End Live Camera",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveStatusBadgePill(
    statusText: String,
    isAnalyzing: Boolean
) {
    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.56f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier.testTag("live_camera_status_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            if (isAnalyzing) {
                CircularProgressIndicator(
                    color = NeonCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(12.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = Color.White
            )
        }
    }
}
