package com.example.brideline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Date

/** Logic behind Groom Home, Payment History and Reviews (no Firebase needed). */
class GroomScreensLogicTest {

    private fun date(y: Int, m: Int, d: Int): Date = Calendar.getInstance().apply { set(y, m - 1, d, 12, 0, 0) }.time

    private fun payment(
        id: String,
        status: PaymentStatus,
        due: Date? = null,
        paid: Date? = null,
        amount: Double = 100.0,
        provider: String = "Rose Land",
        cancelled: Boolean = false,
    ) = WeddingPayment(id, "biz-$id", provider, "Florist", "Deposit", amount, status, cancelled, due, paid)

    // ---------- Groom Home ----------

    @Test
    fun nextDuePayment_picksClosestUnpaidFromToday() {
        val today = date(2026, 12, 10)
        val payments = listOf(
            payment("past", PaymentStatus.UNPAID, due = date(2026, 12, 1)),
            payment("paid", PaymentStatus.PAID, due = date(2026, 12, 11)),
            payment("later", PaymentStatus.PENDING, due = date(2027, 1, 5)),
            payment("next", PaymentStatus.UNPAID, due = date(2026, 12, 20)),
        )
        val next = GroomHomeViewModel.nextDuePayment(payments, now = today)
        assertEquals(date(2026, 12, 20), next?.due)
    }

    @Test
    fun nextDuePayment_skipsCancelledBookings() {
        val payments = listOf(
            payment("cancelled", PaymentStatus.UNPAID, due = date(2026, 12, 12), cancelled = true),
            payment("next", PaymentStatus.UNPAID, due = date(2026, 12, 20)),
        )
        assertEquals(date(2026, 12, 20), GroomHomeViewModel.nextDuePayment(payments, now = date(2026, 12, 10))?.due)
    }

    @Test
    fun nextDuePayment_isNullWhenEverythingIsPaid() {
        val payments = listOf(payment("a", PaymentStatus.PAID, due = date(2026, 12, 20)))
        assertNull(GroomHomeViewModel.nextDuePayment(payments, now = date(2026, 12, 10)))
    }

    @Test
    fun remaining_neverGoesBelowZero() {
        assertEquals(0.0, GroomHomeUiState(totalBudget = 1000.0, totalPaid = 1500.0).remaining, 0.0)
        assertEquals(400.0, GroomHomeUiState(totalBudget = 1000.0, totalPaid = 600.0).remaining, 0.0)
    }

    // ---------- Payment History ----------

    private val history = listOf(
        payment("old", PaymentStatus.PAID, paid = date(2026, 8, 1)),
        payment("new", PaymentStatus.PENDING, due = date(2026, 12, 1), provider = "Glam by Sara"),
        payment("undated", PaymentStatus.UNPAID, cancelled = true),
    )

    @Test
    fun shown_sortsNewestFirstAndKeepsUndatedLast() {
        val ids = PaymentHistoryUiState(payments = history).shown.map { it.id }
        assertEquals(listOf("new", "old", "undated"), ids)
    }

    @Test
    fun shown_oldestFirst() {
        val ids = PaymentHistoryUiState(payments = history, newestFirst = false).shown.map { it.id }
        assertEquals(listOf("old", "new", "undated"), ids)
    }

    @Test
    fun shown_filtersByChipAndSearch() {
        assertEquals(listOf("old"), PaymentHistoryUiState(payments = history, filter = PaymentFilter.COMPLETED).shown.map { it.id })
        assertEquals(listOf("undated"), PaymentHistoryUiState(payments = history, filter = PaymentFilter.CANCELED).shown.map { it.id })
        assertEquals(listOf("new"), PaymentHistoryUiState(payments = history, query = " sara ").shown.map { it.id })
    }

    @Test
    fun parseStatus_readsFirestoreText() {
        assertEquals(PaymentStatus.PAID, GroomRepository.parseStatus(" Paid "))
        assertEquals(PaymentStatus.PAID, GroomRepository.parseStatus("verified"))
        assertEquals(PaymentStatus.PENDING, GroomRepository.parseStatus("pending"))
        assertEquals(PaymentStatus.UNPAID, GroomRepository.parseStatus(null))
        assertEquals(PaymentStatus.UNPAID, GroomRepository.parseStatus("overdue"))
    }

    // ---------- View Reviews ----------

    private val reviews = listOf(
        ProviderReview("a", "Sara A.", 5, "", date(2026, 9, 1)),
        ProviderReview("b", "Noura M.", 3, "", date(2026, 10, 1)),
        ProviderReview("c", "Layan H.", 4, "", date(2026, 8, 1)),
        ProviderReview("d", "Reem K.", 5, "", date(2026, 7, 1)),
    )

    @Test
    fun averageAndBreakdown() {
        val state = ReviewsUiState(reviews = reviews)
        assertEquals(4.25, state.average, 0.001)
        assertEquals(0.5f, state.share(5), 0.001f)
        assertEquals(0f, state.share(1), 0.001f)
        assertEquals(50, state.percent(5))
        assertEquals(25, state.percent(4))
    }

    @Test
    fun emptyReviews_haveZeroAverage() {
        val state = ReviewsUiState()
        assertEquals(0.0, state.average, 0.0)
        assertEquals(0f, state.share(5), 0f)
    }

    @Test
    fun sorting_mostRecentAndHighestRated() {
        assertEquals(listOf("b", "a", "c", "d"), ReviewsUiState(reviews = reviews).sorted.map { it.id })
        assertEquals(listOf("a", "d", "c", "b"), ReviewsUiState(reviews = reviews, mostRecentFirst = false).sorted.map { it.id })
    }

    @Test
    fun isCancelled_acceptsBothSpellings() {
        assertEquals(true, GroomRepository.isCancelled("Cancelled"))
        assertEquals(true, GroomRepository.isCancelled(" canceled "))
        assertEquals(false, GroomRepository.isCancelled("completed"))
        assertEquals(false, GroomRepository.isCancelled(null))
    }

    @Test
    fun shortName_keepsFirstNameAndInitial() {
        assertEquals("Sara A.", GroomRepository.shortName("Sara Ahmed Ali"))
        assertEquals("Noura", GroomRepository.shortName(" Noura "))
        assertEquals("", GroomRepository.shortName(""))
    }
}
