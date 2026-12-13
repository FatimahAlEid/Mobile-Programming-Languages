package com.example.brideline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.brideline.navigation.BrideNavGraph
import com.example.brideline.navigation.BrideRouteFunctions
import com.example.brideline.navigation.GroomNavGraph
import com.example.brideline.ui.theme.BridelineTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BridelineTheme {
                var role by rememberSaveable { mutableStateOf<String?>(null) }

                when (role) {
                    null -> {
                        AuthFlow(
                            onAuthSuccess = { userRole ->
                                role = userRole
                            }
                        )
                    }
                    "groom" -> {
                        GroomNavGraph(
                            onLogout = {
                                FirebaseAuth.getInstance().signOut()
                                role = null
                            },
                            budgetContent = { onHome, onProfile ->
                                GroomWeddingBudget(onHome = onHome, onProfile = onProfile)
                            },
                        )
                    }
                    "bride" -> {
                        BrideNavigation()
                    }
                    "provider" -> {
                        ProviderDashboardRoute()
                    }
                }
            }
        }
    }
}

@Composable
private fun BrideNavigation() {
    // null = BrideHomeScreen, non-null = route inside BrideNavGraph
    var servicesStartRoute by rememberSaveable { mutableStateOf<String?>(null) }

    if (servicesStartRoute == null) {
        BrideHomeScreen(
            onNavigateToServices = {
                servicesStartRoute = BrideRouteFunctions.serviceCategoriesRoute()
            },
            onNavigateToCategory = { routeKey ->
                servicesStartRoute = when (routeKey) {
                    "browse_makeup" -> BrideRouteFunctions.browseMakeupArtistsRoute()
                    "browse_hair" -> BrideRouteFunctions.browseHairStylistsRoute()
                    "browse_flowers" -> BrideRouteFunctions.browseFlowerShopsRoute()
                    "browse_venues" -> BrideRouteFunctions.browseVenuesDecorRoute()
                    "browse_designers" -> BrideRouteFunctions.browseDesignersBoutiquesRoute()
                    "browse_djs" -> BrideRouteFunctions.browseDjsRoute()
                    else -> BrideRouteFunctions.serviceCategoriesRoute()
                }
            }
        )
    } else {
        val returnHome: () -> Unit = { servicesStartRoute = null }
        BackHandler(onBack = returnHome)
        BrideNavGraph(
            startDestination = servicesStartRoute!!,
            onNavigateHome = returnHome
        )
    }
}

@Composable
private fun ProviderDashboardRoute() {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    var providerName by remember { mutableStateOf("Provider") }
    val todayDate = remember {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(Date())
    }

    LaunchedEffect(uid) {
        if (uid != null) {
            try {
                val userDoc = FirebaseFirestore.getInstance()
                    .collection("User")
                    .document(uid)
                    .get()
                    .await()
                val fetchedName = userDoc.getString("fullName")
                if (!fetchedName.isNullOrBlank()) {
                    providerName = fetchedName
                }
            } catch (_: Exception) {
                // Keep default name if fetch fails
            }
        }
    }

    ProviderDashboardScreen(
        providerName = providerName,
        todayDateString = todayDate
    )
}

// Budget tab of the groom flow (GroomNavGraph). Existing auth, bride and provider flows stay unchanged.
@Composable
private fun GroomWeddingBudget(onHome: () -> Unit, onProfile: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    var retry by remember { mutableStateOf(0) }
    var weddingId by remember(uid, retry) { mutableStateOf<String?>(null) }
    var error by remember(uid, retry) { mutableStateOf<String?>(null) }

    LaunchedEffect(uid, retry) {
        if (uid == null) {
            error = "Please sign in to view your budget."
            return@LaunchedEffect
        }
        try {
            val result = FirebaseFirestore.getInstance()
                .collection("Wedding")
                .whereEqualTo("groomId", uid)
                .limit(2)
                .get()
                .await()

            when (result.size()) {
                0 -> error = "No wedding is linked to your account."
                1 -> weddingId = result.documents.first().id
                else -> error = "Multiple weddings are linked to your account."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.localizedMessage ?: "Unable to load your wedding."
        }
    }

    val currentWeddingId = weddingId
    if (currentWeddingId != null) {
        BudgetOverviewRoute(
            weddingId = currentWeddingId,
            totalBudget = 0.0,
            spentAmount = 0.0,
            categories = emptyList(),
            roleLabel = "Bride Line.Groom",
            onBack = onHome,
            onAllocate = {},
            onEdit = {},
            onHome = onHome,
            onProfile = onProfile,
            onAddPayment = {},
            onViewInvoice = { _, _ -> }
        )
    } else {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val message = error
            if (message == null) {
                CircularProgressIndicator()
            } else {
                Text(message)
                TextButton(onClick = { retry++ }) { Text("Retry") }
            }
            TextButton(onClick = onHome) { Text("Back") }
        }
    }
}