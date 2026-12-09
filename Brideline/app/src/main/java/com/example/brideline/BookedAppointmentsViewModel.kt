package com.example.brideline

import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppointmentRow(
    val id: String,
    val provider: String,
    val category: String,
    val time: Long,
    val status: String,
    val imageUrl: String
)

data class BookedAppointmentsUiState(
    val rows: List<AppointmentRow> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

class BookedAppointmentsViewModel(
    private val weddingId: String,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookedAppointmentsUiState())
    val uiState: StateFlow<BookedAppointmentsUiState> = _uiState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    init {
        loadAppointments()
    }

    fun loadAppointments() {
        listenerRegistration?.remove()

        if (weddingId.isBlank()) {
            _uiState.value = BookedAppointmentsUiState(
                isLoading = false,
                error = "Your wedding could not be identified."
            )
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }

        listenerRegistration = db.collection("bookings")
            .whereEqualTo("weddingId", weddingId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = failure.localizedMessage ?: "Could not load appointments."
                        )
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    runCatching {
                        snapshot.documents.map { doc ->
                            val date = requireNotNull(doc.getTimestamp("scheduledDate")) {
                                "Booking ${doc.id} is missing scheduledDate."
                            }

                            AppointmentRow(
                                id = doc.id,
                                provider = doc.getString("providerName")
                                    .orEmpty()
                                    .ifBlank { "Service Provider" },
                                category = doc.getString("category").orEmpty(),
                                time = date.toDate().time,
                                status = doc.getString("status").orEmpty(),
                                imageUrl = doc.getString("imageUrl").orEmpty()
                            )
                        }
                    }.onSuccess { bookings ->
                        _uiState.update {
                            it.copy(
                                rows = bookings,
                                error = null,
                                isLoading = bookings.isEmpty() && snapshot.metadata.isFromCache
                            )
                        }
                    }.onFailure { cause ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = cause.localizedMessage ?: "Check the booking fields."
                            )
                        }
                    }
                }
            }
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }
}