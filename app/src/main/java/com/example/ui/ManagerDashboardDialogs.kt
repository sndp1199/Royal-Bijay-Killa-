package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CustomerRecord
import com.example.model.DefaultYatayatCatalog
import com.example.model.DispatchStatus
import com.example.model.PortalAccount
import com.example.model.PortalRole
import com.example.model.RouteItem
import com.example.model.Trip
import com.example.model.TripStatus
import com.example.model.VehicleDispatch
import com.example.model.VerificationStatus
import com.example.ui.theme.EvEmerald

@Composable
fun ManagerRouteEditorDialog(
    route: RouteItem,
    onSave: (RouteItem) -> Unit,
    onDismiss: () -> Unit
) {
    var origin by remember { mutableStateOf(route.origin) }
    var destination by remember { mutableStateOf(route.destination) }
    var fare by remember { mutableStateOf(route.fareNpr.toString()) }
    var hours by remember { mutableStateOf(route.serviceHoursLabel) }
    var duration by remember { mutableStateOf(route.durationEstimate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (route.id.isBlank()) "Create Route" else "Edit Route") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(origin, { origin = it }, label = { Text("Origin Hub") }, singleLine = true)
                OutlinedTextField(destination, { destination = it }, label = { Text("Destination") }, singleLine = true)
                OutlinedTextField(
                    fare,
                    { fare = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Fare (NPR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(hours, { hours = it }, label = { Text("Service Hours") }, singleLine = true)
                OutlinedTextField(duration, { duration = it }, label = { Text("Duration Estimate") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    route.copy(
                        origin = origin,
                        destination = destination,
                        fareNpr = fare.toLongOrNull() ?: 500L,
                        serviceHoursLabel = hours,
                        durationEstimate = duration
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ManagerTripEditorDialog(
    trip: Trip,
    onSave: (Trip) -> Unit,
    onDismiss: () -> Unit
) {
    var origin by remember { mutableStateOf(trip.origin) }
    var destination by remember { mutableStateOf(trip.destination) }
    var date by remember { mutableStateOf(trip.departureDate) }
    var time by remember { mutableStateOf(trip.departureTime) }
    var capacity by remember { mutableStateOf(trip.vehicleCapacity) }
    var fare by remember { mutableStateOf(trip.fareNpr.toString()) }
    var status by remember { mutableStateOf(trip.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (trip.id.isBlank()) "Create EV Trip" else "Edit EV Trip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(origin, { origin = it }, label = { Text("Origin") }, singleLine = true)
                OutlinedTextField(destination, { destination = it }, label = { Text("Destination") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(time, { time = it }, label = { Text("Departure Time (e.g. 05:30 AM)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = capacity == 11L, onClick = { capacity = 11L }, label = { Text("11-Seater EV") })
                    FilterChip(selected = capacity == 14L, onClick = { capacity = 14L }, label = { Text("14-Seater EV") })
                }
                OutlinedTextField(
                    fare,
                    { fare = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Fare (NPR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TripStatus.entries.forEach { st ->
                        FilterChip(selected = status == st.name, onClick = { status = st.name }, label = { Text(st.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    trip.copy(
                        origin = origin,
                        destination = destination,
                        departureDate = date,
                        departureTime = time,
                        vehicleCapacity = capacity,
                        fareNpr = fare.toLongOrNull() ?: 800L,
                        status = status
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ManagerVerifyCredentialsDialog(
    account: PortalAccount,
    onConfirm: (PortalRole, VerificationStatus, String, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var role by remember {
        mutableStateOf(PortalRole.entries.firstOrNull { it.name == account.role } ?: PortalRole.AGENT)
    }
    var status by remember { mutableStateOf(VerificationStatus.VERIFIED) }
    var companyId by remember {
        mutableStateOf(
            account.companyId ?: "RBK-${if (role == PortalRole.STAFF) "STF" else "AGT"}-${(100..999).random()}"
        )
    }
    var passcode by remember { mutableStateOf(account.portalPasscode ?: "${(100000..999999).random()}") }
    var commission by remember { mutableStateOf(account.commissionPerTicketNpr.takeIf { it > 0 }?.toString() ?: "50") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify ${account.applicantName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == VerificationStatus.VERIFIED,
                        onClick = { status = VerificationStatus.VERIFIED },
                        label = { Text("APPROVE") }
                    )
                    FilterChip(
                        selected = status == VerificationStatus.REJECTED,
                        onClick = { status = VerificationStatus.REJECTED },
                        label = { Text("REJECT") }
                    )
                }
                OutlinedTextField(
                    value = companyId,
                    onValueChange = { companyId = it },
                    label = { Text("Assign Company ID") },
                    singleLine = true,
                    modifier = Modifier.testTag("issue_company_id_input")
                )
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text("Assign Portal Password") },
                    singleLine = true,
                    modifier = Modifier.testTag("issue_passcode_input")
                )
                if (role == PortalRole.AGENT) {
                    OutlinedTextField(
                        value = commission,
                        onValueChange = { commission = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Agent Commission / Seat (NPR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        role,
                        status,
                        companyId,
                        passcode,
                        if (role == PortalRole.AGENT) commission.toLongOrNull() ?: 50L else 0L
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EvEmerald)
            ) { Text("Save & Issue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ManagerCustomerEditorDialog(
    record: CustomerRecord?,
    onSave: (String?, String, String, String?, String, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(record?.customerName.orEmpty()) }
    var phone by remember { mutableStateOf(record?.customerPhone.orEmpty()) }
    var email by remember { mutableStateOf(record?.customerEmail.orEmpty()) }
    var route by remember { mutableStateOf(record?.preferredRoute.orEmpty().ifBlank { "Kathmandu -> Janakpur" }) }
    var discount by remember { mutableStateOf((record?.discountPercent ?: 0L).toString()) }
    var note by remember { mutableStateOf(record?.offerNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (record == null) "Add Customer & Offer" else "Edit Customer • ${record.customerName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Customer Full Name") }, singleLine = true)
                OutlinedTextField(
                    phone,
                    { phone = it },
                    label = { Text("Customer Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(email, { email = it }, label = { Text("Email (Optional)") }, singleLine = true)
                OutlinedTextField(route, { route = it }, label = { Text("Preferred Route") }, singleLine = true)
                OutlinedTextField(
                    discount,
                    { discount = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Discount % (0 - 80)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(note, { note = it }, label = { Text("Offer / Promo Note") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        record?.id,
                        name,
                        phone,
                        email.takeIf { it.isNotBlank() },
                        route,
                        (discount.toLongOrNull() ?: 0L).coerceIn(0L, 80L),
                        note
                    )
                },
                enabled = name.trim().length >= 2 && phone.trim().length >= 7
            ) { Text("Save Customer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ManagerVehicleDispatchDialog(
    trip: Trip,
    existing: VehicleDispatch?,
    isBusy: Boolean,
    onSave: (String, String, String, String, Long, DispatchStatus) -> Unit,
    onDismiss: () -> Unit
) {
    var hub by remember {
        mutableStateOf(
            existing?.hubLocation ?: trip.origin.takeIf { it in DefaultYatayatCatalog.HUB_LOCATIONS } ?: "Kathmandu"
        )
    }
    var vehicleNumber by remember { mutableStateOf(existing?.vehicleNumber.orEmpty()) }
    var driverName by remember { mutableStateOf(existing?.driverName.orEmpty()) }
    var driverPhone by remember { mutableStateOf(existing?.driverPhone.orEmpty()) }
    var orderText by remember { mutableStateOf((existing?.queueOrder ?: trip.dispatchOrder).toString()) }
    var status by remember {
        mutableStateOf(DispatchStatus.entries.firstOrNull { it.name == existing?.dispatchStatus } ?: DispatchStatus.ORDERED)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Vehicle & Hub Order") },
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
                    label = { Text("Vehicle Number (e.g. Ba 2 Jha 4821)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                    label = { Text("Dispatch Queue Order #") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
            ) { Text("Save Dispatch") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
