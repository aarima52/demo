@file:OptIn(ExperimentalMaterial3Api::class)
package com.example.luxuryhotelmanager.ui.guest

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.luxuryhotelmanager.data.entity.*
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.data.repository.RoomRepository
import com.example.luxuryhotelmanager.export.PdfInvoiceGenerator
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// ─────────────────────────────────────────────────────────────────────────────
//  GuestDetailScreen — Premium Luxury Hotel Manager UI
// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestDetailScreen(
    guestId: Long,
    guestRepository: GuestRepository,
    roomRepository: RoomRepository,
    userRole: UserRole = UserRole.ADMIN,
    fromScan: Boolean = false,          // true = show "Scan Completed" banner on open
    onBack: () -> Unit
) {
    val guest by guestRepository.getGuestById(guestId).collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val snackbar = remember { SnackbarHostState() }

    // UI state
    var showCheckoutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm   by remember { mutableStateOf(false) }
    var showEditModal       by remember { mutableStateOf(false) }
    var showScanBanner      by remember { mutableStateOf(fromScan) }
    var saveSuccess         by remember { mutableStateOf(false) }

    // Stay history
    val stayHistory by remember(guest?.documentNumber) {
        if (guest?.documentNumber?.isNotBlank() == true)
            guestRepository.getGuestsByDocumentNumber(guest!!.documentNumber)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    // Auto-hide scan banner after 3.5 seconds
    LaunchedEffect(showScanBanner) {
        if (showScanBanner) {
            delay(3500)
            showScanBanner = false
        }
    }

    // ── Dialogs ────────────────────────────────────────────────────────────

    if (showCheckoutConfirm) {
        PremiumConfirmDialog(
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            iconColor = LuxuryGold,
            title = "Confirm Check-Out",
            message = "Check out ${guest?.fullName ?: "guest"} from Room ${guest?.roomNumber}?",
            confirmText = "Check Out",
            confirmColor = LuxuryGreen,
            onConfirm = {
                showCheckoutConfirm = false
                guest?.let { g ->
                    scope.launch {
                        guestRepository.updateGuest(g.copy(
                            isCheckedOut = true,
                            checkOutDateTime = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        ))
                        roomRepository.getRoomByNumber(g.roomNumber)?.let { room ->
                            roomRepository.updateRoom(room.copy(
                                status = RoomStatus.AVAILABLE,
                                currentGuestId = null
                            ))
                        }
                        onBack()
                    }
                }
            },
            onDismiss = { showCheckoutConfirm = false }
        )
    }

    if (showDeleteConfirm) {
        PremiumConfirmDialog(
            icon = Icons.Default.DeleteForever,
            iconColor = LuxuryRed,
            title = "Delete Guest Record",
            message = "Permanently delete ${guest?.fullName}? This action cannot be undone.",
            confirmText = "Delete",
            confirmColor = LuxuryRed,
            onConfirm = {
                showDeleteConfirm = false
                guest?.let { g ->
                    scope.launch {
                        guestRepository.deleteGuest(g)
                        onBack()
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    // Admin edit modal
    if (showEditModal) {
        guest?.let { g ->
            AdminEditModal(
                guest = g,
                onDismiss = { showEditModal = false },
                onSave = { updated ->
                    scope.launch {
                        guestRepository.updateGuest(updated)
                        showEditModal = false
                        saveSuccess = true
                        snackbar.showSnackbar("✅  Guest Details Updated Successfully")
                        delay(200)
                        saveSuccess = false
                    }
                }
            )
        }
    }

    // ── Main Scaffold ──────────────────────────────────────────────────────
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            guest?.fullName ?: "Guest Details",
                            color = OffWhite,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Room ${guest?.roomNumber ?: "—"}",
                            color = LuxuryGold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                actions = {
                    // Edit Details — always visible
                    IconButton(onClick = { showEditModal = true }) {
                        Icon(Icons.Default.Edit, "Edit Details", tint = LuxuryGold)
                    }
                    // Delete — ADMIN only
                    if (userRole == UserRole.ADMIN) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, "Delete", tint = LuxuryRed)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = RichBlack.copy(alpha = 0.95f)
                )
            )
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                PremiumSnackbar(data.visuals.message)
            }
        },
        containerColor = RichBlack
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            // Gradient background
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                RichBlack,
                                Color(0xFF0D0D0D),
                                DarkCharcoal
                            )
                        )
                    )
            )

            guest?.let { g ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    // ── Scan Success Banner ────────────────────────────
                    AnimatedVisibility(
                        visible = showScanBanner,
                        enter = slideInVertically(
                            initialOffsetY = { -it },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ) + fadeIn(),
                        exit = slideOutVertically(
                            targetOffsetY = { -it },
                            animationSpec = tween(400)
                        ) + fadeOut()
                    ) {
                        ScanSuccessBanner()
                    }

                    // ── Save Success pulse ─────────────────────────────
                    AnimatedVisibility(
                        visible = saveSuccess,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit  = scaleOut() + fadeOut()
                    ) {
                        UpdateSuccessBanner()
                    }

                    // ── Hero Card ──────────────────────────────────────
                    HeroGuestCard(g = g, dateFormat = dateFormat)

                    // ── Quick stats row ────────────────────────────────
                    QuickStatsRow(g = g)

                    // ── Admin Edit Button ──────────────────────────────
                    GlassEditButton { showEditModal = true }

                    // ── Room & Stay ────────────────────────────────────
                    PremiumInfoCard(
                        title = "Room & Stay",
                        icon = Icons.Default.MeetingRoom,
                        iconColor = LuxuryBlue
                    ) {
                        PremiumInfoRow("Room Number", g.roomNumber, valueColor = LuxuryGold)
                        PremiumInfoRow("Room Type", g.roomType)
                        PremiumInfoRow("Check-in", dateFormat.format(Date(g.checkInDateTime)), valueColor = LuxuryGreen)
                        PremiumInfoRow(
                            "Check-out",
                            if (g.checkOutDateTime > 0) dateFormat.format(Date(g.checkOutDateTime)) else "Active Stay",
                            valueColor = if (g.checkOutDateTime > 0) LuxuryOrange else LuxuryBlue
                        )
                        PremiumInfoRow("Total Guests", "${g.totalGuests}")
                        PremiumInfoRow("Booking Source", g.bookingSource.name.replace("_", " "))
                    }

                    // ── Personal Details ───────────────────────────────
                    PremiumInfoCard(
                        title = "Personal Details",
                        icon = Icons.Default.Person,
                        iconColor = LuxuryPurple
                    ) {
                        PremiumInfoRow("Full Name", g.fullName, valueColor = OffWhite)
                        PremiumInfoRow("Date of Birth", g.dob.ifBlank { "—" })
                        PremiumInfoRow("Gender", g.gender.ifBlank { "—" })
                        PremiumInfoRow("Mobile", g.mobileNumber.ifBlank { "—" }, valueColor = LuxuryGold)
                        PremiumInfoRow("Email", g.email.ifBlank { "—" })
                        PremiumInfoRow("Nationality", g.nationality)
                        PremiumInfoRow("Address", g.fullAddress.ifBlank { "—" })
                        if (g.pinCode.isNotBlank()) PremiumInfoRow("PIN Code", g.pinCode)
                    }

                    // ── Document Details ───────────────────────────────
                    PremiumInfoCard(
                        title = "ID Proof",
                        icon = Icons.Default.Badge,
                        iconColor = LuxuryOrange
                    ) {
                        PremiumInfoRow("Document Type", g.documentType.name.replace("_", " "))
                        PremiumInfoRow("Document #", g.documentNumber.ifBlank { "—" }, valueColor = LuxuryGold)
                        if (g.aadhaarNumber.isNotBlank())  PremiumInfoRow("Aadhaar #", g.aadhaarNumber)
                        if (g.passportNumber.isNotBlank()) PremiumInfoRow("Passport #", g.passportNumber)
                        if (g.licenseNumber.isNotBlank())  PremiumInfoRow("License #", g.licenseNumber)
                        if (g.parentName.isNotBlank())     PremiumInfoRow("Father/Parent", g.parentName)
                        if (g.issueDate.isNotBlank())      PremiumInfoRow("Issue Date", g.issueDate)
                        if (g.expiryDate.isNotBlank())     PremiumInfoRow("Expiry Date", g.expiryDate, valueColor = LuxuryRed)
                        if (g.ocrConfidenceScore > 0f) {
                            val c = when {
                                g.ocrConfidenceScore >= 0.8f -> LuxuryGreen
                                g.ocrConfidenceScore >= 0.5f -> LuxuryOrange
                                else -> LuxuryRed
                            }
                            PremiumInfoRow("OCR Confidence", "${(g.ocrConfidenceScore * 100).toInt()}%", valueColor = c)
                        }
                    }

                    // ── Payment Details ────────────────────────────────
                    PremiumInfoCard(
                        title = "Payment",
                        icon = Icons.Default.CurrencyRupee,
                        iconColor = LuxuryGreen
                    ) {
                        PremiumInfoRow("Room Cost", "₹${g.roomCost.toInt()}")
                        PremiumInfoRow("Advance Paid", "₹${g.advancePayment.toInt()}")
                        val outstanding = (g.totalAmount - g.advancePayment).toInt()
                        PremiumInfoRow(
                            "Outstanding",
                            "₹$outstanding",
                            valueColor = if (outstanding > 0) LuxuryRed else LuxuryGreen
                        )
                        PremiumInfoRow("Total Amount", "₹${g.totalAmount.toInt()}", valueColor = LuxuryGold)
                        PremiumInfoRow("Payment Method", g.paymentMethod.name)
                        PremiumInfoRow("Invoice #", g.invoiceNumber)
                    }

                    // ── Special Requests ───────────────────────────────
                    if (g.notes.isNotBlank()) {
                        PremiumInfoCard(
                            title = "Special Requests / Notes",
                            icon = Icons.Default.Spa,
                            iconColor = LuxuryBlue
                        ) {
                            Text(g.notes, color = CoolGray, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    // ── Stay History ───────────────────────────────────
                    val otherStays = stayHistory.filter { it.id != g.id }
                    if (otherStays.isNotEmpty()) {
                        PremiumInfoCard(
                            title = "Stay History (${otherStays.size} previous)",
                            icon = Icons.Default.History,
                            iconColor = LuxuryGold
                        ) {
                            Text(
                                "Repeat guest — ${otherStays.size} stay${if (otherStays.size != 1) "s" else ""} recorded",
                                color = LuxuryGold,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(8.dp))
                            otherStays.take(5).forEach { stay ->
                                HorizontalDivider(color = MediumCharcoal.copy(0.5f))
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(dateFormat.format(Date(stay.checkInDateTime)), color = OffWhite, style = MaterialTheme.typography.bodySmall)
                                        Text("Room ${stay.roomNumber}", color = CoolGray, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("₹${stay.totalAmount.toInt()}", color = LuxuryGold, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }

                    // ── Action Buttons ─────────────────────────────────
                    if (!g.isCheckedOut) {
                        PremiumActionButton(
                            text = "Check Out Guest",
                            icon = Icons.AutoMirrored.Filled.ExitToApp,
                            color = LuxuryGold,
                            onClick = { showCheckoutConfirm = true }
                        )
                    } else {
                        GlassStatusBadge("✓  Guest Checked Out Successfully", LuxuryGreen)
                    }

                    // Generate Invoice
                    PremiumSecondaryButton(
                        text = "Generate PDF Invoice",
                        icon = Icons.Default.PictureAsPdf,
                        color = LuxuryBlue,
                        onClick = {
                            scope.launch {
                                val file = PdfInvoiceGenerator.generateInvoice(context, g)
                                if (file != null) {
                                    // Share via FileProvider — opens chooser to View/WhatsApp/Email/etc.
                                    try {
                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                            putExtra(android.content.Intent.EXTRA_SUBJECT, "Invoice — ${g.fullName}")
                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(intent, "Share Invoice"))
                                        snackbar.showSnackbar("✅  Invoice ready — choose how to share")
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar("✅  Saved: ${file.name}")
                                    }
                                } else {
                                    snackbar.showSnackbar("❌  Invoice generation failed")
                                }
                            }
                        }
                    )

                    Spacer(Modifier.height(48.dp))
                }
            } ?: Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = LuxuryGold, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("Loading guest details…", color = CoolGray)
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Admin Edit Modal — Full-featured glassmorphism popup
// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEditModal(
    guest: GuestEntity,
    onDismiss: () -> Unit,
    onSave: (GuestEntity) -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()) }

    // All editable fields
    var fullName       by remember { mutableStateOf(guest.fullName) }
    var mobile         by remember { mutableStateOf(guest.mobileNumber) }
    var email          by remember { mutableStateOf(guest.email) }
    var address        by remember { mutableStateOf(guest.fullAddress) }
    var roomNumber     by remember { mutableStateOf(guest.roomNumber) }
    var roomType       by remember { mutableStateOf(guest.roomType) }
    var roomCost       by remember { mutableStateOf(guest.roomCost.toInt().toString()) }
    var advance        by remember { mutableStateOf(guest.advancePayment.toInt().toString()) }
    var totalAmount    by remember { mutableStateOf(guest.totalAmount.toInt().toString()) }
    var checkInMs      by remember { mutableLongStateOf(guest.checkInDateTime) }
    var checkOutMs     by remember { mutableLongStateOf(guest.checkOutDateTime) }
    var notes          by remember { mutableStateOf(guest.notes) }
    var dob            by remember { mutableStateOf(guest.dob) }
    var nationality    by remember { mutableStateOf(guest.nationality) }
    var documentType   by remember { mutableStateOf(guest.documentType) }
    var documentNumber by remember { mutableStateOf(guest.documentNumber) }
    var paymentStatus  by remember { mutableStateOf(guest.paymentStatus) }
    var paymentMethod  by remember { mutableStateOf(guest.paymentMethod) }
    var guestType      by remember { mutableStateOf(guest.guestType) }
    var totalGuests    by remember { mutableStateOf(guest.totalGuests.toString()) }

    // Dropdown open states
    var payStatusDd  by remember { mutableStateOf(false) }
    var payMethodDd  by remember { mutableStateOf(false) }
    var docTypeDd    by remember { mutableStateOf(false) }
    var guestTypeDd  by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(RichBlack.copy(alpha = 0.6f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Glass card
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF1C1C1E),
                                Color(0xFF141414),
                                RichBlack
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(listOf(LuxuryGold.copy(0.5f), LuxuryGold.copy(0.1f))),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    )
                    .clickable(onClick = {})  // Prevent dismiss on card click
            ) {
                Column(Modifier.fillMaxSize()) {
                    // ── Modal Header ───────────────────────────────────
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(listOf(LuxuryGold.copy(0.12f), Color.Transparent))
                            )
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(36.dp)
                                            .background(LuxuryGold.copy(0.2f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Edit, null, tint = LuxuryGold, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Edit Guest Details", color = OffWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text("Admin Panel  •  All changes saved instantly", color = LuxuryGold, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, null, tint = CoolGray)
                            }
                        }
                    }

                    HorizontalDivider(color = LuxuryGold.copy(0.2f))

                    // ── Scrollable form ────────────────────────────────
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {

                        // Section: Guest Info
                        ModalSection("Guest Information", Icons.Default.Person) {
                            ModalTextField(fullName, { fullName = it }, "Full Name *", Icons.Default.Person)
                            ModalTextField(mobile, { mobile = it }, "Phone Number", Icons.Default.Phone, KeyboardType.Phone)
                            ModalTextField(email, { email = it }, "Email Address", Icons.Default.Email, KeyboardType.Email)
                            ModalTextField(nationality, { nationality = it }, "Nationality", Icons.Default.Flag)
                            ModalTextField(dob, { dob = it }, "Date of Birth (dd/mm/yyyy)", Icons.Default.Cake)
                            ModalTextField(totalGuests.toString(), { totalGuests = it }, "Total Guests", Icons.Default.People, KeyboardType.Number)
                            // Guest Type
                            ModalDropdown("Guest Type", guestType.name, guestTypeDd, { guestTypeDd = it }) {
                                GuestType.entries.forEach { type ->
                                    DropdownMenuItem(
                                        text = { Text(type.name.replace("_", " "), color = OffWhite) },
                                        onClick = { guestType = type; guestTypeDd = false }
                                    )
                                }
                            }
                        }

                        // Section: Stay Details
                        ModalSection("Stay Details", Icons.Default.Hotel) {
                            ModalTextField(roomNumber, { roomNumber = it }, "Room Number", Icons.Default.MeetingRoom)
                            ModalTextField(roomType, { roomType = it }, "Room Type", Icons.Default.Category)

                            // Check-in date picker
                            ModalDateButton(
                                label = "Check-in",
                                value = dateFormat.format(Date(checkInMs)),
                                icon = Icons.Default.Login,
                                color = LuxuryGreen
                            ) {
                                val cal = Calendar.getInstance().apply { timeInMillis = checkInMs }
                                DatePickerDialog(context, { _, y, m, d ->
                                    TimePickerDialog(context, { _, h, min ->
                                        checkInMs = Calendar.getInstance().apply { set(y, m, d, h, min) }.timeInMillis
                                    }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
                                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                            }

                            // Check-out date picker
                            ModalDateButton(
                                label = "Check-out",
                                value = if (checkOutMs > 0) dateFormat.format(Date(checkOutMs)) else "Not set",
                                icon = Icons.Default.Logout,
                                color = LuxuryOrange
                            ) {
                                val cal = Calendar.getInstance().apply { timeInMillis = if (checkOutMs > 0) checkOutMs else System.currentTimeMillis() }
                                DatePickerDialog(context, { _, y, m, d ->
                                    TimePickerDialog(context, { _, h, min ->
                                        checkOutMs = Calendar.getInstance().apply { set(y, m, d, h, min) }.timeInMillis
                                    }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
                                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                            }
                        }

                        // Section: ID Proof
                        ModalSection("ID Proof Details", Icons.Default.Badge) {
                            ModalDropdown("Document Type", documentType.name.replace("_", " "), docTypeDd, { docTypeDd = it }) {
                                DocumentType.entries.forEach { dt ->
                                    DropdownMenuItem(
                                        text = { Text(dt.name.replace("_", " "), color = OffWhite) },
                                        onClick = { documentType = dt; docTypeDd = false }
                                    )
                                }
                            }
                            ModalTextField(documentNumber, { documentNumber = it }, "Document Number", Icons.Default.Tag)
                            ModalTextField(address, { address = it }, "Address", Icons.Default.Home, singleLine = false, maxLines = 3)
                        }

                        // Section: Payment
                        ModalSection("Payment Details", Icons.Default.CurrencyRupee) {
                            ModalTextField(roomCost, { roomCost = it }, "Room Cost (₹)", Icons.Default.CurrencyRupee, KeyboardType.Decimal)
                            ModalTextField(advance, { advance = it }, "Advance Paid (₹)", Icons.Default.Payment, KeyboardType.Decimal)
                            ModalTextField(totalAmount, { totalAmount = it }, "Total Amount (₹)", Icons.Default.Summarize, KeyboardType.Decimal)

                            // Payment Status
                            ModalDropdown("Payment Status", paymentStatus.name, payStatusDd, { payStatusDd = it }) {
                                PaymentStatus.entries.forEach { ps ->
                                    val color = when(ps) {
                                        PaymentStatus.PAID     -> LuxuryGreen
                                        PaymentStatus.PENDING  -> LuxuryRed
                                        PaymentStatus.PARTIAL  -> LuxuryOrange
                                        PaymentStatus.REFUNDED -> LuxuryBlue
                                    }
                                    DropdownMenuItem(
                                        text = { Text(ps.name, color = color, fontWeight = FontWeight.SemiBold) },
                                        onClick = { paymentStatus = ps; payStatusDd = false }
                                    )
                                }
                            }

                            // Payment Method
                            ModalDropdown("Payment Method", paymentMethod.name, payMethodDd, { payMethodDd = it }) {
                                PaymentMethod.entries.forEach { pm ->
                                    DropdownMenuItem(
                                        text = { Text(pm.name, color = OffWhite) },
                                        onClick = { paymentMethod = pm; payMethodDd = false }
                                    )
                                }
                            }
                        }

                        // Section: Special Requests
                        ModalSection("Special Requests", Icons.Default.Spa) {
                            ModalTextField(notes, { notes = it }, "Special Requests / Notes", Icons.Default.EditNote, singleLine = false, maxLines = 5)
                        }

                        Spacer(Modifier.height(8.dp))
                    }

                    // ── Save Button ────────────────────────────────────
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(RichBlack.copy(0.95f))
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = {
                                onSave(
                                    guest.copy(
                                        fullName       = fullName.trim(),
                                        mobileNumber   = mobile.trim(),
                                        email          = email.trim(),
                                        fullAddress    = address.trim(),
                                        roomNumber     = roomNumber.trim(),
                                        roomType       = roomType.trim(),
                                        roomCost       = roomCost.toDoubleOrNull() ?: guest.roomCost,
                                        advancePayment = advance.toDoubleOrNull() ?: guest.advancePayment,
                                        totalAmount    = totalAmount.toDoubleOrNull() ?: guest.totalAmount,
                                        checkInDateTime  = checkInMs,
                                        checkOutDateTime = checkOutMs,
                                        notes          = notes.trim(),
                                        dob            = dob.trim(),
                                        nationality    = nationality.trim(),
                                        documentType   = documentType,
                                        documentNumber = documentNumber.trim(),
                                        paymentStatus  = paymentStatus,
                                        paymentMethod  = paymentMethod,
                                        guestType      = guestType,
                                        totalGuests    = totalGuests.toIntOrNull() ?: guest.totalGuests,
                                        updatedAt      = System.currentTimeMillis()
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(LuxuryGoldDark, LuxuryGold, LuxuryGoldLight)
                                        ),
                                        RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Save, null, tint = RichBlack, modifier = Modifier.size(20.dp))
                                    Text(
                                        "Save Changes",
                                        color = RichBlack,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Premium UI Components
// ─────────────────────────────────────────────────────────────────────────────

/** Animated "Scan Completed Successfully" banner */
@Composable
fun ScanSuccessBanner() {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "glow"
    )
    val checkScale = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        checkScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            LuxuryGreen.copy(0.15f),
                            LuxuryGreen.copy(0.25f),
                            LuxuryGreen.copy(0.15f)
                        )
                    ),
                    RoundedCornerShape(16.dp)
                )
                .border(1.dp, LuxuryGreen.copy(glowAlpha), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier
                        .size(48.dp)
                        .scale(checkScale.value)
                        .background(LuxuryGreen.copy(0.2f), CircleShape)
                        .border(2.dp, LuxuryGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CheckCircle, null, tint = LuxuryGreen, modifier = Modifier.size(28.dp))
                }
                Column {
                    Text(
                        "Scan Completed Successfully",
                        color = LuxuryGreen,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "All guest details have been extracted and auto-filled",
                        color = LuxuryGreen.copy(0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

/** Animated "Updated Successfully" banner */
@Composable
private fun UpdateSuccessBanner() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(LuxuryGold.copy(0.12f), RoundedCornerShape(12.dp))
            .border(1.dp, LuxuryGold.copy(0.4f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.CheckCircle, null, tint = LuxuryGold, modifier = Modifier.size(24.dp))
            Text("Guest Details Updated Successfully", color = LuxuryGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Hero card at top of guest detail */
@Composable
private fun HeroGuestCard(g: GuestEntity, dateFormat: SimpleDateFormat) {
    val payColor = when (g.paymentStatus) {
        PaymentStatus.PAID     -> LuxuryGreen
        PaymentStatus.PENDING  -> LuxuryRed
        PaymentStatus.PARTIAL  -> LuxuryOrange
        PaymentStatus.REFUNDED -> LuxuryBlue
    }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1C1209), Color(0xFF1A1A1A), Color(0xFF0F0F0F))
                )
            )
            .border(
                1.dp,
                Brush.horizontalGradient(listOf(LuxuryGold.copy(0.6f), LuxuryGold.copy(0.1f), LuxuryGold.copy(0.6f))),
                RoundedCornerShape(20.dp)
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        g.fullName,
                        color = LuxuryGold,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Invoice: ${g.invoiceNumber}",
                        color = SubtleGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Surface(
                    color = payColor.copy(0.15f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, payColor.copy(0.4f))
                ) {
                    Text(
                        g.paymentStatus.name,
                        color = payColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = LuxuryGold.copy(0.15f))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                HeroMetric("Room", g.roomNumber, Icons.Default.MeetingRoom, LuxuryBlue)
                HeroMetric("Total", "₹${g.totalAmount.toInt()}", Icons.Default.CurrencyRupee, LuxuryGold)
                HeroMetric(
                    "Status",
                    if (g.isCheckedOut) "OUT" else "ACTIVE",
                    if (g.isCheckedOut) Icons.Default.CheckCircle else Icons.Default.RadioButtonChecked,
                    if (g.isCheckedOut) CoolGray else LuxuryGreen
                )
            }
        }
    }
}

@Composable
private fun HeroMetric(label: String, value: String, icon: ImageVector, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, color = OffWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(label, color = SubtleGray, style = MaterialTheme.typography.labelSmall)
    }
}

/** Quick stats row below the hero card */
@Composable
private fun QuickStatsRow(g: GuestEntity) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val nights = if (g.checkOutDateTime > 0)
            ((g.checkOutDateTime - g.checkInDateTime) / 86400000L).toInt().coerceAtLeast(1)
        else 1

        GlassStatChip("${g.totalGuests}", "Guests", Icons.Default.People, LuxuryBlue, Modifier.weight(1f))
        GlassStatChip("$nights", "Night${if (nights != 1) "s" else ""}", Icons.Default.NightsStay, LuxuryPurple, Modifier.weight(1f))
        GlassStatChip(g.documentType.name.take(4), "ID", Icons.Default.Badge, LuxuryOrange, Modifier.weight(1f))
    }
}

@Composable
private fun GlassStatChip(value: String, label: String, icon: ImageVector, color: Color, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(0.08f))
            .border(1.dp, color.copy(0.2f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(3.dp))
            Text(value, color = OffWhite, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(label, color = SubtleGray, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Glass "Edit Details" prominent button */
@Composable
private fun GlassEditButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(LuxuryGold, LuxuryGoldLight, LuxuryGold))),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(listOf(LuxuryGold.copy(0.1f), LuxuryGold.copy(0.05f))),
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Edit, null, tint = LuxuryGold, modifier = Modifier.size(18.dp))
                Text(
                    "Edit Guest Details",
                    color = LuxuryGold,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
                Surface(color = LuxuryGold.copy(0.15f), shape = RoundedCornerShape(6.dp)) {
                    Text("ADMIN", color = LuxuryGold, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }
    }
}

/** Premium info card with gradient border */
@Composable
private fun PremiumInfoCard(
    title: String,
    icon: ImageVector,
    iconColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF141414))
            .border(1.dp, Brush.verticalGradient(listOf(iconColor.copy(0.3f), Color.Transparent)), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(32.dp)
                        .background(iconColor.copy(0.15f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = iconColor, modifier = Modifier.size(17.dp))
                }
                Text(title, color = OffWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MediumCharcoal.copy(0.4f))
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** Premium info row with subtle separators */
@Composable
private fun PremiumInfoRow(label: String, value: String, valueColor: Color = CoolGray) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = SubtleGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.42f))
        Text(
            value.ifBlank { "—" },
            color = valueColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (valueColor == LuxuryGold) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(0.58f),
            textAlign = TextAlign.End
        )
    }
}

