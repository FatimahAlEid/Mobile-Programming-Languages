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

        listenerRegistration = db.collection("Booking")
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
                    snapshot.getString("weddingId") != weddingId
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

                viewModelScope.launch {
                    try {
                        val details = buildBookingDetails(snapshot)
                        _uiState.update {
                            it.copy(
                                booking = details,
                                isLoading = false,
                                loadError = null
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (error: Exception) {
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
                val ref = db.collection("Booking").document(appointmentId)

                db.runTransaction { transaction ->
                    val current = transaction.get(ref)

                    check(current.exists() && current.getString("weddingId") == weddingId) {
                        "Appointment not found."
                    }

                    val status = current.getString("bookingStatus")
                        .orEmpty()
                        .ifBlank { current.getString("status").orEmpty() }
                        .trim()
                        .lowercase(Locale.ROOT)

                    check(status !in setOf("completed", "cancelled", "canceled")) {
                        "This booking can no longer be cancelled."
                    }

                    transaction.update(ref, "bookingStatus", "cancelled")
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

    private suspend fun buildBookingDetails(doc: DocumentSnapshot): BookingDetails {
        fun textField(name: String): String =
            (doc.get(name) as? String).orEmpty().trim()

        val scheduledDate = requireNotNull(
            doc.getTimestamp("appointmentAt") ?: doc.getTimestamp("scheduledDate")
        ) {
            "Appointment date is missing."
        }.toDate()

        val businessId = textField("businessId")
        val serviceId = textField("serviceId")

        var providerName = ""
        var categoryName = ""
        var regionName = ""
        var locationName = textField("location").ifBlank { textField("location ") }

        if (businessId.isNotBlank()) {
            val businessDoc = db.collection("BusinessDetails")
                .document(businessId)
                .get()
                .await()
            if (businessDoc.exists()) {
                providerName = businessDoc.getString("businessName").orEmpty().trim()
                categoryName = businessDoc.getString("category").orEmpty().trim()
                regionName = businessDoc.getString("region").orEmpty().trim()
                    .ifBlank { businessDoc.getString("city").orEmpty().trim() }
                if (locationName.isBlank()) {
                    locationName = (businessDoc.getString("location")
                        ?: businessDoc.getString("location "))
                        .orEmpty().trim()
                        .ifBlank { regionName }
                }
            }
        }

        var serviceName = textField("serviceName").ifBlank { textField("service") }
        if (serviceName.isBlank() && serviceId.isNotBlank()) {
            val serviceDoc = db.collection("Service")
                .document(serviceId)
                .get()
                .await()
            if (serviceDoc.exists()) {
                serviceName = serviceDoc.getString("serviceName").orEmpty().trim()
            }
        }

        val priceText = doc.get("price")?.toString()?.trim().orEmpty()
        val displayPrice = when {
            priceText.isBlank() -> "Not specified"
            priceText.toBigDecimalOrNull() != null -> {
                val amount = priceText.toBigDecimal().stripTrailingZeros().toPlainString()
                "SAR $amount"
            }
            else -> priceText
        }

        val rawStatus = textField("bookingStatus")
            .ifBlank { textField("status") }
            .ifBlank { "Unknown" }

        val paymentStatusFromTable = fetchPaymentStatus(appointmentId)
        val rawPaymentStatus = paymentStatusFromTable
            .ifBlank { "Not specified" }
            .replaceFirstChar { it.uppercaseChar() }

        val ratingById = db.collection("Rating").document(appointmentId).get().await()
        val isReviewed = if (ratingById.exists()) {
            true
        } else {
            val ratingQuery = db.collection("Rating")
                .whereEqualTo("bookingId", appointmentId)
                .limit(1)
                .get()
                .await()
            !ratingQuery.isEmpty
        }

        return BookingDetails(
            provider = providerName.ifBlank { "Service Provider" },
            category = categoryName,
            region = regionName,
            status = rawStatus,
            date = formatBookingDate(scheduledDate, "d MMMM yyyy"),
            time = formatBookingDate(scheduledDate, "h:mm a"),
            location = locationName.ifBlank { "Not specified" },
            service = serviceName.ifBlank { "Not specified" },
            price = displayPrice,
            paymentStatus = rawPaymentStatus,
            reviewed = isReviewed
        )
    }

    private suspend fun fetchPaymentStatus(bookingId: String): String {
        val byBookingId = db.collection("Payment")
            .whereEqualTo("bookingId", bookingId)
            .limit(1)
            .get()
            .await()

        val paymentDoc = byBookingId.documents.firstOrNull()
            ?: db.collection("Payment")
                .whereEqualTo("appointmentId", bookingId)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
            ?: db.collection("Payment").document(bookingId).get().await().takeIf { it.exists() }

        return paymentDoc?.getString("paymentStatus").orEmpty().trim()
            .ifBlank { paymentDoc?.getString("status").orEmpty().trim() }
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