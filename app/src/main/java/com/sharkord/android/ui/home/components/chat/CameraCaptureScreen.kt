package com.sharkord.android.ui.home.components.chat

import com.sharkord.android.ui.components.CameraAvailability
import com.sharkord.android.ui.components.rememberCameraAvailability
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import com.sharkord.android.data.network.SharkordClient

@Composable
internal fun CameraCaptureDialog(
    channelId: Int,
    onFinish: (Int) -> Boolean,
    onCaptured: (String, Uri) -> Unit
) {
    // Keep the original channel and its upload callback together for the entire capture.
    val session = remember(channelId) {
        CameraCaptureSession(channelId, onFinish) { name, file ->
            onCaptured(name, Uri.fromFile(file))
        }
    }
    // Invalidate synchronously on Back or Close. Finalize can run before the next composition.
    val dismiss = session::cancel
    DisposableEffect(session) {
        onDispose { session.cancel() }
    }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CameraCaptureScreen(session, dismiss)
    }
}

@Composable
private fun CameraCaptureScreen(session: CameraCaptureSession, onClose: () -> Unit) {
    val context = LocalContext.current
    // A lens may have disappeared since the attachment menu was opened.
    val cameras = rememberCameraAvailability()
    if (cameras == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (!cameras.hasFrontOrBack) {
        LaunchedEffect(Unit) {
            Toast.makeText(context, com.sharkord.android.R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
            onClose()
        }
        return
    }
    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] ?: false
        val audioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        hasPermissions = cameraGranted && audioGranted
    }

    LaunchedEffect(Unit) {
        if (!hasPermissions) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    if (hasPermissions) {
        CameraPreviewContent(session, onClose)
    } else {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(androidx.compose.ui.res.stringResource(com.sharkord.android.R.string.camera_permissionsRequired), color = Color.White)
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { 
                    permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                }) {
                    Text(stringResource(com.sharkord.android.R.string.common_grantPermissions))
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onClose) {
                    Text(androidx.compose.ui.res.stringResource(com.sharkord.android.R.string.settings_close), color = Color.White)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CameraPreviewContent(
    session: CameraCaptureSession,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var isCompressing by remember { mutableStateOf(false) }
    var takingPhoto by remember { mutableStateOf(false) }
    var preferFront by remember { mutableStateOf(false) }
    var canSwitch by remember { mutableStateOf(false) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraFailed by remember { mutableStateOf(false) }

    val previewView = remember(context) { PreviewView(context) }
    val preview = remember(previewView) {
        Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
    }
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    val videoCapture = remember {
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
            .build()
        VideoCapture.withOutput(recorder)
    }

    DisposableEffect(lifecycleOwner, previewView, preferFront) {
        cameraFailed = false
        canSwitch = false
        var disposed = false
        var boundProvider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            // The dialog can close while CameraX is initializing.
            if (disposed || session.closed) return@addListener
            try {
                val provider = future.get()
                val cameras = CameraAvailability(
                    front = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA),
                    back = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                )
                // Binding all three use cases can fail on just one of the two cameras.
                canSwitch = cameras.canSwitch
                val facing = cameras.selectLens(preferFront)
                if (facing == null) {
                    cameraFailed = true
                    return@addListener
                }
                val selector = CameraSelector.Builder().requireLensFacing(facing).build()
                boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)
                boundProvider = provider
                lensFacing = facing
            } catch (e: Exception) {
                Log.e("CameraCaptureScreen", "Cannot start camera", e)
                cameraFailed = true
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            activeRecording?.stop()
            boundProvider?.unbind(preview, imageCapture, videoCapture)
            boundCamera = null
        }
    }

    val cameraInfo = boundCamera?.cameraInfo
    val cameraControl = boundCamera?.cameraControl
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
                .pointerInput(cameraInfo, cameraControl) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (cameraInfo != null && cameraControl != null) {
                            val state = cameraInfo.zoomState.value ?: return@detectTransformGestures
                            val newZoomRatio = (state.zoomRatio * zoom).coerceIn(state.minZoomRatio, state.maxZoomRatio)
                            cameraControl.setZoomRatio(newZoomRatio)
                        }
                    }
                }
                .pointerInput(cameraInfo, cameraControl) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (cameraInfo != null && cameraControl != null) {
                                val factory = previewView.meteringPointFactory
                                val point = factory.createPoint(offset.x, offset.y)
                                val action = FocusMeteringAction.Builder(point).build()
                                cameraControl.startFocusAndMetering(action)
                            }
                        }
                    )
                }
        )

        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 32.dp, start = 16.dp)
                .zIndex(1f).background(Color.Black.copy(alpha = 0.6f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
        }

        if (canSwitch && activeRecording == null && !isRecording && !isCompressing && !takingPhoto) {
            IconButton(
                onClick = { preferFront = !preferFront },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 32.dp, end = 16.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Flip Camera", tint = Color.White)
            }
        }

        if (boundCamera == null) {
            if (cameraFailed) {
                Text(
                    text = stringResource(com.sharkord.android.R.string.camera_unavailable),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            return@Box
        }

        // Recording Indicator
        if (isRecording) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .background(Color.Red.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(androidx.compose.ui.res.stringResource(com.sharkord.android.R.string.camera_recording), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        // Capture Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .size(80.dp)
                .border(4.dp, Color.White, CircleShape)
                .padding(8.dp)
                .clip(CircleShape)
                .background(if (isRecording) Color.Transparent else Color.White.copy(alpha = 0.5f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (session.closed || isCompressing || takingPhoto) return@detectTapGestures
                            if (activeRecording != null) {
                                activeRecording?.stop()
                            } else {
                                takingPhoto = true
                                val mirror = lensFacing == androidx.camera.core.CameraSelector.LENS_FACING_FRONT
                                imageCapture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                                imageCapture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: androidx.camera.core.ImageProxy) {
                                            try {
                                                if (!session.closed) savePhoto(context, image, mirror, session)
                                            } catch (e: Exception) {
                                                Log.e("CameraCaptureScreen", "Cannot save photo", e)
                                            } finally {
                                                image.close()
                                                takingPhoto = false
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            takingPhoto = false
                                            if (!session.closed) Log.e("CameraCaptureScreen", "Photo capture failed", exception)
                                        }
                                    }
                                )
                            }
                        },
                        onLongPress = {
                            if (!session.closed && !takingPhoto && !isCompressing && !isRecording && activeRecording == null) {
                                // Start Video Recording
                                val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
                                val file = try {
                                    File.createTempFile("recording_", ".mp4", context.cacheDir)
                                } catch (e: IOException) {
                                    Log.e("CameraCaptureScreen", "Cannot create recording", e)
                                    return@detectTapGestures
                                }
                                val outputOptions = FileOutputOptions.Builder(file).build()

                                activeRecording = try {
                                    videoCapture.output
                                        .prepareRecording(context, outputOptions)
                                        .apply {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                withAudioEnabled()
                                            }
                                        }
                                        .start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                                            when (recordEvent) {
                                                is VideoRecordEvent.Start -> {
                                                    if (!session.closed) isRecording = true
                                                }
                                                is VideoRecordEvent.Finalize -> {
                                                    activeRecording = null
                                                    isRecording = false
                                                    when {
                                                        session.closed || recordEvent.hasError() -> file.delete()
                                                        SharkordClient.session.compressMedia -> {
                                                            isCompressing = true
                                                            compressVideo(context, "$name.mp4", file, session) {
                                                                isCompressing = false
                                                            }
                                                        }
                                                        else -> session.deliver("$name.mp4", file)
                                                    }
                                                }
                                            }
                                        }
                                } catch (e: RuntimeException) {
                                    file.delete()
                                    Log.e("CameraCaptureScreen", "Cannot start recording", e)
                                    null
                                }
                            }
                        }
                    )
                }
        ) {
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Red)
                        .align(Alignment.Center)
                )
            }
        }
        
        Text(
            text = "Tap for photo, hold for video",
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        )
        
        if (isCompressing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .pointerInput(Unit) {
                        detectTapGestures { } // intercept and block taps
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(androidx.compose.ui.res.stringResource(com.sharkord.android.R.string.camera_compressing), color = Color.White)
                }
            }
        }
    }
}

