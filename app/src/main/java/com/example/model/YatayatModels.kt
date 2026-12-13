package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SeatLayoutType(val capacity: Int, val bookableSeats: Int, val label: String) {
    EV_11_SEATER(11, 10, "11-Seater EV (10 Seats + Driver)"),
    EV_14_SEATER(14, 13, "14-Seater EV (13 Seats + Driver)");

    companion object {
        fun fromCapacity(capacity: Int): SeatLayoutType =
            entries.firstOrNull { it.capacity == capacity } ?: EV_11_SEATER
    }
}

enum class BookingStatus { CONFIRMED, BOARDED, CANCELLED }
enum class PaymentStatus { ADVANCE_PAID, FULL_PAID, REFUNDED }
enum class PaymentMethod(val displayName: String) {
    ESEWA("eSewa Wallet"),
    KHALTI("Khalti Digital"),
    CONNECT_IPS("ConnectIPS Bank"),
    CARD("Visa / Debit Card"),
    CASH_AT_COUNTER("Counter Advance")
}

enum class PortalRole(val label: String) { STAFF("Company Staff"), AGENT("Ticket Agent") }
enum class VerificationStatus { PENDING, VERIFIED, REJECTED }
enum class DispatchStatus { AVAILABLE, ORDERED, DISPATCHED }
enum class TripStatus { SCHEDULED, BOARDING, DEPARTED, CANCELLED }

