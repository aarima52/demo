package com.example.luxuryhotelmanager.ui.rooms

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.data.entity.RoomEntity
import com.example.luxuryhotelmanager.data.entity.RoomStatus
import com.example.luxuryhotelmanager.data.entity.RoomType
import com.example.luxuryhotelmanager.data.repository.RoomRepository
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomSetupScreen(
    roomRepository: RoomRepository,
    onBack: () -> Unit
) {
    val rooms by roomRepository.getAllRooms().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var roomToEdit by remember { mutableStateOf<RoomEntity?>(null) }
    var roomToDelete by remember { mutableStateOf<RoomEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Add/Edit dialog
    if (showAddDialog || roomToEdit != null) {
        RoomEditDialog(
            room = roomToEdit,
            onDismiss = { showAddDialog = false; roomToEdit = null },
            onConfirm = { roomNumber, type, floor, basePrice ->
                scope.launch {
                    try {
                        // Duplicate room number guard
                        val isDuplicate = rooms.any { existingRoom ->
                            existingRoom.roomNumber.trim().equals(roomNumber.trim(), ignoreCase = true) &&
                            existingRoom.id != (roomToEdit?.id ?: -1L)
                        }
                        if (isDuplicate) {
                            snackbarHostState.showSnackbar("Room number \"${roomNumber}\" already exists")
                        } else if (roomToEdit != null) {
                            roomRepository.updateRoom(
                                roomToEdit!!.copy(
                                    roomNumber = roomNumber,
                                    roomType = type,
                                    floor = floor,
                                    basePrice = basePrice
                                )
                            )
                            snackbarHostState.showSnackbar("Room updated")
                        } else {
                            roomRepository.insertRoom(
                                RoomEntity(
                                    roomNumber = roomNumber,
                                    roomType = type,
                                    floor = floor,
                                    basePrice = basePrice
                                )
                            )
                            snackbarHostState.showSnackbar("Room added")
                        }
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar("Error: ${e.message}")
                    }
                }
                showAddDialog = false
                roomToEdit = null
            }
        )
    }

    // Delete dialog
    roomToDelete?.let { room ->
        AlertDialog(
            onDismissRequest = { roomToDelete = null },
            containerColor = DarkCharcoal,
            icon = { Icon(Icons.Default.DeleteForever, null, tint = LuxuryRed) },
            title = { Text("Delete Room", color = OffWhite) },
            text = {
                if (room.status == RoomStatus.OCCUPIED) {
                    Text("Cannot delete an occupied room. Check out the guest first.", color = LuxuryOrange)
                } else {
                    Text("Delete room ${room.roomNumber}? This cannot be undone.", color = CoolGray)
                }
            },
            confirmButton = {
                if (room.status != RoomStatus.OCCUPIED) {
                    Button(
                        onClick = {
                            scope.launch {
                                roomRepository.deleteRoom(room)
                                snackbarHostState.showSnackbar("Room ${room.roomNumber} deleted")
                            }
                            roomToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LuxuryRed)
                    ) { Text("Delete") }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { roomToDelete = null },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)
                ) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Room Setup", color = OffWhite) },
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
                onClick = { showAddDialog = true },
                containerColor = LuxuryGold,
                contentColor = RichBlack
            ) {
                Icon(Icons.Default.Add, "Add Room")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
        ) {
            Text(
                "${rooms.size} rooms configured",
                style = MaterialTheme.typography.bodySmall,
                color = CoolGray,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rooms) { room ->
                    RoomSetupCard(
                        room = room,
                        onEdit = { roomToEdit = room },
                        onDelete = { roomToDelete = room }
                    )
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun RoomSetupCard(room: RoomEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    val statusColor = when (room.status) {
        RoomStatus.AVAILABLE -> LuxuryGreen
        RoomStatus.OCCUPIED -> LuxuryRed
        RoomStatus.RESERVED -> LuxuryOrange
        RoomStatus.MAINTENANCE -> LuxuryPurple
        RoomStatus.CHECKOUT_PENDING -> LuxuryBlue
    }
    LuxuryCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Room ${room.roomNumber}",
                        color = OffWhite,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(color = statusColor.copy(0.15f), shape = MaterialTheme.shapes.small) {
                        Text(
                            room.status.name.replace("_", " "),
                            color = statusColor,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    "${room.roomType.name} • Floor ${room.floor} • Rs.${room.basePrice.toInt()}/night",
                    color = CoolGray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, "Edit", tint = LuxuryGold)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, "Delete", tint = LuxuryRed)
                }
            }
        }
    }
}

@Composable
private fun RoomEditDialog(
    room: RoomEntity?,
    onDismiss: () -> Unit,
    onConfirm: (roomNumber: String, type: RoomType, floor: Int, basePrice: Double) -> Unit
) {
    var roomNumber by remember { mutableStateOf(room?.roomNumber ?: "") }
    var floorStr by remember { mutableStateOf(room?.floor?.toString() ?: "1") }
    var basePriceStr by remember { mutableStateOf(room?.basePrice?.toInt()?.toString() ?: "") }
    var selectedType by remember { mutableStateOf(room?.roomType ?: RoomType.STANDARD) }
    var typeDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCharcoal,
        icon = { Icon(Icons.Default.MeetingRoom, null, tint = LuxuryGold) },
        title = { Text(if (room != null) "Edit Room" else "Add New Room", color = OffWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryTextField(
                    roomNumber, { roomNumber = it }, "Room Number",
                    leadingIcon = Icons.Default.Numbers
                )
                // Type dropdown
                Box {
                    OutlinedButton(
                        onClick = { typeDropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                    ) {
                        Text("Type: ${selectedType.name}")
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = typeDropdownExpanded,
                        onDismissRequest = { typeDropdownExpanded = false },
                        containerColor = DarkCharcoal
                    ) {
                        RoomType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.name, color = OffWhite) },
                                onClick = { selectedType = type; typeDropdownExpanded = false }
                            )
                        }
                    }
                }
                LuxuryTextField(
                    floorStr, { floorStr = it }, "Floor Number",
                    leadingIcon = Icons.Default.Layers,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                LuxuryTextField(
                    basePriceStr, { basePriceStr = it }, "Base Price (Rs.)",
                    leadingIcon = Icons.Default.CurrencyRupee,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            GoldGradientButton(
                if (room != null) "Update Room" else "Add Room",
                onClick = {
                    val floor = floorStr.toIntOrNull() ?: 1
                    val price = basePriceStr.toDoubleOrNull() ?: 0.0
                    if (roomNumber.isNotBlank()) {
                        onConfirm(roomNumber, selectedType, floor, price)
                    }
                },
                enabled = roomNumber.isNotBlank()
            )
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)
            ) { Text("Cancel") }
        }
    )
}
