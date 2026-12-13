package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.QrCodeGenerator
import com.example.model.Booking
import com.example.model.DefaultYatayatCatalog
import com.example.model.PaymentMethod
import com.example.model.Trip
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDark
import com.example.ui.theme.SeatAvailable
import com.example.ui.theme.SeatAvailableBorder
import com.example.ui.theme.SeatBlocked
import com.example.ui.theme.SeatBlockedInk
import com.example.ui.theme.SeatBooked
import com.example.ui.theme.SeatBookedInk
import com.example.ui.theme.SeatSelected
import kotlin.math.roundToLong

@Composable
fun EvSeatChart(
    trip: Trip,
    selectedSeats: Set<String>,
    onToggleSeat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val capacity = trip.vehicleCapacity.toInt()
    val bookableCapacity = DefaultYatayatCatalog.bookableSeatCount(capacity)
    val booked = remember(trip.bookedSeats) { trip.bookedSeats.toSet() }
    val blocked = remember(trip.blockedSeats) { trip.blockedSeats.toSet() }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${capacity}-Seater EV (${bookableCapacity} Seats + Driver)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${trip.origin} → ${trip.destination} • ${trip.departureTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = EvEmerald.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    val freeCount = (bookableCapacity - booked.size - blocked.size).coerceAtLeast(0)
                    Text(
                        text = "$freeCount Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = EvEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SeatLegendChip("Free", SeatAvailable, SeatAvailableBorder)
                SeatLegendChip("Selected", SeatSelected, RoyalNavy)
                SeatLegendChip("Confirmed", SeatBooked, SeatBookedInk)
                SeatLegendChip("Held", SeatBlocked, SeatBlockedInk)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // EV Cabin Frame
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Front Row: Left side Seat A, Right side Driver seat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SeatTile(
                            code = "A",
                            isBooked = "A" in booked,
                            isBlocked = "A" in blocked,
                            isSelected = "A" in selectedSeats,
                            onClick = { onToggleSeat("A") },
                            modifier = Modifier.width(72.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.DirectionsBus,
                                    contentDescription = "Right side Driver Seat",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DRIVER (Right)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Cabin rows:
                    // Row 1: 1, 2, 3 | Row 2: 4, 5, 6 | Back Row: 7, 8, 9 (11-seater = A + 1..9 + Driver)
                    // For 14-seater: Row 3: 7, 8, 9 | Back Row: 10, 11, 12 (A + 1..12 + Driver)
                    if (capacity == 11) {
                        CabinRowThree(listOf("1", "2", "3"), booked, blocked, selectedSeats, onToggleSeat)
                        CabinRowThree(listOf("4", "5", "6"), booked, blocked, selectedSeats, onToggleSeat)
                        CabinRowBackThree(listOf("7", "8", "9"), booked, blocked, selectedSeats, onToggleSeat)
                    } else {
                        CabinRowThree(listOf("1", "2", "3"), booked, blocked, selectedSeats, onToggleSeat)
                        CabinRowThree(listOf("4", "5", "6"), booked, blocked, selectedSeats, onToggleSeat)
                        CabinRowThree(listOf("7", "8", "9"), booked, blocked, selectedSeats, onToggleSeat)
                        CabinRowBackThree(listOf("10", "11", "12"), booked, blocked, selectedSeats, onToggleSeat)
                    }
                }
            }
        }
    }
}

