package com.example.luxuryhotelmanager.ui.ota

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import com.example.luxuryhotelmanager.data.entity.*
import com.example.luxuryhotelmanager.data.repository.OtaBookingRepository
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOtaBookingScreen(
    otaRepository: OtaBookingRepository,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val snackbar = remember { SnackbarHostState() }

    // Form state
    var platform by remember { mutableStateOf(OtaPlatform.MAKEMYTRIP) }
    var otaBookingId by remember { mutableStateOf("") }
    var guestName by remember { mutableStateOf("") }
    var guestMobile by remember { mutableStateOf("") }
    var guestEmail by remember { mutableStateOf("") }
    var guestNationality by remember { mutableStateOf("Indian") }
    var adults by remember { mutableStateOf("1") }
    var children by remember { mutableStateOf("0") }
    var roomTypeRequested by remember { mutableStateOf("") }
    var checkInMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var checkOutMs by remember { mutableLongStateOf(System.currentTimeMillis() + 86400000L) }
    var totalAmount by remember { mutableStateOf("") }
    var otaCommission by remember { mutableStateOf("15") }
    var paymentCollectedBy by remember { mutableStateOf("HOTEL") }
    var isPrepaid by remember { mutableStateOf(false) }
    var mealPlan by remember { mutableStateOf("EP") }
    var specialRequests by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    // Computed
    val nights = remember(checkInMs, checkOutMs) {
        maxOf(1, ((checkOutMs - checkInMs) / 86400000L).toInt())
    }
    val netAmount = remember(totalAmount, otaCommission) {
        val total = totalAmount.toDoubleOrNull() ?: 0.0
        val comm = otaCommission.toDoubleOrNull() ?: 0.0
        total - (total * comm / 100.0)
    }

    // Dropdown expand states
    var platformExpanded by remember { mutableStateOf(false) }
    var mealPlanExpanded by remember { mutableStateOf(false) }
    var paymentByExpanded by remember { mutableStateOf(false) }

    // Platform display names
    val platformLabels = mapOf(
        OtaPlatform.MAKEMYTRIP to "✈️ MakeMyTrip",
        OtaPlatform.BOOKING_COM to "🌐 Booking.com",
        OtaPlatform.GOIBIBO to "🚀 Goibibo",
        OtaPlatform.AIRBNB to "🏠 Airbnb",
        OtaPlatform.OYO to "🏨 OYO",
        OtaPlatform.AGODA to "🌏 Agoda",
        OtaPlatform.EXPEDIA to "💼 Expedia",
        OtaPlatform.TRIPADVISOR to "🦉 TripAdvisor",
        OtaPlatform.YATRA to "🛫 Yatra",
        OtaPlatform.DIRECT_WEBSITE to "💻 Direct Website",
        OtaPlatform.JUSTDIAL to "📞 JustDial Inquiry",
        OtaPlatform.MANUAL to "✏️ Manual Entry"
    )

    fun saveBooking() {
        if (guestName.isBlank()) {
            scope.launch { snackbar.showSnackbar("Guest name is required") }
            return
        }
        if (checkOutMs <= checkInMs) {
            scope.launch { snackbar.showSnackbar("Check-out must be after check-in") }
            return
        }
        isSaving = true
        scope.launch {
            val totalAdults = adults.toIntOrNull() ?: 1
            val totalChildren = children.toIntOrNull() ?: 0
            val autoId = if (otaBookingId.isBlank())
                otaRepository.generateBookingId(platform) else otaBookingId

            val booking = OtaBookingEntity(
                otaPlatform = platform,
                otaBookingId = autoId,
                otaBookingStatus = OtaBookingStatus.PENDING,
                guestName = guestName.trim(),
                guestEmail = guestEmail.trim(),
                guestMobile = guestMobile.trim(),
                guestNationality = guestNationality.trim().ifBlank { "Indian" },
                adults = totalAdults,
                children = totalChildren,
                totalGuests = totalAdults + totalChildren,
                roomTypeRequested = roomTypeRequested.trim(),
                checkInDate = checkInMs,
                checkOutDate = checkOutMs,
                nights = nights,
                totalAmount = totalAmount.toDoubleOrNull() ?: 0.0,
                otaCommission = otaCommission.toDoubleOrNull() ?: 0.0,
                netAmount = netAmount,
                paymentCollectedBy = paymentCollectedBy,
                isPrepaid = isPrepaid,
                mealPlan = mealPlan,
                specialRequests = specialRequests.trim(),
                notes = notes.trim(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            otaRepository.insertBooking(booking)
            isSaving = false
            onSaved()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add OTA Booking", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // ── Platform ──────────────────────────────────────────────────
            LuxuryCard {
                SectionTitle("Booking Platform")
                ExposedDropdownMenuBox(
                    expanded = platformExpanded,
                    onExpandedChange = { platformExpanded = it }
                ) {
                    OutlinedTextField(
                        value = platformLabels[platform] ?: platform.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("OTA Platform") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = platformExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold, unfocusedBorderColor = MediumCharcoal,
                            focusedTextColor = OffWhite, unfocusedTextColor = OffWhite,
                            focusedLabelColor = LuxuryGold, unfocusedLabelColor = CoolGray
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = platformExpanded,
                        onDismissRequest = { platformExpanded = false },
                        containerColor = DarkCharcoal
                    ) {
                        OtaPlatform.entries.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(platformLabels[p] ?: p.name, color = OffWhite) },
                                onClick = {
                                    platform = p
                                    platformExpanded = false
                                    if (otaBookingId.isBlank()) {
                                        otaBookingId = otaRepository.generateBookingId(p)
                                    }
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                LuxuryTextField(
                    value = otaBookingId,
                    onValueChange = { otaBookingId = it },
                    label = "Booking ID (auto-generated if blank)",
                    leadingIcon = Icons.Default.Tag
                )
            }

            // ── Guest Info ────────────────────────────────────────────────
            LuxuryCard {
                SectionTitle("Guest Information")
                LuxuryTextField(guestName, { guestName = it }, "Guest Name *", leadingIcon = Icons.Default.Person)
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(guestMobile, { guestMobile = it }, "Mobile Number", leadingIcon = Icons.Default.Phone)
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(guestEmail, { guestEmail = it }, "Email Address", leadingIcon = Icons.Default.Email)
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(guestNationality, { guestNationality = it }, "Nationality", leadingIcon = Icons.Default.Flag)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuxuryTextField(adults, { adults = it }, "Adults", leadingIcon = Icons.Default.Person, modifier = Modifier.weight(1f))
                    LuxuryTextField(children, { children = it }, "Children", leadingIcon = Icons.Default.ChildCare, modifier = Modifier.weight(1f))
                }
            }

            // ── Stay Details ──────────────────────────────────────────────
            LuxuryCard {
                SectionTitle("Stay Details")
                LuxuryTextField(roomTypeRequested, { roomTypeRequested = it }, "Room Type Requested", leadingIcon = Icons.Default.MeetingRoom)
                Spacer(Modifier.height(10.dp))

                // Check-in date
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = checkInMs }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val c = Calendar.getInstance().apply { set(y, m, d, 14, 0, 0) }
                                checkInMs = c.timeInMillis
                            },
                            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                ) {
                    Icon(Icons.Default.Login, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check-in: ${dateFormat.format(Date(checkInMs))}")
                }

                Spacer(Modifier.height(6.dp))

                // Check-out date
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = checkOutMs }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val c = Calendar.getInstance().apply { set(y, m, d, 11, 0, 0) }
                                checkOutMs = c.timeInMillis
                            },
                            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
                ) {
                    Icon(Icons.Default.Logout, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check-out: ${dateFormat.format(Date(checkOutMs))}")
                }

                Spacer(Modifier.height(6.dp))
                Text("$nights night(s)", color = CoolGray, style = MaterialTheme.typography.bodySmall)

                Spacer(Modifier.height(8.dp))

                // Meal plan dropdown
                ExposedDropdownMenuBox(
                    expanded = mealPlanExpanded,
                    onExpandedChange = { mealPlanExpanded = it }
                ) {
                    OutlinedTextField(
                        value = mealPlanLabel(mealPlan),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Meal Plan") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = mealPlanExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold, unfocusedBorderColor = MediumCharcoal,
                            focusedTextColor = OffWhite, unfocusedTextColor = OffWhite,
                            focusedLabelColor = LuxuryGold, unfocusedLabelColor = CoolGray
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = mealPlanExpanded,
                        onDismissRequest = { mealPlanExpanded = false },
                        containerColor = DarkCharcoal
                    ) {
                        listOf("EP" to "EP — Room Only", "CP" to "CP — Breakfast", "MAP" to "MAP — Breakfast + Dinner", "AP" to "AP — All Meals").forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label, color = OffWhite) },
                                onClick = { mealPlan = code; mealPlanExpanded = false }
                            )
                        }
                    }
                }
            }

            // ── Payment ───────────────────────────────────────────────────
            LuxuryCard {
                SectionTitle("Payment")
                LuxuryTextField(
                    totalAmount, { totalAmount = it }, "Total Amount (₹)",
                    leadingIcon = Icons.Default.CurrencyRupee
                )
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(
                    otaCommission, { otaCommission = it }, "OTA Commission (%)",
                    leadingIcon = Icons.Default.Percent
                )
                Spacer(Modifier.height(6.dp))
                if (totalAmount.isNotBlank()) {
                    Text(
                        "Net to hotel: ₹${netAmount.toInt()}",
                        color = LuxuryGreen,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))

                // Payment collected by
                ExposedDropdownMenuBox(
                    expanded = paymentByExpanded,
                    onExpandedChange = { paymentByExpanded = it }
                ) {
                    OutlinedTextField(
                        value = if (paymentCollectedBy == "HOTEL") "Collected at Hotel" else "Pre-collected by OTA",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Payment Collected By") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentByExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuxuryGold, unfocusedBorderColor = MediumCharcoal,
                            focusedTextColor = OffWhite, unfocusedTextColor = OffWhite,
                            focusedLabelColor = LuxuryGold, unfocusedLabelColor = CoolGray
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = paymentByExpanded,
                        onDismissRequest = { paymentByExpanded = false },
                        containerColor = DarkCharcoal
                    ) {
                        DropdownMenuItem(
                            text = { Text("Collected at Hotel", color = OffWhite) },
                            onClick = { paymentCollectedBy = "HOTEL"; paymentByExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Pre-collected by OTA", color = OffWhite) },
                            onClick = { paymentCollectedBy = "OTA"; paymentByExpanded = false }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Prepaid Booking", color = CoolGray, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isPrepaid,
                        onCheckedChange = { isPrepaid = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = LuxuryGold, checkedTrackColor = LuxuryGold.copy(0.4f))
                    )
                }
            }

            // ── Special Requests ──────────────────────────────────────────
            LuxuryCard {
                SectionTitle("Special Requests & Notes")
                LuxuryTextField(specialRequests, { specialRequests = it }, "Special Requests from Guest", leadingIcon = Icons.Default.Spa)
                Spacer(Modifier.height(8.dp))
                LuxuryTextField(notes, { notes = it }, "Internal Notes", leadingIcon = Icons.Default.Notes)
            }

            // ── Save button ───────────────────────────────────────────────
            GoldGradientButton(
                text = if (isSaving) "Saving…" else "💾 Save Booking",
                onClick = { saveBooking() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSaving,
                icon = Icons.Default.Save
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = LuxuryGold,
        fontWeight = FontWeight.SemiBold
    )
    Spacer(Modifier.height(8.dp))
}

private fun mealPlanLabel(code: String): String = when (code) {
    "EP"  -> "EP — Room Only"
    "CP"  -> "CP — Breakfast Included"
    "MAP" -> "MAP — Breakfast + Dinner"
    "AP"  -> "AP — All Meals Included"
    else  -> code
}