private fun savePhoto(context: Context, image: ImageProxy, mirror: Boolean, session: CameraCaptureSession) {
    val rawBitmap = image.toBitmap()
    val rotationDegrees = image.imageInfo.rotationDegrees
    val matrix = android.graphics.Matrix()
    matrix.postRotate(rotationDegrees.toFloat())

    // mirror front camera
    if (mirror) {
        matrix.postScale(-1f, 1f)
    }

    val rotatedBitmap = android.graphics.Bitmap.createBitmap(
        rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
    )

    val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())

    var quality = 95
    var compressFormat = android.graphics.Bitmap.CompressFormat.JPEG
    var extension = "jpg"

    if (SharkordClient.session.compressMedia) {
        @Suppress("DEPRECATION")
        compressFormat = android.graphics.Bitmap.CompressFormat.WEBP
        extension = "webp"
        quality = when (SharkordClient.session.mediaQuality) {
            "High" -> 90
            "Medium" -> 70
            "Low" -> 50
            else -> 70
        }
    }

    val file = File.createTempFile("capture_", ".$extension", context.cacheDir)
    try {
        file.outputStream().use { stream ->
            if (!rotatedBitmap.compress(compressFormat, quality, stream)) throw IOException("Image encoding failed")
        }
    } catch (e: Exception) {
        file.delete()
        throw e
    }
    session.deliver("$name.$extension", file)
}

@OptIn(UnstableApi::class)
private fun compressVideo(
    context: Context,
    name: String,
    file: File,
    session: CameraCaptureSession,
    onFinished: () -> Unit
) {
    val compressedFile = File(context.cacheDir, "compressed_" + file.name)
    fun finish(success: Boolean) {
        onFinished()
        session.finishExport(name, file, compressedFile, success)
    }
    try {
        val mediaItem = MediaItem.fromUri(Uri.fromFile(file))
        val editedMediaItem = EditedMediaItem.Builder(mediaItem).build()

        val codecName = SharkordClient.session.mediaCodec
        val mimeType = when (codecName) {
            "AV1" -> MimeTypes.VIDEO_AV1
            "HEVC" -> MimeTypes.VIDEO_H265
            else -> MimeTypes.VIDEO_H264
        }

        val targetBitrate = when (SharkordClient.session.mediaQuality) {
            "High" -> 5_000_000 // 5 Mbps
            "Medium" -> 2_500_000 // 2.5 Mbps
            "Low" -> 1_000_000 // 1 Mbps
            else -> 2_500_000
        }

        val videoEncoderSettings = VideoEncoderSettings.Builder()
            .setBitrate(targetBitrate)
            .build()

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(videoEncoderSettings)
            .build()

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(mimeType)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    finish(true)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    Log.e("CameraCaptureScreen", "Transformer error", exportException)
                    finish(false)
                }
            })
            .build()
        session.startExport(file, compressedFile, transformer::cancel)
        transformer.start(editedMediaItem, compressedFile.absolutePath)
    } catch (e: Exception) {
        Log.e("CameraCaptureScreen", "Cannot start compression", e)
        finish(false)
    }
}
