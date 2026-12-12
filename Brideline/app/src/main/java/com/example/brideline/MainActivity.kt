package com.example.brideline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.brideline.navigation.BrideNavGraph
import com.example.brideline.ui.theme.BridelineTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            BridelineTheme {
                var role by rememberSaveable {
                    mutableStateOf<String?>(null)
                }

                when (role) {
                    null -> {
                        AuthFlow(
                            onAuthSuccess = { userRole ->
                                role = userRole
                            }
                        )
                    }

                    "groom" -> {
                        GroomHomeScreen()
                    }

                    "bride" -> {
                        BrideNavGraph()
                    }

                    "provider" -> {
                        ProviderDashboardFirestoreScreen()
                    }
                }
            }
        }
    }
}