package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.DefaultYatayatCatalog
import com.example.model.DispatchStatus
import com.example.model.PaymentMethod
import com.example.model.PortalAccount
import com.example.model.PortalRole
import com.example.model.Trip
import com.example.model.VehicleDispatch
import com.example.model.VerificationStatus
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.RoyalGold
import com.example.viewmodel.UiState

@Composable
fun StaffAgentPortalScreen(
    isSignedIn: Boolean,
    isManager: Boolean,
    defaultName: String,
    myPortalState: UiState<PortalAccount?>,
    isPortalUnlocked: Boolean,
    allBookingsState: UiState<List<Booking>>,
    myBookingsState: UiState<List<Booking>>,
    tripsState: UiState<List<Trip>>,
    dispatchesState: UiState<List<VehicleDispatch>>,
    isBusy: Boolean,
    onSubmitApplication: (String, String, String, String, PortalRole, String?) -> Unit,
    onUnlockPortal: (String, String) -> Unit,
    onLockPortal: () -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus, Boolean) -> Unit,
    onSaveVehicleDispatch: (String, String, String, String, String, Long, DispatchStatus) -> Unit,
    onSellAgentTicket: (
        trip: Trip,
        seats: List<String>,
        name: String,
        phone: String,
        pickup: String,
        advancePaid: Long,
        method: PaymentMethod,
        agentCompanyId: String,
        commissionPerSeat: Long
    ) -> Unit
) {
    if (!isSignedIn) {
        var signInError by remember { mutableStateOf<String?>(null) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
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
                        Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text("Staff, Agent & Manager Sign-In", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Passengers can book EV seats directly on the Book EV tab without logging in. Staff, Ticket Agents, and Managers sign in with Google below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    com.example.data.GoogleSignInButton(
                        onAuthSuccess = { signInError = null },
                        onAuthError = { err -> signInError = err }
                    )
                    if (signInError != null) {
                        Text(
                            text = signInError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        return
    }

    val account = (myPortalState as? UiState.Success)?.data

    // If user is Manager, grant immediate access to both Staff Dispatch & Agent Sales tools
    if (isManager) {
        var managerPreviewRole by remember { mutableStateOf(PortalRole.STAFF) }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = managerPreviewRole == PortalRole.STAFF,
                    onClick = { managerPreviewRole = PortalRole.STAFF },
                    label = { Text("Staff Operations & Vehicle Order") }
                )
                FilterChip(
                    selected = managerPreviewRole == PortalRole.AGENT,
                    onClick = { managerPreviewRole = PortalRole.AGENT },
                    label = { Text("Agent Ticket Sales") }
                )
            }
            if (managerPreviewRole == PortalRole.STAFF) {
                StaffOperationsView(
                    hubLabel = "All Hubs (Manager)",
                    allBookingsState = allBookingsState,
                    tripsState = tripsState,
                    dispatchesState = dispatchesState,
                    isBusy = isBusy,
                    onUpdateBookingStatus = onUpdateBookingStatus,
                    onSaveVehicleDispatch = onSaveVehicleDispatch
                )
            } else {
                AgentSalesView(
                    agentCompanyId = "MANAGER-DESK",
                    commissionPerTicket = 50L,
                    tripsState = tripsState,
                    myBookingsState = myBookingsState,
                    isBusy = isBusy,
                    onSellAgentTicket = onSellAgentTicket
                )
            }
        }
        return
    }

    when {
        account == null || account.status == VerificationStatus.REJECTED.name -> {
            VerificationRegistrationForm(
                defaultName = defaultName,
                wasRejected = account?.status == VerificationStatus.REJECTED.name,
                isBusy = isBusy,
                onSubmit = onSubmitApplication
            )
        }
        account.status == VerificationStatus.PENDING.name -> {
            PendingVerificationCard(account)
        }
        !isPortalUnlocked -> {
            CompanyCredentialsLoginCard(
                account = account,
                onUnlock = onUnlockPortal
            )
        }
        account.role == PortalRole.STAFF.name -> {
            Column(modifier = Modifier.fillMaxSize()) {
                PortalSessionHeader(account = account, onLock = onLockPortal)
                StaffOperationsView(
                    hubLabel = account.hubLocation,
                    allBookingsState = allBookingsState,
                    tripsState = tripsState,
                    dispatchesState = dispatchesState,
                    isBusy = isBusy,
                    onUpdateBookingStatus = onUpdateBookingStatus,
                    onSaveVehicleDispatch = onSaveVehicleDispatch
                )
            }
        }
        else -> {
            Column(modifier = Modifier.fillMaxSize()) {
                PortalSessionHeader(account = account, onLock = onLockPortal)
                AgentSalesView(
                    agentCompanyId = account.companyId ?: "AGENT",
                    commissionPerTicket = account.commissionPerTicketNpr.coerceAtLeast(30L),
                    tripsState = tripsState,
                    myBookingsState = myBookingsState,
                    isBusy = isBusy,
                    onSellAgentTicket = onSellAgentTicket
                )
            }
        }
    }
}

@Composable
private fun VerificationRegistrationForm(
    defaultName: String,
    wasRejected: Boolean,
    isBusy: Boolean,
    onSubmit: (String, String, String, String, PortalRole, String?) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("") }
    var citizenship by remember { mutableStateOf("") }
    var hub by remember { mutableStateOf("Kathmandu") }
    var role by remember { mutableStateOf(PortalRole.AGENT) }
    var idUri by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            idUri = uri.toString()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Company Staff & Agent Verification", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = if (wasRejected) {
                            "Your previous request was declined. Please update accurate details and resubmit for Manager verification."
                        } else {
                            "Register for Staff or Ticket Agent verification. Once approved, the Manager creates your Company ID & Password."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (wasRejected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortalRole.entries.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) },
                                modifier = Modifier.testTag("role_chip_${r.name.lowercase()}")
                            )
                        }
                    }

                    Text("Assigned Hub / Place", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DefaultYatayatCatalog.HUB_LOCATIONS.forEach { loc ->
                            FilterChip(
                                selected = hub == loc,
                                onClick = { hub = loc },
                                label = { Text(loc) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Legal Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("apply_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("apply_phone_input")
                    )
                    OutlinedTextField(
                        value = citizenship,
                        onValueChange = { citizenship = it },
                        label = { Text("Citizenship / Driving License No.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("apply_id_input")
                    )

                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (idUri == null) "Attach ID Photo (Optional)" else "ID Photo Attached")
                    }

                    Button(
                        onClick = { onSubmit(name, phone, citizenship, hub, role, idUri) },
                        enabled = !isBusy && name.isNotBlank() && phone.isNotBlank() && citizenship.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_verification_button")
                    ) {
                        Text("Submit for Manager Verification")
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingVerificationCard(account: PortalAccount) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.HourglassTop, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(48.dp))
                Text("Verification Pending", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Applicant: ${account.applicantName}\nRole: ${account.role} • Hub: ${account.hubLocation}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Your documents are awaiting Manager approval. Once verified, your Company ID and Portal Password will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CompanyCredentialsLoginCard(
    account: PortalAccount,
    onUnlock: (String, String) -> Unit
) {
    var companyIdInput by remember { mutableStateOf(account.companyId.orEmpty()) }
    var passcodeInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = EvEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${account.role} Portal Login", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = "Verified by Manager for ${account.hubLocation}. Enter the Company ID and Password issued by your Manager.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!account.companyId.isNullOrBlank()) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Assigned ID: ${account.companyId}") }
                    )
                }
                OutlinedTextField(
                    value = companyIdInput,
                    onValueChange = { companyIdInput = it },
                    label = { Text("Company ID (e.g. RBK-AGT-101)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("portal_company_id_input")
                )
                OutlinedTextField(
                    value = passcodeInput,
                    onValueChange = { passcodeInput = it },
                    label = { Text("Portal Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("portal_passcode_input")
                )
                Button(
                    onClick = { onUnlock(companyIdInput, passcodeInput) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("unlock_portal_button")
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign In to ${account.role} Portal")
                }
            }
        }
    }
}

@Composable
private fun PortalSessionHeader(account: PortalAccount, onLock: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${account.applicantName} • ${account.companyId ?: account.role}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${account.hubLocation} Hub • Verified ${account.role}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            OutlinedButton(onClick = onLock) { Text("Lock") }
        }
    }
}

@Composable
private fun StaffOperationsView(
    hubLabel: String,
    allBookingsState: UiState<List<Booking>>,
    tripsState: UiState<List<Trip>>,
    dispatchesState: UiState<List<VehicleDispatch>>,
    isBusy: Boolean,
    onUpdateBookingStatus: (Booking, BookingStatus, Boolean) -> Unit,
    onSaveVehicleDispatch: (String, String, String, String, String, Long, DispatchStatus) -> Unit
) {
    var showDispatchTab by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val bookings = (allBookingsState as? UiState.Success)?.data.orEmpty()
        .filter {
            searchQuery.isBlank() ||
                it.passengerName.contains(searchQuery, ignoreCase = true) ||
                it.passengerPhone.contains(searchQuery, ignoreCase = true) ||
                it.pnrCode.contains(searchQuery, ignoreCase = true)
        }
        .sortedByDescending { it.createdAt?.seconds ?: 0L }

    val trips = (tripsState as? UiState.Success)?.data.orEmpty().sortedBy { it.dispatchOrder }
    val dispatches = (dispatchesState as? UiState.Success)?.data.orEmpty().associateBy { it.tripId }

    var selectedTripForDispatch by remember { mutableStateOf<Trip?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showDispatchTab,
                    onClick = { showDispatchTab = false },
                    label = { Text("Manage Bookings (${bookings.size})") }
                )
                FilterChip(
                    selected = showDispatchTab,
                    onClick = { showDispatchTab = true },
                    label = { Text("Vehicle Numbers & Order ($hubLabel)") }
                )
            }
        }

        if (!showDispatchTab) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search passenger name, phone, or PNR") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("staff_booking_search")
                )
            }
            if (bookings.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No matching bookings found.",
                            modifier = Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(bookings, key = { it.id }) { booking ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(booking.pnrCode, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                AssistChip(onClick = {}, label = { Text("${booking.bookingStatus} • ${booking.paymentStatus}") })
                            }
                            Text(
                                "${booking.passengerName} (${booking.passengerPhone})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${booking.origin} → ${booking.destination} • ${booking.departureDate} ${booking.departureTime}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Seats: ${booking.seats.joinToString(", ")} • Pickup: ${booking.pickupPoint}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Advance Paid: Rs. ${booking.advancePaidNpr} | Balance Due: Rs. ${booking.remainingDueNpr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EvEmerald
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (booking.bookingStatus == BookingStatus.CONFIRMED.name) {
                                    Button(
                                        onClick = { onUpdateBookingStatus(booking, BookingStatus.BOARDED, true) },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = EvEmerald),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Board & Collect Due")
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateBookingStatus(booking, BookingStatus.CANCELLED, false) },
                                        enabled = !isBusy
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Private Staff/Manager Dispatch: Assign available EV registration numbers at your hub and set departure queue order. Passengers never see vehicle numbers in the app.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            items(trips, key = { it.id }) { trip ->
                val dispatch = dispatches[trip.id]
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Order #${dispatch?.queueOrder ?: trip.dispatchOrder} • ${trip.origin} → ${trip.destination}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text(dispatch?.dispatchStatus ?: "UNASSIGNED") }
                            )
                        }
                        val bookableSeats = DefaultYatayatCatalog.bookableSeatCount(trip.vehicleCapacity.toInt())
                        Text(
                            "${trip.departureDate} ${trip.departureTime} • ${trip.vehicleCapacity}-Seater EV (${trip.bookedSeats.size}/$bookableSeats + Driver)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (dispatch != null) {
                            Text(
                                "Assigned EV: ${dispatch.vehicleNumber} • Driver: ${dispatch.driverName} (${dispatch.driverPhone})",
                                style = MaterialTheme.typography.labelMedium,
                                color = EvEmerald
                            )
                        }
                        OutlinedButton(
                            onClick = { selectedTripForDispatch = trip },
                            modifier = Modifier.fillMaxWidth().testTag("assign_vehicle_${trip.id}")
                        ) {
                            Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (dispatch == null) "Write Vehicle Number & Order" else "Update Vehicle / Queue Order")
                        }
                    }
                }
            }
        }
    }

    val targetTrip = selectedTripForDispatch
    if (targetTrip != null) {
        VehicleDispatchEditorDialog(
            trip = targetTrip,
            existing = dispatches[targetTrip.id],
            isBusy = isBusy,
            onSave = { hub, regNo, driver, driverPhone, order, status ->
                onSaveVehicleDispatch(targetTrip.id, hub, regNo, driver, driverPhone, order, status)
                selectedTripForDispatch = null
            },
            onDismiss = { selectedTripForDispatch = null }
        )
    }
}

