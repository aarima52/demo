package com.example.luxuryhotelmanager.ui.settings

import android.content.pm.PackageManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.luxuryhotelmanager.backup.BackupManager
import com.example.luxuryhotelmanager.data.entity.UserRole
import com.example.luxuryhotelmanager.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    staffName: String,
    userRole: UserRole,
    onBack: () -> Unit,
    onChangePassword: () -> Unit,
    onStaffManagement: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var isBackingUp by remember { mutableStateOf(false) }

    // App version
    val appVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (e: PackageManager.NameNotFoundException) { "1.0" }
    }

    // Logout confirmation dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = DarkCharcoal,
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = LuxuryRed) },
            title = { Text("Sign Out", color = OffWhite) },
            text = { Text("Are you sure you want to sign out?", color = CoolGray) },
            confirmButton = {
                Button(
                    onClick = { showLogoutDialog = false; onLogout() },
                    colors = ButtonDefaults.buttonColors(containerColor = LuxuryRed)
                ) { Text("Sign Out") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLogoutDialog = false },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)
                ) { Text("Cancel") }
            }
        )
    }

    // Restore picker dialog
    if (showRestoreDialog) {
        val backups = remember { BackupManager.listBackups(context) }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = DarkCharcoal,
            icon = { Icon(Icons.Default.SettingsBackupRestore, null, tint = LuxuryBlue) },
            title = { Text("Restore Database", color = OffWhite) },
            text = {
                if (backups.isEmpty()) {
                    Text("No backups found.", color = CoolGray)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Select a backup to restore. The app will need to restart.",
                            color = CoolGray,
                            style = MaterialTheme.typography.bodySmall
                        )
                        backups.take(5).forEach { file ->
                            OutlinedButton(
                                onClick = {
                                    showRestoreDialog = false
                                    scope.launch {
                                        val ok = BackupManager.restoreDatabase(context, file)
                                        snackbarHostState.showSnackbar(
                                            if (ok) "Restore successful! Please restart the app."
                                            else "Restore failed."
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryBlue)
                            ) {
                                Icon(Icons.Default.Folder, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    file.name.removePrefix("backup_").removeSuffix(".db"),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(
                    onClick = { showRestoreDialog = false },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoolGray)
                ) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Settings",
                        color = OffWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = LuxuryGold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = RichBlack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            // ── Profile Card ──────────────────────────────────────────────────────
            ProfileCard(staffName = staffName, userRole = userRole)

            // ── Account Section ───────────────────────────────────────────────────
            SettingsSection(title = "Account") {
                SettingsItem(
                    icon = Icons.Default.Lock,
                    iconTint = LuxuryGold,
                    title = "Change Password",
                    subtitle = "Update your login password",
                    onClick = onChangePassword
                )
            }

            // ── Staff Section (Admin only) ─────────────────────────────────────────
            if (userRole == UserRole.ADMIN) {
                SettingsSection(title = "Staff Management") {
                    SettingsItem(
                        icon = Icons.Default.Group,
                        iconTint = LuxuryBlue,
                        title = "Manage Staff",
                        subtitle = "Add, view or remove staff accounts",
                        onClick = onStaffManagement
                    )
                }
            }

            // ── Data & Backup Section (Admin only) ────────────────────────────────
            if (userRole == UserRole.ADMIN) {
                SettingsSection(title = "Data & Backup") {
                    SettingsItem(
                        icon = Icons.Default.BackupTable,
                        iconTint = LuxuryGreen,
                        title = "Backup Database",
                        subtitle = "Save a copy of all hotel data",
                        trailingContent = {
                            if (isBackingUp) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = LuxuryGreen
                                )
                            }
                        },
                        onClick = {
                            if (!isBackingUp) {
                                isBackingUp = true
                                scope.launch {
                                    val file = BackupManager.backupDatabase(context)
                                    isBackingUp = false
                                    snackbarHostState.showSnackbar(
                                        if (file != null) "✅ Backup saved: ${file.name}"
                                        else "❌ Backup failed"
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = LightCharcoal.copy(alpha = 0.5f)
                    )
                    SettingsItem(
                        icon = Icons.Default.SettingsBackupRestore,
                        iconTint = LuxuryBlue,
                        title = "Restore from Backup",
                        subtitle = "Load data from a previous backup",
                        onClick = { showRestoreDialog = true }
                    )
                }
            }

            // ── App Info Section ──────────────────────────────────────────────────
            SettingsSection(title = "App Info") {
                SettingsItem(
                    icon = Icons.Default.Info,
                    iconTint = LuxuryGoldMuted,
                    title = "Version",
                    subtitle = "Luxinn Hotel Manager v$appVersion",
                    showArrow = false
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = LightCharcoal.copy(alpha = 0.5f)
                )
                SettingsItem(
                    icon = Icons.Default.Business,
                    iconTint = LuxuryGoldMuted,
                    title = "App",
                    subtitle = "Luxinn · Premium Hotel Management",
                    showArrow = false
                )
            }

            // ── Sign Out ──────────────────────────────────────────────────────────
            SettingsSection(title = "Session") {
                SettingsItem(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    iconTint = LuxuryRed,
                    title = "Sign Out",
                    subtitle = "Log out of your account",
                    titleColor = LuxuryRed,
                    showArrow = false,
                    onClick = { showLogoutDialog = true }
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

// ── Profile Header Card ───────────────────────────────────────────────────────
@Composable
private fun ProfileCard(staffName: String, userRole: UserRole) {
    val roleColor = if (userRole == UserRole.ADMIN) LuxuryGold else LuxuryBlue
    val roleLabel = if (userRole == UserRole.ADMIN) "Administrator" else "Receptionist"
    val roleIcon = if (userRole == UserRole.ADMIN) Icons.Default.AdminPanelSettings else Icons.Default.Person

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            roleColor.copy(alpha = 0.12f),
                            DarkCharcoal,
                            roleColor.copy(alpha = 0.05f)
                        )
                    ),
                    RoundedCornerShape(20.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Avatar circle
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(roleColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = roleIcon,
                        contentDescription = null,
                        tint = roleColor,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Column {
                    Text(
                        text = staffName,
                        style = MaterialTheme.typography.titleLarge,
                        color = OffWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = roleColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = roleIcon,
                                contentDescription = null,
                                tint = roleColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = roleLabel,
                                color = roleColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Settings Section Container ────────────────────────────────────────────────
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
            color = LuxuryGoldMuted,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(content = content)
        }
    }
}

// ── Single Settings Row ───────────────────────────────────────────────────────
@Composable
private fun SettingsItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    titleColor: Color = OffWhite,
    showArrow: Boolean = true,
    trailingContent: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val interactionModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = interactionModifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Icon badge
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }

        // Text block
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = titleColor,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CoolGray
            )
        }

        // Trailing
        if (trailingContent != null) {
            trailingContent()
        } else if (showArrow && onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = SubtleGray,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
