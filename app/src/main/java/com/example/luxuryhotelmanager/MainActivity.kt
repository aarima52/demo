package com.example.luxuryhotelmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luxuryhotelmanager.data.db.HotelDatabase
import com.example.luxuryhotelmanager.data.entity.OtaBookingEntity
import com.example.luxuryhotelmanager.data.entity.UserRole
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.data.repository.OtaBookingRepository
import com.example.luxuryhotelmanager.data.repository.RoomRepository
import com.example.luxuryhotelmanager.data.repository.UserRepository
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.theme.LuxuryHotelManagerTheme
import com.example.luxuryhotelmanager.ui.auth.AuthViewModel
import com.example.luxuryhotelmanager.ui.auth.ChangePasswordScreen
import com.example.luxuryhotelmanager.ui.auth.LoginScreen
import com.example.luxuryhotelmanager.ui.auth.StaffManagementScreen
import com.example.luxuryhotelmanager.ui.dashboard.DashboardScreen
import com.example.luxuryhotelmanager.ui.dashboard.DashboardViewModel
import com.example.luxuryhotelmanager.ui.guest.GuestDetailScreen
import com.example.luxuryhotelmanager.ui.guest.GuestListScreen
import com.example.luxuryhotelmanager.ui.guest.GuestRegistrationScreen
import com.example.luxuryhotelmanager.ui.guest.GuestRegistrationViewModel
import com.example.luxuryhotelmanager.ui.ota.AddOtaBookingScreen
import com.example.luxuryhotelmanager.ui.ota.OtaInboxScreen
import com.example.luxuryhotelmanager.ui.rooms.RoomManagerScreen
import com.example.luxuryhotelmanager.ui.rooms.RoomSetupScreen
import com.example.luxuryhotelmanager.ui.scanner.DualScannerScreen
import com.example.luxuryhotelmanager.ui.settings.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database     = HotelDatabase.getDatabase(this)
        val guestRepo    = GuestRepository(database.guestDao())
        val roomRepo     = RoomRepository(database.roomDao())
        val userRepo     = UserRepository(database.userDao())
        val otaRepo      = OtaBookingRepository(database.otaBookingDao())
        val advanceRepo  = com.example.luxuryhotelmanager.data.repository.AdvanceBookingRepository(database.advanceBookingDao())

        setContent {
            LuxuryHotelManagerTheme {
                val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory(userRepo))
                val authState by authViewModel.state.collectAsState()

                if (!authState.isLoggedIn) {
                    LoginScreen(authViewModel)
                } else {
                    MainNavigation(
                        guestRepo    = guestRepo,
                        roomRepo     = roomRepo,
                        otaRepo      = otaRepo,
                        advanceRepo  = advanceRepo,
                        userRepo     = userRepo,
                        authViewModel = authViewModel,
                        staffName    = authState.currentUser?.displayName ?: "Staff",
                        userRole     = authState.currentUser?.role ?: UserRole.RECEPTIONIST,
                        onLogout     = { authViewModel.logout() }
                    )
                }
            }
        }
    }
}

// ── Screen enum ───────────────────────────────────────────────────────────────
enum class Screen {
    DASHBOARD,
    GUEST_REGISTRATION,
    SCANNER,
    GUEST_LIST,
    ROOM_MANAGER,
    GUEST_DETAIL,
    OTA_INBOX,
    ADD_OTA_BOOKING,
    SETTINGS,
    CHANGE_PASSWORD,
    STAFF_MANAGEMENT,
    ROOM_SETUP,
    ADVANCE_BOOKINGS,
    ADD_ADVANCE_BOOKING
}

enum class NavDirection { FORWARD, BACKWARD }

