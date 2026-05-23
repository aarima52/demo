package com.example.luxuryhotelmanager.ui.auth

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
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.data.entity.UserEntity
import com.example.luxuryhotelmanager.data.entity.UserRole
import com.example.luxuryhotelmanager.data.repository.UserRepository
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffManagementScreen(
    userRepository: UserRepository,
    currentUserId: Long = 0L,
    onBack: () -> Unit
) {
    val users by userRepository.getAllUsers().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var userToDelete by remember { mutableStateOf<UserEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Add user dialog
    if (showAddDialog) {
        AddStaffDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { username, displayName, password, role ->
                scope.launch {
                    try {
                        val existing = userRepository.getUserByUsername(username)
                        if (existing != null) {
                            snackbarHostState.showSnackbar("Username already exists")
                        } else {
                            userRepository.createUser(username, password, displayName, role)
                            snackbarHostState.showSnackbar("Staff member added successfully")
                        }
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar("Error: ${e.message}")
                    }
                }
                showAddDialog = false
            }
        )
    }

    // Delete confirmation dialog
    userToDelete?.let { user ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            containerColor = DarkCharcoal,
            icon = { Icon(Icons.Default.DeleteForever, null, tint = LuxuryRed) },
            title = { Text("Delete Staff Member", color = OffWhite) },
            text = { Text("Remove ${user.displayName} (${user.username})?", color = CoolGray) },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            userRepository.deleteUser(user)
                            snackbarHostState.showSnackbar("Staff member removed")
                        }
                        userToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LuxuryRed)
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { userToDelete = null },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)
                ) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Staff Management", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.PersonAdd, "Add Staff", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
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
                "${users.size} staff members",
                style = MaterialTheme.typography.bodySmall,
                color = CoolGray,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(users) { user ->
                    StaffCard(
                        user = user,
                        isCurrentUser = user.id == currentUserId,
                        onDelete = { userToDelete = user }
                    )
                }
            }
        }
    }
}

@Composable
private fun StaffCard(user: UserEntity, isCurrentUser: Boolean = false, onDelete: () -> Unit) {
    LuxuryCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val roleColor = if (user.role == UserRole.ADMIN) LuxuryGold else LuxuryBlue
                Box(
                    Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (user.role == UserRole.ADMIN) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                        null,
                        tint = roleColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(user.displayName, color = OffWhite, fontWeight = FontWeight.SemiBold)
                    Text("@${user.username}", color = CoolGray, style = MaterialTheme.typography.bodySmall)
                    Surface(color = roleColor.copy(0.15f), shape = MaterialTheme.shapes.small) {
                        Text(
                            user.role.name,
                            color = roleColor,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onDelete,
                enabled = !isCurrentUser
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = if (isCurrentUser) "Cannot delete own account" else "Delete",
                    tint = if (isCurrentUser) SubtleGray else LuxuryRed
                )
            }
            // "You" badge shown next to the current user
            if (isCurrentUser) {
                Surface(
                    color = LuxuryGold.copy(alpha = 0.15f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        "You",
                        color = LuxuryGold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddStaffDialog(
    onDismiss: () -> Unit,
    onConfirm: (username: String, displayName: String, password: String, role: UserRole) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.RECEPTIONIST) }
    var roleDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCharcoal,
        icon = { Icon(Icons.Default.PersonAdd, null, tint = LuxuryGold) },
        title = { Text("Add Staff Member", color = OffWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryTextField(username, { username = it }, "Username")
                LuxuryTextField(displayName, { displayName = it }, "Display Name")
                LuxuryTextField(password, { password = it }, "Password", isPassword = true)
                // Role dropdown
                Box {
                    OutlinedButton(
                        onClick = { roleDropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                    ) {
                        Text("Role: ${selectedRole.name}")
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = roleDropdownExpanded,
                        onDismissRequest = { roleDropdownExpanded = false },
                        containerColor = DarkCharcoal
                    ) {
                        UserRole.entries.forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role.name, color = OffWhite) },
                                onClick = { selectedRole = role; roleDropdownExpanded = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            GoldGradientButton(
                "Add Staff",
                onClick = {
                    if (username.isNotBlank() && displayName.isNotBlank() && password.isNotBlank()) {
                        onConfirm(username, displayName, password, selectedRole)
                    }
                },
                enabled = username.isNotBlank() && displayName.isNotBlank() && password.isNotBlank()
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
