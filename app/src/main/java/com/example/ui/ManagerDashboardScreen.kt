package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.example.data.GoogleSignInButton
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.CompanyConfig
import com.example.model.CustomerRecord
import com.example.model.DefaultYatayatCatalog
import com.example.model.DispatchStatus
import com.example.model.NotificationItem
import com.example.model.PaymentMethod
import com.example.model.PortalAccount
import com.example.model.PortalRole
import com.example.model.ReelItem
import com.example.model.RouteItem
import com.example.model.Trip
import com.example.model.VehicleDispatch
import com.example.model.VerificationStatus
import com.example.ui.theme.EvEmerald
import com.example.viewmodel.UiState

private enum class ManagerSection(val label: String) {
    OVERVIEW("All Options"),
    BOOKINGS("Bookings & Seats"),
    FLEET("Vehicle Numbers"),
    ROUTES_TRIPS("Routes & Trips"),
    VERIFY("Staff & Agents"),
    CUSTOMERS("Customers CRM"),
    REELS("EV Reels"),
    ALERTS_CONFIG("Alerts & QR")
}

@Composable
fun ManagerDashboardScreen(
    isSignedIn: Boolean,
    isManager: Boolean,
    currentUserEmail: String,
    routesState: UiState<List<RouteItem>>,
    tripsState: UiState<List<Trip>>,
    allBookingsState: UiState<List<Booking>>,
    portalAccountsState: UiState<List<PortalAccount>>,
    customerRecordsState: UiState<List<CustomerRecord>>,
    dispatchesState: UiState<List<VehicleDispatch>>,
    notificationsState: UiState<List<NotificationItem>>,
    reels: List<ReelItem>,
    builtInReelHidden: Boolean,
    companyConfig: CompanyConfig,
    availableDates: List<String>,
    isBusy: Boolean,
    onSignOutRequested: () -> Unit,
    onSeedDefaults: () -> Unit,
    onSubmitBooking: (Trip, List<String>, String, String, String, Long, PaymentMethod) -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus, Boolean) -> Unit,
    onToggleBlockedSeat: (Trip, String) -> Unit,
    onSaveVehicleDispatch: (String, String, String, String, String, Long, DispatchStatus) -> Unit,
    onDeleteVehicleDispatch: (String) -> Unit,
    onSaveRoute: (RouteItem) -> Unit,
    onDeleteRoute: (String) -> Unit,
    onSaveTrip: (Trip) -> Unit,
    onDeleteTrip: (String) -> Unit,
    onVerifyAccount: (String, PortalRole, VerificationStatus, String, String, Long) -> Unit,
    onDeletePortalAccount: (String) -> Unit,
    onSaveCustomerRecord: (String?, String, String, String?, String, Long, String) -> Unit,
    onDeleteCustomerRecord: (String) -> Unit,
    onSyncBookingToCustomer: (Booking) -> Unit,
    onSendNotification: (String, String, String, String) -> Unit,
    onDeleteNotification: (String) -> Unit,
    onUploadPickedReel: (String, String, Uri) -> Unit,
    onUploadUrlReel: (String, String, String) -> Unit,
    onDeleteReel: (ReelItem) -> Unit,
    onRestoreDefaultReel: () -> Unit,
    onUpdateConfig: (String, List<String>, String, String) -> Unit,
    onOpenApkQr: () -> Unit,
    onOpenAiHub: () -> Unit
) {
    if (!isManager) {
        ManagerAccessGate(
            isSignedIn = isSignedIn,
            currentUserEmail = currentUserEmail,
            onSignOutRequested = onSignOutRequested
        )
        return
    }

    var activeSection by remember { mutableStateOf(ManagerSection.OVERVIEW) }
    var editingRoute by remember { mutableStateOf<RouteItem?>(null) }
    var editingTrip by remember { mutableStateOf<Trip?>(null) }
    var verifyingAccount by remember { mutableStateOf<PortalAccount?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerRecord?>(null) }
    var dispatchTrip by remember { mutableStateOf<Trip?>(null) }
    var bookingSearch by remember { mutableStateOf("") }
    var selectedTripForSeatConsole by remember { mutableStateOf<Trip?>(null) }
    var selectedSeatsForConsole by remember { mutableStateOf<Set<String>>(emptySet()) }
    var holdSeatMode by remember { mutableStateOf(false) }
    var showConsoleCheckout by remember { mutableStateOf(false) }
    var selectedPassBooking by remember { mutableStateOf<Booking?>(null) }

    val routes = (routesState as? UiState.Success)?.data.orEmpty()
    val trips = (tripsState as? UiState.Success)?.data.orEmpty().sortedBy { it.dispatchOrder }
    val allBookings = (allBookingsState as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.createdAt?.seconds ?: 0L }
    val filteredBookings = remember(allBookings, bookingSearch) {
        if (bookingSearch.isBlank()) allBookings
        else allBookings.filter {
            it.passengerName.contains(bookingSearch, ignoreCase = true) ||
                it.passengerPhone.contains(bookingSearch, ignoreCase = true) ||
                it.pnrCode.contains(bookingSearch, ignoreCase = true)
        }
    }
    val portalAccounts = (portalAccountsState as? UiState.Success)?.data.orEmpty()
    val customers = (customerRecordsState as? UiState.Success)?.data.orEmpty()
    val dispatches = (dispatchesState as? UiState.Success)?.data.orEmpty().associateBy { it.tripId }
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.createdAt?.seconds ?: 0L }

    val activeConsoleTrip = trips.firstOrNull { it.id == selectedTripForSeatConsole?.id } ?: trips.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ManagerSection.entries.forEach { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.label) },
                    modifier = Modifier.testTag("manager_tab_${sec.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSection) {
                ManagerSection.OVERVIEW -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Manager Command Center", style = MaterialTheme.typography.titleLarge)
                                }
                                Text(
                                    "Full access to every option: Bookings & 11/14-Seater Seats, Vehicle Numbers, Routes & Trips, Staff/Agent IDs, Saved Customer Offers, Notifications, APK QR & AI Hub.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Button(
                                    onClick = onSeedDefaults,
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth().testTag("sync_defaults_button")
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Default 11-Seater Routes & Trips")
                                }
                            }
                        }
                    }

                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard("Bookings", allBookings.size.toString(), Modifier.weight(1f))
                            KpiCard("Vehicles Ready", dispatches.size.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard("Advance Collected", "Rs. ${allBookings.sumOf { it.advancePaidNpr }}", Modifier.weight(1f))
                            KpiCard("Pending Verify", portalAccounts.count { it.status == VerificationStatus.PENDING.name }.toString(), Modifier.weight(1f))
                        }
                    }

                    item {
                        Text("All Manager Tools", style = MaterialTheme.typography.titleMedium)
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { activeSection = ManagerSection.BOOKINGS }, modifier = Modifier.weight(1f)) {
                                    Text("Bookings & Seats (${allBookings.size})")
                                }
                                OutlinedButton(onClick = { activeSection = ManagerSection.FLEET }, modifier = Modifier.weight(1f)) {
                                    Text("Vehicle Numbers (${dispatches.size})")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { activeSection = ManagerSection.ROUTES_TRIPS }, modifier = Modifier.weight(1f)) {
                                    Text("Routes & Trips (${routes.size}/${trips.size})")
                                }
                                OutlinedButton(onClick = { activeSection = ManagerSection.VERIFY }, modifier = Modifier.weight(1f)) {
                                    Text("Staff & Agents (${portalAccounts.size})")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { activeSection = ManagerSection.CUSTOMERS }, modifier = Modifier.weight(1f)) {
                                    Text("Customer CRM (${customers.size})")
                                }
                                OutlinedButton(onClick = { activeSection = ManagerSection.REELS }, modifier = Modifier.weight(1f)) {
                                    Text("EV Reels (${reels.size})")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { activeSection = ManagerSection.ALERTS_CONFIG }, modifier = Modifier.weight(1f)) {
                                    Text("Alerts & APK QR (${notifications.size})")
                                }
                                OutlinedButton(onClick = onOpenAiHub, modifier = Modifier.weight(1f)) {
                                    Text("AI Studio & Chat")
                                }
                            }
                        }
                    }
                }

                ManagerSection.BOOKINGS -> {
                    managerBookingsAndSeatsContent(
                        trips = trips,
                        bookings = filteredBookings,
                        selectedTrip = activeConsoleTrip,
                        selectedSeats = selectedSeatsForConsole,
                        holdSeatMode = holdSeatMode,
                        searchQuery = bookingSearch,
                        isBusy = isBusy,
                        onSelectTrip = {
                            selectedTripForSeatConsole = it
                            selectedSeatsForConsole = emptySet()
                        },
                        onToggleHoldMode = {
                            holdSeatMode = it
                            selectedSeatsForConsole = emptySet()
                        },
                        onToggleSeat = { code ->
                            val tripTarget = activeConsoleTrip ?: return@managerBookingsAndSeatsContent
                            if (holdSeatMode) {
                                onToggleBlockedSeat(tripTarget, code)
                            } else {
                                selectedSeatsForConsole =
                                    if (code in selectedSeatsForConsole) selectedSeatsForConsole - code
                                    else selectedSeatsForConsole + code
                            }
                        },
                        onOpenCheckout = { showConsoleCheckout = true },
                        onSearchChange = { bookingSearch = it },
                        onUpdateBookingStatus = onUpdateBookingStatus,
                        onSyncBookingToCustomer = onSyncBookingToCustomer,
                        onViewBoardingPass = { selectedPassBooking = it }
                    )
                }

                ManagerSection.FLEET -> {
                    managerFleetVehiclesContent(
                        trips = trips,
                        dispatchesByTrip = dispatches,
                        onEditDispatch = { dispatchTrip = it },
                        onDeleteDispatch = onDeleteVehicleDispatch
                    )
                }

                ManagerSection.ROUTES_TRIPS -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    editingRoute = RouteItem("", "Kathmandu", "Janakpur", 1000L, "5:30 AM – 3:00 PM", "7h 00m", true)
                                },
                                modifier = Modifier.weight(1f).testTag("add_route_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Route")
                            }
                            Button(
                                onClick = {
                                    editingTrip = Trip(
                                        id = "",
                                        routeId = "ktm_jkp",
                                        origin = "Kathmandu",
                                        destination = "Janakpur",
                                        departureDate = availableDates.firstOrNull().orEmpty(),
                                        departureTime = "05:30 AM",
                                        vehicleCapacity = 11L,
                                        fareNpr = 1000L,
                                        dispatchOrder = (trips.size + 1).toLong()
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("add_trip_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New EV Trip")
                            }
                        }
                    }

                    item { Text("Routes & Fares (${routes.size})", style = MaterialTheme.typography.titleMedium) }
                    items(routes, key = { "r_${it.id}" }) { route ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${route.origin} → ${route.destination}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Rs. ${route.fareNpr} • ${route.serviceHoursLabel}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { editingRoute = route }) { Icon(Icons.Default.Edit, contentDescription = "Edit route") }
                                IconButton(onClick = { onDeleteRoute(route.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete route", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    item { Text("EV Departures (${trips.size})", style = MaterialTheme.typography.titleMedium) }
                    items(trips, key = { "t_${it.id}" }) { trip ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${trip.origin} → ${trip.destination}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val bookable = DefaultYatayatCatalog.bookableSeatCount(trip.vehicleCapacity.toInt())
                                    Text("${trip.departureDate} ${trip.departureTime} • ${trip.vehicleCapacity}-Seater • Rs. ${trip.fareNpr}", style = MaterialTheme.typography.bodySmall)
                                    Text("Booked: ${trip.bookedSeats.size}/$bookable (+ Driver) • Held: ${trip.blockedSeats.size} • ${trip.status}", style = MaterialTheme.typography.labelSmall, color = EvEmerald)
                                }
                                IconButton(onClick = { editingTrip = trip }) { Icon(Icons.Default.Edit, contentDescription = "Edit trip") }
                                IconButton(onClick = { onDeleteTrip(trip.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete trip", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                ManagerSection.VERIFY -> {
                    item { Text("Staff & Agent Verification Queue (${portalAccounts.size})", style = MaterialTheme.typography.titleMedium) }
                    if (portalAccounts.isEmpty()) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text("No Staff or Agent verification requests yet.", modifier = Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        items(portalAccounts, key = { it.id }) { acc ->
                            val agentBookings = allBookings.filter {
                                it.bookedByRole == "AGENT" &&
                                    it.agentCompanyId == acc.companyId &&
                                    it.bookingStatus != BookingStatus.CANCELLED.name
                            }
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(acc.applicantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        AssistChip(onClick = {}, label = { Text("${acc.role} • ${acc.status}") })
                                    }
                                    Text("Phone: ${acc.phone} • Hub: ${acc.hubLocation}", style = MaterialTheme.typography.bodySmall)
                                    Text("ID/Citizenship: ${acc.citizenshipNo} • ${acc.applicantEmail}", style = MaterialTheme.typography.bodySmall)
                                    if (!acc.companyId.isNullOrBlank()) {
                                        Text(
                                            "ID: ${acc.companyId} • Pass: ${acc.portalPasscode} • Comm: Rs. ${acc.commissionPerTicketNpr}/seat",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EvEmerald
                                        )
                                        if (acc.role == PortalRole.AGENT.name) {
                                            Text(
                                                "Sales: ${agentBookings.sumOf { it.seats.size }} seats • Commission Earned: Rs. ${agentBookings.sumOf { it.agentCommissionNpr }}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { verifyingAccount = acc },
                                            modifier = Modifier.weight(1f).testTag("verify_account_${acc.id}")
                                        ) {
                                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (acc.status == VerificationStatus.VERIFIED.name) "Edit Credentials" else "Verify & Issue ID")
                                        }
                                        IconButton(onClick = { onDeletePortalAccount(acc.userId) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove account", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ManagerSection.CUSTOMERS -> {
                    managerCustomersContent(
                        customers = customers,
                        bookings = allBookings,
                        onAddCustomer = {
                            editingCustomer = null
                            showCustomerDialog = true
                        },
                        onEditCustomer = {
                            editingCustomer = it
                            showCustomerDialog = true
                        },
                        onDeleteCustomer = onDeleteCustomerRecord,
                        onSyncBookingToCustomer = onSyncBookingToCustomer
                    )
                }

                ManagerSection.REELS -> {
                    managerReelsContent(
                        reels = reels,
                        builtInHidden = builtInReelHidden,
                        isBusy = isBusy,
                        onUploadPickedReel = onUploadPickedReel,
                        onUploadUrlReel = onUploadUrlReel,
                        onDeleteReel = onDeleteReel,
                        onRestoreDefaultReel = onRestoreDefaultReel
                    )
                }

                ManagerSection.ALERTS_CONFIG -> {
                    managerAlertsAndConfigContent(
                        notifications = notifications,
                        companyConfig = companyConfig,
                        isBusy = isBusy,
                        onSendNotification = onSendNotification,
                        onDeleteNotification = onDeleteNotification,
                        onUpdateConfig = onUpdateConfig,
                        onOpenQrDialog = onOpenApkQr
                    )
                }
            }
        }
    }

    editingRoute?.let { route ->
        ManagerRouteEditorDialog(route, { onSaveRoute(it); editingRoute = null }, { editingRoute = null })
    }
    editingTrip?.let { trip ->
        ManagerTripEditorDialog(trip, { onSaveTrip(it); editingTrip = null }, { editingTrip = null })
    }
    verifyingAccount?.let { acc ->
        ManagerVerifyCredentialsDialog(
            account = acc,
            onConfirm = { role, status, compId, pass, comm ->
                onVerifyAccount(acc.userId, role, status, compId, pass, comm)
                verifyingAccount = null
            },
            onDismiss = { verifyingAccount = null }
        )
    }
    if (showCustomerDialog) {
        ManagerCustomerEditorDialog(
            record = editingCustomer,
            onSave = { id, name, phone, email, route, disc, note ->
                onSaveCustomerRecord(id, name, phone, email, route, disc, note)
                showCustomerDialog = false
                editingCustomer = null
            },
            onDismiss = {
                showCustomerDialog = false
                editingCustomer = null
            }
        )
    }
    dispatchTrip?.let { trip ->
        ManagerVehicleDispatchDialog(
            trip = trip,
            existing = dispatches[trip.id],
            isBusy = isBusy,
            onSave = { hub, regNo, driver, phone, order, status ->
                onSaveVehicleDispatch(trip.id, hub, regNo, driver, phone, order, status)
                dispatchTrip = null
            },
            onDismiss = { dispatchTrip = null }
        )
    }
    if (showConsoleCheckout && activeConsoleTrip != null && selectedSeatsForConsole.isNotEmpty()) {
        val seats = selectedSeatsForConsole.sorted()
        SecurePaymentCheckoutSheet(
            trip = activeConsoleTrip,
            selectedSeats = seats,
            defaultName = "",
            isBusy = isBusy,
            isAgentSale = false,
            agentCommissionPerTicket = 0L,
            onConfirmAndPay = { name, phone, pickup, advance, method ->
                onSubmitBooking(activeConsoleTrip, seats, name, phone, pickup, advance, method)
                showConsoleCheckout = false
                selectedSeatsForConsole = emptySet()
            },
            onDismiss = { showConsoleCheckout = false }
        )
    }
    selectedPassBooking?.let { pass ->
        DigitalBoardingPassDialog(booking = pass, onDismiss = { selectedPassBooking = null })
    }
}

@Composable
private fun ManagerAccessGate(
    isSignedIn: Boolean,
    currentUserEmail: String,
    onSignOutRequested: () -> Unit
) {
    var signInError by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text("Manager Command Center", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (!isSignedIn) {
                        "Sign in with the Manager Google account (${DefaultYatayatCatalog.MANAGER_EMAIL}) to access all options: routes, trips, bookings, vehicle numbers, staff/agent verification, CRM offers & notifications."
                    } else {
                        "Signed in as $currentUserEmail. Manager tools are restricted to ${DefaultYatayatCatalog.MANAGER_EMAIL}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isSignedIn) {
                    GoogleSignInButton(
                        onAuthSuccess = { signInError = null },
                        onAuthError = { err -> signInError = err }
                    )
                } else {
                    OutlinedButton(onClick = onSignOutRequested, modifier = Modifier.fillMaxWidth()) {
                        Text("Switch to Manager Google Account")
                    }
                }
                if (signInError != null) {
                    Text(signInError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = EvEmerald)
        }
    }
}
