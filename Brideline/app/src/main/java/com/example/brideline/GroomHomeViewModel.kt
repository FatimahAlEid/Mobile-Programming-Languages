package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

/** Why the Groom Home could not be shown. The screen turns each one into a message. */
enum class GroomLoadError { NOT_SIGNED_IN, NOT_LINKED, FAILED }

data class UpcomingPayment(val title: String, val providerName: String, val due: Date, val amount: Double)

data class GroomHomeUiState(
    val isLoading: Boolean = true,
    val error: GroomLoadError? = null,
    /** Message from the team's ErrorHandler (no internet, permission...); empty = use the default text. */
    val errorMessage: String = "",
    val groomName: String = "",
    val weddingDate: Date? = null,
    val totalBudget: Double = 0.0,
    val totalPaid: Double = 0.0,
    val upcoming: UpcomingPayment? = null,
) {
    /** What is left of the budget after paid payments; never below zero. */
    val remaining: Double get() = (totalBudget - totalPaid).coerceAtLeast(0.0)
}

class GroomHomeViewModel(
    private val repository: GroomRepository = GroomRepository(),
    private val currentUid: () -> String? = { FirebaseAuth.getInstance().currentUser?.uid },
) : ViewModel() {

    private val _uiState = MutableStateFlow(GroomHomeUiState())
    val uiState: StateFlow<GroomHomeUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Also called by the Retry button. */
    fun load() {
        val uid = currentUid()
        if (uid == null) {
            _uiState.value = GroomHomeUiState(isLoading = false, error = GroomLoadError.NOT_SIGNED_IN)
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val weddingId = repository.findWeddingId(uid)
                val name = repository.loadFirstName(uid)
                val budget = repository.loadTotalBudget(weddingId, uid)
                val weddingDate = repository.loadWeddingDate(weddingId)
                val payments = repository.loadPayments(weddingId)

                _uiState.value = GroomHomeUiState(
                    isLoading = false,
                    groomName = name,
                    weddingDate = weddingDate,
                    totalBudget = budget,
                    totalPaid = payments.filter { it.status == PaymentStatus.PAID }.sumOf { it.amount },
                    upcoming = nextDuePayment(payments),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: WeddingNotLinkedException) {
                _uiState.update { it.copy(isLoading = false, error = GroomLoadError.NOT_LINKED) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = GroomLoadError.FAILED, errorMessage = ErrorHandler.getMessage(e, ""))
                }
            }
        }
    }

    companion object {
        /** The unpaid payment (of a booking that is not cancelled) with the closest due date from today on. */
        fun nextDuePayment(payments: List<WeddingPayment>, now: Date = Date()): UpcomingPayment? {
            val startOfToday = Calendar.getInstance().apply {
                time = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.time

            val next = payments
                .filter { it.status != PaymentStatus.PAID && !it.bookingCancelled }
                .mapNotNull { payment -> payment.dueDate?.let { due -> payment to due } }
                .filter { (_, due) -> !due.before(startOfToday) }
                .minByOrNull { (_, due) -> due }
                ?: return null

            val (payment, due) = next
            return UpcomingPayment(payment.title, payment.providerName, due, payment.amount)
        }
    }
}
