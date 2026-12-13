package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SavedPassengerProfile
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.CompanyConfig
import com.example.model.DefaultYatayatCatalog
import com.example.model.PaymentMethod
import com.example.model.RouteItem
import com.example.model.Trip
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyLight
import com.example.viewmodel.UiState

private data class RouteTripGroup(
    val routeKey: String,
    val origin: String,
    val destination: String,
    val trips: List<Trip>
)

@Composable
fun PassengerHomeScreen(
    routesState: UiState<List<RouteItem>>,
    tripsState: UiState<List<Trip>>,
    myBookingsState: UiState<List<Booking>>,
    companyConfig: CompanyConfig,
    availableDates: List<String>,
    defaultUserName: String,
    savedProfile: SavedPassengerProfile = SavedPassengerProfile(),
    isBusy: Boolean,
    isManager: Boolean,
    onSubmitBooking: (
        trip: Trip,
        seats: List<String>,
        name: String,
        phone: String,
        pickup: String,
        advancePaid: Long,
        method: PaymentMethod
    ) -> Unit,
    onCancelBooking: (String) -> Unit,
    onSyncDefaultsIfManager: () -> Unit,
    onOpenApkQr: () -> Unit
) {
    val context = LocalContext.current
    var selectedOrigin by remember { mutableStateOf("All") }
    var selectedDate by remember(availableDates) { mutableStateOf(availableDates.firstOrNull().orEmpty()) }
    var selectedCapacityFilter by remember { mutableStateOf<Int?>(null) }
    var expandedRouteKey by remember { mutableStateOf<String?>(null) }
    var selectedTripIdByRoute by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selectedSeatsByTrip by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var checkoutTrip by remember { mutableStateOf<Trip?>(null) }
    var selectedTicketPass by remember { mutableStateOf<Booking?>(null) }
    var pendingCancelBooking by remember { mutableStateOf<Booking?>(null) }
    var showMyTicketsTab by remember { mutableStateOf(false) }

    val liveTrips = (tripsState as? UiState.Success)?.data.orEmpty()
    val usingCatalogFallbackTrips = liveTrips.isEmpty()
    val baseTrips = if (liveTrips.isNotEmpty()) {
        liveTrips
    } else {
        DefaultYatayatCatalog.defaultTripsForDate(selectedDate)
    }

    // Deduplicate and group by route so each route booking option appears only ONCE
    val groupedRoutes = remember(baseTrips, selectedOrigin, selectedDate, selectedCapacityFilter) {
        val filtered = baseTrips.filter { trip ->
            (selectedOrigin == "All" || trip.origin.equals(selectedOrigin, ignoreCase = true)) &&
                (selectedDate.isBlank() || trip.departureDate == selectedDate) &&
                (selectedCapacityFilter == null || trip.vehicleCapacity.toInt() == selectedCapacityFilter)
        }.sortedBy { it.dispatchOrder }

        filtered
            .groupBy { "${it.origin.trim().lowercase()}_${it.destination.trim().lowercase()}" }
            .entries
            .map { (key, list) ->
                val distinctTrips = list.distinctBy { "${it.departureTime}_${it.vehicleCapacity}" }
                val first = distinctTrips.first()
                RouteTripGroup(
                    routeKey = key,
                    origin = first.origin,
                    destination = first.destination,
                    trips = distinctTrips
                )
            }
    }

    LaunchedEffect(groupedRoutes) {
        if (expandedRouteKey == null && groupedRoutes.isNotEmpty()) {
            expandedRouteKey = groupedRoutes.first().routeKey
        }
    }

    val myBookings = (myBookingsState as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.createdAt?.seconds ?: 0L }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Banner
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(Brush.horizontalGradient(listOf(RoyalNavy, RoyalNavyLight)))
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = EvEmerald.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("11 & 14-SEATER EV (INC. DRIVER)", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenApkQr,
                                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoyalGold),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("apk_qr_button")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("APK QR", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Book EV Seat Instantly",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "No login needed. Pick 11-seater (10+Driver) or 14-seater (13+Driver) EV seats • Rs. 200 fixed advance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !showMyTicketsTab,
                                onClick = { showMyTicketsTab = false },
                                label = { Text("Book EV Seat") },
                                modifier = Modifier.testTag("tab_book_seat")
                            )
                            FilterChip(
                                selected = showMyTicketsTab,
                                onClick = { showMyTicketsTab = true },
                                label = { Text("My Tickets (${myBookings.size})") },
                                modifier = Modifier.testTag("tab_my_tickets")
                            )
                        }
                    }
                }
            }
        }

        if (showMyTicketsTab) {
            if (myBookingsState is UiState.Loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (myBookings.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.ConfirmationNumber,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No bookings yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap any route, choose your EV seats, and confirm from Rs. 200 advance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(myBookings, key = { it.id }) { booking ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = booking.pnrCode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                AssistChip(
                                    onClick = {},
                                    label = { Text(booking.bookingStatus) }
                                )
                            }
                            Text(
                                text = "${booking.origin} → ${booking.destination}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Passenger: ${booking.passengerName} • ${booking.passengerPhone}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${booking.departureDate} • ${booking.departureTime} • ${booking.vehicleCapacity}-Seater EV • Pickup: ${booking.pickupPoint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Seats: ${booking.seats.joinToString(", ")} • Fixed Advance Rs. ${booking.advancePaidNpr} • Due Rs. ${booking.remainingDueNpr}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EvEmerald
                            )
                            if (booking.bookingStatus == BookingStatus.CANCELLED.name) {
                                Text(
                                    text = "Cancelled • Rs. ${booking.cancellationDeductionNpr} non-refundable deducted (Refund: Rs. ${booking.refundableOnCancelNpr})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { selectedTicketPass = booking },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Boarding Pass")
                                }
                                if (booking.bookingStatus == BookingStatus.CONFIRMED.name) {
                                    OutlinedButton(
                                        onClick = { pendingCancelBooking = booking },
                                        modifier = Modifier.weight(1f)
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
            // Filters: Date, Hub Origin, EV Seater Filter
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableDates.forEachIndexed { idx, date ->
                            FilterChip(
                                selected = selectedDate == date,
                                onClick = { selectedDate = date },
                                label = { Text(if (idx == 0) "Today ($date)" else "Tomorrow ($date)") }
                            )
                        }
                        FilterChip(
                            selected = selectedCapacityFilter == null,
                            onClick = { selectedCapacityFilter = null },
                            label = { Text("All EVs") }
                        )
                        FilterChip(
                            selected = selectedCapacityFilter == 11,
                            onClick = { selectedCapacityFilter = 11 },
                            label = { Text("11-Seater") }
                        )
                        FilterChip(
                            selected = selectedCapacityFilter == 14,
                            onClick = { selectedCapacityFilter = 14 },
                            label = { Text("14-Seater") }
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (listOf("All") + DefaultYatayatCatalog.HUB_LOCATIONS).forEach { hub ->
                            FilterChip(
                                selected = selectedOrigin == hub,
                                onClick = { selectedOrigin = hub },
                                label = { Text(if (hub == "All") "All Hubs" else "From $hub") }
                            )
                        }
                    }

                    if (usingCatalogFallbackTrips && isManager) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Previewing default 11-seater timetable. Sync to publish live trips.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onSyncDefaultsIfManager) {
                                    Text("Sync Live")
                                }
                            }
                        }
                    }
                }
            }

            // Single Booking Card per Route + Expandable 11-Seater / 14-Seater EV Seat Chart
            items(groupedRoutes, key = { it.routeKey }) { group ->
                val activeTripId = selectedTripIdByRoute[group.routeKey]
                val trip = group.trips.firstOrNull { it.id == activeTripId } ?: group.trips.first()
                val isExpanded = expandedRouteKey == group.routeKey
                val selectedSeats = selectedSeatsByTrip[trip.id].orEmpty()
                val bookableCount = DefaultYatayatCatalog.bookableSeatCount(trip.vehicleCapacity.toInt())
                val freeSeats = (bookableCount - trip.bookedSeats.size - trip.blockedSeats.size).coerceAtLeast(0)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedRouteKey = if (isExpanded) null else group.routeKey
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${group.origin} → ${group.destination}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${trip.departureTime} • ${trip.vehicleCapacity}-Seater EV ($bookableCount+Driver) • $freeSeats open",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse seat chart" else "Open seat chart"
                            )
                        }

                        if (!isExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { expandedRouteKey = group.routeKey },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_seat_btn_${trip.id}")
                            ) {
                                Text("Open ${trip.vehicleCapacity}-Seater EV Seat Chart")
                            }
                        } else {
                            if (group.trips.size > 1) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    group.trips.forEach { option ->
                                        FilterChip(
                                            selected = option.id == trip.id,
                                            onClick = {
                                                selectedTripIdByRoute = selectedTripIdByRoute + (group.routeKey to option.id)
                                            },
                                            label = { Text("${option.departureTime} (${option.vehicleCapacity}S)") }
                                        )
                                    }
                                }
                            }

                            if (group.origin.equals("Bardibas", ignoreCase = true) ||
                                group.destination.equals("Bardibas", ignoreCase = true)
                            ) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = DefaultYatayatCatalog.BARDIBAS_SERVICE_NOTE,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            EvSeatChart(
                                trip = trip,
                                selectedSeats = selectedSeats,
                                onToggleSeat = { code ->
                                    val updated = if (code in selectedSeats) selectedSeats - code else selectedSeats + code
                                    selectedSeatsByTrip = selectedSeatsByTrip + (trip.id to updated)
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { checkoutTrip = trip },
                                enabled = selectedSeats.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("proceed_checkout_btn_${trip.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = EvEmerald)
                            ) {
                                Text(
                                    if (selectedSeats.isEmpty()) "Tap blue seats above to book"
                                    else "Confirm ${selectedSeats.size} Seat(s) • Fixed Rs. 200 Advance"
                                )
                            }
                        }
                    }
                }
            }

            // Service Hours (no fare amount list)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("EV Departure Service Hours", style = MaterialTheme.typography.titleMedium)
                        }
                        DefaultYatayatCatalog.SERVICE_WINDOWS.forEach { win ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${win.origin}: ${win.hoursLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = win.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hub Counter Contacts
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("24/7 Counter & Dispatch Contacts", style = MaterialTheme.typography.titleMedium)
                        companyConfig.kathmanduPhones.forEach { phone ->
                            ContactActionRow("Kathmandu Counter", phone) {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${companyConfig.bardibasPhone}"))
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bardibas ${companyConfig.bardibasPhone}", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val waUri = Uri.parse("https://wa.me/977${companyConfig.bardibasPhone}")
                                    context.startActivity(Intent(Intent.ACTION_VIEW, waUri))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EvEmerald)
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = "WhatsApp Bardibas", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("WhatsApp")
                            }
                        }
                        ContactActionRow("Janakpur Counter", companyConfig.janakpurPhone) {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${companyConfig.janakpurPhone}")))
                        }
                    }
                }
            }
        }
    }

    val activeCheckoutTrip = checkoutTrip
    if (activeCheckoutTrip != null) {
        val seats = selectedSeatsByTrip[activeCheckoutTrip.id].orEmpty().sorted()
        if (seats.isNotEmpty()) {
            SecurePaymentCheckoutSheet(
                trip = activeCheckoutTrip,
                selectedSeats = seats,
                defaultName = savedProfile.name.ifBlank { defaultUserName },
                savedPhone = savedProfile.phone,
                savedPickup = savedProfile.pickupPoint,
                isBusy = isBusy,
                isAgentSale = false,
                agentCommissionPerTicket = 0L,
                onConfirmAndPay = { name, phone, pickup, advance, method ->
                    onSubmitBooking(activeCheckoutTrip, seats, name, phone, pickup, advance, method)
                    selectedSeatsByTrip = selectedSeatsByTrip - activeCheckoutTrip.id
                    checkoutTrip = null
                },
                onDismiss = { checkoutTrip = null }
            )
        }
    }

    val pass = selectedTicketPass
    if (pass != null) {
        DigitalBoardingPassDialog(booking = pass, onDismiss = { selectedTicketPass = null })
    }

    val cancelTarget = pendingCancelBooking
    if (cancelTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingCancelBooking = null },
            title = { Text("Cancel Seat ${cancelTarget.seats.joinToString(", ")}?") },
            text = {
                Text(
                    "Fixed Rs. 200 advance booking policy: If you cancel this seat, Rs. ${cancelTarget.cancellationDeductionNpr} is deducted and you will NOT get Rs. 100 back (refund: Rs. ${cancelTarget.refundableOnCancelNpr})."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelBooking(cancelTarget.id)
                        pendingCancelBooking = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirm Cancel (Rs. 100 Fee)")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancelBooking = null }) {
                    Text("Keep Seat")
                }
            }
        )
    }
}

@Composable
private fun ContactActionRow(label: String, phone: String, onDial: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(phone, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onDial) {
            Icon(Icons.Default.Call, contentDescription = "Call $label", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Call")
        }
    }
}
