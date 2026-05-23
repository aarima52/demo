package com.example.luxuryhotelmanager.ui.advancebooking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.data.entity.AdvanceBookingEntity
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.LuxuryCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvanceBookingListScreen(
    viewModel: AdvanceBookingViewModel,
    onBack: () -> Unit,
    onAddBooking: () -> Unit,
    onBookingClick: (AdvanceBookingEntity) -> Unit
) {
    val bookings by viewModel.bookings.collectAsState()
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Advance Bookings", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddBooking,
                containerColor = LuxuryGold,
                contentColor = RichBlack
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Booking")
            }
        },
        containerColor = RichBlack
    ) { padding ->
        if (bookings.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.EventAvailable, null, tint = CoolGray, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("No Upcoming Bookings", color = CoolGray, style = MaterialTheme.typography.titleMedium)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(bookings) { booking ->
                    AdvanceBookingCard(booking, dateFormat) { onBookingClick(booking) }
                }
            }
        }
    }
}

@Composable
private fun AdvanceBookingCard(
    booking: AdvanceBookingEntity,
    dateFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    LuxuryCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = booking.guestName,
                    style = MaterialTheme.typography.titleMedium,
                    color = OffWhite,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text("📱 ${booking.mobileNumber}", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Text("🏨 Preferences: ${booking.roomPreferences}", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Check-in: ${dateFormat.format(Date(booking.expectedCheckInTime))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryGold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "₹${booking.advanceAmountPaid.toInt()}",
                    style = MaterialTheme.typography.titleSmall,
                    color = LuxuryGreen,
                    fontWeight = FontWeight.Bold
                )
                Text("Advance", style = MaterialTheme.typography.labelSmall, color = CoolGray)
                
                Spacer(Modifier.height(12.dp))
                val reminderStr = if (booking.reminderTimeMs > 0) dateFormat.format(Date(booking.reminderTimeMs)) else "No Reminder"
                Text("🔔 $reminderStr", style = MaterialTheme.typography.labelSmall, color = LuxuryBlue)
            }
        }
    }
}