/** Premium action button with gradient */
@Composable
private fun PremiumActionButton(text: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(listOf(color.copy(0.8f), color, color.copy(0.8f))),
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = RichBlack, modifier = Modifier.size(20.dp))
                Text(text, color = RichBlack, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PremiumSecondaryButton(text: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Icon(icon, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun GlassStatusBadge(text: String, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(color.copy(0.08f), RoundedCornerShape(14.dp))
            .border(1.dp, color.copy(0.3f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.CheckCircle, null, tint = color, modifier = Modifier.size(22.dp))
            Text(text, color = color, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Premium snackbar */
@Composable
private fun PremiumSnackbar(message: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF1C2B1C), Color(0xFF1A2A1A)))
            )
            .border(1.dp, LuxuryGreen.copy(0.4f), RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.CheckCircle, null, tint = LuxuryGreen, modifier = Modifier.size(20.dp))
            Text(message, color = OffWhite, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

/** Confirm dialog */
@Composable
private fun PremiumConfirmDialog(
    icon: ImageVector, iconColor: Color,
    title: String, message: String,
    confirmText: String, confirmColor: Color,
    onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1A1A),
        shape = RoundedCornerShape(20.dp),
        icon = {
            Box(Modifier.size(52.dp).background(iconColor.copy(0.15f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconColor, modifier = Modifier.size(28.dp))
            }
        },
        title = { Text(title, color = OffWhite, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) },
        text  = { Text(message, color = CoolGray, textAlign = TextAlign.Center) },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = confirmColor)) {
                Text(confirmText, color = RichBlack, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)) {
                Text("Cancel")
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
//  Modal Form Helpers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ModalSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(4.dp).background(LuxuryGold, RoundedCornerShape(2.dp)))
            Icon(icon, null, tint = LuxuryGold, modifier = Modifier.size(16.dp))
            Text(title, color = LuxuryGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        content()
    }
}

@Composable
private fun ModalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    maxLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        leadingIcon = { Icon(leadingIcon, null, tint = LuxuryGold, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LuxuryGold,
            unfocusedBorderColor = MediumCharcoal,
            focusedLabelColor = LuxuryGold,
            unfocusedLabelColor = SubtleGray,
            focusedTextColor = OffWhite,
            unfocusedTextColor = OffWhite,
            cursorColor = LuxuryGold,
            focusedLeadingIconColor = LuxuryGold,
            unfocusedLeadingIconColor = SubtleGray
        )
    )
}

@Composable
private fun ModalDropdown(
    label: String,
    value: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, style = MaterialTheme.typography.bodySmall) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LuxuryGold,
                unfocusedBorderColor = MediumCharcoal,
                focusedLabelColor = LuxuryGold,
                unfocusedLabelColor = SubtleGray,
                focusedTextColor = OffWhite,
                unfocusedTextColor = OffWhite
            )
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = Color(0xFF1E1E1E)
        ) {
            content()
        }
    }
}

@Composable
private fun ModalDateButton(label: String, value: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MediumCharcoal),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Icon(icon, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SubtleGray)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = color, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.Default.EditCalendar, null, tint = SubtleGray, modifier = Modifier.size(16.dp))
    }
}
