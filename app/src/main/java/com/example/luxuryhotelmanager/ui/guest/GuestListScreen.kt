package com.example.luxuryhotelmanager.ui.guest

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import com.example.luxuryhotelmanager.data.entity.PaymentStatus
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestListScreen(
    guestRepository: GuestRepository,
    initialSearchQuery: String = "",
    onBack: () -> Unit,
    onGuestClick: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf(initialSearchQuery) }
    var showActive by remember { mutableStateOf(initialSearchQuery.isEmpty()) }
    val guestsFlow: Flow<List<GuestEntity>> = remember(searchQuery, showActive) {
        when {
            searchQuery.isNotBlank() -> guestRepository.searchGuests(searchQuery)
            showActive -> guestRepository.getActiveGuests()
            else -> guestRepository.getCheckedOutGuests()
        }
    }
    val guests by guestsFlow.collectAsState(initial = emptyList())
    val dateFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Guest Records", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
        ) {
            // Search bar
            LuxuryTextField(
                searchQuery, { searchQuery = it }, "Search by name, mobile, room...",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                leadingIcon = Icons.Default.Search
            )
            // Tabs
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(showActive, { showActive = true }, label = { Text("Active") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LuxuryGold.copy(0.2f), selectedLabelColor = LuxuryGold))
                FilterChip(!showActive, { showActive = false }, label = { Text("Checked Out") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LuxuryGold.copy(0.2f), selectedLabelColor = LuxuryGold))
                Spacer(Modifier.weight(1f))
                Text("${guests.size} guests", style = MaterialTheme.typography.bodySmall, color = CoolGray,
                    modifier = Modifier.align(Alignment.CenterVertically))
            }

            if (guests.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.PersonOff, null, tint = MediumCharcoal, modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(16.dp))
                        Text("No guests found", color = CoolGray, style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(guests) { guest ->
                        GuestCard(guest, dateFormat) { onGuestClick(guest.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestCard(guest: GuestEntity, dateFormat: SimpleDateFormat, onClick: () -> Unit) {
    val payColor = when (guest.paymentStatus) {
        PaymentStatus.PAID -> LuxuryGreen; PaymentStatus.PENDING -> LuxuryRed
        PaymentStatus.PARTIAL -> LuxuryOrange; PaymentStatus.REFUNDED -> LuxuryBlue
    }
    LuxuryCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(guest.fullName.ifEmpty { "Unknown" }, style = MaterialTheme.typography.titleMedium,
                    color = OffWhite, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("🏠 ${guest.roomNumber}", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                    Text("📱 ${guest.mobileNumber}", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                }
                Spacer(Modifier.height(4.dp))
                Text("Check-in: ${dateFormat.format(Date(guest.checkInDateTime))}",
                    style = MaterialTheme.typography.bodySmall, color = SubtleGray)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("₹${guest.totalAmount.toInt()}", style = MaterialTheme.typography.titleSmall,
                    color = LuxuryGold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = payColor.copy(alpha = 0.15f)
                ) {
                    Text(guest.paymentStatus.name, color = payColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
    }
}
