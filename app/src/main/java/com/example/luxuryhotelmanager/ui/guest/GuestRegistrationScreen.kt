package com.example.luxuryhotelmanager.ui.guest

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.luxuryhotelmanager.data.entity.*
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestRegistrationScreen(
    viewModel: GuestRegistrationViewModel,
    onScanId: () -> Unit,
    onGuestSaved: ((Long) -> Unit)? = null,  // called with savedGuestId after successful save
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val rooms by viewModel.availableRooms.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            val gId = state.savedGuestId
            if (gId != null && onGuestSaved != null) {
                onGuestSaved(gId)
            } else {
                onBack()
            }
        }
    }

    // Duplicate warning dialog
    state.duplicateWarning?.let { warning ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDuplicateWarning() },
            containerColor = DarkCharcoal,
            icon = { Icon(Icons.Default.Warning, null, tint = LuxuryOrange) },
            title = { Text("Duplicate Guest", color = OffWhite) },
            text = { Text(warning, color = CoolGray) },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissDuplicateWarning() },
                    colors = ButtonDefaults.buttonColors(containerColor = LuxuryGold)
                ) { Text("Continue Anyway", color = RichBlack) }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { viewModel.dismissDuplicateWarning(); onBack() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryRed)
                ) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("New Guest Registration", color = OffWhite, style = MaterialTheme.typography.titleMedium)
                        if (state.ocrConfidenceScore > 0f) {
                            val confColor = when { state.ocrConfidenceScore >= 0.8f -> LuxuryGreen; state.ocrConfidenceScore >= 0.5f -> LuxuryOrange; else -> LuxuryRed }
                            Text("OCR Confidence: ${(state.ocrConfidenceScore * 100).toInt()}%", color = confColor, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal))).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Scan ID Button
            GoldGradientButton("📷 Scan ID Document (Front + Back)", onScanId, Modifier.fillMaxWidth(), icon = Icons.Default.CameraAlt)

            // OCR Warnings
            if (state.warnings.isNotEmpty()) {
                LuxuryCard {
                    Text("⚠️ OCR Notices", color = LuxuryOrange, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    state.warnings.take(5).forEach {
                        Text("• $it", color = CoolGray, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Guest Details (from scan) with confidence badges
            LuxuryCard {
                Text("👤 Guest Details", style = MaterialTheme.typography.titleMedium,
                    color = LuxuryGold, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                if (state.documentType != DocumentType.UNKNOWN) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Document: ${state.documentType.name}", style = MaterialTheme.typography.bodySmall, color = LuxuryGreen)
                        Spacer(Modifier.weight(1f))
                        if (state.ocrConfidenceScore > 0f) {
                            val c = if (state.ocrConfidenceScore >= 0.8f) LuxuryGreen else if (state.ocrConfidenceScore >= 0.5f) LuxuryOrange else LuxuryRed
                            Text("${(state.ocrConfidenceScore * 100).toInt()}% confident",
                                color = c, fontSize = 11.sp,
                                modifier = Modifier.background(c.copy(0.15f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                ConfidenceTextField(state.fullName, { viewModel.updateField { copy(fullName = it) } }, "Full Name", state.fieldConfidences["fullName"], leadingIcon = Icons.Default.Person)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { ConfidenceTextField(state.dob, { viewModel.updateField { copy(dob = it) } }, "DOB", state.fieldConfidences["dob"]) }
                    Box(Modifier.weight(1f)) { ConfidenceTextField(state.gender, { viewModel.updateField { copy(gender = it) } }, "Gender", state.fieldConfidences["gender"]) }
                }
                Spacer(Modifier.height(8.dp))
                ConfidenceTextField(state.documentNumber, { viewModel.updateField { copy(documentNumber = it) } }, "Document Number", state.fieldConfidences["documentNumber"], leadingIcon = Icons.Default.Badge)
                Spacer(Modifier.height(8.dp))
                // Document-specific number fields
                if (state.aadhaarNumber.isNotBlank() || state.documentType == DocumentType.AADHAAR) {
                    ConfidenceTextField(state.aadhaarNumber, { viewModel.updateField { copy(aadhaarNumber = it) } }, "Aadhaar Number", state.fieldConfidences["aadhaarNumber"])
                    Spacer(Modifier.height(8.dp))
                }
                if (state.passportNumber.isNotBlank() || state.documentType == DocumentType.PASSPORT) {
                    ConfidenceTextField(state.passportNumber, { viewModel.updateField { copy(passportNumber = it) } }, "Passport Number", state.fieldConfidences["passportNumber"])
                    Spacer(Modifier.height(8.dp))
                }
                if (state.licenseNumber.isNotBlank() || state.documentType == DocumentType.DRIVING_LICENSE) {
                    ConfidenceTextField(state.licenseNumber, { viewModel.updateField { copy(licenseNumber = it) } }, "License Number", state.fieldConfidences["licenseNumber"])
                    Spacer(Modifier.height(8.dp))
                }
                ConfidenceTextField(state.fullAddress, { viewModel.updateField { copy(fullAddress = it) } }, "Full Address",
                    state.fieldConfidences["address"], leadingIcon = Icons.Default.LocationOn, singleLine = false, maxLines = 3)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { ConfidenceTextField(state.pinCode, { viewModel.updateField { copy(pinCode = it) } }, "PIN Code", state.fieldConfidences["pinCode"]) }
                    Box(Modifier.weight(1f)) { ConfidenceTextField(state.nationality, { viewModel.updateField { copy(nationality = it) } }, "Nationality", state.fieldConfidences["nationality"]) }
                }
                if (state.parentName.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    LuxuryTextField(state.parentName, { viewModel.updateField { copy(parentName = it) } }, "Father/Parent Name")
                }
            }

            // Contact & Booking
            LuxuryCard {
                Text("📞 Contact & Booking", style = MaterialTheme.typography.titleMedium,
                    color = LuxuryGold, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                LuxuryTextField(state.mobileNumber, { viewModel.updateField { copy(mobileNumber = it) } }, "Mobile Number", leadingIcon = Icons.Default.Phone)
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(
                    state.email,
                    { viewModel.updateField { copy(email = it) } },
                    "Email Address",
                    leadingIcon = Icons.Default.Email,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(state.staffName, { viewModel.updateField { copy(staffName = it) } }, "Staff Name", leadingIcon = Icons.Default.SupportAgent)
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(state.totalGuests, { viewModel.updateField { copy(totalGuests = it) } }, "Total Guests", leadingIcon = Icons.Default.Groups)
                Spacer(Modifier.height(8.dp))
                Text("Booking Source", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BookingSource.entries.forEach { src ->
                        FilterChip(
                            selected = state.bookingSource == src,
                            onClick = { viewModel.updateField { copy(bookingSource = src) } },
                            label = { Text(src.name.replace("_", " "), fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuxuryGold.copy(alpha = 0.2f),
                                selectedLabelColor = LuxuryGold
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Guest Type", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GuestType.entries.forEach { type ->
                        FilterChip(
                            selected = state.guestType == type,
                            onClick = { viewModel.updateField { copy(guestType = type) } },
                            label = { Text(type.name, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuxuryGold.copy(alpha = 0.2f),
                                selectedLabelColor = LuxuryGold
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(state.notes, { viewModel.updateField { copy(notes = it) } }, "Notes",
                    leadingIcon = Icons.Default.Notes, singleLine = false, maxLines = 3)
            }

            // Room Selection
            LuxuryCard {
                Text("🏨 Room Selection", style = MaterialTheme.typography.titleMedium,
                    color = LuxuryGold, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                if (rooms.isEmpty()) {
                    Text("No rooms available", color = LuxuryRed, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("Available Rooms (${rooms.size})", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                    Spacer(Modifier.height(8.dp))
                    // Bug fix: removed hardcoded take(10) — show all available rooms
                    rooms.forEach { room ->
                        val isSelected = state.roomNumber == room.roomNumber
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable { viewModel.selectRoom(room) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) LuxuryGold.copy(alpha = 0.15f) else Charcoal
                            )
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Room ${room.roomNumber}", color = if (isSelected) LuxuryGold else OffWhite,
                                        style = MaterialTheme.typography.titleSmall)
                                    Text("${room.roomType.name} • Floor ${room.floor}",
                                        style = MaterialTheme.typography.bodySmall, color = CoolGray)
                                }
                                Text("₹${room.basePrice.toInt()}", color = LuxuryGold,
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (isSelected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Default.CheckCircle, null, tint = LuxuryGreen, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(state.roomCost, { viewModel.updateField { copy(roomCost = it) } }, "Room Cost (₹)", leadingIcon = Icons.Default.CurrencyRupee)
            }

            // Payment Section
            LuxuryCard {
                Text("💳 Payment", style = MaterialTheme.typography.titleMedium,
                    color = LuxuryGold, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                LuxuryTextField(state.advancePayment, { viewModel.updateField { copy(advancePayment = it) } }, "Advance Payment (₹)", leadingIcon = Icons.Default.Payment)
                Spacer(Modifier.height(12.dp))

                // Payment Method — Cash / Online / Card / UPI
                Text("Payment Method", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data class MethodOption(val method: PaymentMethod, val label: String, val color: androidx.compose.ui.graphics.Color)
                    listOf(
                        MethodOption(PaymentMethod.CASH,   "💵 Cash",   LuxuryGreen),
                        MethodOption(PaymentMethod.ONLINE, "🌐 Online", LuxuryBlue),
                        MethodOption(PaymentMethod.CARD,   "💳 Card",   LuxuryOrange),
                        MethodOption(PaymentMethod.UPI,    "📱 UPI",    LuxuryPurple)
                    ).forEach { opt ->
                        FilterChip(
                            selected = state.paymentMethod == opt.method,
                            onClick = { viewModel.updateField { copy(paymentMethod = opt.method) } },
                            label = { Text(opt.label, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = opt.color.copy(alpha = 0.2f),
                                selectedLabelColor = opt.color,
                                labelColor = CoolGray
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Payment Status — ALL 4 options
                Text("Payment Status", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data class StatusOption(val status: PaymentStatus, val label: String, val color: androidx.compose.ui.graphics.Color)
                    listOf(
                        StatusOption(PaymentStatus.PENDING,  "⏳ Pending",  LuxuryOrange),
                        StatusOption(PaymentStatus.PARTIAL,  "🔶 Partial",  LuxuryBlue),
                        StatusOption(PaymentStatus.PAID,     "✅ Paid",     LuxuryGreen),
                        StatusOption(PaymentStatus.REFUNDED, "↩ Refunded", LuxuryRed)
                    ).forEach { opt ->
                        FilterChip(
                            selected = state.paymentStatus == opt.status,
                            onClick = { viewModel.updateField { copy(paymentStatus = opt.status) } },
                            label = { Text(opt.label, fontSize = 10.sp) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = opt.color.copy(alpha = 0.2f),
                                selectedLabelColor = opt.color,
                                labelColor = CoolGray
                            )
                        )
                    }
                }
            }

            // Error
            AnimatedVisibility(state.error != null) {
                Text(state.error ?: "", color = LuxuryRed, style = MaterialTheme.typography.bodySmall)
            }

            // Save Button with Excel sync status
            GoldGradientButton(
                text = when {
                    state.isSaving -> "Saving & syncing..."
                    else -> "✅ Register Guest & Sync Excel"
                },
                onClick = { viewModel.saveGuest(context) },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.fullName.isNotBlank() && state.roomNumber.isNotBlank() && !state.isSaving,
                icon = Icons.Default.Save
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * A text field with an optional confidence badge indicator.
 */
@Composable
private fun ConfidenceTextField(
    value: String, onValueChange: (String) -> Unit, label: String,
    confidence: Float?, leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    singleLine: Boolean = true, maxLines: Int = 1
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            LuxuryTextField(value, onValueChange, label, leadingIcon = leadingIcon, singleLine = singleLine, maxLines = maxLines)
        }
        confidence?.let {
            val (emoji, color) = when {
                it >= 0.8f -> "🟢" to LuxuryGreen
                it >= 0.5f -> "🟡" to LuxuryOrange
                else -> "🔴" to LuxuryRed
            }
            Spacer(Modifier.width(4.dp))
            Text(emoji, fontSize = 14.sp)
        }
    }
}
