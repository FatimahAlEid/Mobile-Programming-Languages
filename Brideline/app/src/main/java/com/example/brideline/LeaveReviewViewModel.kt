package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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

data class LeaveReviewUiState(
    val displayProvider: String = "Service Provider",
    val category: String = "",
    val region: String = "",
    val completedDateText: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val previewSubmittedNotice: Boolean = false
)

class LeaveReviewViewModel(
    private val weddingId: String,
    private val appointmentId: String,
    initialProviderName: String,
    private val isPreview: Boolean = false,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LeaveReviewUiState(
            displayProvider = initialProviderName.ifBlank { "Service Provider" },
            category = if (isPreview) "Florist" else "",
            region = if (isPreview) "Eastern Province" else "",
            completedDateText = if (isPreview) "05 Oct 2026" else ""
        )
    )
    val uiState: StateFlow<LeaveReviewUiState> = _uiState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    init {
        observeAppointment()
    }

    private fun observeAppointment() {
        if (isPreview || appointmentId.isBlank()) return

        listenerRegistration = db.collection("bookings")
            .document(appointmentId)
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val fetchedProvider = doc.getString("providerName").orEmpty().trim()
                    val fetchedCategory = doc.getString("category").orEmpty().trim()
                    val fetchedRegion = doc.getString("region").orEmpty().trim()
                    val fetchedDate = doc.extractFormattedDate(
                        "scheduledDate",
                        "completedDate",
                        "date",
                        "appointmentDate",
                        "createdAt"
                    )

                    _uiState.update { state ->
                        state.copy(
                            displayProvider = fetchedProvider.ifBlank { state.displayProvider },
                            category = fetchedCategory,
                            region = fetchedRegion,
                            completedDateText = fetchedDate
                        )
                    }
                }
            }
    }

    fun clearNotices() {
        _uiState.update { it.copy(error = null, previewSubmittedNotice = false) }
    }

    fun submitReview(
        rating: Int,
        reviewText: String,
        onReviewSubmitted: () -> Unit
    ) {
        if (_uiState.value.isSubmitting) return

        if (rating == 0) {
            _uiState.update { it.copy(error = "Please select a rating.") }
            return
        }

        val comment = reviewText.trim()
        _uiState.update { it.copy(error = null) }

        if (isPreview) {
            _uiState.update { it.copy(previewSubmittedNotice = true) }
            onReviewSubmitted()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            try {
                val bookingRef = db.collection("bookings").document(appointmentId)
                val reviewRef = db.collection("reviews").document()
                val fallbackProvider = _uiState.value.displayProvider

                db.runTransaction { transaction ->
                    val booking = transaction.get(bookingRef)
                    check(booking.exists() && booking.getString("weddingId") == weddingId) {
                        "Appointment not found for this wedding."
                    }
                    check(
                        booking.getString("status").orEmpty().trim()
                            .equals("completed", ignoreCase = true)
                    ) {
                        "You can review a completed appointment."
                    }
                    check(booking.getBoolean("reviewed") != true) {
                        "This appointment already has a review."
                    }

                    val review = mapOf(
                        "weddingId" to weddingId,
                        "bookingId" to appointmentId,
                        "providerName" to booking.getString("providerName")
                            .orEmpty().ifBlank { fallbackProvider },
                        "rating" to rating,
                        "review" to comment,
                        "createdAt" to FieldValue.serverTimestamp()
                    )

                    transaction.set(reviewRef, review)
                    transaction.update(bookingRef, "reviewed", true)
                    Unit
                }.await()

                onReviewSubmitted()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = e.localizedMessage ?: "Could not submit your review.")
                }
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }

    private fun DocumentSnapshot.extractFormattedDate(vararg fieldNames: String): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        for (field in fieldNames) {
            val raw = get(field) ?: continue
            when (raw) {
                is Timestamp -> return formatter.format(raw.toDate())
                is Date -> return formatter.format(raw)
                is Long -> return formatter.format(Date(raw))
                is String -> if (raw.isNotBlank()) return raw.trim()
            }
        }
        return ""
    }
}