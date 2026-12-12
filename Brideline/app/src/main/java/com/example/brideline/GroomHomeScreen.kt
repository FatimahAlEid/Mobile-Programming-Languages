package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

/*
 * Brideline — Groom Home Page (Figma frame "Groom -Home Page")
 * GroomHomeRoute owns the state through GroomHomeViewModel; GroomHomeScreen only draws it.
 * Data: User.fullName, Wedding.weddingDate, the wedding budget and the wedding's payments.
 */

@Composable
fun GroomHomeRoute(
    onPaymentHistoryClick: () -> Unit,
    onDueDatesClick: () -> Unit,
    onInvoicesClick: () -> Unit,
    onTabSelected: (BridelineTab) -> Unit,
    onBudgetClick: () -> Unit = {},
    viewModel: GroomHomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    GroomHomeScreen(
        state = state,
        onRetryClick = viewModel::load,
        onPaymentHistoryClick = onPaymentHistoryClick,
        onDueDatesClick = onDueDatesClick,
        onInvoicesClick = onInvoicesClick,
        onTabSelected = onTabSelected,
        onBudgetClick = onBudgetClick,
    )
}

@Composable
fun GroomHomeScreen(
    state: GroomHomeUiState,
    onRetryClick: () -> Unit,
    onPaymentHistoryClick: () -> Unit,
    onDueDatesClick: () -> Unit,
    onInvoicesClick: () -> Unit,
    onTabSelected: (BridelineTab) -> Unit,
    onBudgetClick: () -> Unit = {},
) {
    GroomTheme {
        Scaffold(
            containerColor = GroomCanvas,
            // The team's groom bottom bar (BridelineBottomBarG.kt).
            bottomBar = { BridelineBottomBar(selectedTab = BridelineTab.Home, onTabSelected = onTabSelected) },
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)
            when {
                state.isLoading -> GroomLoading(contentModifier)
                state.error != null -> GroomErrorState(GroomErrorMessage(state.error, state.errorMessage), onRetryClick, contentModifier)
                else -> GroomHomeContent(state, onPaymentHistoryClick, onDueDatesClick, onInvoicesClick, onBudgetClick, contentModifier)
            }
        }
    }
}

@Composable
private fun GroomHomeContent(
    state: GroomHomeUiState,
    onPaymentHistoryClick: () -> Unit,
    onDueDatesClick: () -> Unit,
    onInvoicesClick: () -> Unit,
    onBudgetClick: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Header
        Column(Modifier.padding(horizontal = 15.dp)) {
            HomeText(stringResource(R.string.groom_app_label), 16.sp, GroomRoseText)
            HomeText(
                stringResource(R.string.groom_home_title), 27.sp, GroomPlum,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(6.dp))
            HomeText(
                if (state.groomName.isBlank()) stringResource(R.string.groom_welcome_no_name)
                else stringResource(R.string.groom_welcome, state.groomName),
                16.sp, GroomRoseText,
            )
        }
        Spacer(Modifier.height(12.dp))

        WeddingCountdownCard(state.weddingDate)

        SectionTitle(stringResource(R.string.groom_quick_access), Modifier.padding(top = 36.dp, bottom = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(Icons.Outlined.CalendarMonth, stringResource(R.string.groom_due_dates), onDueDatesClick, Modifier.weight(1f))
            QuickTile(
                Icons.Outlined.CreditCard, stringResource(R.string.groom_payment_history), onPaymentHistoryClick,
                Modifier.weight(1f), highlighted = true,
            )
            QuickTile(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.groom_invoices), onInvoicesClick, Modifier.weight(1f))
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle(stringResource(R.string.groom_payment_overview), Modifier.weight(1f))
            HomeText(
                stringResource(R.string.groom_see_all), 12.sp, GroomRoseText,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onPaymentHistoryClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            // Total paid opens the payments; Remaining opens the budget pages.
            OverviewTile(Icons.Outlined.Payments, stringResource(R.string.groom_total_paid), state.totalPaid, onPaymentHistoryClick, Modifier.weight(1f))
            OverviewTile(Icons.Outlined.AccountBalanceWallet, stringResource(R.string.groom_remaining), state.remaining, onBudgetClick, Modifier.weight(1f))
        }

        SectionTitle(stringResource(R.string.groom_upcoming_appointments), Modifier.padding(top = 36.dp, bottom = 12.dp))
        val upcoming = state.upcoming
        if (upcoming == null) {
            HomeText(stringResource(R.string.groom_no_upcoming), 14.sp, GroomGrey, Modifier.padding(horizontal = 8.dp))
        } else {
            UpcomingCard(upcoming, onClick = onPaymentHistoryClick)
        }
    }
}

