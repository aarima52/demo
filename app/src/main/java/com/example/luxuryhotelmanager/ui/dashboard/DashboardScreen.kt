package com.example.luxuryhotelmanager.ui.dashboard

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.R
import com.example.luxuryhotelmanager.backup.BackupManager
import com.example.luxuryhotelmanager.data.entity.UserRole
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    staffName: String,
    userRole: UserRole = UserRole.ADMIN,
    onNewGuest: () -> Unit,
    onViewGuests: () -> Unit,
    onSearch: (String) -> Unit,
    onViewAdvanceBookings: () -> Unit,
    onViewRooms: () -> Unit,
    onViewScanner: () -> Unit,
    onViewCheckIns: () -> Unit,
    onViewCheckOuts: () -> Unit,
    onViewActiveGuests: () -> Unit,
    onViewPendingPayments: () -> Unit,
    onViewOtaBookings: () -> Unit = {},
    onSettings: () -> Unit,
    onRoomSetup: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = DarkCharcoal,
            titleContentColor = OffWhite,
            textContentColor = CoolGray,
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = LuxuryGold) },
            title = { Text("Sign Out") },
            text = { Text("Are you sure you want to sign out?") },
            confirmButton = {
                Button(
                    onClick = { showLogoutDialog = false; onLogout() },
                    colors = ButtonDefaults.buttonColors(containerColor = LuxuryRed)
                ) { Text("Sign Out") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLogoutDialog = false },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                ) { Text("Cancel") }
            }
        )
    }

    if (showExportDialog) {
        ExportDateRangeDialog(
            context = context,
            onDismiss = { showExportDialog = false },
            onExport = { startMs, endMs ->
                showExportDialog = false
                scope.launch {
                    val file = viewModel.exportGuestsByDateRange(context, startMs, endMs)
                    if (file != null) {
                        snackbarHostState.showSnackbar("Exported: ${file.name}")
                    } else {
                        snackbarHostState.showSnackbar("Export failed or no guests in range")
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.luxinn_logo),
                            contentDescription = stringResource(id = R.string.dashboard_logo_description),
                            modifier = Modifier.size(36.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Luxinn", style = MaterialTheme.typography.titleLarge, color = LuxuryGold)
                            Text("Welcome, $staffName", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                        }
                    }
                },
                actions = {
                    // Settings icon (navigates to Change Password)
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, "Settings", tint = CoolGray)
                    }
                    TextButton(
                        onClick = { showLogoutDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = LuxuryRed)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, "Sign Out", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sign Out", style = MaterialTheme.typography.labelMedium)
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
                .verticalScroll(rememberScrollState())
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ── Search Bar ─────────────────────────────────────────────────────
            var dashboardSearch by remember { mutableStateOf("") }
            StaggeredEntrance(index = 0) {
                LuxuryTextField(
                    value = dashboardSearch,
                    onValueChange = { dashboardSearch = it },
                    label = "Search guests by name, phone, or ID...",
                    leadingIcon = Icons.Default.Search,
                    trailingIcon = {
                        if (dashboardSearch.isNotEmpty()) {
                            IconButton(onClick = { onSearch(dashboardSearch) }) {
                                Icon(Icons.Default.ArrowForward, contentDescription = "Search", tint = LuxuryGold)
                            }
                        }
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Search
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onSearch = { onSearch(dashboardSearch) }
                    )
                )
            }

            // ── Quick Actions ──────────────────────────────────────────────────
            StaggeredEntrance(index = 1) {
                Text("Quick Actions", style = MaterialTheme.typography.titleMedium, color = OffWhite, fontWeight = FontWeight.SemiBold)
            }
            StaggeredEntrance(index = 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoldGradientButton("➕ New Guest", onNewGuest, Modifier.weight(1f), icon = Icons.Default.PersonAdd)
                    GoldGradientButton("👥 All Guests", onViewGuests, Modifier.weight(1f), icon = Icons.Default.People)
                }
            }
            StaggeredEntrance(index = 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoldGradientButton("🏨 Rooms", onViewRooms, Modifier.weight(1f), icon = Icons.Default.MeetingRoom)
                    GoldGradientButton("📷 Scan ID", onViewScanner, Modifier.weight(1f), icon = Icons.Default.CameraAlt)
                }
            }
            StaggeredEntrance(index = 4) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoldGradientButton("📅 Advance Bookings", onViewAdvanceBookings, Modifier.weight(1f), icon = Icons.Default.EventAvailable)
                }
            }
            // OTA Bookings — prominent button with platform icons
            StaggeredEntrance(index = 5) {
                OutlinedButton(
                    onClick = onViewOtaBookings,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LuxuryGold.copy(0.5f))
                ) {
                    Icon(Icons.Default.Inbox, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("✈️ OTA Bookings  (MakeMyTrip · Booking.com · Goibibo)", style = MaterialTheme.typography.labelMedium)
                }
            }

            // ── Tools ──────────────────────────────────────────────────────────
            StaggeredEntrance(index = 6) {
                Text("Tools", style = MaterialTheme.typography.titleMedium, color = OffWhite, fontWeight = FontWeight.SemiBold)
            }
            StaggeredEntrance(index = 7) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                    ) {
                        Icon(Icons.Default.TableChart, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Excel", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onRoomSetup() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryBlue)
                    ) {
                        Icon(Icons.Default.Tune, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Room Setup", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            // Backup — only for ADMIN
            if (userRole == UserRole.ADMIN) {
                StaggeredEntrance(index = 8) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val file = BackupManager.backupDatabase(context)
                                if (file != null) {
                                    snackbarHostState.showSnackbar("Backup saved: ${file.name}")
                                } else {
                                    snackbarHostState.showSnackbar("Backup failed")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGreen)
                    ) {
                        Icon(Icons.Default.BackupTable, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup Database", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // ── Today's Overview ───────────────────────────────────────────────
            StaggeredEntrance(index = 9) {
                Text("Today's Overview", style = MaterialTheme.typography.titleMedium, color = OffWhite, fontWeight = FontWeight.SemiBold)
            }
            StaggeredEntrance(index = 10) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClickableStatCard(
                        title = "Check-ins",
                        value = "${state.todayCheckIns}",
                        icon = Icons.Default.Login,
                        modifier = Modifier.weight(1f),
                        color = LuxuryGreen,
                        onClick = onViewCheckIns
                    )
                    ClickableStatCard(
                        title = "Check-outs",
                        value = "${state.todayCheckOuts}",
                        icon = Icons.Default.Logout,
                        modifier = Modifier.weight(1f),
                        color = LuxuryOrange,
                        onClick = onViewCheckOuts
                    )
                }
            }
            StaggeredEntrance(index = 11) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClickableStatCard(
                        title = "Active Guests",
                        value = "${state.activeGuests}",
                        icon = Icons.Default.People,
                        modifier = Modifier.weight(1f),
                        color = LuxuryBlue,
                        onClick = onViewActiveGuests
                    )
                    ClickableStatCard(
                        title = "Pending ₹",
                        value = "${state.pendingPayments}",
                        icon = Icons.Default.Warning,
                        modifier = Modifier.weight(1f),
                        color = LuxuryRed,
                        onClick = onViewPendingPayments
                    )
                }
            }

            // ── Room Status ────────────────────────────────────────────────────
            StaggeredEntrance(index = 12) {
                Text("Room Status", style = MaterialTheme.typography.titleMedium, color = OffWhite, fontWeight = FontWeight.SemiBold)
            }
            StaggeredEntrance(index = 13) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClickableStatCard(
                        title = "Available",
                        value = "${state.availableRooms}",
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f),
                        color = LuxuryGreen,
                        onClick = onViewRooms
                    )
                    ClickableStatCard(
                        title = "Occupied",
                        value = "${state.occupiedRooms}",
                        icon = Icons.Default.Hotel,
                        modifier = Modifier.weight(1f),
                        color = LuxuryOrange,
                        onClick = onViewRooms
                    )
                }
            }

            // Occupancy bar
            StaggeredEntrance(index = 14) {
                LuxuryCard {
                    Text("Occupancy Rate", style = MaterialTheme.typography.titleSmall, color = CoolGray)
                    Spacer(Modifier.height(8.dp))
                    val animatedRate by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = state.occupancyRate,
                        animationSpec = androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        label = "occupancy"
                    )
                    LinearProgressIndicator(
                        progress = { animatedRate },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)),
                        color = LuxuryGold,
                        trackColor = MediumCharcoal
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${(state.occupancyRate * 100).toInt()}% of ${state.totalRooms} rooms",
                        style = MaterialTheme.typography.bodySmall, color = CoolGray
                    )
                }
            }

            // ── Revenue ────────────────────────────────────────────────────────
            StaggeredEntrance(index = 15) {
                Text("Revenue", style = MaterialTheme.typography.titleMedium, color = OffWhite, fontWeight = FontWeight.SemiBold)
            }
            StaggeredEntrance(index = 16) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Today", currencyFormat.format(state.todayRevenue), Icons.Default.CurrencyRupee, Modifier.weight(1f))
                    StatCard("Monthly", currencyFormat.format(state.monthlyRevenue), Icons.Default.TrendingUp, Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ExportDateRangeDialog(
    context: Context,
    onDismiss: () -> Unit,
    onExport: (startMs: Long, endMs: Long) -> Unit
) {
    var startDateMs by remember { mutableLongStateOf(System.currentTimeMillis() - 7 * 86400000L) }
    var endDateMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val dateFormat = remember { java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCharcoal,
        icon = { Icon(Icons.Default.TableChart, null, tint = LuxuryGold) },
        title = { Text("Export Excel", color = OffWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Select date range for guest export.", color = CoolGray, style = MaterialTheme.typography.bodySmall)

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = startDateMs }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val c = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }
                                startDateMs = c.timeInMillis
                            },
                            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                ) {
                    Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("From: ${dateFormat.format(Date(startDateMs))}")
                }

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = endDateMs }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val c = Calendar.getInstance().apply { set(y, m, d, 23, 59, 59) }
                                endDateMs = c.timeInMillis
                            },
                            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryGold)
                ) {
                    Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("To: ${dateFormat.format(Date(endDateMs))}")
                }
            }
        },
        confirmButton = {
            GoldGradientButton(
                "Export",
                onClick = { onExport(startDateMs, endDateMs) },
                icon = Icons.Default.FileDownload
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

/** Stat card with tap action */
@Composable
fun ClickableStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = LuxuryGold,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.pressableScale { onClick() },
        colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
        elevation = CardDefaults.cardElevation(8.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    ) {
        Box(
            Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            color.copy(alpha = 0.08f),
                            DarkCharcoal,
                            DarkCharcoal
                        )
                    )
                )
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0.08f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) { Icon(icon, null, tint = color, modifier = Modifier.size(16.dp)) }
                    Spacer(Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.bodySmall, color = CoolGray)
                }
                Text(value, style = MaterialTheme.typography.headlineSmall, color = OffWhite, fontWeight = FontWeight.Bold)
                Text("Tap to view →", style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.7f))
            }
        }
    }
}
