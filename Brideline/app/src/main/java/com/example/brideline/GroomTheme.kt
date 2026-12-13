package com.example.brideline

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Brideline — colours, font and small shared pieces for Groom Home, Payment History and Reviews.
 * Values are taken from the Figma frames "Groom -Home Page", "Groom -Payment History" and "Reviews".
 */

internal val GroomRose = Color(0xFFD2647D)        // primary
internal val GroomRoseText = Color(0xFFDE878D)    // "Bride Line . Groom", "Welcome back", "See all"
internal val GroomPinkCard = Color(0xFFEDBEC6)    // selected tile, upcoming card, search bar
internal val GroomPinkLight = Color(0xFFFADDE2)   // tiles
internal val GroomCanvas = Color(0xFFECEDF3)      // screen background (same as the team pages and bottom bars)
internal val GroomPlum = Color(0xFF51383D)        // main text
internal val GroomGrey = Color(0xFF565656)        // secondary text
internal val GroomChipBg = Color(0xFFF8EDEF)      // unselected chip, rating track
internal val GroomChipBorder = Color(0xFFE9D4DA)
internal val GroomChipText = Color(0xFF817781)

/** Archivo SemiBold, the font in the style guide (res/font/archivo_semibold.ttf). */
internal val GroomFont = FontFamily(Font(R.font.archivo_semibold, FontWeight.SemiBold))

private val GroomColorScheme = lightColorScheme(
    primary = GroomRose,
    onPrimary = Color.White,
    background = GroomCanvas,
    onBackground = GroomPlum,
    surface = Color.White,
    onSurface = GroomPlum,
    onSurfaceVariant = GroomGrey,
)

@Composable
fun GroomTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GroomColorScheme, content = content)
}

/** 13000.0 -> "13,000" */
internal fun groomAmount(value: Double): String =
    NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }.format(value)

/** "11 Mar 2027" (Groom Home) */
internal fun groomDate(date: Date): String = SimpleDateFormat("d MMM yyyy", Locale.US).format(date)

/** "05 Oct 2026" (Payment History and Reviews) */
internal fun groomDatePadded(date: Date): String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(date)

@Composable
internal fun GroomErrorMessage(error: GroomLoadError, detail: String = ""): String {
    if (error == GroomLoadError.FAILED && detail.isNotBlank()) return detail
    return stringResource(
        when (error) {
            GroomLoadError.NOT_SIGNED_IN -> R.string.groom_error_not_signed_in
            GroomLoadError.NOT_LINKED -> R.string.groom_error_not_linked
            GroomLoadError.FAILED -> R.string.groom_error_failed
        }
    )
}

@Composable
internal fun GroomLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = GroomRose)
    }
}

/** Message with a Retry button, used for load errors on all three screens. */
@Composable
internal fun GroomErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, color = GroomPlum, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = GroomRose)) {
            Text(stringResource(R.string.groom_retry), fontFamily = GroomFont)
        }
    }
}

/** Header from the Figma frames: back arrow on the left, 21sp title in the middle. */
@Composable
internal fun GroomTopBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(58.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
            Image(
                painter = painterResource(R.drawable.ic_groom_back),
                contentDescription = stringResource(R.string.groom_back),
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            title,
            color = GroomPlum,
            fontFamily = GroomFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 21.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        // Same width as the back button so the title stays centred.
        Box(Modifier.size(40.dp))
    }
}