@Composable
private fun CabinRowBackThree(
    codes: List<String>,
    booked: Set<String>,
    blocked: Set<String>,
    selectedSeats: Set<String>,
    onToggleSeat: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        codes.forEach { code ->
            SeatTile(
                code = code,
                isBooked = code in booked,
                isBlocked = code in blocked,
                isSelected = code in selectedSeats,
                onClick = { onToggleSeat(code) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CabinRowThree(
    codes: List<String>,
    booked: Set<String>,
    blocked: Set<String>,
    selectedSeats: Set<String>,
    onToggleSeat: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SeatTile(codes[0], codes[0] in booked, codes[0] in blocked, codes[0] in selectedSeats, { onToggleSeat(codes[0]) }, Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        SeatTile(codes[1], codes[1] in booked, codes[1] in blocked, codes[1] in selectedSeats, { onToggleSeat(codes[1]) }, Modifier.weight(1f))
        Spacer(modifier = Modifier.width(24.dp)) // Aisle gap
        SeatTile(codes[2], codes[2] in booked, codes[2] in blocked, codes[2] in selectedSeats, { onToggleSeat(codes[2]) }, Modifier.weight(1f))
    }
}

@Composable
private fun CabinRowFour(
    codes: List<String>,
    booked: Set<String>,
    blocked: Set<String>,
    selectedSeats: Set<String>,
    onToggleSeat: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        codes.forEach { code ->
            SeatTile(
                code = code,
                isBooked = code in booked,
                isBlocked = code in blocked,
                isSelected = code in selectedSeats,
                onClick = { onToggleSeat(code) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SeatTile(
    code: String,
    isBooked: Boolean,
    isBlocked: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isBooked -> SeatBooked
        isBlocked -> SeatBlocked
        isSelected -> SeatSelected
        else -> SeatAvailable
    }
    val borderColor = when {
        isBooked -> SeatBookedInk.copy(alpha = 0.4f)
        isBlocked -> SeatBlockedInk.copy(alpha = 0.5f)
        isSelected -> RoyalNavyDark
        else -> SeatAvailableBorder
    }
    val textColor = when {
        isBooked -> SeatBookedInk
        isBlocked -> SeatBlockedInk
        isSelected -> Color.White
        else -> RoyalNavy
    }
    val statusLabel = when {
        isBooked -> "Booked"
        isBlocked -> "Reserved"
        isSelected -> "Selected"
        else -> "Available"
    }

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = !isBooked && !isBlocked, onClick = onClick)
            .testTag("seat_tile_$code")
            .semantics { contentDescription = "Seat $code, $statusLabel" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun SeatLegendChip(label: String, bg: Color, border: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurePaymentCheckoutSheet(
    trip: Trip,
    selectedSeats: List<String>,
    defaultName: String,
    isBusy: Boolean,
    isAgentSale: Boolean,
    agentCommissionPerTicket: Long,
    onConfirmAndPay: (
        passengerName: String,
        passengerPhone: String,
        pickupPoint: String,
        advancePaidNpr: Long,
        paymentMethod: PaymentMethod
    ) -> Unit,
    onDismiss: () -> Unit,
    savedPhone: String = "",
    savedPickup: String = ""
) {
    val totalFare = trip.fareNpr * selectedSeats.size
    val fixedAdvance = DefaultYatayatCatalog.FIXED_ADVANCE_NPR.coerceAtMost(totalFare)
    val isBardibasTrip = trip.origin.equals("Bardibas", ignoreCase = true) ||
        trip.destination.equals("Bardibas", ignoreCase = true)

    var passengerName by remember { mutableStateOf(defaultName) }
    var passengerPhone by remember { mutableStateOf(savedPhone) }
    var pickupPoint by remember { mutableStateOf(savedPickup.ifBlank { trip.origin }) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.ESEWA) }
    var walletPinLast4 by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = EvEmerald)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (isAgentSale) "Agent Ticket Checkout" else "Fixed Rs. 200 Seat Booking",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Seats ${selectedSeats.joinToString(", ")} • ${trip.origin} → ${trip.destination}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isBardibasTrip) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = DefaultYatayatCatalog.BARDIBAS_SERVICE_NOTE,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            OutlinedTextField(
                value = passengerName,
                onValueChange = { passengerName = it; validationError = null },
                label = { Text("Passenger Full Name") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_name_input")
            )

            OutlinedTextField(
                value = passengerPhone,
                onValueChange = { passengerPhone = it; validationError = null },
                label = { Text("Mobile Number (98XXXXXXXX)") },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_phone_input")
            )

            OutlinedTextField(
                value = pickupPoint,
                onValueChange = { pickupPoint = it },
                label = {
                    Text(
                        if (isBardibasTrip) "Pickup / Drop Point (Near Bardibas areas only)"
                        else "Pickup / Boarding Point"
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_pickup_input")
            )

            if (!isAgentSale) {
                Text(
                    text = "Your name & mobile number are saved in-app for faster booking and Manager offers.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Fixed Rs. 200 Advance Payment Summary
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Fare", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Rs. $totalFare",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fixed Advance Pay Now (Only)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Rs. $fixedAdvance",
                            style = MaterialTheme.typography.titleMedium,
                            color = EvEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Balance due on boarding: Rs. ${totalFare - fixedAdvance}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Cancellation Policy: Rs. 200 fixed advance seat booking. If you cancel your seat, Rs. 100 is deducted (you do NOT get Rs. 100 back).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    if (isAgentSale) {
                        Text(
                            text = "Agent Commission Earned: Rs. ${agentCommissionPerTicket * selectedSeats.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EvEmerald
                        )
                    }
                }
            }

            Text("Select Payment Gateway", style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.entries.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { method ->
                            val isChosen = selectedMethod == method
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isChosen) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isChosen) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .clickable { selectedMethod = method }
                                    .testTag("gateway_${method.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (method == PaymentMethod.CARD) Icons.Default.CreditCard
                                        else Icons.Default.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = method.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedMethod != PaymentMethod.CASH_AT_COUNTER) {
                OutlinedTextField(
                    value = walletPinLast4,
                    onValueChange = { if (it.length <= 6) walletPinLast4 = it; validationError = null },
                    label = { Text("${selectedMethod.displayName} Verification Code / MPIN") },
                    leadingIcon = { Icon(Icons.Default.Security, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gateway_mpin_input")
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    when {
                        passengerName.trim().length < 2 ->
                            validationError = "Please enter passenger full name."
                        passengerPhone.trim().length < 7 ->
                            validationError = "Please enter a valid phone number."
                        selectedMethod != PaymentMethod.CASH_AT_COUNTER && walletPinLast4.trim().length < 4 ->
                            validationError = "Enter 4-6 digit gateway verification code / MPIN."
                        else -> {
                            onConfirmAndPay(
                                passengerName.trim(),
                                passengerPhone.trim(),
                                pickupPoint.trim().ifBlank { trip.origin },
                                fixedAdvance,
                                selectedMethod
                            )
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_pay_button"),
                colors = ButtonDefaults.buttonColors(containerColor = EvEmerald)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = "Pay Fixed Rs. $fixedAdvance & Confirm Seat(s)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun DigitalBoardingPassDialog(
    booking: Booking,
    onDismiss: () -> Unit
) {
    val qrPayload = remember(booking.pnrCode) {
        "RBK|PNR:${booking.pnrCode}|${booking.origin}-${booking.destination}|${booking.departureDate} ${booking.departureTime}|Seats:${booking.seats.joinToString(",")}|Paid:Rs.${booking.advancePaidNpr}"
    }
    val qrBitmap = remember(qrPayload) { QrCodeGenerator.generateQrBitmap(qrPayload, 420) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(EvEmerald.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EvEmerald)
            }
        },
        title = {
            Text(
                text = "Seat Confirmed • ${booking.pnrCode}",
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${booking.origin} → ${booking.destination}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${booking.departureDate} at ${booking.departureTime} (${booking.vehicleCapacity}-Seater EV)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(160.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Boarding Pass QR Code",
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Passenger: ${booking.passengerName} (${booking.passengerPhone})", style = MaterialTheme.typography.bodySmall)
                        Text("Seats: ${booking.seats.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = EvEmerald)
                        Text("Pickup: ${booking.pickupPoint}", style = MaterialTheme.typography.bodySmall)
                        Text("Paid: Rs. ${booking.advancePaidNpr} via ${booking.paymentMethod} (${booking.paymentReference})", style = MaterialTheme.typography.bodySmall)
                        Text("Remaining Due on Boarding: Rs. ${booking.remainingDueNpr}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "Note: Vehicle registration is assigned by hub staff prior to departure.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Done")
            }
        }
    )
}
