package com.example.luxuryhotelmanager.ui.scanner

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.luxuryhotelmanager.scanner.analyzer.FaceExtractor
import com.example.luxuryhotelmanager.scanner.analyzer.TextAnalyzer
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.scanner.model.ScanState
import com.example.luxuryhotelmanager.scanner.parser.DocumentParser
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    onDataExtracted: (ExtractedIdData, String, String) -> Unit,
    onBack: () -> Unit
) {
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var scanState by remember { mutableStateOf<ScanState>(ScanState.Idle) }
    var capturedText by remember { mutableStateOf("") }
    val imageCapture = remember { ImageCapture.Builder().build() }

    LaunchedEffect(Unit) {
        if (!cameraPermission.status.isGranted) cameraPermission.launchPermissionRequest()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scan ID Document", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        containerColor = RichBlack
    ) { padding ->
        if (!cameraPermission.status.isGranted) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CameraAlt, null, tint = CoolGray, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("Camera permission required", color = OffWhite, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    GoldGradientButton("Grant Permission", { cameraPermission.launchPermissionRequest() })
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Camera Preview
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1.586f)
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, LuxuryGold.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analyzer = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                                analyzer.setAnalyzer(Executors.newSingleThreadExecutor(),
                                    TextAnalyzer(
                                        onTextRecognized = { text ->
                                            if (text.length > 20 && scanState is ScanState.Idle) {
                                                capturedText = text
                                                scanState = ScanState.TextDetected(text)
                                            }
                                        },
                                        onError = { scanState = ScanState.Error(it.message ?: "Error") }
                                    ))
                                try {
                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview, analyzer, imageCapture
                                    )
                                } catch (e: Exception) { scanState = ScanState.Error(e.message ?: "Camera error") }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Scan guide overlay
                    Box(
                        Modifier.fillMaxSize().border(3.dp, LuxuryGold.copy(0.3f), RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (scanState is ScanState.Idle) {
                            Text("Place ID card in frame", color = LuxuryGold, style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.background(RichBlack.copy(0.7f), RoundedCornerShape(8.dp)).padding(12.dp))
                        }
                    }
                }

                // Status
                when (val s = scanState) {
                    is ScanState.Idle -> Text("Position the ID card within the frame", color = CoolGray, style = MaterialTheme.typography.bodyMedium)
                    is ScanState.Scanning -> { ShimmerLoading(); Text("Processing...", color = LuxuryGold) }
                    is ScanState.TextDetected -> {
                        LuxuryCard {
                            Text("✅ Text Detected!", color = LuxuryGreen, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(s.text.take(200) + "...", color = CoolGray, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = { scanState = ScanState.Idle; capturedText = "" },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                            ) { Text("Rescan") }
                            GoldGradientButton("Extract & Use", {
                                scanState = ScanState.Scanning
                                scope.launch {
                                    val data = DocumentParser.parse(capturedText)
                                    // Capture ID image
                                    val frontPath = captureImage(context, imageCapture, "id_front")
                                    var profilePath = ""
                                    if (frontPath.isNotEmpty()) {
                                        val bmp = BitmapFactory.decodeFile(frontPath)
                                        if (bmp != null) {
                                            val face = FaceExtractor.extractFaceFromBitmap(bmp)
                                            if (face != null) {
                                                val pFile = File(context.filesDir, "profile_${System.currentTimeMillis()}.jpg")
                                                FileOutputStream(pFile).use { face.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                                                profilePath = pFile.absolutePath
                                            }
                                        }
                                    }
                                    onDataExtracted(data, frontPath, profilePath)
                                }
                            }, Modifier.weight(1f))
                        }
                    }
                    is ScanState.Parsed -> Text("Data extracted!", color = LuxuryGreen)
                    is ScanState.Error -> {
                        Text("Error: ${s.message}", color = LuxuryRed)
                        GoldGradientButton("Retry", { scanState = ScanState.Idle })
                    }
                }
            }
        }
    }
}

private suspend fun captureImage(context: Context, imageCapture: ImageCapture, prefix: String): String {
    return try {
        val file = File(context.filesDir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) { cont.resume(file.absolutePath) {} }
                    override fun onError(e: ImageCaptureException) { cont.resume("") {} }
                })
        }
    } catch (e: Exception) { "" }
}
