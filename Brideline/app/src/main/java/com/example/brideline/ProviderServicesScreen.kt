package com.example.brideline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brideline.ui.BridelineBottomBar
import com.example.brideline.ui.BridelineNavTab
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.math.BigDecimal

private val ProviderServicesBackground = Color(0xFFF6F6F8)
private val ProviderServicesRose = Color(0xFFD2647D)
private val ProviderServicesInk = Color(0xFF332227)
private val ProviderServicesMuted = Color(0xFF8C8A93)

private data class ProviderServiceItem(
    val id: String,
    val serviceName: String,
    val price: Double?
)

/**
 * Provider-only service manager. Services are stored in the Service collection
 * with businessId, serviceName, and numeric price fields.
 */
@Composable
fun ProviderServicesScreen(
    providerId: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
    onBack: () -> Unit,
    onBottomNavClick: (BridelineNavTab) -> Unit = {}
) {
    val db = remember { FirebaseFirestore.getInstance() }
    val coroutineScope = rememberCoroutineScope()

    var services by remember(providerId) {
        mutableStateOf(emptyList<ProviderServiceItem>())
    }
    var isLoading by remember(providerId) { mutableStateOf(true) }
    var loadError by remember(providerId) { mutableStateOf<String?>(null) }
    var retry by rememberSaveable(providerId) { mutableIntStateOf(0) }

    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingServiceId by rememberSaveable { mutableStateOf<String?>(null) }
    var serviceNameInput by rememberSaveable { mutableStateOf("") }
    var priceInput by rememberSaveable { mutableStateOf("") }
    var editorError by rememberSaveable { mutableStateOf<String?>(null) }

    val editingService = services.firstOrNull { it.id == editingServiceId }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(providerId, retry) {
        isLoading = true
        loadError = null
        services = emptyList()

        val signedInUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (providerId.isBlank() || providerId != signedInUid) {
            isLoading = false
            loadError = "Sign in with your provider account to manage services."
            return@LaunchedEffect
        }

        var serviceListener: ListenerRegistration? = null

        try {
            val user = db.collection("User")
                .document(providerId)
                .get()
                .await()

            if (!user.getString("role").equals("provider", ignoreCase = true)) {
                isLoading = false
                loadError = "Only provider accounts can manage services."
                return@LaunchedEffect
            }

            serviceListener = db.collection("Service")
                .whereEqualTo("businessId", providerId)
                .addSnapshotListener { snapshot, failure ->
                    if (failure != null) {
                        isLoading = false
                        loadError = failure.localizedMessage
                            ?: "Could not load your services."
                    } else if (snapshot != null) {
                        services = snapshot.documents
                            .mapNotNull(::serviceFromDocument)
                            .sortedBy { it.serviceName.lowercase() }
                        isLoading = false
                        loadError = null
                    }
                }

            awaitCancellation()
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            isLoading = false
            loadError = cause.localizedMessage ?: "Could not load your services."
        } finally {
            serviceListener?.remove()
        }
    }

    fun openAddService() {
        editingServiceId = null
        serviceNameInput = ""
        priceInput = ""
        editorError = null
        showEditor = true
    }

    fun openEditService(service: ProviderServiceItem) {
        editingServiceId = service.id
        serviceNameInput = service.serviceName
        priceInput = service.price?.let(::formatPrice).orEmpty()
        editorError = null
        showEditor = true
    }

    fun saveService() {
        val cleanedName = serviceNameInput.trim()

        if (cleanedName.isBlank()) {
            editorError = "Enter a service name."
            return
        }

        val parsedPrice = priceInput.trim().toDoubleOrNull()
        if (parsedPrice == null || !parsedPrice.isFinite() || parsedPrice < 0.0) {
            editorError = "Enter a valid starting price of 0 or more."
            return
        }

        if (providerId != FirebaseAuth.getInstance().currentUser?.uid) {
            editorError = "Your provider account could not be verified."
            return
        }

        isSaving = true
        editorError = null

        coroutineScope.launch {
            try {
                if (editingServiceId == null) {
                    db.collection("Service")
                        .document()
                        .set(
                            mapOf(
                                "businessId" to providerId,
                                "serviceName" to cleanedName,
                                "price" to parsedPrice
                            )
                        )
                        .await()
                } else {
                    val service = editingService
                        ?: throw IllegalStateException("Wait for the service to load, then try again.")
                    val serviceReference = db.collection("Service")
                        .document(service.id)

                    val currentDocument = serviceReference.get().await()

                    if (
                        !currentDocument.exists() ||
                        currentDocument.getString("businessId") != providerId
                    ) {
                        throw IllegalStateException(
                            "You can edit only your own services."
                        )
                    }

                    serviceReference.update(
                        mapOf(
                            "serviceName" to cleanedName,
                            "price" to parsedPrice
                        )
                    ).await()
                }

                showEditor = false
                loadError = null
            } catch (cause: Exception) {
                editorError = cause.localizedMessage
                    ?: "Could not save this service."
            } finally {
                isSaving = false
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = {
                if (!isSaving) showEditor = false
            },
            title = {
                Text(
                    text = if (editingServiceId == null) {
                        "Add service"
                    } else {
                        "Edit service"
                    },
                    color = ProviderServicesInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = serviceNameInput,
                        onValueChange = { serviceNameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Service name") },
                        singleLine = true,
                        enabled = !isSaving
                    )

                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() || it == '.' }) {
                                priceInput = input
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Starting price (SAR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        ),
                        enabled = !isSaving
                    )

                    editorError?.let { message ->
                        Text(
                            text = message,
                            color = ProviderServicesRose,
                            fontSize = 13.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = ::saveService,
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = ProviderServicesRose,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (editingServiceId == null) "Add" else "Save",
                            color = ProviderServicesRose
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditor = false },
                    enabled = !isSaving
                ) {
                    Text("Cancel", color = ProviderServicesMuted)
                }
            },
            containerColor = Color.White
        )
    }

    Scaffold(
        containerColor = ProviderServicesBackground,
        bottomBar = {
            BridelineBottomBar(
                selectedTab = BridelineNavTab.Home,
                onTabSelected = onBottomNavClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = ProviderServicesInk
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Services",
                        color = ProviderServicesInk,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage your services and starting prices",
                        color = ProviderServicesMuted,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = ::openAddService,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProviderServicesRose,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 13.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Add service", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))

            loadError?.let { message ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = message,
                            color = ProviderServicesInk,
                            fontSize = 14.sp
                        )
                        TextButton(onClick = { retry++ }) {
                            Text("Try again", color = ProviderServicesRose)
                        }
                    }
                }
            }

            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = ProviderServicesRose)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading services…",
                            color = ProviderServicesMuted
                        )
                    }
                }

                loadError != null -> {
                    Spacer(modifier = Modifier.weight(1f))
                }

                services.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "No services added yet",
                            color = ProviderServicesInk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Add a service and its starting price to show it here.",
                            color = ProviderServicesMuted,
                            fontSize = 13.sp
                        )
                    }
                }

                else -> {
                    Text(
                        text = "Your services (${services.size})",
                        color = ProviderServicesInk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(services, key = ProviderServiceItem::id) { service ->
                            ProviderServiceCard(
                                service = service,
                                onEdit = { openEditService(service) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderServiceCard(
    service: ProviderServiceItem,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = service.serviceName,
                    color = ProviderServicesInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = service.price?.let {
                        "Starting from SAR ${formatPrice(it)}"
                    } ?: "Starting price not set",
                    color = ProviderServicesRose,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit ${service.serviceName}",
                    tint = ProviderServicesRose
                )
            }
        }
    }
}

private fun serviceFromDocument(
    document: DocumentSnapshot
): ProviderServiceItem? {
    val serviceName = document.getString("serviceName")
        ?.trim()
        .orEmpty()

    if (serviceName.isBlank()) return null

    val rawPrice = document.get("price")
    val price = when (rawPrice) {
        is Number -> rawPrice.toDouble()
        is String -> rawPrice.toDoubleOrNull()
        else -> null
    }

    return ProviderServiceItem(
        id = document.id,
        serviceName = serviceName,
        price = price?.takeIf { it.isFinite() && it >= 0.0 }
    )
}

private fun formatPrice(price: Double): String =
    BigDecimal.valueOf(price).stripTrailingZeros().toPlainString()
