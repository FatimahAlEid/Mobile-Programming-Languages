package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Groom Profile tab: who is signed in, and a Log out button.
 * The name comes from User.fullName (same field Groom Home uses), the email from Firebase Auth.
 */
@Composable
fun GroomProfileRoute(
    onBackClick: () -> Unit,
    onLogout: () -> Unit,
    onTabSelected: (BridelineTab) -> Unit,
) {
    val user = FirebaseAuth.getInstance().currentUser
    val fullName by produceState(initialValue = "", user?.uid) {
        val uid = user?.uid ?: return@produceState
        value = try {
            FirebaseFirestore.getInstance().collection("User").document(uid).get().await()
                .getString("fullName").orEmpty().trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "" // The email is still shown, so a failed name load doesn't block the page.
        }
    }
    GroomProfileScreen(
        fullName = fullName,
        email = user?.email.orEmpty(),
        onBackClick = onBackClick,
        onLogout = onLogout,
        onTabSelected = onTabSelected,
    )
}

@Composable
fun GroomProfileScreen(
    fullName: String,
    email: String,
    onBackClick: () -> Unit,
    onLogout: () -> Unit,
    onTabSelected: (BridelineTab) -> Unit,
) {
    GroomTheme {
        Scaffold(
            containerColor = GroomCanvas,
            topBar = { GroomTopBar(stringResource(R.string.groom_profile_title), onBackClick) },
            // The team's groom bottom bar (BridelineBottomBarG.kt).
            bottomBar = { BridelineBottomBar(selectedTab = BridelineTab.Profile, onTabSelected = onTabSelected) },
        ) { innerPadding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(GroomPinkCard, RoundedCornerShape(16.dp))
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = GroomPlum,
                        modifier = Modifier.size(48.dp),
                    )
                    Column(Modifier.padding(start = 16.dp).weight(1f)) {
                        Text(
                            fullName.ifBlank { stringResource(R.string.groom_profile_role) },
                            color = GroomPlum,
                            fontFamily = GroomFont,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (email.isNotBlank()) {
                            Text(
                                email,
                                color = GroomGrey,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            stringResource(R.string.groom_profile_role),
                            color = GroomRoseText,
                            fontFamily = GroomFont,
                            fontSize = 13.sp,
                        )
                    }
                }

                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = GroomRose),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        stringResource(R.string.groom_logout),
                        fontFamily = GroomFont,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GroomProfileScreenPreview() {
    GroomProfileScreen(
        fullName = "Ahmed Alqahtani",
        email = "ahmed@example.com",
        onBackClick = {},
        onLogout = {},
        onTabSelected = {},
    )
}