@Keep
@IgnoreExtraProperties
data class RouteItem(
    @DocumentId val id: String = "",
    val origin: String = "",
    val destination: String = "",
    val fareNpr: Long = 0L,
    val serviceHoursLabel: String = "",
    val durationEstimate: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Trip(
    @DocumentId val id: String = "",
    val routeId: String = "",
    val origin: String = "",
    val destination: String = "",
    val departureDate: String = "",
    val departureTime: String = "",
    val vehicleCapacity: Long = 14L,
    val fareNpr: Long = 0L,
    val bookedSeats: List<String> = emptyList(),
    val blockedSeats: List<String> = emptyList(),
    val dispatchOrder: Long = 1L,
    val status: String = TripStatus.SCHEDULED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pnrCode: String = "",
    val tripId: String = "",
    val routeId: String = "",
    val origin: String = "",
    val destination: String = "",
    val departureDate: String = "",
    val departureTime: String = "",
    val vehicleCapacity: Long = 14L,
    val seats: List<String> = emptyList(),
    val passengerName: String = "",
    val passengerPhone: String = "",
    val pickupPoint: String = "",
    val totalFareNpr: Long = 0L,
    val advancePaidNpr: Long = 200L,
    val remainingDueNpr: Long = 0L,
    val paymentMethod: String = PaymentMethod.ESEWA.name,
    val paymentReference: String = "",
    val paymentStatus: String = PaymentStatus.ADVANCE_PAID.name,
    val bookingStatus: String = BookingStatus.CONFIRMED.name,
    val bookedByRole: String = "PASSENGER",
    val agentCompanyId: String? = null,
    val agentCommissionNpr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val cancellationDeductionNpr: Long
        get() = DefaultYatayatCatalog.CANCELLATION_DEDUCTION_NPR.coerceAtMost(advancePaidNpr)

    @get:Exclude
    val refundableOnCancelNpr: Long
        get() = (advancePaidNpr - cancellationDeductionNpr).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class PortalAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicantName: String = "",
    val applicantEmail: String = "",
    val phone: String = "",
    val citizenshipNo: String = "",
    val hubLocation: String = "Kathmandu",
    val role: String = PortalRole.STAFF.name,
    val status: String = VerificationStatus.PENDING.name,
    val idPhotoUri: String? = null,
    val companyId: String? = null,
    val portalPasscode: String? = null,
    val commissionPerTicketNpr: Long = 0L,
    val verifiedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VehicleDispatch(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val hubLocation: String = "Kathmandu",
    val vehicleNumber: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val queueOrder: Long = 1L,
    val dispatchStatus: String = DispatchStatus.AVAILABLE.name,
    val assignedByUid: String = "",
    val assignedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerRecord(
    @DocumentId val id: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String? = null,
    val preferredRoute: String = "",
    val totalBookings: Long = 1L,
    val totalAdvancePaidNpr: Long = 0L,
    val discountPercent: Long = 0L,
    val offerNote: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val targetAudience: String = "ALL",
    val priority: String = "NORMAL",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanyConfig(
    @DocumentId val id: String = "",
    val apkDownloadUrl: String = DefaultYatayatCatalog.DEFAULT_APK_DOWNLOAD_URL,
    val kathmanduPhones: List<String> = DefaultYatayatCatalog.KATHMANDU_PHONES,
    val bardibasPhone: String = DefaultYatayatCatalog.BARDIBAS_PHONE,
    val janakpurPhone: String = DefaultYatayatCatalog.JANAKPUR_PHONE,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReelItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val caption: String = "",
    val videoUrl: String = "",
    val isBuiltIn: Boolean = false,
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DefaultYatayatCatalog {
    const val COMPANY_NAME = "Royal Bijay Killa Yatayat"
    const val MANAGER_EMAIL = "sandipphuyal444@gmail.com"
    const val MIN_ADVANCE_NPR = 200L
    const val FIXED_ADVANCE_NPR = 200L
    const val CANCELLATION_DEDUCTION_NPR = 100L
    const val BARDIBAS_SERVICE_NOTE =
        "Bardibas vehicle provides pickup and drop service only near Bardibas areas."
    const val DEFAULT_APK_DOWNLOAD_URL =
        "https://ais-pre-ko2eacns5wlzdrdnyuhicj-987313042097.asia-northeast1.run.app"

    val HUB_LOCATIONS = listOf("Kathmandu", "Sindhuli", "Bardibas", "Janakpur")
    val ALL_STOPS = listOf("Kathmandu", "Khurkot", "Sindhuli", "Bardibas", "Janakpur")

    val KATHMANDU_PHONES = listOf("9763444533", "9864048444")
    const val BARDIBAS_PHONE = "9715615151"
    const val JANAKPUR_PHONE = "9844053863"

    data class ServiceWindow(
        val origin: String,
        val hoursLabel: String,
        val departures: List<String>,
        val notes: String
    )

    val SERVICE_WINDOWS = listOf(
        ServiceWindow(
            origin = "Kathmandu",
            hoursLabel = "5:30 AM – 3:00 PM",
            departures = listOf("05:30 AM", "07:00 AM", "09:00 AM", "11:00 AM", "01:00 PM", "03:00 PM"),
            notes = "Frequent AC EV vans via BP Highway"
        ),
        ServiceWindow(
            origin = "Bardibas",
            hoursLabel = "5:30 AM – 3:00 PM",
            departures = listOf("05:30 AM", "07:30 AM", "09:30 AM", "11:30 AM", "01:30 PM", "03:00 PM"),
            notes = "Pickup & drop service available only near Bardibas areas • WhatsApp desk"
        ),
        ServiceWindow(
            origin = "Sindhuli",
            hoursLabel = "5:00 AM – 3:00 PM",
            departures = listOf("05:00 AM", "07:00 AM", "09:30 AM", "12:00 PM", "03:00 PM"),
            notes = "Early 5:00 AM hill departure"
        ),
        ServiceWindow(
            origin = "Janakpur",
            hoursLabel = "4 Services: 7:30 AM – 11:00 PM",
            departures = listOf("07:30 AM", "12:30 PM", "05:30 PM", "11:00 PM"),
            notes = "4 daily EV services including night departure"
        )
    )

    val DEFAULT_ROUTES: List<RouteItem> = listOf(
        RouteItem("ktm_jkp", "Kathmandu", "Janakpur", 1000L, "5:30 AM – 3:00 PM", "7h 00m", true),
        RouteItem("ktm_bdb", "Kathmandu", "Bardibas", 999L, "5:30 AM – 3:00 PM", "5h 45m", true),
        RouteItem("ktm_snd", "Kathmandu", "Sindhuli", 800L, "5:30 AM – 3:00 PM", "4h 30m", true),
        RouteItem("ktm_khk", "Kathmandu", "Khurkot", 500L, "5:30 AM – 3:00 PM", "3h 15m", true),
        RouteItem("jkp_ktm", "Janakpur", "Kathmandu", 1000L, "4 Services (7:30 AM – 11:00 PM)", "7h 00m", true),
        RouteItem("bdb_khk", "Bardibas", "Khurkot", 500L, "5:30 AM – 3:00 PM", "2h 30m", true),
        RouteItem("bdb_ktm", "Bardibas", "Kathmandu", 999L, "5:30 AM – 3:00 PM", "5h 45m", true),
        RouteItem("snd_khk", "Sindhuli", "Khurkot", 400L, "5:00 AM – 3:00 PM", "1h 15m", true),
        RouteItem("snd_ktm", "Sindhuli", "Kathmandu", 800L, "5:00 AM – 3:00 PM", "4h 30m", true)
    )

    fun bookableSeatCount(capacity: Int): Int =
        if (capacity == 11) 10 else 13

    fun seatLabelsForCapacity(capacity: Int): List<String> =
        if (capacity == 11) {
            // Right: Driver (1) | Left: A (1) | Row 1: 1,2,3 | Row 2: 4,5,6 | Back Row: 7,8,9 (10 + Driver = 11)
            listOf("A", "1", "2", "3", "4", "5", "6", "7", "8", "9")
        } else {
            // Right: Driver (1) | Left: A (1) | Row 1: 1,2,3 | Row 2: 4,5,6 | Row 3: 7,8,9 | Back Row: 10,11,12 (13 + Driver = 14)
            listOf("A", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12")
        }

    fun defaultTripsForDate(dateStr: String): List<Trip> {
        val list = mutableListOf<Trip>()
        var order = 1L
        DEFAULT_ROUTES.forEach { route ->
            val window = SERVICE_WINDOWS.firstOrNull { it.origin == route.origin }
            val firstDeparture = window?.departures?.firstOrNull() ?: "05:30 AM"
            list.add(
                Trip(
                    id = "${route.id}_${dateStr.replace("-", "")}_ev11",
                    routeId = route.id,
                    origin = route.origin,
                    destination = route.destination,
                    departureDate = dateStr,
                    departureTime = firstDeparture,
                    vehicleCapacity = 11L,
                    fareNpr = route.fareNpr,
                    bookedSeats = emptyList(),
                    blockedSeats = emptyList(),
                    dispatchOrder = order++,
                    status = TripStatus.SCHEDULED.name
                )
            )
        }
        return list
    }
}
