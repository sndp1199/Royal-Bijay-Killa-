package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.data.GoogleSignInButton
import com.example.data.attemptAutoSignIn
import com.example.data.signOut
import com.example.ui.AiAndMediaHubScreen
import com.example.ui.ApkQrDownloadDialog
import com.example.ui.DigitalBoardingPassDialog
import com.example.ui.ManagerDashboardScreen
import com.example.ui.NotificationsSheet
import com.example.ui.PassengerHomeScreen
import com.example.ui.StaffAgentPortalScreen
import com.example.ui.theme.RoyalBijayKillaTheme
import com.example.viewmodel.AiViewModel
import com.example.viewmodel.UiState
import com.example.viewmodel.YatayatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object BookEv : AppRoute

    @Serializable
    data object Portal : AppRoute

    @Serializable
    data object Manager : AppRoute

    @Serializable
    data object AiHub : AppRoute
}

private data class NavTabItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check with launch intent before setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            RoyalBijayKillaTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    // Passengers open directly onto the EV Seat Chart & Booking screen without any login gate
    key(currentUser?.uid ?: "guest_passenger") {
        YatayatAppShell(
            userId = currentUser?.uid,
            userEmail = currentUser?.email.orEmpty(),
            userName = currentUser?.displayName.orEmpty()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YatayatAppShell(
    userId: String?,
    userEmail: String,
    userName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val db = remember(context) {
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    }

    val yatayatViewModel: YatayatViewModel = viewModel(
        key = userId ?: "guest_passenger",
        factory = YatayatViewModel.provideFactory(
            context = context,
            db = db,
            userId = userId,
            userEmail = userEmail,
            userName = userName
        )
    )

    val aiViewModel: AiViewModel = viewModel(
        key = "ai_${userId ?: "guest"}",
        factory = AiViewModel.provideFactory()
    )

    val routesState by yatayatViewModel.routes.collectAsStateWithLifecycle()
    val tripsState by yatayatViewModel.trips.collectAsStateWithLifecycle()
    val myBookingsState by yatayatViewModel.myBookings.collectAsStateWithLifecycle()
    val allBookingsState by yatayatViewModel.allBookings.collectAsStateWithLifecycle()
    val myPortalState by yatayatViewModel.myPortalAccount.collectAsStateWithLifecycle()
    val allPortalState by yatayatViewModel.allPortalAccounts.collectAsStateWithLifecycle()
    val dispatchesState by yatayatViewModel.vehicleDispatches.collectAsStateWithLifecycle()
    val customersState by yatayatViewModel.customerRecords.collectAsStateWithLifecycle()
    val notificationsState by yatayatViewModel.notifications.collectAsStateWithLifecycle()
    val companyConfig by yatayatViewModel.companyConfig.collectAsStateWithLifecycle()
    val isPortalUnlocked by yatayatViewModel.isPortalSessionUnlocked.collectAsStateWithLifecycle()
    val isBusy by yatayatViewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by yatayatViewModel.feedback.collectAsStateWithLifecycle()
    val confirmedBooking by yatayatViewModel.latestConfirmedBooking.collectAsStateWithLifecycle()
    val savedPassengerProfile by yatayatViewModel.savedPassengerProfile.collectAsStateWithLifecycle()
    val reels by yatayatViewModel.reels.collectAsStateWithLifecycle()
    val builtInReelHidden by yatayatViewModel.builtInReelHidden.collectAsStateWithLifecycle()

    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.createdAt?.seconds ?: 0L }

    var showNotifications by remember { mutableStateOf(false) }
    var showApkQr by remember { mutableStateOf(false) }
    var showSignInDialog by remember { mutableStateOf(false) }
    var signInDialogError by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val banner = feedback
        if (banner != null) {
            snackbarHostState.showSnackbar(banner.message)
            yatayatViewModel.clearFeedback()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val tabs = remember {
        listOf(
            NavTabItem(AppRoute.BookEv, "Book EV", Icons.Default.DirectionsBus, "nav_book_ev"),
            NavTabItem(AppRoute.Portal, "Staff/Agent", Icons.Default.Badge, "nav_portal"),
            NavTabItem(AppRoute.Manager, "Manager", Icons.Default.AdminPanelSettings, "nav_manager"),
            NavTabItem(AppRoute.AiHub, "AI & Reel", Icons.Default.SmartToy, "nav_ai_hub")
        )
    }

    val navigateTab: (AppRoute) -> Unit = { target ->
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    title = {
                        Text(
                            text = "Royal Bijay Killa",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showApkQr = true },
                            modifier = Modifier.testTag("topbar_qr_button")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = "APK Download QR")
                        }
                        IconButton(
                            onClick = { showNotifications = true },
                            modifier = Modifier.testTag("topbar_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (notifications.isNotEmpty()) {
                                        Badge { Text(notifications.size.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                            }
                        }
                        if (yatayatViewModel.isSignedIn) {
                            IconButton(
                                onClick = { signOut(credentialManager, scope) },
                                modifier = Modifier.testTag("topbar_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                            }
                        } else {
                            IconButton(
                                onClick = { showSignInDialog = true },
                                modifier = Modifier.testTag("topbar_sign_in_button")
                            ) {
                                Icon(Icons.Default.Login, contentDescription = "Staff or Manager Login")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.BookEv,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable<AppRoute.BookEv> {
                            PassengerHomeScreen(
                                routesState = routesState,
                                tripsState = tripsState,
                                myBookingsState = myBookingsState,
                                companyConfig = companyConfig,
                                availableDates = yatayatViewModel.availableDates,
                                defaultUserName = userName,
                                savedProfile = savedPassengerProfile,
                                isBusy = isBusy,
                                isManager = yatayatViewModel.isManager,
                                onSubmitBooking = { trip, seats, name, phone, pickup, advance, method ->
                                    yatayatViewModel.submitBooking(
                                        trip = trip,
                                        selectedSeats = seats,
                                        passengerName = name,
                                        passengerPhone = phone,
                                        pickupPoint = pickup,
                                        advancePaidNpr = advance,
                                        paymentMethod = method,
                                        bookedByRole = if (yatayatViewModel.isManager) "MANAGER" else "PASSENGER"
                                    )
                                },
                                onCancelBooking = yatayatViewModel::cancelMyBooking,
                                onSyncDefaultsIfManager = yatayatViewModel::seedDefaultCatalog,
                                onOpenApkQr = { showApkQr = true }
                            )
                        }

                        composable<AppRoute.Portal> {
                            StaffAgentPortalScreen(
                                isSignedIn = yatayatViewModel.isSignedIn,
                                isManager = yatayatViewModel.isManager,
                                defaultName = userName,
                                myPortalState = myPortalState,
                                isPortalUnlocked = isPortalUnlocked,
                                allBookingsState = allBookingsState,
                                myBookingsState = myBookingsState,
                                tripsState = tripsState,
                                dispatchesState = dispatchesState,
                                isBusy = isBusy,
                                onSubmitApplication = yatayatViewModel::submitPortalApplication,
                                onUnlockPortal = yatayatViewModel::unlockPortalWithCredentials,
                                onLockPortal = yatayatViewModel::lockPortalSession,
                                onUpdateBookingStatus = yatayatViewModel::updateBookingByStaff,
                                onSaveVehicleDispatch = yatayatViewModel::saveVehicleDispatch,
                                onSellAgentTicket = { trip, seats, name, phone, pickup, advance, method, agentId, commPerSeat ->
                                    yatayatViewModel.submitBooking(
                                        trip = trip,
                                        selectedSeats = seats,
                                        passengerName = name,
                                        passengerPhone = phone,
                                        pickupPoint = pickup,
                                        advancePaidNpr = advance,
                                        paymentMethod = method,
                                        bookedByRole = "AGENT",
                                        agentCompanyId = agentId,
                                        agentCommissionPerTicket = commPerSeat
                                    )
                                }
                            )
                        }

                        composable<AppRoute.Manager> {
                            ManagerDashboardScreen(
                                isSignedIn = yatayatViewModel.isSignedIn,
                                isManager = yatayatViewModel.isManager,
                                currentUserEmail = userEmail,
                                routesState = routesState,
                                tripsState = tripsState,
                                allBookingsState = allBookingsState,
                                portalAccountsState = allPortalState,
                                customerRecordsState = customersState,
                                dispatchesState = dispatchesState,
                                notificationsState = notificationsState,
                                reels = reels,
                                builtInReelHidden = builtInReelHidden,
                                companyConfig = companyConfig,
                                availableDates = yatayatViewModel.availableDates,
                                isBusy = isBusy,
                                onSignOutRequested = { signOut(credentialManager, scope) },
                                onSeedDefaults = yatayatViewModel::seedDefaultCatalog,
                                onSubmitBooking = { trip, seats, name, phone, pickup, advance, method ->
                                    yatayatViewModel.submitBooking(
                                        trip = trip,
                                        selectedSeats = seats,
                                        passengerName = name,
                                        passengerPhone = phone,
                                        pickupPoint = pickup,
                                        advancePaidNpr = advance,
                                        paymentMethod = method,
                                        bookedByRole = "MANAGER"
                                    )
                                },
                                onUpdateBookingStatus = yatayatViewModel::updateBookingByStaff,
                                onToggleBlockedSeat = yatayatViewModel::toggleBlockedSeat,
                                onSaveVehicleDispatch = yatayatViewModel::saveVehicleDispatch,
                                onDeleteVehicleDispatch = yatayatViewModel::deleteVehicleDispatch,
                                onSaveRoute = yatayatViewModel::saveRoute,
                                onDeleteRoute = yatayatViewModel::deleteRoute,
                                onSaveTrip = yatayatViewModel::saveTrip,
                                onDeleteTrip = yatayatViewModel::deleteTrip,
                                onVerifyAccount = yatayatViewModel::verifyAndIssueCredentials,
                                onDeletePortalAccount = yatayatViewModel::deletePortalAccount,
                                onSaveCustomerRecord = yatayatViewModel::saveCustomerRecord,
                                onDeleteCustomerRecord = yatayatViewModel::deleteCustomerRecord,
                                onSyncBookingToCustomer = yatayatViewModel::syncBookingToCustomerRecord,
                                onSendNotification = yatayatViewModel::sendNotification,
                                onDeleteNotification = yatayatViewModel::deleteNotification,
                                onUploadPickedReel = yatayatViewModel::uploadReelFromPicker,
                                onUploadUrlReel = yatayatViewModel::uploadReelFromUrl,
                                onDeleteReel = yatayatViewModel::deleteReel,
                                onRestoreDefaultReel = yatayatViewModel::restoreDefaultReel,
                                onUpdateConfig = yatayatViewModel::updateCompanyConfig,
                                onOpenApkQr = { showApkQr = true },
                                onOpenAiHub = { navigateTab(AppRoute.AiHub) }
                            )
                        }

                        composable<AppRoute.AiHub> {
                            AiAndMediaHubScreen(
                                aiViewModel = aiViewModel,
                                reels = reels,
                                isManager = yatayatViewModel.isManager,
                                builtInReelHidden = builtInReelHidden,
                                isBusy = isBusy,
                                onUploadPickedReel = yatayatViewModel::uploadReelFromPicker,
                                onUploadUrlReel = yatayatViewModel::uploadReelFromUrl,
                                onDeleteReel = yatayatViewModel::deleteReel,
                                onRestoreDefaultReel = yatayatViewModel::restoreDefaultReel
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotifications) {
        NotificationsSheet(
            notifications = notifications,
            isManager = yatayatViewModel.isManager,
            onDeleteNotification = yatayatViewModel::deleteNotification,
            onDismiss = { showNotifications = false }
        )
    }

    if (showApkQr) {
        ApkQrDownloadDialog(
            companyConfig = companyConfig,
            onDismiss = { showApkQr = false }
        )
    }

    if (showSignInDialog) {
        AlertDialog(
            onDismissRequest = { showSignInDialog = false },
            title = { Text("Staff, Agent & Manager Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Passengers can book EV seats directly without logging in. Sign in with Google for Staff Dispatch, Agent Ticket Sales, or Manager Control.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GoogleSignInButton(
                        onAuthSuccess = {
                            signInDialogError = null
                            showSignInDialog = false
                        },
                        onAuthError = { err -> signInDialogError = err }
                    )
                    if (signInDialogError != null) {
                        Text(
                            text = signInDialogError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSignInDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    val bookingPass = confirmedBooking
    if (bookingPass != null) {
        DigitalBoardingPassDialog(
            booking = bookingPass,
            onDismiss = yatayatViewModel::clearConfirmedBooking
        )
    }
}
