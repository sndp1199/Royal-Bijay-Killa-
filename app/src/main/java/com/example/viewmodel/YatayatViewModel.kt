package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GuestBookingStore
import com.example.data.ReelLocalStore
import com.example.data.SavedPassengerProfile
import com.example.data.YatayatRepository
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
import com.example.model.VehicleDispatch
import com.example.model.VerificationStatus
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class FeedbackBanner(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class YatayatViewModel(
    private val repository: YatayatRepository,
    private val guestBookingStore: GuestBookingStore,
    private val reelLocalStore: ReelLocalStore,
    val currentUserId: String?,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    val isSignedIn: Boolean = !currentUserId.isNullOrBlank()
    val isManager: Boolean =
        isSignedIn && currentUserEmail.equals(DefaultYatayatCatalog.MANAGER_EMAIL, ignoreCase = true)

    private val todayStr: String
    private val tomorrowStr: String

    private val _guestBookings = MutableStateFlow(guestBookingStore.loadBookings())
    private val _savedPassengerProfile = MutableStateFlow(guestBookingStore.loadPassengerProfile())
    val savedPassengerProfile: StateFlow<SavedPassengerProfile> = _savedPassengerProfile.asStateFlow()
    private val _localReels = MutableStateFlow(reelLocalStore.loadLocalReels())
    private val _builtInReelHidden = MutableStateFlow(reelLocalStore.isBuiltInHidden())

    init {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        todayStr = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, 1)
        tomorrowStr = fmt.format(cal.time)

        if (isManager) {
            viewModelScope.launch {
                repository.seedDefaultCatalogIfEmpty(todayStr, tomorrowStr)
            }
        }
    }

    val availableDates: List<String> = listOf(todayStr, tomorrowStr)

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val routes: StateFlow<UiState<List<RouteItem>>> =
        if (isSignedIn) {
            repository.observeRoutes().toUiState("routes")
        } else {
            MutableStateFlow(UiState.Success(DefaultYatayatCatalog.DEFAULT_ROUTES))
        }

    val trips: StateFlow<UiState<List<Trip>>> =
        if (isSignedIn) {
            combine(
                repository.observeTrips(),
                _guestBookings
            ) { liveTrips, localBookings ->
                val activeLocalByTrip = localBookings
                    .filter { it.bookingStatus != BookingStatus.CANCELLED.name }
                    .groupBy { it.tripId }
                val base = liveTrips.ifEmpty {
                    DefaultYatayatCatalog.defaultTripsForDate(todayStr) +
                        DefaultYatayatCatalog.defaultTripsForDate(tomorrowStr)
                }
                base.map { trip ->
                    val extraSeats = activeLocalByTrip[trip.id].orEmpty().flatMap { it.seats }
                    if (extraSeats.isEmpty()) trip
                    else trip.copy(bookedSeats = (trip.bookedSeats + extraSeats).distinct())
                }
            }.toUiState("trips")
        } else {
            _guestBookings.map { localBookings ->
                val activeByTrip = localBookings
                    .filter { it.bookingStatus != BookingStatus.CANCELLED.name }
                    .groupBy { it.tripId }
                val defaultTrips = DefaultYatayatCatalog.defaultTripsForDate(todayStr) +
                    DefaultYatayatCatalog.defaultTripsForDate(tomorrowStr)
                val merged = defaultTrips.map { trip ->
                    val localSeats = activeByTrip[trip.id].orEmpty().flatMap { it.seats }
                    if (localSeats.isEmpty()) trip
                    else trip.copy(bookedSeats = (trip.bookedSeats + localSeats).distinct())
                }
                UiState.Success(merged) as UiState<List<Trip>>
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val myBookings: StateFlow<UiState<List<Booking>>> =
        if (currentUserId != null) {
            combine(
                repository.observeMyBookings(currentUserId),
                _guestBookings
            ) { cloud, guest ->
                (cloud + guest).distinctBy { it.id }
            }.toUiState("my bookings")
        } else {
            _guestBookings.map { UiState.Success(it) as UiState<List<Booking>> }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val notifications: StateFlow<UiState<List<NotificationItem>>> =
        if (isSignedIn) {
            repository.observeNotifications().toUiState("notifications")
        } else {
            MutableStateFlow(
                UiState.Success(
                    listOf(
                        NotificationItem(
                            id = "welcome_guest",
                            title = "Royal Bijay Killa EV Service",
                            message = "Select any seat on our 11-seater AC EV vans and confirm immediately from Rs. 200 advance—no login needed.",
                            targetAudience = "ALL",
                            priority = "OFFER"
                        )
                    )
                )
            )
        }

    val companyConfig: StateFlow<CompanyConfig> =
        if (isSignedIn) {
            repository.observeCompanyConfig()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(CompanyConfig())
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = CompanyConfig()
                )
        } else {
            MutableStateFlow(CompanyConfig())
        }

    val myPortalAccount: StateFlow<UiState<PortalAccount?>> =
        if (currentUserId != null) {
            repository.observeMyPortalAccount(currentUserId).toUiState("portal account")
        } else {
            MutableStateFlow(UiState.Success(null))
        }

    private val isStaffOrManagerFlow: Flow<Boolean> = myPortalAccount.map { state ->
        if (isManager) true
        else if (!isSignedIn) false
        else {
            val acc = (state as? UiState.Success)?.data
            acc != null &&
                acc.status == VerificationStatus.VERIFIED.name &&
                acc.role == PortalRole.STAFF.name
        }
    }

    val allBookings: StateFlow<UiState<List<Booking>>> =
        if (isSignedIn) {
            isStaffOrManagerFlow.flatMapLatest { allowed ->
                if (allowed) {
                    combine(
                        repository.observeAllBookings(),
                        _guestBookings
                    ) { cloud, local ->
                        (cloud + local).distinctBy { it.id }
                    }.map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to load bookings"))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val vehicleDispatches: StateFlow<UiState<List<VehicleDispatch>>> =
        if (isSignedIn) {
            isStaffOrManagerFlow.flatMapLatest { allowed ->
                if (allowed) repository.observeVehicleDispatches().map<List<VehicleDispatch>, UiState<List<VehicleDispatch>>> { UiState.Success(it) }
                else flowOf(UiState.Success(emptyList()))
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to load vehicle dispatches"))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val allPortalAccounts: StateFlow<UiState<List<PortalAccount>>> =
        if (isManager) {
            repository.observeAllPortalAccounts().toUiState("portal applications")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val customerRecords: StateFlow<UiState<List<CustomerRecord>>> =
        if (isManager) {
            repository.observeCustomerRecords().toUiState("saved customer records")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val builtInReelHidden: StateFlow<Boolean> = _builtInReelHidden.asStateFlow()

    private val cloudReels: Flow<List<ReelItem>> =
        if (isSignedIn) {
            repository.observeReels().catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }

    val reels: StateFlow<List<ReelItem>> = combine(
        cloudReels,
        _localReels,
        _builtInReelHidden
    ) { remote, local, hideBuiltIn ->
        val builtInList = if (hideBuiltIn) emptyList() else listOf(reelLocalStore.builtinReel())
        (local + remote + builtInList).distinctBy { it.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = if (reelLocalStore.isBuiltInHidden()) reelLocalStore.loadLocalReels()
        else reelLocalStore.loadLocalReels() + reelLocalStore.builtinReel()
    )

    private val _isPortalSessionUnlocked = MutableStateFlow(false)
    val isPortalSessionUnlocked: StateFlow<Boolean> = _isPortalSessionUnlocked.asStateFlow()

    private val _feedback = MutableStateFlow<FeedbackBanner?>(null)
    val feedback: StateFlow<FeedbackBanner?> = _feedback.asStateFlow()

    private val _latestConfirmedBooking = MutableStateFlow<Booking?>(null)
    val latestConfirmedBooking: StateFlow<Booking?> = _latestConfirmedBooking.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearConfirmedBooking() {
        _latestConfirmedBooking.value = null
    }

    fun unlockPortalWithCredentials(companyIdInput: String, passcodeInput: String) {
        val account = (myPortalAccount.value as? UiState.Success)?.data
        if (account == null || account.status != VerificationStatus.VERIFIED.name) {
            _feedback.value = FeedbackBanner("Your staff/agent account is not verified by Manager yet.", true)
            return
        }
        val expectedId = account.companyId.orEmpty().trim()
        val expectedPass = account.portalPasscode.orEmpty().trim()
        if (expectedId.isBlank() || expectedPass.isBlank()) {
            _feedback.value = FeedbackBanner("Manager has not assigned your ID & password yet.", true)
            return
        }
        if (companyIdInput.trim().equals(expectedId, ignoreCase = true) &&
            passcodeInput.trim() == expectedPass
        ) {
            _isPortalSessionUnlocked.value = true
            _feedback.value = FeedbackBanner("Portal unlocked for ${account.role} ($expectedId)")
        } else {
            _feedback.value = FeedbackBanner("Invalid Company ID or Password.", true)
        }
    }

    fun lockPortalSession() {
        _isPortalSessionUnlocked.value = false
    }

    fun seedDefaultCatalog() {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedDefaultCatalogIfEmpty(todayStr, tomorrowStr)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Default routes, schedules & trips synced to live database.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Failed to sync defaults", true) }
            )
        }
    }

    fun submitBooking(
        trip: Trip,
        selectedSeats: List<String>,
        passengerName: String,
        passengerPhone: String,
        pickupPoint: String,
        advancePaidNpr: Long,
        paymentMethod: PaymentMethod,
        bookedByRole: String,
        agentCompanyId: String? = null,
        agentCommissionPerTicket: Long = 0L
    ) {
        viewModelScope.launch {
            if (!isSignedIn) {
                val cleanName = passengerName.trim()
                val cleanPhone = passengerPhone.trim()
                val cleanPickup = pickupPoint.trim().ifBlank { trip.origin }
                if (cleanName.length < 2 || cleanPhone.length < 7 || selectedSeats.isEmpty()) {
                    _feedback.value = FeedbackBanner("Please complete passenger details and seat selection.", true)
                    return@launch
                }
                val conflict = selectedSeats.firstOrNull { it in trip.bookedSeats || it in trip.blockedSeats }
                if (conflict != null) {
                    _feedback.value = FeedbackBanner("Seat $conflict is already reserved.", true)
                    return@launch
                }
                val totalFare = trip.fareNpr * selectedSeats.size
                val safeAdvance = DefaultYatayatCatalog.FIXED_ADVANCE_NPR.coerceAtMost(totalFare)
                val remaining = totalFare - safeAdvance
                val booking = Booking(
                    id = "guest_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    userId = "guest",
                    pnrCode = "RBK-${(100000..999999).random()}",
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
                    advancePaidNpr = safeAdvance,
                    remainingDueNpr = remaining,
                    paymentMethod = paymentMethod.name,
                    paymentReference = "${paymentMethod.name.take(3)}-${System.currentTimeMillis().toString().takeLast(7)}",
                    paymentStatus = if (remaining == 0L) PaymentStatus.FULL_PAID.name else PaymentStatus.ADVANCE_PAID.name,
                    bookingStatus = BookingStatus.CONFIRMED.name,
                    bookedByRole = "PASSENGER"
                )
                _guestBookings.value = guestBookingStore.saveBooking(booking)
                _savedPassengerProfile.value = guestBookingStore.loadPassengerProfile()
                _latestConfirmedBooking.value = booking
                _feedback.value = FeedbackBanner("Seat confirmed with Rs. $safeAdvance fixed advance! PNR: ${booking.pnrCode}")
                return@launch
            }

            _isBusy.value = true
            val fixedAdvance = DefaultYatayatCatalog.FIXED_ADVANCE_NPR.coerceAtMost(trip.fareNpr * selectedSeats.size)
            val res = repository.createBookingWithPayment(
                trip = trip,
                selectedSeats = selectedSeats,
                passengerName = passengerName,
                passengerPhone = passengerPhone,
                pickupPoint = pickupPoint,
                advancePaidNpr = fixedAdvance,
                paymentMethod = paymentMethod,
                bookedByRole = bookedByRole,
                agentCompanyId = agentCompanyId,
                agentCommissionPerTicketNpr = agentCommissionPerTicket,
                isManagerUser = isManager
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { booking ->
                    if (bookedByRole == "PASSENGER") {
                        _savedPassengerProfile.value = guestBookingStore.savePassengerProfile(
                            name = booking.passengerName,
                            phone = booking.passengerPhone,
                            pickupPoint = booking.pickupPoint
                        )
                    }
                    _latestConfirmedBooking.value = booking
                    _feedback.value = FeedbackBanner("Seats confirmed with Rs. ${booking.advancePaidNpr} fixed advance! PNR: ${booking.pnrCode}")
                },
                onFailure = { err ->
                    _feedback.value = FeedbackBanner(err.localizedMessage ?: "Booking failed", true)
                }
            )
        }
    }

    fun cancelMyBooking(bookingId: String) {
        viewModelScope.launch {
            if (!isSignedIn || bookingId.startsWith("guest_")) {
                _guestBookings.value = guestBookingStore.cancelBooking(bookingId)
                _feedback.value = FeedbackBanner("Seat cancelled. Rs. 100 cancellation fee deducted (non-refundable).")
                return@launch
            }
            _isBusy.value = true
            val res = repository.cancelMyBooking(bookingId)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Seat cancelled. Rs. 100 cancellation fee deducted (non-refundable).") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Cancellation failed", true) }
            )
        }
    }

    fun updateBookingByStaff(booking: Booking, status: BookingStatus, markFullPaid: Boolean) {
        if (!isSignedIn) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateBookingStatusByStaff(booking, status, markFullPaid)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Booking ${booking.pnrCode} updated.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Update failed", true) }
            )
        }
    }

    fun saveVehicleDispatch(
        tripId: String,
        hubLocation: String,
        vehicleNumber: String,
        driverName: String,
        driverPhone: String,
        queueOrder: Long,
        dispatchStatus: DispatchStatus
    ) {
        if (!isSignedIn) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveVehicleDispatch(
                tripId = tripId,
                hubLocation = hubLocation,
                vehicleNumber = vehicleNumber,
                driverName = driverName,
                driverPhone = driverPhone,
                queueOrder = queueOrder,
                dispatchStatus = dispatchStatus,
                assignedByName = currentUserName.ifBlank { currentUserEmail }
            )
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Vehicle $vehicleNumber assigned (Order #$queueOrder).") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Dispatch update failed", true) }
            )
        }
    }

    fun submitPortalApplication(
        applicantName: String,
        phone: String,
        citizenshipNo: String,
        hubLocation: String,
        role: PortalRole,
        idPhotoUri: String?
    ) {
        if (!isSignedIn) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitPortalApplication(
                applicantName = applicantName,
                phone = phone,
                citizenshipNo = citizenshipNo,
                hubLocation = hubLocation,
                role = role,
                idPhotoUri = idPhotoUri
            )
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Verification submitted! Manager will issue your ID & password.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Submission failed", true) }
            )
        }
    }

    fun verifyAndIssueCredentials(
        accountUid: String,
        role: PortalRole,
        status: VerificationStatus,
        companyId: String,
        passcode: String,
        commissionPerTicket: Long
    ) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.verifyAndIssuePortalCredentials(
                accountUid = accountUid,
                role = role,
                status = status,
                companyId = companyId,
                portalPasscode = passcode,
                commissionPerTicketNpr = commissionPerTicket
            )
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Credentials updated for $companyId.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Verification update failed", true) }
            )
        }
    }

    fun saveRoute(route: RouteItem) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveRoute(route)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Route ${route.origin} → ${route.destination} saved.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Failed to save route", true) }
            )
        }
    }

    fun deleteRoute(routeId: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.deleteRoute(routeId)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Route removed.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Delete failed", true) }
            )
        }
    }

    fun saveTrip(trip: Trip) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTrip(trip)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Trip ${trip.origin} → ${trip.destination} (${trip.departureTime}) saved.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Failed to save trip", true) }
            )
        }
    }

    fun deleteTrip(tripId: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.deleteTrip(tripId)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Trip removed.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Delete trip failed", true) }
            )
        }
    }

    fun toggleBlockedSeat(trip: Trip, seatCode: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.toggleBlockedSeat(trip, seatCode)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Updated seat $seatCode status.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Seat update failed", true) }
            )
        }
    }

    fun deleteVehicleDispatch(tripId: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.deleteVehicleDispatch(tripId)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Vehicle assignment cleared.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Clear failed", true) }
            )
        }
    }

    fun deletePortalAccount(accountUid: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.deletePortalAccount(accountUid)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Portal account removed.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Remove failed", true) }
            )
        }
    }

    fun saveCustomerRecord(
        recordId: String?,
        customerName: String,
        customerPhone: String,
        customerEmail: String?,
        preferredRoute: String,
        discountPercent: Long,
        offerNote: String
    ) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveCustomerRecordByManager(
                recordId = recordId,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                preferredRoute = preferredRoute,
                discountPercent = discountPercent,
                offerNote = offerNote
            )
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Customer $customerName saved to Manager CRM.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Customer save failed", true) }
            )
        }
    }

    fun deleteCustomerRecord(recordId: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.deleteCustomerRecord(recordId)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Customer record deleted.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Delete failed", true) }
            )
        }
    }

    fun updateCustomerOffer(recordId: String, discountPercent: Long, offerNote: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.updateCustomerOffer(recordId, discountPercent, offerNote)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Customer offer updated ($discountPercent% discount).") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Failed to update offer", true) }
            )
        }
    }

    fun syncBookingToCustomerRecord(booking: Booking) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.syncBookingToCustomerRecord(booking)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("${booking.passengerName} saved to Manager CRM.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "CRM sync failed", true) }
            )
        }
    }

    fun sendNotification(title: String, message: String, targetAudience: String, priority: String) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.sendNotification(title, message, targetAudience, priority)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Notification published to $targetAudience.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Failed to publish notification", true) }
            )
        }
    }

    fun deleteNotification(notifId: String) {
        if (!isManager) return
        viewModelScope.launch {
            val res = repository.deleteNotification(notifId)
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Notification removed.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Delete failed", true) }
            )
        }
    }

    fun updateCompanyConfig(
        apkUrl: String,
        ktmPhones: List<String>,
        bardibasPhone: String,
        janakpurPhone: String
    ) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateCompanyConfig(apkUrl, ktmPhones, bardibasPhone, janakpurPhone)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Company QR URL & hub contacts updated.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Config update failed", true) }
            )
        }
    }

    fun uploadReelFromPicker(title: String, caption: String, videoUri: Uri) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = runCatching {
                reelLocalStore.saveVideoFromPicker(
                    sourceUri = videoUri,
                    title = title,
                    caption = caption,
                    createdByUid = currentUserId ?: "manager"
                )
            }
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _localReels.value = reelLocalStore.loadLocalReels()
                    _feedback.value = FeedbackBanner("Reel '${it.title}' uploaded.")
                },
                onFailure = { err ->
                    _feedback.value = FeedbackBanner(err.localizedMessage ?: "Failed to upload reel", true)
                }
            )
        }
    }

    fun uploadReelFromUrl(title: String, caption: String, videoUrl: String) {
        if (!isManager) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveReel(title, caption, videoUrl)
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _feedback.value = FeedbackBanner("Reel uploaded to live feed.")
                },
                onFailure = { err ->
                    _feedback.value = FeedbackBanner(err.localizedMessage ?: "Failed to upload reel", true)
                }
            )
        }
    }

    fun deleteReel(reel: ReelItem) {
        if (!isManager) return
        viewModelScope.launch {
            if (reel.isBuiltIn || reel.id == ReelLocalStore.BUILTIN_REEL_ID) {
                reelLocalStore.setBuiltInHidden(true)
                _builtInReelHidden.value = true
                _feedback.value = FeedbackBanner("Default EV reel removed.")
                return@launch
            }
            if (reel.id.startsWith("local_reel_")) {
                _localReels.value = reelLocalStore.deleteLocalReel(reel)
                _feedback.value = FeedbackBanner("Reel deleted.")
                return@launch
            }
            _isBusy.value = true
            val res = repository.deleteReel(reel.id)
            _isBusy.value = false
            _feedback.value = res.fold(
                onSuccess = { FeedbackBanner("Reel deleted.") },
                onFailure = { FeedbackBanner(it.localizedMessage ?: "Delete reel failed", true) }
            )
        }
    }

    fun restoreDefaultReel() {
        if (!isManager) return
        reelLocalStore.setBuiltInHidden(false)
        _builtInReelHidden.value = false
        _feedback.value = FeedbackBanner("Default EV story reel restored.")
    }

    companion object {
        private const val TAG = "YatayatVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun provideFactory(
            context: Context,
            db: FirebaseFirestore,
            userId: String?,
            userEmail: String,
            userName: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                YatayatViewModel(
                    repository = YatayatRepository(db),
                    guestBookingStore = GuestBookingStore(context.applicationContext),
                    reelLocalStore = ReelLocalStore(context.applicationContext),
                    currentUserId = userId,
                    currentUserEmail = userEmail,
                    currentUserName = userName
                )
            }
        }
    }
}
