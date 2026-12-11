package com.example.brideline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar
import java.util.Date

/**
 * UI tests for Groom Home, Payment History and Reviews (Aeshah Almaghrabi).
 * Each test draws one screen with sample data, so no login, Firebase or internet is needed.
 */
@RunWith(AndroidJUnit4::class)
class GroomScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun date(y: Int, m: Int, d: Int): Date =
        Calendar.getInstance().apply { set(y, m - 1, d, 18, 0, 0) }.time

    // ---------------- Groom Home ----------------

    private val homeState = GroomHomeUiState(
        isLoading = false,
        groomName = "Ayman",
        weddingDate = date(2027, 3, 11),
        totalBudget = 19000.0,
        totalPaid = 4500.0,
        upcoming = UpcomingPayment("Venue Deposit", "Al-Noor Grand Hall", date(2026, 12, 20), 13000.0),
    )

    @Test
    fun groomHome_showsWeddingAndPaymentOverview() {
        composeRule.setContent {
            GroomHomeScreen(homeState, {}, {}, {}, {}, {})
        }
        composeRule.onNodeWithText(text(R.string.groom_welcome, "Ayman")).assertIsDisplayed()
        composeRule.onNodeWithText("11 Mar 2027").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.amount_sar, "4,500")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.amount_sar, "14,500")).assertIsDisplayed()
        composeRule.onNodeWithText("Venue Deposit").assertIsDisplayed()
    }

    @Test
    fun groomHome_buttonsCallTheirActions() {
        var paymentHistory = 0
        var dueDates = 0
        var invoices = 0
        var budget = 0
        var tab: BridelineTab? = null
        composeRule.setContent {
            GroomHomeScreen(
                state = homeState,
                onRetryClick = {},
                onPaymentHistoryClick = { paymentHistory++ },
                onDueDatesClick = { dueDates++ },
                onInvoicesClick = { invoices++ },
                onTabSelected = { tab = it },
                onBudgetClick = { budget++ },
            )
        }
        composeRule.onNodeWithText(text(R.string.groom_payment_history)).performClick()
        composeRule.onNodeWithText(text(R.string.groom_see_all)).performClick()
        composeRule.onNodeWithText(text(R.string.groom_due_dates)).performClick()
        composeRule.onNodeWithText(text(R.string.groom_invoices)).performClick()
        composeRule.onNodeWithText(text(R.string.groom_total_paid)).performClick()
        composeRule.onNodeWithText(text(R.string.groom_remaining)).performClick()
        composeRule.onNodeWithText("Venue Deposit").performClick()
        composeRule.onNodeWithText(BridelineTab.Budget.label).performClick()

        // Payment History tile + See all + Total paid + the upcoming card
        assertEquals(4, paymentHistory)
        assertEquals(1, budget)
        assertEquals(1, dueDates)
        assertEquals(1, invoices)
        assertEquals(BridelineTab.Budget, tab)
    }

    @Test
    fun groomHome_notLinked_showsMessageAndRetry() {
        var retries = 0
        composeRule.setContent {
            GroomHomeScreen(
                GroomHomeUiState(isLoading = false, error = GroomLoadError.NOT_LINKED),
                onRetryClick = { retries++ }, {}, {}, {}, {},
            )
        }
        composeRule.onNodeWithText(text(R.string.groom_error_not_linked)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.groom_retry)).performClick()
        assertEquals(1, retries)
    }

    // ---------------- Payment History ----------------

    private val payments = listOf(
        WeddingPayment("p1", "biz-venue", "Venue Deposit", "Wedding Venue", "", 13000.0, PaymentStatus.PAID, false, null, date(2026, 10, 5)),
        WeddingPayment("p2", "biz-lulu", "Lulu Al-Otaibi", "Makeup Artist", "", 300.0, PaymentStatus.PAID, false, null, date(2026, 9, 20)),
        WeddingPayment("p3", "biz-rose", "Rose Land", "Bridal Flowers", "", 200.0, PaymentStatus.UNPAID, true, date(2026, 9, 15), null),
    )

    /** Payment History with its state kept here, the same way the ViewModel keeps it. */
    private fun setPaymentHistory(onPaymentClick: (String) -> Unit = {}, onBackClick: () -> Unit = {}) {
        composeRule.setContent {
            var state by remember { mutableStateOf(PaymentHistoryUiState(isLoading = false, payments = payments)) }
            PaymentHistoryScreen(
                state = state,
                onBackClick = onBackClick,
                onRetryClick = {},
                onQueryChange = { state = state.copy(query = it) },
                onFilterChange = { state = state.copy(filter = it) },
                onSortClick = { state = state.copy(newestFirst = !state.newestFirst) },
                onPaymentClick = onPaymentClick,
                onTabSelected = {},
                onFilterIconClick = { state = state.copy(showFilterSheet = true) },
                onFilterSheetDismiss = { state = state.copy(showFilterSheet = false) },
                onSortChange = { state = state.copy(newestFirst = it) },
            )
        }
    }

    @Test
    fun paymentHistory_showsAllPayments() {
        setPaymentHistory()
        composeRule.onNodeWithText("Venue Deposit").assertIsDisplayed()
        composeRule.onNodeWithText("Lulu Al-Otaibi").assertIsDisplayed()
        composeRule.onNodeWithText("Rose Land").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.history_amount, "13,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.history_date, "05 Oct 2026")).assertIsDisplayed()
    }

    @Test
    fun paymentHistory_chipsFilterThePayments() {
        setPaymentHistory()

        composeRule.onNodeWithText(text(R.string.history_filter_completed)).performClick()
        composeRule.onNodeWithText("Venue Deposit").assertIsDisplayed()
        composeRule.onNodeWithText("Rose Land").assertDoesNotExist()

        // "Canceled" is both a chip and a badge; the chip comes first on the screen.
        composeRule.onAllNodesWithText(text(R.string.history_filter_canceled)).onFirst().performClick()
        composeRule.onNodeWithText("Rose Land").assertIsDisplayed()
        composeRule.onNodeWithText("Venue Deposit").assertDoesNotExist()

        composeRule.onNodeWithText(text(R.string.history_filter_all)).performClick()
        composeRule.onNodeWithText("Venue Deposit").assertIsDisplayed()
        composeRule.onNodeWithText("Rose Land").assertIsDisplayed()
    }

    @Test
    fun paymentHistory_searchAndSort() {
        setPaymentHistory()

        composeRule.onNodeWithContentDescription(text(R.string.history_search_hint)).performTextInput("lulu")
        composeRule.onNodeWithText("Lulu Al-Otaibi").assertIsDisplayed()
        composeRule.onNodeWithText("Venue Deposit").assertDoesNotExist()

        composeRule.onNodeWithText(text(R.string.history_sort_newest)).performClick()
        composeRule.onNodeWithText(text(R.string.history_sort_oldest)).assertIsDisplayed()
    }

    @Test
    fun paymentHistory_filterIconOpensSheet() {
        setPaymentHistory()

        composeRule.onNodeWithContentDescription(text(R.string.history_filter_open)).performClick()
        composeRule.onNodeWithText(text(R.string.history_filter_sheet_title)).assertIsDisplayed()

        composeRule.onNodeWithText(text(R.string.history_sort_oldest_option)).performClick()
        composeRule.onNodeWithText(text(R.string.history_filter_done)).performClick()

        composeRule.onNodeWithText(text(R.string.history_filter_sheet_title)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.history_sort_oldest)).assertIsDisplayed()
    }

    @Test
    fun paymentHistory_cardOpensReviewsAndBackWorks() {
        var openedBusiness: String? = null
        var backs = 0
        setPaymentHistory(onPaymentClick = { openedBusiness = it }, onBackClick = { backs++ })

        composeRule.onNodeWithText("Lulu Al-Otaibi").performClick()
        assertEquals("biz-lulu", openedBusiness)

        composeRule.onNodeWithContentDescription(text(R.string.groom_back)).performClick()
        assertEquals(1, backs)
    }

    // ---------------- Reviews ----------------

    private val reviewsState = ReviewsUiState(
        providerName = "Rose Land",
        isLoading = false,
        reviews = listOf(
            ProviderReview("r1", "Sara A.", 5, "Beautiful flowers and excellent service.", date(2026, 9, 15)),
            ProviderReview("r2", "Noura M.", 5, "The arrangements were elegant.", date(2026, 9, 2)),
            ProviderReview("r3", "Layan H.", 4, "Lovely flowers and good communication.", date(2026, 8, 20)),
        ),
    )

    @Test
    fun reviews_showsSummaryAndReviews() {
        composeRule.setContent {
            ReviewsScreen(reviewsState, {}, {}, {}, {})
        }
        composeRule.onNodeWithText("Rose Land").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.reviews_average, 4.666)).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.resources.getQuantityString(R.plurals.reviews_based_on, 3, 3)
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Sara A.").assertIsDisplayed()
        composeRule.onNodeWithText("Layan H.").assertIsDisplayed()
    }

    @Test
    fun reviews_sortAndBack() {
        var backs = 0
        composeRule.setContent {
            var state by remember { mutableStateOf(reviewsState) }
            ReviewsScreen(
                state = state,
                onBackClick = { backs++ },
                onRetryClick = {},
                onSortClick = { state = state.copy(mostRecentFirst = !state.mostRecentFirst) },
                onTabSelected = {},
            )
        }
        composeRule.onNodeWithText(text(R.string.reviews_sort_recent)).performClick()
        composeRule.onNodeWithText(text(R.string.reviews_sort_highest)).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(text(R.string.groom_back)).performClick()
        assertEquals(1, backs)
    }

    @Test
    fun reviews_empty_showsNoReviewsYet() {
        composeRule.setContent {
            ReviewsScreen(reviewsState.copy(reviews = emptyList()), {}, {}, {}, {})
        }
        composeRule.onNodeWithText(text(R.string.reviews_empty)).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Sara A.").fetchSemanticsNodes().isEmpty())
    }
}