@Composable
private fun VehicleDispatchEditorDialog(
    trip: Trip,
    existing: VehicleDispatch?,
    isBusy: Boolean,
    onSave: (String, String, String, String, Long, DispatchStatus) -> Unit,
    onDismiss: () -> Unit
) {
    var hub by remember { mutableStateOf(existing?.hubLocation ?: trip.origin.takeIf { it in DefaultYatayatCatalog.HUB_LOCATIONS } ?: "Kathmandu") }
    var vehicleNumber by remember { mutableStateOf(existing?.vehicleNumber.orEmpty()) }
    var driverName by remember { mutableStateOf(existing?.driverName.orEmpty()) }
    var driverPhone by remember { mutableStateOf(existing?.driverPhone.orEmpty()) }
    var orderText by remember { mutableStateOf((existing?.queueOrder ?: trip.dispatchOrder).toString()) }
    var status by remember {
        mutableStateOf(
            DispatchStatus.entries.firstOrNull { it.name == existing?.dispatchStatus } ?: DispatchStatus.ORDERED
        )
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Vehicle & Queue Order") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${trip.origin} → ${trip.destination} (${trip.departureTime})", style = MaterialTheme.typography.bodySmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DefaultYatayatCatalog.HUB_LOCATIONS.forEach { loc ->
                        FilterChip(selected = hub == loc, onClick = { hub = loc }, label = { Text(loc) })
                    }
                }
                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it },
                    label = { Text("Available Vehicle Number (e.g. Ba 2 Jha 4821)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dispatch_vehicle_number_input")
                )
                OutlinedTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = { Text("Driver Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = driverPhone,
                    onValueChange = { driverPhone = it },
                    label = { Text("Driver Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Vehicle Order / Queue #") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DispatchStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val orderVal = orderText.toLongOrNull()?.coerceIn(1L, 999L) ?: 1L
                    onSave(hub, vehicleNumber, driverName, driverPhone, orderVal, status)
                },
                enabled = !isBusy && vehicleNumber.isNotBlank() && driverName.isNotBlank() && driverPhone.isNotBlank()
            ) {
                Text("Save Dispatch")
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AgentSalesView(
    agentCompanyId: String,
    commissionPerTicket: Long,
    tripsState: UiState<List<Trip>>,
    myBookingsState: UiState<List<Booking>>,
    isBusy: Boolean,
    onSellAgentTicket: (
        trip: Trip,
        seats: List<String>,
        name: String,
        phone: String,
        pickup: String,
        advancePaid: Long,
        method: PaymentMethod,
        agentCompanyId: String,
        commissionPerSeat: Long
    ) -> Unit
) {
    val trips = (tripsState as? UiState.Success)?.data.orEmpty()
    val mySales = (myBookingsState as? UiState.Success)?.data.orEmpty()
        .filter { it.bookedByRole == "AGENT" && it.bookingStatus != BookingStatus.CANCELLED.name }
    val totalCommission = mySales.sumOf { it.agentCommissionNpr }
    val totalTicketsSold = mySales.sumOf { it.seats.size }

    var selectedTrip by remember { mutableStateOf<Trip?>(null) }
    var selectedSeats by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCheckout by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Agent Commission Wallet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("ID: $agentCompanyId • Rs. $commissionPerTicket/seat", style = MaterialTheme.typography.bodySmall)
                        Text("Seats Sold: $totalTicketsSold", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Icon(Icons.Default.Paid, contentDescription = null, tint = EvEmerald)
                        Text("Rs. $totalCommission", style = MaterialTheme.typography.headlineMedium, color = EvEmerald)
                    }
                }
            }
        }

        if (selectedTrip != null) {
            val activeTrip = selectedTrip!!
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Select Passenger Seats", style = MaterialTheme.typography.titleMedium)
                        androidx.compose.material3.TextButton(onClick = {
                            selectedTrip = null
                            selectedSeats = emptySet()
                        }) { Text("Change Trip") }
                    }
                    EvSeatChart(
                        trip = activeTrip,
                        selectedSeats = selectedSeats,
                        onToggleSeat = { code ->
                            selectedSeats = if (code in selectedSeats) selectedSeats - code else selectedSeats + code
                        }
                    )
                    Button(
                        onClick = { showCheckout = true },
                        enabled = selectedSeats.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EvEmerald)
                    ) {
                        Text("Sell ${selectedSeats.size} Seat(s) • Earn Rs. ${selectedSeats.size * commissionPerTicket}")
                    }
                }
            }
        } else {
            item {
                Text("Select Departure to Sell Ticket", style = MaterialTheme.typography.titleMedium)
            }
            items(trips, key = { it.id }) { trip ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bookable = DefaultYatayatCatalog.bookableSeatCount(trip.vehicleCapacity.toInt())
                        val open = (bookable - trip.bookedSeats.size - trip.blockedSeats.size).coerceAtLeast(0)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${trip.origin} → ${trip.destination}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${trip.departureDate} • ${trip.departureTime} • ${trip.vehicleCapacity}-Seater ($bookable+Driver • $open open)", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = {
                            selectedTrip = trip
                            selectedSeats = emptySet()
                        }) {
                            Text("Sell (Rs. ${trip.fareNpr})")
                        }
                    }
                }
            }
        }
    }

    if (showCheckout && selectedTrip != null && selectedSeats.isNotEmpty()) {
        val activeTrip = selectedTrip!!
        val seats = selectedSeats.sorted()
        SecurePaymentCheckoutSheet(
            trip = activeTrip,
            selectedSeats = seats,
            defaultName = "",
            isBusy = isBusy,
            isAgentSale = true,
            agentCommissionPerTicket = commissionPerTicket,
            onConfirmAndPay = { name, phone, pickup, advance, method ->
                onSellAgentTicket(
                    activeTrip,
                    seats,
                    name,
                    phone,
                    pickup,
                    advance,
                    method,
                    agentCompanyId,
                    commissionPerTicket
                )
                showCheckout = false
                selectedTrip = null
                selectedSeats = emptySet()
            },
            onDismiss = { showCheckout = false }
        )
    }
}
