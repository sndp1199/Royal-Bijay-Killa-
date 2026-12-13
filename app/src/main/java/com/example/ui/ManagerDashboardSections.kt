package com.example.ui

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.QrCodeGenerator
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.CompanyConfig
import com.example.model.CustomerRecord
import com.example.model.DefaultYatayatCatalog
import com.example.model.NotificationItem
import com.example.model.ReelItem
import com.example.model.Trip
import com.example.model.VehicleDispatch
import com.example.ui.theme.EvEmerald

fun LazyListScope.managerBookingsAndSeatsContent(
    trips: List<Trip>,
    bookings: List<Booking>,
    selectedTrip: Trip?,
    selectedSeats: Set<String>,
    holdSeatMode: Boolean,
    searchQuery: String,
    isBusy: Boolean,
    onSelectTrip: (Trip?) -> Unit,
    onToggleHoldMode: (Boolean) -> Unit,
    onToggleSeat: (String) -> Unit,
    onOpenCheckout: () -> Unit,
    onSearchChange: (String) -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus, Boolean) -> Unit,
    onSyncBookingToCustomer: (Booking) -> Unit,
    onViewBoardingPass: (Booking) -> Unit
) {
    item {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("11 / 14-Seater EV Seat Console", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    trips.forEach { trip ->
                        FilterChip(
                            selected = selectedTrip?.id == trip.id,
                            onClick = { onSelectTrip(trip) },
                            label = {
                                Text("${trip.origin.take(3)}→${trip.destination.take(3)} ${trip.departureTime} (${trip.vehicleCapacity}S)")
                            }
                        )
                    }
                }
                if (selectedTrip != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !holdSeatMode,
                            onClick = { onToggleHoldMode(false) },
                            label = { Text("Book Seats") }
                        )
                        FilterChip(
                            selected = holdSeatMode,
                            onClick = { onToggleHoldMode(true) },
                            label = { Text("Hold / Unhold Seats") }
                        )
                    }
                    EvSeatChart(
                        trip = selectedTrip,
                        selectedSeats = if (holdSeatMode) emptySet() else selectedSeats,
                        onToggleSeat = onToggleSeat
                    )
                    if (!holdSeatMode) {
                        Button(
                            onClick = onOpenCheckout,
                            enabled = selectedSeats.isNotEmpty() && !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = EvEmerald)
                        ) {
                            Text(
                                if (selectedSeats.isEmpty()) "Tap blue seats to book for passenger"
                                else "Book ${selectedSeats.size} Seat(s) • Pay Rs. 200+ Advance"
                            )
                        }
                    } else {
                        Text(
                            text = "Hold mode active: Tap any available or held seat above to block/unblock it in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    item {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Search all bookings (name, phone, PNR)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    items(bookings, key = { "mgr_bk_${it.id}" }) { booking ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(booking.pnrCode, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    AssistChip(onClick = {}, label = { Text("${booking.bookingStatus} • ${booking.paymentStatus}") })
                }
                Text("${booking.passengerName} (${booking.passengerPhone})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${booking.origin} → ${booking.destination} • ${booking.departureDate} ${booking.departureTime}", style = MaterialTheme.typography.bodySmall)
                Text("Seats: ${booking.seats.joinToString(", ")} • Paid Rs. ${booking.advancePaidNpr} • Due Rs. ${booking.remainingDueNpr}", style = MaterialTheme.typography.labelMedium, color = EvEmerald)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (booking.bookingStatus == BookingStatus.CONFIRMED.name) {
                        Button(
                            onClick = { onUpdateBookingStatus(booking, BookingStatus.BOARDED, true) },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Board & Full Pay")
                        }
                        OutlinedButton(
                            onClick = { onUpdateBookingStatus(booking, BookingStatus.CANCELLED, false) },
                            enabled = !isBusy
                        ) { Text("Cancel") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onViewBoardingPass(booking) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("QR Pass")
                    }
                    OutlinedButton(onClick = { onSyncBookingToCustomer(booking) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save to CRM")
                    }
                }
            }
        }
    }
}