// ── Main navigation ───────────────────────────────────────────────────────────
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MainNavigation(
    guestRepo: GuestRepository,
    roomRepo: RoomRepository,
    otaRepo: OtaBookingRepository,
    advanceRepo: com.example.luxuryhotelmanager.data.repository.AdvanceBookingRepository,
    userRepo: UserRepository,
    authViewModel: AuthViewModel,
    staffName: String,
    userRole: UserRole,
    onLogout: () -> Unit
) {
    val authState        by authViewModel.state.collectAsState()
    val backStack        = remember { mutableStateListOf(Screen.DASHBOARD) }
    var navDirection     by remember { mutableStateOf(NavDirection.FORWARD) }
    var scannedData      by remember { mutableStateOf<ExtractedIdData?>(null) }
    var scannedIdFrontPath by remember { mutableStateOf("") }
    var scannedIdBackPath  by remember { mutableStateOf("") }
    var registrationKey  by remember { mutableIntStateOf(0) }
    var selectedGuestId  by remember { mutableLongStateOf(0L) }
    var fromScannerFlow  by remember { mutableStateOf(false) }   // true = scan → registration → detail
    var guestDetailFromScan by remember { mutableStateOf(false) } // used only for next GuestDetail open
    // OTA booking that triggered a check-in (pre-fill registration)
    var otaBookingToCheckIn by remember { mutableStateOf<OtaBookingEntity?>(null) }
    // Returning guest identified from document scan
    var returningGuestForPrefill by remember { mutableStateOf<com.example.luxuryhotelmanager.data.entity.GuestEntity?>(null) }
    // Pass search query from dashboard to guest list
    var initialSearchQuery by remember { mutableStateOf("") }

    val currentScreen = backStack.lastOrNull() ?: Screen.DASHBOARD

    fun navigateTo(screen: Screen) {
        if (backStack.lastOrNull() != screen) {
            navDirection = NavDirection.FORWARD
            backStack.add(screen)
        }
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            navDirection = NavDirection.BACKWARD
            backStack.removeLastOrNull()
        }
    }

    BackHandler(enabled = backStack.size > 1) { navigateBack() }

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            if (navDirection == NavDirection.FORWARD) {
                (slideInHorizontally(
                    animationSpec = tween(360, easing = FastOutSlowInEasing)
                ) { fullWidth -> (fullWidth * 0.85f).toInt() } +
                 fadeIn(tween(380, easing = FastOutSlowInEasing)) +
                 scaleIn(initialScale = 0.96f, animationSpec = tween(380, easing = FastOutSlowInEasing))
                ).togetherWith(
                    slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { fullWidth -> -fullWidth / 4 } +
                    fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.98f, animationSpec = tween(360, easing = FastOutSlowInEasing))
                )
            } else {
                (slideInHorizontally(
                    animationSpec = tween(360, easing = FastOutSlowInEasing)
                ) { fullWidth -> -(fullWidth * 0.85f).toInt() } +
                 fadeIn(tween(380, easing = FastOutSlowInEasing)) +
                 scaleIn(initialScale = 0.96f, animationSpec = tween(380, easing = FastOutSlowInEasing))
                ).togetherWith(
                    slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { fullWidth -> fullWidth / 4 } +
                    fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.98f, animationSpec = tween(360, easing = FastOutSlowInEasing))
                )
            }
        },
        label = "screen_transition"
    ) { screen ->
        when (screen) {

            // ── Dashboard ─────────────────────────────────────────────────
            Screen.DASHBOARD -> {
                val dashViewModel: DashboardViewModel = viewModel(
                    factory = DashboardViewModel.Factory(guestRepo, roomRepo)
                )
                DashboardScreen(
                    viewModel            = dashViewModel,
                    staffName            = staffName,
                    userRole             = userRole,
                    onNewGuest           = {
                        registrationKey++
                        scannedData = null
                        otaBookingToCheckIn = null
                        scannedIdFrontPath = ""
                        scannedIdBackPath  = ""
                        navigateTo(Screen.GUEST_REGISTRATION)
                    },
                    onViewGuests         = { navigateTo(Screen.GUEST_LIST) },
                    onSearch             = { query -> 
                        initialSearchQuery = query
                        navigateTo(Screen.GUEST_LIST) 
                    },
                    onViewAdvanceBookings = { navigateTo(Screen.ADVANCE_BOOKINGS) },
                    onViewRooms          = { navigateTo(Screen.ROOM_MANAGER) },
                    onViewScanner        = { navigateTo(Screen.SCANNER) },
                    onViewCheckIns       = { navigateTo(Screen.GUEST_LIST) },
                    onViewCheckOuts      = { navigateTo(Screen.GUEST_LIST) },
                    onViewActiveGuests   = { navigateTo(Screen.GUEST_LIST) },
                    onViewPendingPayments = { navigateTo(Screen.GUEST_LIST) },
                    onViewOtaBookings    = { navigateTo(Screen.OTA_INBOX) },
                    onSettings           = { navigateTo(Screen.SETTINGS) },
                    onRoomSetup          = { navigateTo(Screen.ROOM_SETUP) },
                    onLogout             = onLogout
                )
            }

            // ── Guest Registration ────────────────────────────────────────
            Screen.GUEST_REGISTRATION -> {
                key(registrationKey) {
                    val regViewModel: GuestRegistrationViewModel = viewModel(
                        factory = GuestRegistrationViewModel.Factory(guestRepo, roomRepo),
                        key     = "reg_$registrationKey"
                    )
                    LaunchedEffect(scannedData, otaBookingToCheckIn, returningGuestForPrefill) {
                        scannedData?.let { data ->
                            if (returningGuestForPrefill != null) {
                                // Returning guest: merge historical + fresh OCR data
                                regViewModel.applyReturningGuest(returningGuestForPrefill!!, data)
                            } else {
                                regViewModel.applyScannedData(data)
                            }
                            regViewModel.updateField {
                                copy(
                                    idFrontImagePath = scannedIdFrontPath,
                                    idBackImagePath  = scannedIdBackPath,
                                    staffName        = staffName
                                )
                            }
                            scannedData = null
                            returningGuestForPrefill = null
                        }
                        otaBookingToCheckIn?.let { ota ->
                            regViewModel.applyOtaBooking(ota)
                            regViewModel.updateField { copy(staffName = staffName) }
                            otaBookingToCheckIn = null
                        }
                    }
                    GuestRegistrationScreen(
                        viewModel = regViewModel,
                        onScanId  = { navigateTo(Screen.SCANNER) },
                        onGuestSaved = { guestId ->
                            // Navigate to GuestDetail with scan-origin flag
                            selectedGuestId = guestId
                            guestDetailFromScan = fromScannerFlow
                            fromScannerFlow = false
                            navDirection = NavDirection.FORWARD
                            backStack.add(Screen.GUEST_DETAIL)
                        },
                        onBack    = { navigateBack() }
                    )
                }
            }

            // ── ID Scanner ────────────────────────────────────────────────
            Screen.SCANNER -> {
                DualScannerScreen(
                    guestRepository = guestRepo,
                    onDataExtracted = { data, frontPath, backPath, returningGuest ->
                        scannedData             = data
                        scannedIdFrontPath      = frontPath
                        scannedIdBackPath       = backPath
                        returningGuestForPrefill = returningGuest
                        fromScannerFlow          = true          // mark: next save → show scan banner
                        registrationKey++
                        navDirection = NavDirection.BACKWARD
                        backStack.removeLastOrNull()
                        navDirection = NavDirection.FORWARD
                        backStack.add(Screen.GUEST_REGISTRATION)
                    },
                    onBack = { navigateBack() }
                )
            }

            // ── Guest List ────────────────────────────────────────────────
            Screen.GUEST_LIST -> {
                GuestListScreen(
                    guestRepository = guestRepo,
                    initialSearchQuery = initialSearchQuery,
                    onBack          = { 
                        initialSearchQuery = ""
                        navigateBack() 
                    },
                    onGuestClick    = { guestId ->
                        selectedGuestId = guestId
                        guestDetailFromScan = false
                        fromScannerFlow = false
                        initialSearchQuery = ""
                        navigateTo(Screen.GUEST_DETAIL)
                    }
                )
            }

            // ── Room Manager ──────────────────────────────────────────────
            Screen.ROOM_MANAGER -> {
                RoomManagerScreen(
                    roomRepository  = roomRepo,
                    guestRepository = guestRepo,
                    onBack          = { navigateBack() },
                    onRoomSetup     = { navigateTo(Screen.ROOM_SETUP) }
                )
            }

            // ── Guest Detail ──────────────────────────────────────────────
            Screen.GUEST_DETAIL -> {
                GuestDetailScreen(
                    guestId         = selectedGuestId,
                    guestRepository = guestRepo,
                    roomRepository  = roomRepo,
                    userRole        = userRole,
                    fromScan        = guestDetailFromScan,
                    onBack          = {
                        guestDetailFromScan = false
                        navigateBack()
                    }
                )
            }

            // ── OTA Inbox ─────────────────────────────────────────────────
            Screen.OTA_INBOX -> {
                OtaInboxScreen(
                    otaRepository      = otaRepo,
                    onBack             = { navigateBack() },
                    onAddBooking       = { navigateTo(Screen.ADD_OTA_BOOKING) },
                    onCheckInBooking   = { booking ->
                        otaBookingToCheckIn = booking
                        registrationKey++
                        scannedData = null
                        guestDetailFromScan = false
                        fromScannerFlow = false
                        navDirection = NavDirection.FORWARD
                        backStack.add(Screen.GUEST_REGISTRATION)
                    }
                )
            }

            // ── Add OTA Booking ───────────────────────────────────────────
            Screen.ADD_OTA_BOOKING -> {
                AddOtaBookingScreen(
                    otaRepository = otaRepo,
                    onBack        = { navigateBack() },
                    onSaved       = { navigateBack() }
                )
            }

            // ── Settings Hub ──────────────────────────────────────────────
            Screen.SETTINGS -> {
                SettingsScreen(
                    staffName         = staffName,
                    userRole          = userRole,
                    onBack            = { navigateBack() },
                    onChangePassword  = { navigateTo(Screen.CHANGE_PASSWORD) },
                    onStaffManagement = { navigateTo(Screen.STAFF_MANAGEMENT) },
                    onLogout          = onLogout
                )
            }

            // ── Change Password ───────────────────────────────────────────
            Screen.CHANGE_PASSWORD -> {
                ChangePasswordScreen(
                    authViewModel = authViewModel,
                    onBack = { navigateBack() }
                )
            }

            // ── Staff Management ──────────────────────────────────────────
            Screen.STAFF_MANAGEMENT -> {
                // Admin-only — protected at both navigation and UI level
                if (userRole == UserRole.ADMIN) {
                    StaffManagementScreen(
                        userRepository = userRepo,
                        currentUserId  = authState.currentUser?.id ?: 0L,
                        onBack         = { navigateBack() }
                    )
                } else {
                    navigateBack()
                }
            }

            // ── Room Setup ────────────────────────────────────────────────
            Screen.ROOM_SETUP -> {
                // Admin + Reception can manage rooms (common hotel operation)
                RoomSetupScreen(
                    roomRepository = roomRepo,
                    onBack = { navigateBack() }
                )
            }

            // ── Advance Bookings ──────────────────────────────────────────
            Screen.ADVANCE_BOOKINGS -> {
                val advanceViewModel: com.example.luxuryhotelmanager.ui.advancebooking.AdvanceBookingViewModel = viewModel(
                    factory = com.example.luxuryhotelmanager.ui.advancebooking.AdvanceBookingViewModel.Factory(advanceRepo)
                )
                com.example.luxuryhotelmanager.ui.advancebooking.AdvanceBookingListScreen(
                    viewModel = advanceViewModel,
                    onBack = { navigateBack() },
                    onAddBooking = { navigateTo(Screen.ADD_ADVANCE_BOOKING) },
                    onBookingClick = { /* Can implement detail view later */ }
                )
            }

            Screen.ADD_ADVANCE_BOOKING -> {
                val advanceViewModel: com.example.luxuryhotelmanager.ui.advancebooking.AdvanceBookingViewModel = viewModel(
                    factory = com.example.luxuryhotelmanager.ui.advancebooking.AdvanceBookingViewModel.Factory(advanceRepo)
                )
                com.example.luxuryhotelmanager.ui.advancebooking.AddAdvanceBookingScreen(
                    viewModel = advanceViewModel,
                    onBack = { navigateBack() }
                )
            }
        }
    }
}
