package com.example.data

import android.content.Context
import com.example.model.Booking
import org.json.JSONArray
import org.json.JSONObject

data class SavedPassengerProfile(
    val name: String = "",
    val phone: String = "",
    val pickupPoint: String = ""
)

class GuestBookingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadPassengerProfile(): SavedPassengerProfile =
        SavedPassengerProfile(
            name = prefs.getString(KEY_PROFILE_NAME, "").orEmpty(),
            phone = prefs.getString(KEY_PROFILE_PHONE, "").orEmpty(),
            pickupPoint = prefs.getString(KEY_PROFILE_PICKUP, "").orEmpty()
        )

    fun savePassengerProfile(name: String, phone: String, pickupPoint: String): SavedPassengerProfile {
        val clean = SavedPassengerProfile(
            name = name.trim(),
            phone = phone.trim(),
            pickupPoint = pickupPoint.trim()
        )
        prefs.edit()
            .putString(KEY_PROFILE_NAME, clean.name)
            .putString(KEY_PROFILE_PHONE, clean.phone)
            .putString(KEY_PROFILE_PICKUP, clean.pickupPoint)
            .apply()
        return clean
    }

    fun loadBookings(): List<Booking> {
        val raw = prefs.getString(KEY_BOOKINGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val seatsArr = obj.optJSONArray("seats") ?: JSONArray()
                    val seats = buildList {
                        for (j in 0 until seatsArr.length()) {
                            add(seatsArr.optString(j))
                        }
                    }.filter { it.isNotBlank() }

                    add(
                        Booking(
                            id = obj.optString("id"),
                            userId = obj.optString("userId", "guest"),
                            pnrCode = obj.optString("pnrCode"),
                            tripId = obj.optString("tripId"),
                            routeId = obj.optString("routeId"),
                            origin = obj.optString("origin"),
                            destination = obj.optString("destination"),
                            departureDate = obj.optString("departureDate"),
                            departureTime = obj.optString("departureTime"),
                            vehicleCapacity = obj.optLong("vehicleCapacity", 11L),
                            seats = seats,
                            passengerName = obj.optString("passengerName"),
                            passengerPhone = obj.optString("passengerPhone"),
                            pickupPoint = obj.optString("pickupPoint"),
                            totalFareNpr = obj.optLong("totalFareNpr"),
                            advancePaidNpr = obj.optLong("advancePaidNpr"),
                            remainingDueNpr = obj.optLong("remainingDueNpr"),
                            paymentMethod = obj.optString("paymentMethod"),
                            paymentReference = obj.optString("paymentReference"),
                            paymentStatus = obj.optString("paymentStatus"),
                            bookingStatus = obj.optString("bookingStatus"),
                            bookedByRole = obj.optString("bookedByRole", "PASSENGER"),
                            agentCompanyId = obj.optString("agentCompanyId").takeIf { it.isNotBlank() },
                            agentCommissionNpr = obj.optLong("agentCommissionNpr", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveBooking(booking: Booking): List<Booking> {
        val updated = listOf(booking) + loadBookings().filterNot { it.id == booking.id }
        persist(updated)
        savePassengerProfile(booking.passengerName, booking.passengerPhone, booking.pickupPoint)
        return updated
    }

    fun cancelBooking(bookingId: String): List<Booking> {
        val updated = loadBookings().map {
            if (it.id == bookingId) it.copy(bookingStatus = "CANCELLED") else it
        }
        persist(updated)
        return updated
    }

    private fun persist(bookings: List<Booking>) {
        val arr = JSONArray()
        bookings.forEach { b ->
            val obj = JSONObject().apply {
                put("id", b.id)
                put("userId", b.userId)
                put("pnrCode", b.pnrCode)
                put("tripId", b.tripId)
                put("routeId", b.routeId)
                put("origin", b.origin)
                put("destination", b.destination)
                put("departureDate", b.departureDate)
                put("departureTime", b.departureTime)
                put("vehicleCapacity", b.vehicleCapacity)
                put("seats", JSONArray(b.seats))
                put("passengerName", b.passengerName)
                put("passengerPhone", b.passengerPhone)
                put("pickupPoint", b.pickupPoint)
                put("totalFareNpr", b.totalFareNpr)
                put("advancePaidNpr", b.advancePaidNpr)
                put("remainingDueNpr", b.remainingDueNpr)
                put("paymentMethod", b.paymentMethod)
                put("paymentReference", b.paymentReference)
                put("paymentStatus", b.paymentStatus)
                put("bookingStatus", b.bookingStatus)
                put("bookedByRole", b.bookedByRole)
                put("agentCompanyId", b.agentCompanyId ?: "")
                put("agentCommissionNpr", b.agentCommissionNpr)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_BOOKINGS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "rbk_guest_bookings"
        private const val KEY_BOOKINGS = "bookings_json"
        private const val KEY_PROFILE_NAME = "saved_passenger_name"
        private const val KEY_PROFILE_PHONE = "saved_passenger_phone"
        private const val KEY_PROFILE_PICKUP = "saved_passenger_pickup"
    }
}
