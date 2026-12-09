package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BookingDetails(
    val provider: String,
    val category: String,
    val region: String,
    val status: String,
    val date: String,
    val time: String,
    val location: String,
    val service: String,
    val price: String,
    val paymentStatus: String,
    val reviewed: Boolean = false
)

data class AppointmentDetailsUiState(
    val booking: BookingDetails? = null,
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val isCancelling: Boolean = false,
    val cancelError: String? = null
)

class AppointmentDetailsViewModel(
    private val weddingId: String,
    private val appointmentId: String,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    private val isPreviewMode = weddingId == "preview-wedding"

    private val _uiState = MutableStateFlow(AppointmentDetailsUiState())
    val uiState: StateFlow<AppointmentDetailsUiState> = _uiState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    init {
        loadAppointment()
    }

    fun loadAppointment() {
        listenerRegistration?.remove()

        if (isPreviewMode) {
            _uiState.value = AppointmentDetailsUiState(
                booking = getPreviewBooking(appointmentId),
                isLoading = false
            )
            return
        }

        if (weddingId.isBlank() || appointmentId.isBlank()) {
            _uiState.value = AppointmentDetailsUiState(
                isLoading = false,
                loadError = "Appointment not found."
            )
            return
        }

        _uiState.update { it.copy(isLoading = true, loadError = null) }

        listenerRegistration = db.collection("bookings")
            .document(appointmentId)
            .addSnapshotListener { snapshot, failure ->
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadError = failure.localizedMessage ?: "Could not load appointment."
                        )
                    }
                    return@addSnapshotListener
                }

                if (snapshot == null ||
                    !snapshot.exists() ||
                    snapshot.get("weddingId") != weddingId
                ) {
                    _uiState.update {
                        it.copy(
                            booking = null,
                            isLoading = false,
                            loadError = "Appointment not found."
                        )
                    }
                    return@addSnapshotListener
                }

                runCatching { snapshot.toBookingDetails() }
                    .onSuccess { details ->
                        _uiState.update {
                            it.copy(
                                booking = details,
                                isLoading = false,
                                loadError = null
                            )
                        }
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                booking = null,
                                isLoading = false,
                                loadError = error.localizedMessage
                                    ?: "Could not read appointment details."
                            )
                        }
                    }
            }
    }

    fun cancelBooking() {
        if (_uiState.value.isCancelling) return

        if (isPreviewMode) {
            _uiState.update { state ->
                state.copy(booking = state.booking?.copy(status = "Cancelled"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isCancelling = true, cancelError = null) }
            try {
                val ref = db.collection("bookings").document(appointmentId)

                db.runTransaction { transaction ->
                    val current = transaction.get(ref)

                    check(current.exists() && current.get("weddingId") == weddingId) {
                        "Appointment not found."
                    }

                    val status = current.getString("status")
                        .orEmpty()
                        .trim()
                        .lowercase(Locale.ROOT)

                    check(status !in setOf("completed", "cancelled", "canceled")) {
                        "This booking can no longer be cancelled."
                    }

                    transaction.update(ref, "status", "Cancelled")
                    Unit
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(cancelError = e.localizedMessage ?: "Could not cancel booking.")
                }
            } finally {
                _uiState.update { it.copy(isCancelling = false) }
            }
        }
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }

    private fun DocumentSnapshot.toBookingDetails(): BookingDetails {
        fun textField(name: String): String =
            (get(name) as? String).orEmpty().trim()

        val scheduledDate = requireNotNull(getTimestamp("scheduledDate")) {
            "Appointment date is missing."
        }.toDate()

        val priceText = get("price")?.toString()?.trim().orEmpty()
        val displayPrice = when {
            priceText.isBlank() -> "Not specified"
            priceText.toBigDecimalOrNull() != null -> {
                val amount = priceText.toBigDecimal().stripTrailingZeros().toPlainString()
                "SAR $amount"
            }
            else -> priceText
        }

        return BookingDetails(
            provider = textField("providerName").ifBlank { "Service Provider" },
            category = textField("category"),
            region = textField("region"),
            status = textField("status").ifBlank { "Unknown" },
            date = formatBookingDate(scheduledDate, "d MMMM yyyy"),
            time = formatBookingDate(scheduledDate, "h:mm a"),
            location = textField("location").ifBlank { "Not specified" },
            service = textField("serviceName")
                .ifBlank { textField("service") }
                .ifBlank { "Not specified" },
            price = displayPrice,
            paymentStatus = textField("paymentStatus").ifBlank { "Not specified" },
            reviewed = get("reviewed") == true
        )
    }

    private fun formatBookingDate(date: Date, pattern: String): String {
        return SimpleDateFormat(pattern, Locale.ENGLISH).format(date)
    }

    private fun getPreviewBooking(id: String): BookingDetails = when (id) {
        "2" -> BookingDetails(
            provider = "Bloom Events",
            category = "Flowers",
            region = "Eastern Province",
            status = "Pending",
            date = "23 November 2026",
            time = "03:44 AM",
            location = "Khobar",
            service = "Floral Arrangement",
            price = "SAR 450",
            paymentStatus = "Deposit Due"
        )
        "3" -> BookingDetails(
            provider = "Pearl Hall",
            category = "Venue",
            region = "Eastern Province",
            status = "Completed",
            date = "20 November 2026",
            time = "05:00 PM",
            location = "Dammam",
            service = "Hall Booking",
            price = "SAR 1500",
            paymentStatus = "Paid",
            reviewed = false
        )
        else -> BookingDetails(
            provider = "Rose Studio",
            category = "Photography",
            region = "Eastern Province",
            status = "Confirmed",
            date = "22 November 2026",
            time = "03:44 AM",
            location = "Dammam",
            service = "Wedding Photography",
            price = "SAR 800",
            paymentStatus = "Paid"
        )
    }

    class Factory(
        private val weddingId: String,
        private val appointmentId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppointmentDetailsViewModel(weddingId, appointmentId) as T
        }
    }
}