fun LazyListScope.managerFleetVehiclesContent(
    trips: List<Trip>,
    dispatchesByTrip: Map<String, VehicleDispatch>,
    onEditDispatch: (Trip) -> Unit,
    onDeleteDispatch: (String) -> Unit
) {
    item {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Manager & Staff Vehicle Dispatch: Enter available vehicle registration numbers at each hub and set departure order. Hidden from passengers and agents.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
    }

    items(trips, key = { "mgr_fleet_${it.id}" }) { trip ->
        val dispatch = dispatchesByTrip[trip.id]
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Order #${dispatch?.queueOrder ?: trip.dispatchOrder} • ${trip.origin} → ${trip.destination}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    AssistChip(onClick = {}, label = { Text(dispatch?.dispatchStatus ?: "UNASSIGNED") })
                }
                Text("${trip.departureDate} ${trip.departureTime} • ${trip.vehicleCapacity}-Seater EV", style = MaterialTheme.typography.bodySmall)
                if (dispatch != null) {
                    Text(
                        "Vehicle: ${dispatch.vehicleNumber} • Hub: ${dispatch.hubLocation} • Driver: ${dispatch.driverName} (${dispatch.driverPhone})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EvEmerald
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onEditDispatch(trip) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (dispatch == null) "Assign Vehicle & Order" else "Edit Vehicle / Order")
                    }
                    if (dispatch != null) {
                        IconButton(onClick = { onDeleteDispatch(trip.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear vehicle assignment", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

fun LazyListScope.managerCustomersContent(
    customers: List<CustomerRecord>,
    bookings: List<Booking>,
    onAddCustomer: () -> Unit,
    onEditCustomer: (CustomerRecord) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onSyncBookingToCustomer: (Booking) -> Unit
) {
    item {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.People, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Manager-Only CRM: Saved passenger details for future offers & loyalty discounts. Only Manager can view or edit.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onAddCustomer, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Customer")
            }
            if (bookings.isNotEmpty()) {
                OutlinedButton(
                    onClick = { bookings.forEach { onSyncBookingToCustomer(it) } },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sync All (${bookings.size})")
                }
            }
        }
    }

    items(customers, key = { it.id }) { cust ->
        val context = LocalContext.current
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(cust.customerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    AssistChip(onClick = { onEditCustomer(cust) }, label = { Text("${cust.discountPercent}% Offer") })
                }
                Text("Phone: ${cust.customerPhone} • Route: ${cust.preferredRoute}", style = MaterialTheme.typography.bodySmall)
                Text("Rides: ${cust.totalBookings} • Advance Paid: Rs. ${cust.totalAdvancePaidNpr}", style = MaterialTheme.typography.labelMedium, color = EvEmerald)
                if (cust.offerNote.isNotBlank()) {
                    Text("Offer: ${cust.offerNote}", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onEditCustomer(cust) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit & Offer")
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${cust.customerPhone}")))
                        }
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call ${cust.customerName}", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call")
                    }
                    IconButton(onClick = { onDeleteCustomer(cust.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete customer", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

fun LazyListScope.managerAlertsAndConfigContent(
    notifications: List<NotificationItem>,
    companyConfig: CompanyConfig,
    isBusy: Boolean,
    onSendNotification: (String, String, String, String) -> Unit,
    onDeleteNotification: (String) -> Unit,
    onUpdateConfig: (String, List<String>, String, String) -> Unit,
    onOpenQrDialog: () -> Unit
) {
    item {
        NotificationComposerCard(isBusy = isBusy, onSend = onSendNotification)
    }

    if (notifications.isNotEmpty()) {
        item {
            Text("Published Notifications (${notifications.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(notifications, key = { "mgr_notif_${it.id}" }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(item.message, style = MaterialTheme.typography.bodySmall)
                        Text("${item.targetAudience} • ${item.priority}", style = MaterialTheme.typography.labelSmall, color = EvEmerald)
                    }
                    IconButton(onClick = { onDeleteNotification(item.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete notification", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    item {
        CompanyConfigEditorCard(
            companyConfig = companyConfig,
            isBusy = isBusy,
            onSave = onUpdateConfig,
            onOpenQrDialog = onOpenQrDialog
        )
    }
}

@Composable
private fun NotificationComposerCard(
    isBusy: Boolean,
    onSend: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("ALL") }
    var priority by remember { mutableStateOf("NORMAL") }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Campaign, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Broadcast Real-Time Notification", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Notification Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("notif_title_input")
            )
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Message to Passengers / Staff / Agents") },
                modifier = Modifier.fillMaxWidth().testTag("notif_message_input")
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "PASSENGERS", "STAFF", "AGENTS").forEach { aud ->
                    FilterChip(selected = audience == aud, onClick = { audience = aud }, label = { Text(aud) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("NORMAL", "URGENT", "OFFER").forEach { pr ->
                    FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(pr) })
                }
            }
            Button(
                onClick = {
                    onSend(title, message, audience, priority)
                    title = ""
                    message = ""
                },
                enabled = !isBusy && title.isNotBlank() && message.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("send_notif_button")
            ) { Text("Publish Notification") }
        }
    }
}

@Composable
private fun CompanyConfigEditorCard(
    companyConfig: CompanyConfig,
    isBusy: Boolean,
    onSave: (String, List<String>, String, String) -> Unit,
    onOpenQrDialog: () -> Unit
) {
    var apkUrl by remember(companyConfig.apkDownloadUrl) { mutableStateOf(companyConfig.apkDownloadUrl) }
    var ktmPhones by remember(companyConfig.kathmanduPhones) { mutableStateOf(companyConfig.kathmanduPhones.joinToString(", ")) }
    var bdbPhone by remember(companyConfig.bardibasPhone) { mutableStateOf(companyConfig.bardibasPhone) }
    var jkpPhone by remember(companyConfig.janakpurPhone) { mutableStateOf(companyConfig.janakpurPhone) }
    val qrBitmap = remember(apkUrl) { QrCodeGenerator.generateQrBitmap(apkUrl, 260) }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("APK Download QR & Hub Contacts", style = MaterialTheme.typography.titleMedium)
            }
            if (qrBitmap != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color.White, shadowElevation = 2.dp) {
                        Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "APK QR Preview", modifier = Modifier.size(84.dp).padding(6.dp))
                    }
                    OutlinedButton(onClick = onOpenQrDialog, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Full APK QR Code")
                    }
                }
            }
            OutlinedTextField(apkUrl, { apkUrl = it }, label = { Text("APK Download URL (encoded in QR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(ktmPhones, { ktmPhones = it }, label = { Text("Kathmandu Phones (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(bdbPhone, { bdbPhone = it }, label = { Text("Bardibas WhatsApp Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(jkpPhone, { jkpPhone = it }, label = { Text("Janakpur Contact Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val list = ktmPhones.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(apkUrl, list.ifEmpty { DefaultYatayatCatalog.KATHMANDU_PHONES }, bdbPhone, jkpPhone)
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save Company Settings") }
        }
    }
}

fun LazyListScope.managerReelsContent(
    reels: List<ReelItem>,
    builtInHidden: Boolean,
    isBusy: Boolean,
    onUploadPickedReel: (String, String, Uri) -> Unit,
    onUploadUrlReel: (String, String, String) -> Unit,
    onDeleteReel: (ReelItem) -> Unit,
    onRestoreDefaultReel: () -> Unit
) {
    item {
        ManagerReelUploadCard(
            isBusy = isBusy,
            builtInHidden = builtInHidden,
            onUploadPickedReel = onUploadPickedReel,
            onUploadUrlReel = onUploadUrlReel,
            onRestoreDefaultReel = onRestoreDefaultReel
        )
    }

    item {
        Text("Published EV Reels (${reels.size})", style = MaterialTheme.typography.titleMedium)
    }

    if (reels.isEmpty()) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No active reels right now. Pick a video from your device or paste a video link above.",
                    modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        items(reels, key = { "mgr_reel_${it.id}" }) { reel ->
            var showPreview by remember { mutableStateOf(false) }
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(reel.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (reel.caption.isNotBlank()) {
                                Text(
                                    text = reel.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (reel.isBuiltIn) "Built-in EV Reel" else if (reel.id.startsWith("local_reel_")) "Device Uploaded Video" else "Cloud Reel Link",
                                style = MaterialTheme.typography.labelSmall,
                                color = EvEmerald
                            )
                        }
                        IconButton(
                            onClick = { onDeleteReel(reel) },
                            modifier = Modifier.testTag("delete_reel_${reel.id}")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete reel ${reel.title}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showPreview = !showPreview },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showPreview) "Hide Video" else "Preview Reel")
                        }
                        OutlinedButton(
                            onClick = { onDeleteReel(reel) }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    if (showPreview) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.parse(reel.videoUrl))
                                        val controller = MediaController(ctx)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerReelUploadCard(
    isBusy: Boolean,
    builtInHidden: Boolean,
    onUploadPickedReel: (String, String, Uri) -> Unit,
    onUploadUrlReel: (String, String, String) -> Unit,
    onRestoreDefaultReel: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadPickedReel(
                title.trim().ifBlank { "Royal Bijay EV Van Reel" },
                caption.trim(),
                uri
            )
            title = ""
            caption = ""
        }
    }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Upload EV Story Reel", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Manager can pick a video reel from the phone or publish a video link, and delete any reel below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Reel Title (e.g. Kathmandu–Bardibas EV)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("reel_title_input")
            )
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                label = { Text("Short Caption (Optional)") },
                modifier = Modifier.fillMaxWidth().testTag("reel_caption_input")
            )
            Button(
                onClick = {
                    videoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("pick_upload_reel_button")
            ) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick & Upload Video from Phone")
            }
            OutlinedTextField(
                value = videoUrl,
                onValueChange = { videoUrl = it },
                label = { Text("Or Video Link (https://...mp4)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("reel_url_input")
            )
            OutlinedButton(
                onClick = {
                    onUploadUrlReel(title, caption, videoUrl)
                    title = ""
                    caption = ""
                    videoUrl = ""
                },
                enabled = !isBusy && title.trim().length >= 2 && videoUrl.trim().length >= 5,
                modifier = Modifier.fillMaxWidth().testTag("upload_reel_url_button")
            ) {
                Text("Publish Video Link Reel")
            }
            if (builtInHidden) {
                OutlinedButton(
                    onClick = onRestoreDefaultReel,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore Default EV Story Reel")
                }
            }
        }
    }
}

