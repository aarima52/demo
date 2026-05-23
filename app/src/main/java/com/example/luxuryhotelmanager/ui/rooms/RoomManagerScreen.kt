package com.example.luxuryhotelmanager.ui.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.data.entity.RoomEntity
import com.example.luxuryhotelmanager.data.entity.RoomStatus
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.data.repository.RoomRepository
import com.example.luxuryhotelmanager.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomManagerScreen(
    roomRepository: RoomRepository,
    guestRepository: GuestRepository,
    onBack: () -> Unit,
    onRoomSetup: (() -> Unit)? = null
) {
    val rooms by roomRepository.getAllRooms().collectAsState(initial = emptyList())
    var filterStatus by remember { mutableStateOf<RoomStatus?>(null) }
    val filteredRooms = if (filterStatus != null) rooms.filter { it.status == filterStatus } else rooms
    var selectedRoom by remember { mutableStateOf<RoomEntity?>(null) }
    val scope = rememberCoroutineScope()

    // Room action dialog
    selectedRoom?.let { room ->
        RoomActionDialog(
            room = room,
            guestRepository = guestRepository,
            onCheckOut = {
                scope.launch {
                    // Find active guest in this room and check them out
                    guestRepository.getGuestsByRoom(room.roomNumber)
                        .firstOrNull { !it.isCheckedOut }
                        ?.let { guest ->
                            guestRepository.updateGuest(
                                guest.copy(
                                    isCheckedOut = true,
                                    checkOutDateTime = System.currentTimeMillis(),
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                    roomRepository.updateRoom(room.copy(status = RoomStatus.AVAILABLE, currentGuestId = null))
                    selectedRoom = null
                }
            },
            onSetMaintenance = {
                scope.launch {
                    roomRepository.updateRoom(room.copy(status = RoomStatus.MAINTENANCE))
                    selectedRoom = null
                }
            },
            onMarkAvailable = {
                scope.launch {
                    roomRepository.updateRoom(room.copy(status = RoomStatus.AVAILABLE, currentGuestId = null))
                    selectedRoom = null
                }
            },
            onDismiss = { selectedRoom = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Room Manager", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
        ) {
            // Summary row
            val available = rooms.count { it.status == RoomStatus.AVAILABLE }
            val occupied = rooms.count { it.status == RoomStatus.OCCUPIED }
            val maintenance = rooms.count { it.status == RoomStatus.MAINTENANCE }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryChip("Free: $available", LuxuryGreen, Modifier.weight(1f))
                SummaryChip("Busy: $occupied", LuxuryRed, Modifier.weight(1f))
                SummaryChip("Maint: $maintenance", LuxuryOrange, Modifier.weight(1f))
            }

            // Configure Rooms button
            if (onRoomSetup != null) {
                OutlinedButton(
                    onClick = onRoomSetup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                ) {
                    Icon(Icons.Default.Tune, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Configure Rooms (Add / Edit / Delete)", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Filter chips
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    filterStatus == null, { filterStatus = null },
                    label = { Text("All (${rooms.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LuxuryGold.copy(0.2f),
                        selectedLabelColor = LuxuryGold
                    )
                )
                FilterChip(
                    filterStatus == RoomStatus.AVAILABLE, { filterStatus = RoomStatus.AVAILABLE },
                    label = { Text("Free") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LuxuryGreen.copy(0.2f),
                        selectedLabelColor = LuxuryGreen
                    )
                )
                FilterChip(
                    filterStatus == RoomStatus.OCCUPIED, { filterStatus = RoomStatus.OCCUPIED },
                    label = { Text("Busy") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LuxuryRed.copy(0.2f),
                        selectedLabelColor = LuxuryRed
                    )
                )
                FilterChip(
                    filterStatus == RoomStatus.MAINTENANCE, { filterStatus = RoomStatus.MAINTENANCE },
                    label = { Text("Maint") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LuxuryOrange.copy(0.2f),
                        selectedLabelColor = LuxuryOrange
                    )
                )
            }

            Text(
                "Tap a room to manage it",
                style = MaterialTheme.typography.bodySmall,
                color = SubtleGray,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredRooms) { room -> RoomTile(room, onClick = { selectedRoom = room }) }
            }
        }
    }
}

@Composable
private fun SummaryChip(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, color = color.copy(0.15f), shape = MaterialTheme.shapes.small) {
        Text(
            text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RoomTile(room: RoomEntity, onClick: () -> Unit) {
    val statusColor = when (room.status) {
        RoomStatus.AVAILABLE -> LuxuryGreen
        RoomStatus.OCCUPIED -> LuxuryRed
        RoomStatus.RESERVED -> LuxuryOrange
        RoomStatus.MAINTENANCE -> LuxuryPurple
        RoomStatus.CHECKOUT_PENDING -> LuxuryBlue
    }
    val statusIcon = when (room.status) {
        RoomStatus.AVAILABLE -> Icons.Default.CheckCircle
        RoomStatus.OCCUPIED -> Icons.Default.Person
        RoomStatus.RESERVED -> Icons.Default.EventBusy
        RoomStatus.MAINTENANCE -> Icons.Default.Build
        RoomStatus.CHECKOUT_PENDING -> Icons.Default.AccessTime
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(statusIcon, null, tint = statusColor, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                room.roomNumber,
                style = MaterialTheme.typography.titleMedium,
                color = OffWhite,
                fontWeight = FontWeight.Bold
            )
            Text(room.roomType.name, style = MaterialTheme.typography.labelSmall, color = CoolGray)
            Text("Rs.${room.basePrice.toInt()}", style = MaterialTheme.typography.labelSmall, color = LuxuryGold)
            Spacer(Modifier.height(4.dp))
            Surface(shape = MaterialTheme.shapes.small, color = statusColor.copy(0.15f)) {
                Text(
                    room.status.name.replace("_", " "),
                    color = statusColor,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun RoomActionDialog(
    room: RoomEntity,
    guestRepository: GuestRepository,
    onCheckOut: () -> Unit,
    onSetMaintenance: () -> Unit,
    onMarkAvailable: () -> Unit,
    onDismiss: () -> Unit
) {
    val statusColor = when (room.status) {
        RoomStatus.AVAILABLE -> LuxuryGreen
        RoomStatus.OCCUPIED -> LuxuryRed
        RoomStatus.RESERVED -> LuxuryOrange
        RoomStatus.MAINTENANCE -> LuxuryPurple
        RoomStatus.CHECKOUT_PENDING -> LuxuryBlue
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCharcoal,
        icon = { Icon(Icons.Default.MeetingRoom, null, tint = LuxuryGold) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Room ${room.roomNumber}", color = OffWhite, fontWeight = FontWeight.Bold)
                Text(
                    "${room.roomType.name} • Floor ${room.floor}",
                    color = CoolGray,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Surface(color = statusColor.copy(0.15f), shape = MaterialTheme.shapes.small) {
                    Text(
                        room.status.name.replace("_", " "),
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (room.status == RoomStatus.OCCUPIED || room.status == RoomStatus.CHECKOUT_PENDING) {
                    Button(
                        onClick = onCheckOut,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = LuxuryGreen)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = RichBlack)
                        Spacer(Modifier.width(8.dp))
                        Text("Check Out Guest", color = RichBlack)
                    }
                }
                if (room.status != RoomStatus.MAINTENANCE) {
                    OutlinedButton(
                        onClick = onSetMaintenance,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
                    ) {
                        Icon(Icons.Default.Build, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Set Maintenance")
                    }
                }
                if (room.status != RoomStatus.AVAILABLE) {
                    OutlinedButton(
                        onClick = onMarkAvailable,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGreen)
                    ) {
                        Icon(Icons.Default.CheckCircle, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Mark Available")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = CoolGray)
            ) { Text("Cancel") }
        }
    )
}