/** Every text on this screen is Archivo SemiBold in the Figma frame. */
@Composable
private fun HomeText(
    text: String,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = size, color = color),
    )
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    HomeText(title, 18.sp, GroomPlum, modifier.padding(horizontal = 12.dp).semantics { heading() })
}

@Composable
private fun WeddingCountdownCard(weddingDate: Date?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .heightIn(min = 102.dp)
            .background(GroomRose, RoundedCornerShape(10.dp))
            .padding(horizontal = 19.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        HomeText(stringResource(R.string.groom_wedding_day), 16.sp, GroomPinkCard)
        if (weddingDate == null) {
            HomeText(stringResource(R.string.groom_wedding_date_missing), 24.sp, GroomCanvas)
        } else {
            val days = TimeUnit.MILLISECONDS.toDays(weddingDate.time - System.currentTimeMillis()).coerceAtLeast(0).toInt()
            HomeText(groomDate(weddingDate), 32.sp, GroomCanvas)
            HomeText(stringResource(R.string.groom_days_left, days), 16.sp, GroomPinkCard)
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    highlighted: Boolean = false,
) {
    Column(
        modifier
            .height(81.dp)
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .background(if (highlighted) GroomPinkCard else GroomPinkLight, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Decorative: TalkBack reads the label below it.
        Icon(icon, contentDescription = null, tint = GroomPlum, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(4.dp))
        HomeText(label, 12.sp, GroomPlum, align = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun OverviewTile(icon: ImageVector, label: String, amount: Double, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .height(71.dp)
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .background(GroomPinkLight, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = GroomPlum, modifier = Modifier.size(34.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            HomeText(label, 12.sp, GroomPlum)
            Spacer(Modifier.height(6.dp))
            HomeText(stringResource(R.string.amount_sar, groomAmount(amount)), 16.sp, GroomPlum, maxLines = 1)
        }
    }
}

@Composable
private fun UpcomingCard(upcoming: UpcomingPayment, onClick: () -> Unit) {
    val title = upcoming.title.ifBlank { upcoming.providerName }.ifBlank { stringResource(R.string.history_payment_fallback) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .heightIn(min = 102.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(GroomPinkCard)
            .clickable(onClickLabel = title, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Event, contentDescription = null, tint = GroomPlum, modifier = Modifier.padding(horizontal = 8.dp).size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            HomeText(title, 24.sp, GroomPlum, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            HomeText(
                stringResource(R.string.groom_due_line, groomDate(upcoming.due), groomAmount(upcoming.amount)),
                12.sp, GroomPlum,
            )
        }
    }
}

// ---------------- Previews (sample data only, never used by the app) ----------------
private fun previewDate(y: Int, m: Int, d: Int): Date = Calendar.getInstance().apply { set(y, m - 1, d, 18, 0, 0) }.time

private val previewState = GroomHomeUiState(
    isLoading = false,
    groomName = "Ayman",
    weddingDate = previewDate(2027, 3, 11),
    totalBudget = 19000.0,
    totalPaid = 4500.0,
    upcoming = UpcomingPayment("Venue Deposit", "Al-Noor Grand Hall", previewDate(2026, 12, 20), 13000.0),
)

@Composable
private fun GroomHomePreview(state: GroomHomeUiState) {
    GroomHomeScreen(state, onRetryClick = {}, onPaymentHistoryClick = {}, onDueDatesClick = {}, onInvoicesClick = {}, onTabSelected = {})
}

@Preview(showBackground = true, name = "Groom Home", widthDp = 402, heightDp = 874)
@Composable
private fun GroomHomeScreenPreview() = GroomHomePreview(previewState)

@Preview(showBackground = true, name = "Groom Home – nothing due", widthDp = 402, heightDp = 874)
@Composable
private fun GroomHomeEmptyPreview() = GroomHomePreview(previewState.copy(upcoming = null))

@Preview(showBackground = true, name = "Groom Home – not linked", widthDp = 402, heightDp = 874)
@Composable
private fun GroomHomeNotLinkedPreview() = GroomHomePreview(GroomHomeUiState(isLoading = false, error = GroomLoadError.NOT_LINKED))
