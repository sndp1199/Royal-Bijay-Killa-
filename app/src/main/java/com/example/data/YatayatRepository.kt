package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.CompanyConfig
import com.example.model.CustomerRecord
import com.example.model.DefaultYatayatCatalog
import com.example.model.DispatchStatus
import com.example.model.NotificationItem
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.PortalAccount
import com.example.model.PortalRole
import com.example.model.ReelItem
import com.example.model.RouteItem
import com.example.model.Trip
import com.example.model.TripStatus
import com.example.model.VehicleDispatch
import com.example.model.VerificationStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class YatayatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Query.safeSnapshots(
        path: String,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            snapshots()
                .map { querySnapshot -> mapper(querySnapshot.documents) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoutes(): Flow<List<RouteItem>> =
        db.collection("routes")
            .safeSnapshots("routes") { docs ->
                docs.mapNotNull {
                    it.toObject(RouteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeTrips(): Flow<List<Trip>> =
        db.collection("trips")
            .safeSnapshots("trips") { docs ->
                docs.mapNotNull {
                    it.toObject(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeMyBookings(userId: String): Flow<List<Booking>> =
        db.collection("bookings")
            .whereEqualTo("userId", userId)
            .safeSnapshots("bookings") { docs ->
                docs.mapNotNull {
                    it.toObject(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeAllBookings(): Flow<List<Booking>> =
        db.collection("bookings")
            .safeSnapshots("bookings") { docs ->
                docs.mapNotNull {
                    it.toObject(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeMyPortalAccount(userId: String): Flow<PortalAccount?> = flow {
        val path = "portal_accounts/$userId"
        emitAll(
            db.collection("portal_accounts").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PortalAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllPortalAccounts(): Flow<List<PortalAccount>> =
        db.collection("portal_accounts")
            .safeSnapshots("portal_accounts") { docs ->
                docs.mapNotNull {
                    it.toObject(PortalAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeVehicleDispatches(): Flow<List<VehicleDispatch>> =
        db.collection("vehicle_dispatches")
            .safeSnapshots("vehicle_dispatches") { docs ->
                docs.mapNotNull {
                    it.toObject(VehicleDispatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeCustomerRecords(): Flow<List<CustomerRecord>> =
        db.collection("customer_records")
            .safeSnapshots("customer_records") { docs ->
                docs.mapNotNull {
                    it.toObject(CustomerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeNotifications(): Flow<List<NotificationItem>> =
        db.collection("notifications")
            .safeSnapshots("notifications") { docs ->
                docs.mapNotNull {
                    it.toObject(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeReels(): Flow<List<ReelItem>> =
        db.collection("reels")
            .safeSnapshots("reels") { docs ->
                docs.mapNotNull {
                    it.toObject(ReelItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeCompanyConfig(): Flow<CompanyConfig> = flow {
        val uid = requireUserId()
        val path = "company_settings/config"
        emitAll(
            db.collection("company_settings").document("config")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CompanyConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: CompanyConfig()
                    } else CompanyConfig()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // --- Manager Bootstrap / Seeding ---
    suspend fun seedDefaultCatalogIfEmpty(todayStr: String, tomorrowStr: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val routesSnap = db.collection("routes").limit(1).get().await()
            if (routesSnap.isEmpty) {
                val batch = db.batch()
                DefaultYatayatCatalog.DEFAULT_ROUTES.forEach { route ->
                    val ref = db.collection("routes").document(route.id)
                    batch.set(
                        ref,
                        mapOf(
                            "origin" to route.origin,
                            "destination" to route.destination,
                            "fareNpr" to route.fareNpr,
                            "serviceHoursLabel" to route.serviceHoursLabel,
                            "durationEstimate" to route.durationEstimate,
                            "active" to route.active,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            val tripsSnap = db.collection("trips").limit(1).get().await()
            if (tripsSnap.isEmpty) {
                val defaultTrips = DefaultYatayatCatalog.defaultTripsForDate(todayStr) +
                    DefaultYatayatCatalog.defaultTripsForDate(tomorrowStr)
                val batch = db.batch()
                defaultTrips.forEach { trip ->
                    val ref = db.collection("trips").document(trip.id)
                    batch.set(
                        ref,
                        mapOf(
                            "routeId" to trip.routeId,
                            "origin" to trip.origin,
                            "destination" to trip.destination,
                            "departureDate" to trip.departureDate,
                            "departureTime" to trip.departureTime,
                            "vehicleCapacity" to trip.vehicleCapacity,
                            "fareNpr" to trip.fareNpr,
                            "bookedSeats" to trip.bookedSeats,
                            "blockedSeats" to trip.blockedSeats,
                            "dispatchOrder" to trip.dispatchOrder,
                            "status" to trip.status,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            val configSnap = db.collection("company_settings").document("config").get().await()
            if (!configSnap.exists()) {
                db.collection("company_settings").document("config").set(
                    mapOf(
                        "apkDownloadUrl" to DefaultYatayatCatalog.DEFAULT_APK_DOWNLOAD_URL,
                        "kathmanduPhones" to DefaultYatayatCatalog.KATHMANDU_PHONES,
                        "bardibasPhone" to DefaultYatayatCatalog.BARDIBAS_PHONE,
                        "janakpurPhone" to DefaultYatayatCatalog.JANAKPUR_PHONE,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val notifSnap = db.collection("notifications").limit(1).get().await()
            if (notifSnap.isEmpty) {
                db.collection("notifications").document("welcome_rbk").set(
                    mapOf(
                        "title" to "Royal Bijay Killa EV Service Live",
                        "message" to "Book 11 & 14-seater AC EV vans across Kathmandu, Sindhuli, Bardibas & Janakpur from Rs. 200 advance.",
                        "targetAudience" to "ALL",
                        "priority" to "OFFER",
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "routes/trips")
            Result.failure(e)
        }
    }

    // --- Passenger / Agent Booking with Atomic Seat Lock ---
    suspend fun createBookingWithPayment(
        trip: Trip,
        selectedSeats: List<String>,
        passengerName: String,
        passengerPhone: String,
        pickupPoint: String,
        advancePaidNpr: Long,
        paymentMethod: PaymentMethod,
        bookedByRole: String,
        agentCompanyId: String?,
        agentCommissionPerTicketNpr: Long,
        isManagerUser: Boolean
    ): Result<Booking> {
        val bookingId = "bk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            val uid = requireUserId()
            require(selectedSeats.isNotEmpty() && selectedSeats.size <= 14) {
                "Please select between 1 and 14 seats."
            }
            val cleanName = passengerName.trim()
            val cleanPhone = passengerPhone.trim()
            val cleanPickup = pickupPoint.trim().ifBlank { trip.origin }
            require(cleanName.length in 2..100) { "Passenger name must be 2-100 characters." }
            require(cleanPhone.length in 7..25) { "Enter a valid phone number." }
            val totalFare = trip.fareNpr * selectedSeats.size
            require(advancePaidNpr >= DefaultYatayatCatalog.MIN_ADVANCE_NPR) {
                "Minimum Rs. 200 advance payment is required to confirm seats."
            }
            require(advancePaidNpr <= totalFare) {
                "Advance cannot exceed total fare of Rs. $totalFare."
            }
            val remainingDue = totalFare - advancePaidNpr
            val paymentStatus = if (remainingDue == 0L) {
                PaymentStatus.FULL_PAID.name
            } else {
                PaymentStatus.ADVANCE_PAID.name
            }
            val pnr = "RBK-${(100000..999999).random()}"
            val paymentRef = "${paymentMethod.name.take(3)}-${System.currentTimeMillis().toString().takeLast(7)}"
            val commission = if (bookedByRole == "AGENT") {
                agentCommissionPerTicketNpr * selectedSeats.size
            } else 0L

            val tripRef = db.collection("trips").document(trip.id)
            val bookingRef = db.collection("bookings").document(bookingId)

            db.runTransaction { tx ->
                val liveTripSnap = tx.get(tripRef)
                if (!liveTripSnap.exists()) {
                    tx.set(
                        tripRef,
                        mapOf(
                            "routeId" to trip.routeId.ifBlank { "${trip.origin.take(3).lowercase()}_${trip.destination.take(3).lowercase()}" },
                            "origin" to trip.origin,
                            "destination" to trip.destination,
                            "departureDate" to trip.departureDate,
                            "departureTime" to trip.departureTime,
                            "vehicleCapacity" to trip.vehicleCapacity,
                            "fareNpr" to trip.fareNpr,
                            "bookedSeats" to selectedSeats,
                            "blockedSeats" to emptyList<String>(),
                            "dispatchOrder" to trip.dispatchOrder.coerceIn(1L, 999L),
                            "status" to TripStatus.SCHEDULED.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val liveTrip = liveTripSnap.toObject(Trip::class.java)
                        ?: throw IllegalStateException("Unable to read live trip schedule.")
                    if (liveTrip.status != TripStatus.SCHEDULED.name && liveTrip.status != TripStatus.BOARDING.name) {
                        throw IllegalStateException("This departure is no longer open for booking.")
                    }
                    val conflict = selectedSeats.firstOrNull {
                        it in liveTrip.bookedSeats || it in liveTrip.blockedSeats
                    }
                    if (conflict != null) {
                        throw IllegalStateException("Seat $conflict was just reserved by another passenger.")
                    }
                    val updatedSeats = (liveTrip.bookedSeats + selectedSeats).distinct()
                    if (updatedSeats.size > liveTrip.vehicleCapacity.toInt()) {
                        throw IllegalStateException("Not enough seats remaining on this EV.")
                    }

                    tx.update(
                        tripRef,
                        mapOf(
                            "bookedSeats" to updatedSeats,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val bookingPayload = mapOf(
                    "userId" to uid,
                    "pnrCode" to pnr,
                    "tripId" to trip.id,
                    "routeId" to trip.routeId,
                    "origin" to trip.origin,
                    "destination" to trip.destination,
                    "departureDate" to trip.departureDate,
                    "departureTime" to trip.departureTime,
                    "vehicleCapacity" to trip.vehicleCapacity,
                    "seats" to selectedSeats,
                    "passengerName" to cleanName,
                    "passengerPhone" to cleanPhone,
                    "pickupPoint" to cleanPickup,
                    "totalFareNpr" to totalFare,
                    "advancePaidNpr" to advancePaidNpr,
                    "remainingDueNpr" to remainingDue,
                    "paymentMethod" to paymentMethod.name,
                    "paymentReference" to paymentRef,
                    "paymentStatus" to paymentStatus,
                    "bookingStatus" to BookingStatus.CONFIRMED.name,
                    "bookedByRole" to bookedByRole,
                    "agentCompanyId" to agentCompanyId?.takeIf { it.isNotBlank() },
                    "agentCommissionNpr" to commission,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                tx.set(bookingRef, bookingPayload)
                null
            }.await()

            // Save customer details for Manager-only offers & discounts
            saveCustomerRecordBestEffort(
                uid = uid,
                customerName = cleanName,
                customerPhone = cleanPhone,
                customerEmail = auth.currentUser?.email,
                routeLabel = "${trip.origin} -> ${trip.destination}",
                advancePaid = advancePaidNpr,
                isManagerUser = isManagerUser
            )

            val created = Booking(
                id = bookingId,
                userId = uid,
                pnrCode = pnr,
                tripId = trip.id,
                routeId = trip.routeId,
                origin = trip.origin,
                destination = trip.destination,
                departureDate = trip.departureDate,
                departureTime = trip.departureTime,
                vehicleCapacity = trip.vehicleCapacity,
                seats = selectedSeats,
                passengerName = cleanName,
                passengerPhone = cleanPhone,
                pickupPoint = cleanPickup,
                totalFareNpr = totalFare,
                advancePaidNpr = advancePaidNpr,
                remainingDueNpr = remainingDue,
                paymentMethod = paymentMethod.name,
                paymentReference = paymentRef,
                paymentStatus = paymentStatus,
                bookingStatus = BookingStatus.CONFIRMED.name,
                bookedByRole = bookedByRole,
                agentCompanyId = agentCompanyId,
                agentCommissionNpr = commission
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "bookings/$bookingId")
            Result.failure(e)
        }
    }

    private suspend fun saveCustomerRecordBestEffort(
        uid: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String?,
        routeLabel: String,
        advancePaid: Long,
        isManagerUser: Boolean
    ) {
        val digits = customerPhone.filter { it.isDigit() }.ifBlank { "unknown" }.take(24)
        val recordId = "cust_$digits"
        val docRef = db.collection("customer_records").document(recordId)
        try {
            if (isManagerUser) {
                val snap = docRef.get().await()
                if (snap.exists()) {
                    val existing = snap.toObject(CustomerRecord::class.java)
                    docRef.update(
                        mapOf(
                            "customerName" to customerName,
                            "preferredRoute" to routeLabel,
                            "totalBookings" to ((existing?.totalBookings ?: 0L) + 1L),
                            "totalAdvancePaidNpr" to ((existing?.totalAdvancePaidNpr ?: 0L) + advancePaid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return
                }
            }
            val payload = mapOf(
                "customerName" to customerName,
                "customerPhone" to customerPhone,
                "customerEmail" to customerEmail?.takeIf { it.isNotBlank() },
                "preferredRoute" to routeLabel,
                "totalBookings" to 1L,
                "totalAdvancePaidNpr" to advancePaid,
                "discountPercent" to 0L,
                "offerNote" to "Saved automatically for Royal Bijay Killa loyalty offers",
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
        } catch (_: Exception) {
            // Non-managers cannot read or overwrite existing manager-only customer records; fail silently.
        }
    }

    suspend fun cancelMyBooking(bookingId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("bookings").document(bookingId)
                .update(
                    mapOf(
                        "bookingStatus" to BookingStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
            Result.failure(e)
        }
    }

    // --- Staff & Manager Booking / Seat Management ---
    suspend fun updateBookingStatusByStaff(
        booking: Booking,
        newStatus: BookingStatus,
        markFullPaid: Boolean
    ): Result<Unit> {
        return try {
            requireUserId()
            val bookingRef = db.collection("bookings").document(booking.id)
            val updates = mutableMapOf<String, Any>(
                "bookingStatus" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (markFullPaid) {
                updates["advancePaidNpr"] = booking.totalFareNpr
                updates["remainingDueNpr"] = 0L
                updates["paymentStatus"] = PaymentStatus.FULL_PAID.name
            } else if (newStatus == BookingStatus.CANCELLED) {
                updates["paymentStatus"] = PaymentStatus.REFUNDED.name
            }
            bookingRef.update(updates).await()

            if (newStatus == BookingStatus.CANCELLED) {
                val tripRef = db.collection("trips").document(booking.tripId)
                val snap = tripRef.get().await()
                val liveTrip = snap.toObject(Trip::class.java)
                if (liveTrip != null) {
                    val remainingSeats = liveTrip.bookedSeats.filterNot { it in booking.seats }
                    tripRef.update(
                        mapOf(
                            "bookedSeats" to remainingSeats,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "bookings/${booking.id}")
            Result.failure(e)
        }
    }

    // --- Staff & Manager Vehicle Number & Hub Order Assignment ---
    suspend fun saveVehicleDispatch(
        tripId: String,
        hubLocation: String,
        vehicleNumber: String,
        driverName: String,
        driverPhone: String,
        queueOrder: Long,
        dispatchStatus: DispatchStatus,
        assignedByName: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(hubLocation in DefaultYatayatCatalog.HUB_LOCATIONS) { "Invalid hub location" }
            require(vehicleNumber.trim().length in 3..40) { "Enter valid vehicle number (e.g. Ba 2 Jha 4821)" }
            require(driverName.trim().length in 2..80) { "Enter driver name" }
            require(driverPhone.trim().length in 7..25) { "Enter driver phone" }
            require(queueOrder in 1L..999L) { "Order number must be between 1 and 999" }

            val dispatchRef = db.collection("vehicle_dispatches").document(tripId)
            val existingSnap = dispatchRef.get().await()
            if (existingSnap.exists()) {
                dispatchRef.update(
                    mapOf(
                        "hubLocation" to hubLocation,
                        "vehicleNumber" to vehicleNumber.trim(),
                        "driverName" to driverName.trim(),
                        "driverPhone" to driverPhone.trim(),
                        "queueOrder" to queueOrder,
                        "dispatchStatus" to dispatchStatus.name,
                        "assignedByUid" to uid,
                        "assignedByName" to assignedByName.ifBlank { "Staff" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                dispatchRef.set(
                    mapOf(
                        "tripId" to tripId,
                        "hubLocation" to hubLocation,
                        "vehicleNumber" to vehicleNumber.trim(),
                        "driverName" to driverName.trim(),
                        "driverPhone" to driverPhone.trim(),
                        "queueOrder" to queueOrder,
                        "dispatchStatus" to dispatchStatus.name,
                        "assignedByUid" to uid,
                        "assignedByName" to assignedByName.ifBlank { "Staff" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Also sync queue order onto trip without exposing vehicle number
            db.collection("trips").document(tripId)
                .update(
                    mapOf(
                        "dispatchOrder" to queueOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "vehicle_dispatches/$tripId")
            Result.failure(e)
        }
    }

    // --- Staff & Agent Verification Application ---
    suspend fun submitPortalApplication(
        applicantName: String,
        phone: String,
        citizenshipNo: String,
        hubLocation: String,
        role: PortalRole,
        idPhotoUri: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val authUid = requireUserId()
            val email = auth.currentUser?.email ?: "unknown@user.com"
            require(applicantName.trim().length in 2..100) { "Name must be 2-100 characters." }
            require(phone.trim().length in 7..25) { "Phone must be 7-25 characters." }
            require(citizenshipNo.trim().length in 3..50) { "Enter Citizenship / License No." }

            val docRef = db.collection("portal_accounts").document(authUid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "applicantName" to applicantName.trim(),
                    "applicantEmail" to email,
                    "phone" to phone.trim(),
                    "citizenshipNo" to citizenshipNo.trim(),
                    "hubLocation" to hubLocation,
                    "role" to role.name,
                    "status" to VerificationStatus.PENDING.name,
                    "commissionPerTicketNpr" to 0L,
                    "companyId" to FieldValue.delete(),
                    "portalPasscode" to FieldValue.delete(),
                    "verifiedByUid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val cleanPhoto = idPhotoUri?.takeIf { it.isNotBlank() && it.length <= 500 }
                if (cleanPhoto != null) {
                    updates["idPhotoUri"] = cleanPhoto
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to authUid,
                    "applicantName" to applicantName.trim(),
                    "applicantEmail" to email,
                    "phone" to phone.trim(),
                    "citizenshipNo" to citizenshipNo.trim(),
                    "hubLocation" to hubLocation,
                    "role" to role.name,
                    "status" to VerificationStatus.PENDING.name,
                    "idPhotoUri" to idPhotoUri?.takeIf { it.isNotBlank() && it.length <= 500 },
                    "commissionPerTicketNpr" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "portal_accounts/$uid")
            Result.failure(e)
        }
    }

    // --- Manager Verification & Credential Creation ---
    suspend fun verifyAndIssuePortalCredentials(
        accountUid: String,
        role: PortalRole,
        status: VerificationStatus,
        companyId: String,
        portalPasscode: String,
        commissionPerTicketNpr: Long
    ): Result<Unit> {
        return try {
            val managerUid = requireUserId()
            if (status == VerificationStatus.VERIFIED) {
                require(companyId.trim().length in 3..40) { "Company ID must be 3-40 characters." }
                require(portalPasscode.trim().length in 4..40) { "Password must be 4-40 characters." }
            }
            val updates = mutableMapOf<String, Any>(
                "role" to role.name,
                "status" to status.name,
                "commissionPerTicketNpr" to commissionPerTicketNpr.coerceIn(0L, 2000L),
                "verifiedByUid" to managerUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (companyId.isNotBlank()) updates["companyId"] = companyId.trim()
            if (portalPasscode.isNotBlank()) updates["portalPasscode"] = portalPasscode.trim()

            db.collection("portal_accounts").document(accountUid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "portal_accounts/$accountUid")
            Result.failure(e)
        }
    }

    // --- Manager Route, Trip, Customer, Notification & Config CRUD ---
    suspend fun saveRoute(route: RouteItem): Result<Unit> {
        val routeId = route.id.ifBlank {
            "${route.origin.take(3).lowercase()}_${route.destination.take(3).lowercase()}_${System.currentTimeMillis() % 1000}"
        }
        return try {
            requireUserId()
            require(route.origin.isNotBlank() && route.destination.isNotBlank()) { "Origin and destination required" }
            require(route.fareNpr in 100L..20000L) { "Fare must be Rs. 100 to 20000" }
            val ref = db.collection("routes").document(routeId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "origin" to route.origin.trim(),
                        "destination" to route.destination.trim(),
                        "fareNpr" to route.fareNpr,
                        "serviceHoursLabel" to route.serviceHoursLabel.trim().ifBlank { "5:30 AM – 3:00 PM" },
                        "durationEstimate" to route.durationEstimate.trim().ifBlank { "5h 00m" },
                        "active" to route.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "origin" to route.origin.trim(),
                        "destination" to route.destination.trim(),
                        "fareNpr" to route.fareNpr,
                        "serviceHoursLabel" to route.serviceHoursLabel.trim().ifBlank { "5:30 AM – 3:00 PM" },
                        "durationEstimate" to route.durationEstimate.trim().ifBlank { "5h 00m" },
                        "active" to route.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "routes/$routeId")
            Result.failure(e)
        }
    }

    suspend fun deleteRoute(routeId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("routes").document(routeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "routes/$routeId")
            Result.failure(e)
        }
    }

    suspend fun saveTrip(trip: Trip): Result<Unit> {
        val tripId = trip.id.ifBlank {
            "trip_${trip.origin.take(3).lowercase()}_${System.currentTimeMillis()}"
        }
        return try {
            requireUserId()
            require(trip.vehicleCapacity == 11L || trip.vehicleCapacity == 14L) { "Capacity must be 11 or 14" }
            val ref = db.collection("trips").document(tripId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "origin" to trip.origin.trim(),
                        "destination" to trip.destination.trim(),
                        "departureDate" to trip.departureDate.trim(),
                        "departureTime" to trip.departureTime.trim(),
                        "vehicleCapacity" to trip.vehicleCapacity,
                        "fareNpr" to trip.fareNpr,
                        "blockedSeats" to trip.blockedSeats,
                        "dispatchOrder" to trip.dispatchOrder,
                        "status" to trip.status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "routeId" to trip.routeId.ifBlank { "${trip.origin.take(3).lowercase()}_${trip.destination.take(3).lowercase()}" },
                        "origin" to trip.origin.trim(),
                        "destination" to trip.destination.trim(),
                        "departureDate" to trip.departureDate.trim(),
                        "departureTime" to trip.departureTime.trim(),
                        "vehicleCapacity" to trip.vehicleCapacity,
                        "fareNpr" to trip.fareNpr,
                        "bookedSeats" to emptyList<String>(),
                        "blockedSeats" to trip.blockedSeats,
                        "dispatchOrder" to trip.dispatchOrder,
                        "status" to trip.status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "trips/$tripId")
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(tripId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("trips").document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "trips/$tripId")
            Result.failure(e)
        }
    }

    suspend fun toggleBlockedSeat(trip: Trip, seatCode: String): Result<Unit> {
        return try {
            requireUserId()
            val updated = if (seatCode in trip.blockedSeats) {
                trip.blockedSeats - seatCode
            } else {
                (trip.blockedSeats + seatCode).distinct()
            }
            db.collection("trips").document(trip.id)
                .update(
                    mapOf(
                        "blockedSeats" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "trips/${trip.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteVehicleDispatch(tripId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("vehicle_dispatches").document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "vehicle_dispatches/$tripId")
            Result.failure(e)
        }
    }

    suspend fun deletePortalAccount(accountUid: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("portal_accounts").document(accountUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "portal_accounts/$accountUid")
            Result.failure(e)
        }
    }

    suspend fun saveCustomerRecordByManager(
        recordId: String?,
        customerName: String,
        customerPhone: String,
        customerEmail: String?,
        preferredRoute: String,
        discountPercent: Long,
        offerNote: String
    ): Result<Unit> {
        val cleanName = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val digits = cleanPhone.filter { it.isDigit() }.ifBlank { "${System.currentTimeMillis()}" }.take(24)
        val docId = recordId?.takeIf { it.isNotBlank() } ?: "cust_$digits"
        return try {
            val uid = requireUserId()
            require(cleanName.length in 2..100) { "Customer name must be 2-100 characters" }
            require(cleanPhone.length in 7..25) { "Enter a valid customer phone" }
            val ref = db.collection("customer_records").document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "customerName" to cleanName,
                    "customerPhone" to cleanPhone,
                    "preferredRoute" to preferredRoute.trim().ifBlank { "Kathmandu -> Janakpur" },
                    "discountPercent" to discountPercent.coerceIn(0L, 80L),
                    "offerNote" to offerNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!customerEmail.isNullOrBlank()) {
                    updates["customerEmail"] = customerEmail.trim()
                }
                ref.update(updates).await()
            } else {
                val payload = mapOf(
                    "customerName" to cleanName,
                    "customerPhone" to cleanPhone,
                    "customerEmail" to customerEmail?.trim()?.takeIf { it.isNotBlank() },
                    "preferredRoute" to preferredRoute.trim().ifBlank { "Kathmandu -> Janakpur" },
                    "totalBookings" to 1L,
                    "totalAdvancePaidNpr" to 0L,
                    "discountPercent" to discountPercent.coerceIn(0L, 80L),
                    "offerNote" to offerNote.trim().take(300),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "customer_records/$docId")
            Result.failure(e)
        }
    }

    suspend fun deleteCustomerRecord(recordId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("customer_records").document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "customer_records/$recordId")
            Result.failure(e)
        }
    }

    suspend fun updateCustomerOffer(
        recordId: String,
        discountPercent: Long,
        offerNote: String
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("customer_records").document(recordId)
                .update(
                    mapOf(
                        "discountPercent" to discountPercent.coerceIn(0L, 80L),
                        "offerNote" to offerNote.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "customer_records/$recordId")
            Result.failure(e)
        }
    }

    suspend fun syncBookingToCustomerRecord(booking: Booking): Result<Unit> {
        return try {
            val uid = requireUserId()
            val digits = booking.passengerPhone.filter { it.isDigit() }.ifBlank { "unknown" }.take(24)
            val recordId = "cust_$digits"
            val docRef = db.collection("customer_records").document(recordId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(CustomerRecord::class.java)
                docRef.update(
                    mapOf(
                        "customerName" to booking.passengerName,
                        "preferredRoute" to "${booking.origin} -> ${booking.destination}",
                        "totalBookings" to ((existing?.totalBookings ?: 0L) + 1L),
                        "totalAdvancePaidNpr" to ((existing?.totalAdvancePaidNpr ?: 0L) + booking.advancePaidNpr),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "customerName" to booking.passengerName,
                        "customerPhone" to booking.passengerPhone,
                        "preferredRoute" to "${booking.origin} -> ${booking.destination}",
                        "totalBookings" to 1L,
                        "totalAdvancePaidNpr" to booking.advancePaidNpr,
                        "discountPercent" to 0L,
                        "offerNote" to "Synced from booking ${booking.pnrCode}",
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "customer_records")
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        title: String,
        message: String,
        targetAudience: String,
        priority: String
    ): Result<Unit> {
        val notifId = "notif_${System.currentTimeMillis()}"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..100) { "Title must be 2-100 characters" }
            require(message.trim().length in 2..500) { "Message must be 2-500 characters" }
            db.collection("notifications").document(notifId).set(
                mapOf(
                    "title" to title.trim(),
                    "message" to message.trim(),
                    "targetAudience" to targetAudience,
                    "priority" to priority,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications/$notifId")
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notifId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("notifications").document(notifId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "notifications/$notifId")
            Result.failure(e)
        }
    }

    suspend fun updateCompanyConfig(
        apkDownloadUrl: String,
        kathmanduPhones: List<String>,
        bardibasPhone: String,
        janakpurPhone: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(apkDownloadUrl.trim().length in 8..400) { "Enter valid APK download URL" }
            db.collection("company_settings").document("config").set(
                mapOf(
                    "apkDownloadUrl" to apkDownloadUrl.trim(),
                    "kathmanduPhones" to kathmanduPhones.map { it.trim() }.filter { it.isNotBlank() },
                    "bardibasPhone" to bardibasPhone.trim(),
                    "janakpurPhone" to janakpurPhone.trim(),
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "company_settings/config")
            Result.failure(e)
        }
    }

    suspend fun saveReel(
        title: String,
        caption: String,
        videoUrl: String
    ): Result<String> {
        val reelId = "reel_${System.currentTimeMillis()}"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanCaption = caption.trim().take(300)
            val cleanUrl = videoUrl.trim()
            require(cleanTitle.length in 2..100) { "Reel title must be 2-100 characters" }
            require(cleanUrl.length in 5..500) { "Enter a valid video URL" }
            db.collection("reels").document(reelId).set(
                mapOf(
                    "title" to cleanTitle,
                    "caption" to cleanCaption,
                    "videoUrl" to cleanUrl,
                    "active" to true,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(reelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reels/$reelId")
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("reels").document(reelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "reels/$reelId")
            Result.failure(e)
        }
    }
}
