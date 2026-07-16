package com.example.rfidpaymentsys.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rfidpaymentsys.viewmodel.MainViewModel
import com.example.rfidpaymentsys.R
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import kotlin.time.Duration.Companion.seconds


@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val users by viewModel.allUsers.collectAsState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            IconButton(
                onClick = { viewModel.navigateTo("ADMIN") },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Admin")
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Section: Main Interface centered in the top area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // --- APP LOGO ---
                    // This will look for a file named 'logo' in your res/drawable folder
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = "App Logo",
                        modifier = Modifier
                            .size(120.dp)
                            .padding(bottom = 16.dp),
                        // If you haven't added the image yet, this might show an error in the IDE
                    )

                    Text(
                        text = "RFID PAYMENT SYSTEM",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Flat Rate: ₱15.00 per swipe", color = Color.Gray, fontSize = 14.sp)

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Arduino : ",
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (viewModel.isConnected) "Connected" else "Disconnected",
                            fontSize = 18.sp,
                            color = if (viewModel.isConnected) Color(0xFF4CAF50) else Color.Red,
                            fontWeight = FontWeight.Bold
                        )
                        if (!viewModel.isConnected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = { viewModel.connectArduino() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Search", fontSize = 14.sp)
                            }
                        }
                    }

                    if (!viewModel.isConnected && viewModel.adminStatus != null) {
                        Text(
                            text = viewModel.adminStatus!!,
                            fontSize = 12.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    if (viewModel.scannedUid == null) {
                        Text(
                            text = "Waiting for Card...",
                            fontSize = 20.sp,
                            color = Color.Gray
                        )
                    } else {
                        val user = viewModel.currentUser
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "UID: ${viewModel.scannedUid}",
                                fontSize = 16.sp,
                                color = Color.Gray
                            )

                            if (user != null || viewModel.paymentStatus?.contains("Processing") == true) {
                                Spacer(modifier = Modifier.height(24.dp))
                                if (user != null) {
                                    Text(
                                        text = user.name,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }

                                // Payment Status Pop-up
                                viewModel.paymentStatus?.let { status ->

                                    // Auto-close success messages after 5 seconds
                                    LaunchedEffect(status) {
                                        if (status.contains("Received") || status.contains("Registered")) {
                                            delay(5.seconds)
                                            viewModel.clearStatus()
                                        }
                                    }

                                    AlertDialog(
                                        onDismissRequest = { 
                                            if (!status.contains("Processing")) {
                                                viewModel.clearStatus()
                                            }
                                        },

                                        title = {
                                            Text(
                                                text = when {
                                                    status.contains("Processing") -> "Processing"
                                                    status.contains("Received") || status.contains("Registered") -> "Success"
                                                    else -> "Notice"
                                                },
                                                color = when {
                                                    status.contains("Processing") -> Color.Gray
                                                    status.contains("Received") || status.contains("Registered") -> Color(0xFF2E7D32)
                                                    else -> Color.Red
                                                }
                                            )
                                        },

                                        text = {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (status.contains("Processing")) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.padding(bottom = 16.dp),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }

                                                Text(
                                                    text = status,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 18.sp,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )

                                                if (status.contains("Received") && user != null) {
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = "Thank you, ${user.name}!",
                                                        fontSize = 16.sp,
                                                        color = Color.DarkGray
                                                    )
                                                }
                                            }
                                        },

                                        confirmButton = {
                                            if (!status.contains("Processing")) {
                                                Button(onClick = { viewModel.clearStatus() }) {
                                                    Text("OK")
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Section: Registered Users list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                ) {
                    HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Registered Users",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(users) { user ->
                            UserListItem(user)
                        }
                    }
                }
            }
        }

        // New User Registration Dialog
        if (viewModel.showRegistrationDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.cancelRegistration() },
                title = { Text("New Card Detected") },
                text = {
                    Column {
                        Text("UID: ${viewModel.scannedUid}", fontSize = 14.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Enter name for this card:")
                        OutlinedTextField(
                            value = viewModel.registrationName,
                            onValueChange = { viewModel.registrationName = it },
                            placeholder = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Initial Balance: ₱1,000.00", fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.registerNewUser() }) {
                        Text("Register")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.cancelRegistration() }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun UserListItem(user: com.example.rfidpaymentsys.data.entity.User) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = user.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "UID: ${user.uid}",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
    }
}
