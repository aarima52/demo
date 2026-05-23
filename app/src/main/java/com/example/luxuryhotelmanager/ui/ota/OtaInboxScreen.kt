package com.example.luxuryhotelmanager.ui.ota

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
fun OtaInboxScreen(
    otaRepository: OtaBookingRepository,
    onBack: () -> Unit,
    onAddBooking: () -> Unit,
    onCheckInBooking: (OtaBookingEntity) -> Unit   // passes booking to pre-fill guest registration
) {
    val allBookings by otaRepository.getAllBookings().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val dateFormat = remember { SimpleDateFormat("dd MMM yy", Locale.getDefault()) }

    // Filter chips
    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val filterOptions = listOf("ALL", "PENDING", "CONFIRMED", "CHECKED_IN", "CANCELLED")

    // Apply search + filter
    val filteredBookings = remember(allBookings, selectedFilter, searchQuery) {
        allBookings
            .filter { b ->
                if (selectedFilter == "ALL") true
                else b.otaBookingStatus.name == selectedFilter
            }
            .filter { b ->
                if (searchQuery.isBlank()) true
                else b.guestName.contains(searchQuery, ignoreCase = true) ||
                     b.otaBookingId.contains(searchQuery, ignoreCase = true) ||
                     b.guestMobile.contains(searchQuery, ignoreCase = true)
            }
    }

    // Stats
    val pendingCount   = allBookings.count { it.otaBookingStatus == OtaBookingStatus.PENDING }
    val confirmedCount = allBookings.count { it.otaBookingStatus == OtaBookingStatus.CONFIRMED }
    val todayCheckIns  = allBookings.count { b ->
        val today = Calendar.getInstance()
        val cin = Calendar.getInstance().apply { timeInMillis = b.checkInDate }
        !b.isCheckedInOrLater() &&
        cin.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) &&
        cin.get(Calendar.YEAR) == today.get(Calendar.YEAR)
    }

    // Selected booking for detail dialog
    var selectedBooking by remember { mutableStateOf<OtaBookingEntity?>(null) }

    selectedBooking?.let { booking ->
        OtaBookingDetailDialog(
            booking = booking,
            onDismiss = { selectedBooking = null },
            onConfirm = {
                scope.launch {
                    otaRepository.confirmBooking(booking)
                    selectedBooking = null
                    snackbar.showSnackbar("Booking confirmed ✓")
                }
            },
            onCancel = {
                scope.launch {
                    otaRepository.cancelBooking(booking)
                    selectedBooking = null
                    snackbar.showSnackbar("Booking cancelled")
                }
            },
            onCheckIn = {
                selectedBooking = null
                onCheckInBooking(booking)
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OTA Bookings Inbox", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                actions = {
                    IconButton(onClick = onAddBooking) {
                        Icon(Icons.Default.Add, "Add Booking", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddBooking,
                containerColor = LuxuryGold,
                contentColor = RichBlack
            ) {
                Icon(Icons.Default.Add, "Add OTA Booking")
            }
        },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
        ) {
            // ── Summary strip ────────────────────────────────────────────────
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OtaMiniStat("Pending", pendingCount, LuxuryOrange, Modifier.weight(1f))
                OtaMiniStat("Confirmed", confirmedCount, LuxuryGreen, Modifier.weight(1f))
                OtaMiniStat("Today's CI", todayCheckIns, LuxuryBlue, Modifier.weight(1f))
            }

            // ── Search bar ──────────────────────────────────────────────────
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by name, booking ID, mobile…", color = SubtleGray) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = CoolGray) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, null, tint = CoolGray)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LuxuryGold,
                    unfocusedBorderColor = MediumCharcoal,
                    focusedTextColor = OffWhite,
                    unfocusedTextColor = OffWhite,
                    cursorColor = LuxuryGold
                ),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(8.dp))

            // ── Filter chips ────────────────────────────────────────────────
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filterOptions) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LuxuryGold,
                            selectedLabelColor = RichBlack
                        )
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Booking list ────────────────────────────────────────────────
            if (filteredBookings.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Inbox,
                            null,
                            tint = SubtleGray,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (allBookings.isEmpty()) "No OTA bookings yet.\nTap + to add a booking manually."
                            else "No bookings match your filter.",
                            color = CoolGray,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredBookings, key = { it.id }) { booking ->
                        OtaBookingCard(
                            booking = booking,
                            dateFormat = dateFormat,
                            onClick = { selectedBooking = booking }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

// ── Booking Card ──────────────────────────────────────────────────────────────

@Composable
private fun OtaBookingCard(
    booking: OtaBookingEntity,
    dateFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    val statusColor = when (booking.otaBookingStatus) {
        OtaBookingStatus.PENDING    -> LuxuryOrange
        OtaBookingStatus.CONFIRMED  -> LuxuryBlue
        OtaBookingStatus.CHECKED_IN -> LuxuryGreen
        OtaBookingStatus.CHECKED_OUT -> CoolGray
        OtaBookingStatus.CANCELLED  -> LuxuryRed
        OtaBookingStatus.NO_SHOW    -> SubtleGray
    }
    val platformColor = platformColor(booking.otaPlatform)
    val platformEmoji = platformEmoji(booking.otaPlatform)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Header row: platform badge + name + status
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Platform badge
                    Surface(
                        color = platformColor.copy(0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "$platformEmoji ${booking.otaPlatform.name.replace("_", ".")}",
                            color = platformColor,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    // Booking ID
                    Text(
                        booking.otaBookingId.ifBlank { "#${booking.id}" },
                        color = SubtleGray,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                // Status badge
                Surface(color = statusColor.copy(0.15f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        booking.otaBookingStatus.name,
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Guest name
            Text(
                booking.guestName.ifBlank { "Unknown Guest" },
                style = MaterialTheme.typography.titleMedium,
                color = OffWhite,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Dates + guests + room
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconTextRow(Icons.Default.Login, dateFormat.format(Date(booking.checkInDate)))
                IconTextRow(Icons.Default.Logout, dateFormat.format(Date(booking.checkOutDate)))
                IconTextRow(Icons.Default.People, "${booking.totalGuests} guests")
            }

            // Room type + amount
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    booking.roomTypeRequested.ifBlank { "Room type not specified" },
                    color = CoolGray,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "₹${booking.totalAmount.toInt()}",
                    color = LuxuryGold,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Special requests if any
            if (booking.specialRequests.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null, tint = LuxuryBlue, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        booking.specialRequests,
                        color = LuxuryBlue,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Tap hint
            if (booking.otaBookingStatus == OtaBookingStatus.PENDING || booking.otaBookingStatus == OtaBookingStatus.CONFIRMED) {
                Text(
                    "Tap to review & check in →",
                    color = LuxuryGold.copy(0.7f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

// ── Detail / Action Dialog ────────────────────────────────────────────────────

@Composable
private fun OtaBookingDetailDialog(
    booking: OtaBookingEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onCheckIn: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCharcoal,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(platformEmoji(booking.otaPlatform), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(8.dp))
                Text(
                    booking.otaPlatform.name.replace("_", " "),
                    color = platformColor(booking.otaPlatform),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailRow("Booking ID", booking.otaBookingId.ifBlank { "#${booking.id}" })
                DetailRow("Guest", booking.guestName)
                DetailRow("Mobile", booking.guestMobile.ifBlank { "—" })
                DetailRow("Email", booking.guestEmail.ifBlank { "—" })
                DetailRow("Nationality", booking.guestNationality)
                HorizontalDivider(color = MediumCharcoal)
                DetailRow("Room Type", booking.roomTypeRequested.ifBlank { "Any" })
                DetailRow("Room Assigned", booking.roomNumberAssigned.ifBlank { "Not assigned" })
                DetailRow("Check-in", dateFormat.format(Date(booking.checkInDate)))
                DetailRow("Check-out", dateFormat.format(Date(booking.checkOutDate)))
                DetailRow("Nights", "${booking.nights}")
                DetailRow("Guests", "${booking.adults} adults, ${booking.children} children")
                DetailRow("Meal Plan", booking.mealPlan)
                HorizontalDivider(color = MediumCharcoal)
                DetailRow("Total Amount", "₹${booking.totalAmount.toInt()}")
                DetailRow("OTA Commission", "${booking.otaCommission.toInt()}%")
                DetailRow("Net to Hotel", "₹${booking.netAmount.toInt()}")
                DetailRow("Payment by", booking.paymentCollectedBy)
                DetailRow("Prepaid", if (booking.isPrepaid) "Yes ✓" else "No")
                if (booking.specialRequests.isNotBlank()) {
                    HorizontalDivider(color = MediumCharcoal)
                    DetailRow("Special Requests", booking.specialRequests)
                }
            }
        },
        confirmButton = {
            when (booking.otaBookingStatus) {
                OtaBookingStatus.PENDING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GoldGradientButton(
                            "✓ Confirm Booking",
                            onConfirm,
                            Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = onCheckIn,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = LuxuryGreen)
                        ) { Text("➡ Check In Now", color = RichBlack) }
                    }
                }
                OtaBookingStatus.CONFIRMED -> {
                    Button(
                        onClick = onCheckIn,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = LuxuryGreen)
                    ) { Text("➡ Check In Guest", color = RichBlack) }
                }
                else -> {}
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (booking.otaBookingStatus == OtaBookingStatus.PENDING ||
                    booking.otaBookingStatus == OtaBookingStatus.CONFIRMED) {
                    OutlinedButton(
                        onClick = onCancel,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryRed)
                    ) { Text("Cancel Booking") }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)
                ) { Text("Close") }
            }
        }
    )
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun OtaBookingEntity.isCheckedInOrLater() =
    otaBookingStatus == OtaBookingStatus.CHECKED_IN ||
    otaBookingStatus == OtaBookingStatus.CHECKED_OUT ||
    otaBookingStatus == OtaBookingStatus.CANCELLED

fun platformColor(platform: OtaPlatform): Color = when (platform) {
    OtaPlatform.MAKEMYTRIP   -> Color(0xFFD13239)  // MMT red
    OtaPlatform.BOOKING_COM  -> Color(0xFF003580)  // Booking blue
    OtaPlatform.GOIBIBO     -> Color(0xFFE87722)  // Goibibo orange
    OtaPlatform.AIRBNB      -> Color(0xFFFF5A5F)  // Airbnb coral
    OtaPlatform.OYO         -> Color(0xFFD11F26)  // OYO red
    OtaPlatform.AGODA       -> Color(0xFF4A90D9)  // Agoda blue
    OtaPlatform.EXPEDIA     -> Color(0xFF00355F)  // Expedia navy
    OtaPlatform.TRIPADVISOR -> Color(0xFF34E0A1)  // TA green
    OtaPlatform.YATRA       -> Color(0xFF0076BD)  // Yatra blue
    OtaPlatform.DIRECT_WEBSITE -> Color(0xFF9B59B6) // Purple for direct
    OtaPlatform.JUSTDIAL      -> Color(0xFFFF6600)  // JustDial orange
    OtaPlatform.MANUAL      -> Color(0xFF95A5A6)  // Gray for manual
}

fun platformEmoji(platform: OtaPlatform): String = when (platform) {
    OtaPlatform.MAKEMYTRIP   -> "✈️"
    OtaPlatform.BOOKING_COM  -> "🌐"
    OtaPlatform.GOIBIBO     -> "🚀"
    OtaPlatform.AIRBNB      -> "🏠"
    OtaPlatform.OYO         -> "🏨"
    OtaPlatform.AGODA       -> "🌏"
    OtaPlatform.EXPEDIA     -> "💼"
    OtaPlatform.TRIPADVISOR -> "🦉"
    OtaPlatform.YATRA       -> "🛫"
    OtaPlatform.DIRECT_WEBSITE -> "💻"
    OtaPlatform.JUSTDIAL      -> "📞"
    OtaPlatform.MANUAL      -> "✏️"
}

@Composable
private fun OtaMiniStat(label: String, count: Int, color: Color, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = color.copy(0.1f)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$count", style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = CoolGray)
        }
    }
}

@Composable
private fun IconTextRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = CoolGray, modifier = Modifier.size(13.dp))
        Text(text, color = CoolGray, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = CoolGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.45f))
        Text(value, color = OffWhite, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.55f))
    }
}
