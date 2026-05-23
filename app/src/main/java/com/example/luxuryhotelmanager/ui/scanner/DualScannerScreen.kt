package com.example.luxuryhotelmanager.ui.scanner

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.scanner.pipeline.ScanQualityAnalyzer
import com.example.luxuryhotelmanager.storage.ImageType
import com.example.luxuryhotelmanager.storage.SecureImageStorage
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// Helper: decode a content URI into a Bitmap safely
// ─────────────────────────────────────────────────────────────────────────────
fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (_: Exception) { null }
}

// ─────────────────────────────────────────────────────────────────────────────
// Main Screen
// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DualScannerScreen(
    guestRepository: GuestRepository,
    onDataExtracted: (ExtractedIdData, String, String, GuestEntity?) -> Unit,
    onBack: () -> Unit
) {
    val vm: ScannerViewModel = viewModel(factory = ScannerViewModel.Factory(guestRepository))
    val state by vm.state.collectAsState()
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!cameraPermission.status.isGranted) cameraPermission.launchPermissionRequest()
    }

    // ── Image picker launchers ──────────────────────────────────────────────

    // Photo Picker (API 33+) — front
    val frontPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { u ->
            scope.launch(Dispatchers.IO) {
                val bmp = uriToBitmap(context, u)
                if (bmp != null) withContext(Dispatchers.Main) { vm.onFrontPickedFromGallery(bmp) }
            }
        }
    }

    // Photo Picker (API 33+) — back
    val backPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { u ->
            scope.launch(Dispatchers.IO) {
                val bmp = uriToBitmap(context, u)
                if (bmp != null) withContext(Dispatchers.Main) { vm.onBackPickedFromGallery(bmp) }
            }
        }
    }

    // Fallback GetContent for older APIs / WhatsApp downloads — front
    val frontGetContentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { u ->
            scope.launch(Dispatchers.IO) {
                val bmp = uriToBitmap(context, u)
                if (bmp != null) withContext(Dispatchers.Main) { vm.onFrontPickedFromGallery(bmp) }
            }
        }
    }

    // Fallback GetContent — back
    val backGetContentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { u ->
            scope.launch(Dispatchers.IO) {
                val bmp = uriToBitmap(context, u)
                if (bmp != null) withContext(Dispatchers.Main) { vm.onBackPickedFromGallery(bmp) }
            }
        }
    }

    // Single image scan (WhatsApp / Files) — one image processed immediately
    val singleImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { u ->
            scope.launch(Dispatchers.IO) {
                val bmp = uriToBitmap(context, u)
                if (bmp != null) withContext(Dispatchers.Main) { vm.onSingleImagePicked(bmp) }
            }
        }
    }

    // Document file picker — PDF, DOCX, TXT (any file type)
    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { u ->
            scope.launch { vm.onDocumentFilePicked(context, u) }
        }
    }

    // Supported MIME types for document picker
    val documentMimes = "application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,application/msword,text/plain,image/*"

    // Helper: picks front from gallery using best available method
    fun pickFrontImage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            frontPhotoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            frontGetContentLauncher.launch("image/*")
        }
    }

    fun pickBackImage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backPhotoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            backGetContentLauncher.launch("image/*")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AI Document Scanner", color = OffWhite, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (state.currentStep) {
                                ScanStep.FRONT -> "Step 1: Scan or Upload Front Side"
                                ScanStep.BACK -> "Step 2: Scan or Upload Back Side"
                                ScanStep.PROCESSING -> "Processing..."
                                ScanStep.REVIEW -> "Review Extracted Data"
                            },
                            color = LuxuryGold, style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.reset(); onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        containerColor = RichBlack
    ) { padding ->
        if (!cameraPermission.status.isGranted) {
            // Camera not granted — show upload-only option
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, null, tint = CoolGray, modifier = Modifier.size(64.dp))
                    Text("Camera permission not granted", color = OffWhite, textAlign = TextAlign.Center)
                    Text(
                        "You can still upload ID photos from your Gallery or WhatsApp",
                        color = CoolGray, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall
                    )
                    GoldGradientButton("Grant Camera Permission", { cameraPermission.launchPermissionRequest() })
                    Spacer(Modifier.height(8.dp))
                    // Upload options without camera
                    UploadSourceCard(
                        onPickFront = { pickFrontImage() },
                        onPickBack = { pickBackImage() },
                        onPickSingle = { singleImageLauncher.launch("image/*") },
                        onPickDocument = { documentLauncher.launch("*/*") }
                    )
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Step indicator
                StepIndicator(state.currentStep)

                when (state.currentStep) {

                    ScanStep.FRONT, ScanStep.BACK -> {
                        val isFront = state.currentStep == ScanStep.FRONT

                        // ── Camera capture ─────────────────────────────────
                        CameraCaptureView(
                            isFront = isFront,
                            onImageCaptured = { bitmap, quality ->
                                if (isFront) vm.onFrontCaptured(bitmap, quality)
                                else vm.onBackCaptured(bitmap, quality)
                            }
                        )

                        // ── OR divider ─────────────────────────────────────
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(Modifier.weight(1f), color = MediumCharcoal)
                            Text(
                                "  OR UPLOAD FROM  ",
                                color = CoolGray,
                                style = MaterialTheme.typography.labelSmall
                            )
                            HorizontalDivider(Modifier.weight(1f), color = MediumCharcoal)
                        }

                        // ── Upload buttons ─────────────────────────────────
                        if (isFront) {
                            UploadRow(
                                label = "Upload Front Side",
                                onGallery = { pickFrontImage() },
                                onWhatsApp = { frontGetContentLauncher.launch("image/*") },
                                onFiles = { frontGetContentLauncher.launch("image/*") }
                            )
                        } else {
                            UploadRow(
                                label = "Upload Back Side",
                                onGallery = { pickBackImage() },
                                onWhatsApp = { backGetContentLauncher.launch("image/*") },
                                onFiles = { backGetContentLauncher.launch("image/*") }
                            )
                        }

                        // ── Quick single-image scan ────────────────────────
                        OutlinedButton(
                            onClick = { singleImageLauncher.launch("image/*") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryBlue),
                            border = BorderStroke(1.dp, LuxuryBlue.copy(0.4f))
                        ) {
                            Icon(Icons.Default.BoltIcon(), null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("⚡ Quick Scan — Upload 1 Image & Process Now")
                        }

                        // ── Document file scan (PDF / DOCX / TXT) ──────────
                        OutlinedButton(
                            onClick = { documentLauncher.launch("*/*") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryRed),
                            border = BorderStroke(1.dp, LuxuryRed.copy(0.4f))
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("📄 Upload PDF / DOCX / TXT File")
                        }

                        // Show front thumbnail when capturing back
                        if (!isFront && state.frontBitmap != null) {
                            LuxuryCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        state.frontBitmap!!.asImageBitmap(), "Front",
                                        modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("✅ Front side captured", color = LuxuryGreen, style = MaterialTheme.typography.bodyMedium)
                                        state.frontQuality?.let {
                                            Text("Quality: ${(it.overallScore * 100).toInt()}%", color = CoolGray, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            TextButton(
                                onClick = { vm.skipBack() },
                                colors = ButtonDefaults.textButtonColors(contentColor = CoolGray)
                            ) {
                                Text("Skip back side →")
                            }
                        }
                    }

                    ScanStep.PROCESSING -> ProcessingView(state.processingProgress)

                    ScanStep.REVIEW -> {
                        state.extractedData?.let { data ->

                            // ── Returning customer check indicator ──────────
                            if (state.isCheckingReturning) {
                                LuxuryCard {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = LuxuryGold
                                        )
                                        Text(
                                            "Checking guest history...",
                                            color = CoolGray,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            // ── Returning guest banner ──────────────────────
                            state.returningGuest?.let { returning ->
                                ReturningGuestBanner(
                                    guest = returning,
                                    onPrefill = {
                                        // Pass returning guest info back so registration can merge
                                        scope.launch {
                                            val storage = SecureImageStorage(context)
                                            val tempId  = "scan_${System.currentTimeMillis()}"
                                            val srNo    = "LH-${System.currentTimeMillis() % 100000000}"
                                            val frontPath = state.frontBitmap?.let { bmp ->
                                                storage.saveImage(bmp, tempId, ImageType.FRONT_ID,
                                                    state.frontQuality?.overallScore ?: 0f, srNo).filePath
                                            } ?: ""
                                            val backPath = state.backBitmap?.let { bmp ->
                                                storage.saveImage(bmp, tempId, ImageType.BACK_ID,
                                                    state.backQuality?.overallScore ?: 0f, srNo).filePath
                                            } ?: ""
                                            onDataExtracted(data, frontPath, backPath, returning)
                                        }
                                    },
                                    onNewRegistration = {
                                        vm.clearReturningGuest()
                                    }
                                )
                            }

                            ReviewView(
                                data = data,
                                frontBitmap = state.frontBitmap,
                                backBitmap = state.backBitmap,
                                processingTimeMs = state.processingTimeMs,
                                corrections = state.corrections,
                                isReturningGuest = state.returningGuest != null,
                                onAccept = {
                                    scope.launch {
                                        val storage = SecureImageStorage(context)
                                        val tempId = "scan_${System.currentTimeMillis()}"
                                        val srNo = "LH-${System.currentTimeMillis() % 100000000}"

                                        val frontPath = state.frontBitmap?.let { bmp ->
                                            storage.saveImage(
                                                bitmap = bmp,
                                                guestId = tempId,
                                                imageType = ImageType.FRONT_ID,
                                                qualityScore = state.frontQuality?.overallScore ?: 0f,
                                                serialNumber = srNo
                                            ).filePath
                                        } ?: ""

                                        val backPath = state.backBitmap?.let { bmp ->
                                            storage.saveImage(
                                                bitmap = bmp,
                                                guestId = tempId,
                                                imageType = ImageType.BACK_ID,
                                                qualityScore = state.backQuality?.overallScore ?: 0f,
                                                serialNumber = srNo
                                            ).filePath
                                        } ?: ""

                                        onDataExtracted(data, frontPath, backPath, null)
                                    }
                                },
                                onRescanFront = { vm.rescanFront() },
                                onRescanBack = { vm.rescanBack() }
                            )
                        }
                    }
                }

                // Error display
                state.error?.let { error ->
                    LuxuryCard {
                        Text("⚠️ $error", color = LuxuryRed, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        GoldGradientButton("Try Again", { vm.rescanFront() })
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Upload Row — three buttons: Gallery, WhatsApp, Files
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun UploadRow(
    label: String,
    onGallery: () -> Unit,
    onWhatsApp: () -> Unit,
    onFiles: () -> Unit
) {
    LuxuryCard {
        Text(
            label,
            color = LuxuryGold,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UploadOptionButton(
                emoji = "🖼️",
                label = "Gallery",
                sublabel = "Photos app",
                color = Color(0xFF4CAF50),
                onClick = onGallery,
                modifier = Modifier.weight(1f)
            )
            UploadOptionButton(
                emoji = "💬",
                label = "WhatsApp",
                sublabel = "Received pics",
                color = Color(0xFF25D366),
                onClick = onWhatsApp,
                modifier = Modifier.weight(1f)
            )
            UploadOptionButton(
                emoji = "📁",
                label = "Files",
                sublabel = "Downloads",
                color = Color(0xFF2196F3),
                onClick = onFiles,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "💡 Tip: WhatsApp photos are in Gallery → WhatsApp → Images",
            color = SubtleGray,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun UploadOptionButton(
    emoji: String,
    label: String,
    sublabel: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        border = BorderStroke(1.dp, color.copy(0.5f)),
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 22.sp)
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text(sublabel, style = MaterialTheme.typography.labelSmall, color = CoolGray, fontSize = 9.sp)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Upload source card — shown when camera permission not granted
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun UploadSourceCard(
    onPickFront: () -> Unit,
    onPickBack: () -> Unit,
    onPickSingle: () -> Unit,
    onPickDocument: () -> Unit
) {
    LuxuryCard {
        Text("Upload ID Photos", color = LuxuryGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        GoldGradientButton("📷 Upload Front Side", onPickFront, Modifier.fillMaxWidth(), icon = Icons.Default.Upload)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onPickBack,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
        ) {
            Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Upload Back Side (optional)")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onPickSingle,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryBlue),
            border = BorderStroke(1.dp, LuxuryBlue.copy(0.5f))
        ) {
            Text("⚡ Quick: Upload 1 Image & Scan")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onPickDocument,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryRed),
            border = BorderStroke(1.dp, LuxuryRed.copy(0.5f))
        ) {
            Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("📄 Upload PDF / DOCX / TXT")
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Step Indicator — animated progress line + pulsing active dot
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun StepIndicator(currentStep: ScanStep) {
    val steps = listOf("Front" to ScanStep.FRONT, "Back" to ScanStep.BACK, "Process" to ScanStep.PROCESSING, "Review" to ScanStep.REVIEW)
    val activeIndex = steps.indexOfFirst { it.second == currentStep }.coerceAtLeast(0)
    val maxIndex = (steps.size - 1).coerceAtLeast(1)
    val progress by animateFloatAsState(
        targetValue = activeIndex.toFloat() / maxIndex,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "stepIndicatorProgress"
    )
    val pulseTransition = rememberInfiniteTransition(label = "stepPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.85f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 16.dp)
    ) {
        // Background rail
        Box(
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MediumCharcoal)
        )
        // Progressed rail
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
                .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(LuxuryGoldDark, LuxuryGold, LuxuryGoldLight)
                    )
                )
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, (label, step) ->
                val isActive = currentStep == step
                val isDone = currentStep.ordinal > step.ordinal
                val dotColor = when {
                    isDone -> LuxuryGreen
                    isActive -> LuxuryGold
                    else -> MediumCharcoal
                }
                val scale = if (isActive) pulse else 1f
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .scale(scale)
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(
                                width = if (isActive) 2.dp else 0.dp,
                                color = LuxuryGoldLight.copy(alpha = if (isActive) 0.7f else 0f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDone) Icon(Icons.Default.Check, null, tint = RichBlack, modifier = Modifier.size(18.dp))
                        else Text(
                            "${index + 1}",
                            color = if (isActive) RichBlack else CoolGray,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        label,
                        color = if (isActive || isDone) OffWhite else CoolGray,
                        fontSize = 10.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Camera Capture View — with pulsing reticle + auto-quality coaching
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun CameraCaptureView(
    isFront: Boolean,
    onImageCaptured: (Bitmap, ScanQualityAnalyzer.ScanQuality) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    var liveQuality by remember { mutableStateOf<ScanQualityAnalyzer.ScanQuality?>(null) }

    // Pulsing reticle animation
    val infiniteTransition = rememberInfiniteTransition(label = "reticle")
    val reticleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reticleAlpha"
    )
    val sweep by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(RoundedCornerShape(20.dp))
            .border(2.dp, LuxuryGold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                    } catch (_: Exception) {}
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Dark vignette outside the card reticle for focus
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, RichBlack.copy(alpha = 0.35f)),
                        radius = 900f
                    )
                )
        )

        // Pulsing reticle frame
        Box(
            Modifier
                .fillMaxSize()
                .padding(24.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, LuxuryGold.copy(alpha = reticleAlpha), RoundedCornerShape(14.dp))
        ) {
            // Corner accents — give it that scanner-app feel
            CornerAccent(Alignment.TopStart)
            CornerAccent(Alignment.TopEnd)
            CornerAccent(Alignment.BottomStart)
            CornerAccent(Alignment.BottomEnd)
            // Horizontal sweep line
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopStart)
                    .offset(y = (180 * sweep).dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, LuxuryGoldLight, Color.Transparent)
                        )
                    )
            )
        }

        // Top-center hint
        Text(
            if (isFront) "📄 Place FRONT side in frame" else "🔄 Place BACK side in frame",
            color = OffWhite,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .background(RichBlack.copy(0.75f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )

        // Quality strip — bottom
        liveQuality?.let { q ->
            val color = when { q.isGood -> LuxuryGreen; q.isAcceptable -> LuxuryOrange; else -> LuxuryRed }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
                    .background(RichBlack.copy(0.85f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Text(
                    "${(q.overallScore * 100).toInt()}% · ${q.message}",
                    color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    Spacer(Modifier.height(12.dp))

    GoldGradientButton(
        text = if (isFront) "📸 Capture Front Side" else "📸 Capture Back Side",
        onClick = {
            scope.launch {
                val bitmap = captureImageAsBitmap(context, imageCapture)
                if (bitmap != null) {
                    val quality = withContext(Dispatchers.Default) { ScanQualityAnalyzer.analyze(bitmap) }
                    liveQuality = quality
                    if (quality.isAcceptable) {
                        onImageCaptured(bitmap, quality)
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/** Animated corner accent rendered inside the camera reticle. */
@Composable
private fun BoxScope.CornerAccent(alignment: Alignment) {
    Box(
        Modifier
            .align(alignment)
            .size(20.dp)
            .background(LuxuryGold.copy(alpha = 0.85f))
            .clip(RoundedCornerShape(2.dp))
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Processing View — polished with sweeping gradient ring + animated step text
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ProcessingView(progress: Float) {
    val transition = rememberInfiniteTransition(label = "processing")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.96f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val stepText = when {
        progress < 0.2f -> "Preprocessing image…"
        progress < 0.4f -> "Running multi-orientation OCR…"
        progress < 0.6f -> "Parsing document fields…"
        progress < 0.8f -> "Cross-validating data…"
        else -> "Scoring confidence…"
    }

    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier.size(110.dp).scale(pulse),
            contentAlignment = Alignment.Center
        ) {
            // Sweeping gold ring (rotated)
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { rotationZ = rotation }
                    .clip(CircleShape)
                    .background(
                        Brush.sweepGradient(
                            colors = listOf(
                                LuxuryGold.copy(alpha = 0.05f),
                                LuxuryGoldLight.copy(alpha = 0.45f),
                                LuxuryGold,
                                LuxuryGoldLight.copy(alpha = 0.45f),
                                LuxuryGold.copy(alpha = 0.05f)
                            )
                        )
                    )
            )
            // Inner mask — keeps the ring narrow
            Box(
                Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(RichBlack)
                    .border(1.dp, LuxuryGold.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.DocumentScanner,
                    null,
                    tint = LuxuryGold,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Text(
            "Processing ID Card",
            color = OffWhite,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )

        // Animated transitioning step text
        AnimatedContent(
            targetState = stepText,
            transitionSpec = {
                (fadeIn(tween(280)) + slideInVertically { it / 4 })
                    .togetherWith(fadeOut(tween(180)) + slideOutVertically { -it / 4 })
            },
            label = "stepText"
        ) { txt -> Text(txt, color = CoolGray, style = MaterialTheme.typography.bodyMedium) }

        val animatedProgress by animateFloatAsState(
            targetValue = progress,
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            label = "processingProgress"
        )
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = LuxuryGold,
            trackColor = MediumCharcoal
        )
        Text(
            "${(animatedProgress * 100).toInt()}% complete",
            color = LuxuryGoldMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Review View
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ReviewView(
    data: ExtractedIdData,
    frontBitmap: Bitmap?,
    backBitmap: Bitmap?,
    processingTimeMs: Long,
    corrections: List<String>,
    isReturningGuest: Boolean = false,
    onAccept: () -> Unit,
    onRescanFront: () -> Unit,
    onRescanBack: () -> Unit
) {
    val confColor = when {
        data.confidenceScore >= 0.8f -> LuxuryGreen
        data.confidenceScore >= 0.5f -> LuxuryOrange
        else -> LuxuryRed
    }
    LuxuryCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("OCR Confidence", color = CoolGray, style = MaterialTheme.typography.bodySmall)
                Text("${(data.confidenceScore * 100).toInt()}%", color = confColor, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Document: ${data.documentType.name}", color = LuxuryGold, style = MaterialTheme.typography.bodySmall)
                Text("Processed in ${processingTimeMs}ms", color = CoolGray, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (isReturningGuest) {
        LuxuryCard {
            Text("👋 Welcome Back!", color = LuxuryBlue, style = MaterialTheme.typography.titleSmall)
            Text("We recognized this ID. You can proceed with your saved details or rescan to update.", color = OffWhite, style = MaterialTheme.typography.bodySmall)
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        frontBitmap?.let {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(it.asImageBitmap(), "Front", Modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(12.dp)))
                Text("Front Side", color = CoolGray, fontSize = 10.sp)
            }
        }
        backBitmap?.let {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(it.asImageBitmap(), "Back", Modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(12.dp)))
                Text("Back Side", color = CoolGray, fontSize = 10.sp)
            }
        }
    }

    LuxuryCard {
        Text("Extracted Information", color = LuxuryGold, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        ConfidenceField("Full Name", data.fullName, data.fieldConfidences["fullName"])
        ConfidenceField("DOB", data.dob, data.fieldConfidences["dob"])
        ConfidenceField("Gender", data.gender, data.fieldConfidences["gender"])
        ConfidenceField("Document #", data.documentNumber, data.fieldConfidences["documentNumber"])
        if (data.aadhaarNumber.isNotBlank()) ConfidenceField("Aadhaar #", data.aadhaarNumber, data.fieldConfidences["aadhaarNumber"])
        if (data.passportNumber.isNotBlank()) ConfidenceField("Passport #", data.passportNumber, data.fieldConfidences["passportNumber"])
        if (data.licenseNumber.isNotBlank()) ConfidenceField("License #", data.licenseNumber, data.fieldConfidences["licenseNumber"])
        ConfidenceField("Address", data.address, data.fieldConfidences["address"])
        if (data.pinCode.isNotBlank()) ConfidenceField("PIN Code", data.pinCode, data.fieldConfidences["pinCode"])
        ConfidenceField("Nationality", data.nationality, data.fieldConfidences["nationality"])
        if (data.parentName.isNotBlank()) ConfidenceField("Father/Parent", data.parentName, null)
        if (data.mobileNumber.isNotBlank()) ConfidenceField("Mobile", data.mobileNumber, null)
    }

    if (data.warnings.isNotEmpty()) {
        LuxuryCard {
            Text("⚠️ Notices", color = LuxuryOrange, style = MaterialTheme.typography.titleSmall)
            data.warnings.take(5).forEach { Text("• $it", color = CoolGray, style = MaterialTheme.typography.bodySmall) }
        }
    }

    // Only show Accept button when no returning guest is detected
    if (!isReturningGuest) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRescanFront, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
            ) { Text("↺ Rescan Front", fontSize = 12.sp) }
            OutlinedButton(
                onClick = onRescanBack, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
            ) { Text("↺ Rescan Back", fontSize = 12.sp) }
        }
        GoldGradientButton("✅ Accept & Continue", onAccept, Modifier.fillMaxWidth())
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRescanFront, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
            ) { Text("↺ Rescan Front", fontSize = 12.sp) }
            OutlinedButton(
                onClick = onRescanBack, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
            ) { Text("↺ Rescan Back", fontSize = 12.sp) }
        }
        Text(
            "↑ Use the \"Welcome Back\" options above to proceed",
            color = CoolGray, style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(Modifier.height(32.dp))
}

// ─────────────────────────────────────────────────────────────────────────────
// Returning Guest Banner
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ReturningGuestBanner(
    guest: GuestEntity,
    onPrefill: () -> Unit,
    onNewRegistration: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val lastStayDate = remember(guest.checkInDateTime) {
        dateFormat.format(Date(guest.checkInDateTime))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
        border = BorderStroke(1.5.dp, LuxuryBlue.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(LuxuryBlue.copy(alpha = 0.12f), DarkCharcoal)
                    ),
                    RoundedCornerShape(20.dp)
                )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {

                // Header row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(LuxuryBlue.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = LuxuryBlue,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "🌟 Welcome Back!",
                            style = MaterialTheme.typography.titleMedium,
                            color = LuxuryBlue,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "This guest has stayed with us before",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoolGray
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = LuxuryBlue.copy(alpha = 0.2f))
                Spacer(Modifier.height(12.dp))

                // Guest summary
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    GuestInfoChip(label = "Name", value = guest.fullName.ifBlank { "—" })
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GuestInfoChip(label = "Last Room", value = guest.roomNumber.ifBlank { "—" }, modifier = Modifier.weight(1f))
                    GuestInfoChip(label = "Last Stay", value = lastStayDate, modifier = Modifier.weight(1f))
                }
                if (guest.mobileNumber.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    GuestInfoChip(label = "Mobile", value = guest.mobileNumber)
                }

                Spacer(Modifier.height(16.dp))

                // Action buttons
                GoldGradientButton(
                    text = "🙌 Pre-fill All Details",
                    onClick = onPrefill,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onNewRegistration,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray),
                    border = BorderStroke(1.dp, LightCharcoal)
                ) {
                    Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Registration (Different Person)")
                }
            }
        }
    }
}

@Composable
private fun GuestInfoChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LuxuryGoldMuted,
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = OffWhite,
            fontWeight = FontWeight.Medium
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Confidence Field Row
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ConfidenceField(label: String, value: String, confidence: Float?) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = CoolGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(90.dp))
        Text(value, color = OffWhite, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        confidence?.let {
            val emoji = when { it >= 0.8f -> "🟢"; it >= 0.5f -> "🟡"; else -> "🔴" }
            Text(emoji, fontSize = 12.sp)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Camera helpers
// ─────────────────────────────────────────────────────────────────────────────
private suspend fun captureImageAsBitmap(context: Context, imageCapture: ImageCapture): Bitmap? {
    return try {
        val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        val bmp = BitmapFactory.decodeFile(file.absolutePath)
                        file.delete()
                        cont.resume(bmp) {}
                    }
                    override fun onError(e: ImageCaptureException) { cont.resume(null) {} }
                })
        }
    } catch (_: Exception) { null }
}

private suspend fun saveBitmap(context: Context, bitmap: Bitmap, prefix: String): String {
    return withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            file.absolutePath
        } catch (_: Exception) { "" }
    }
}

// Extension to avoid import conflict
private fun Icons.Filled.BoltIcon() = Icons.Default.Bolt
