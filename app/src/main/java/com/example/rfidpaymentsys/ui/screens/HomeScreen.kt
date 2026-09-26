package com.example.rfidpaymentsys.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rfidpaymentsys.navigation.Screen
import com.example.rfidpaymentsys.ui.components.LottieAnimationView
import com.example.rfidpaymentsys.viewmodel.MainViewModel
import androidx.compose.material.icons.filled.Lock
import com.example.rfidpaymentsys.R
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.QrCode
import kotlin.time.Duration.Companion.seconds
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import com.example.rfidpaymentsys.data.entity.UserAccount
import java.util.Locale


@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val users by viewModel.recentUsers.collectAsState()
    val operator = viewModel.currentUser // Logged in operator
    var tempGcashNumber by remember { mutableStateOf(operator?.gcashNumber ?: "") }

    BackHandler {
        viewModel.showLogoutDialog = true
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.showLogoutDialog = true }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = Color.Red)
                }
                
                IconButton(onClick = { viewModel.navigateTo(Screen.OperatorProfit.route) }) {
                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = "My Profit")
                }

                IconButton(onClick = { viewModel.showChangePasswordDialog = true }) {
                    Icon(Icons.Default.Lock, contentDescription = "Change Password")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = "App Logo",
                        modifier = Modifier.size(120.dp).padding(bottom = 16.dp),
                    )

                    Text(text = "OPERATOR TERMINAL", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Flat Rate: ₱15.00 per swipe", color = Color.Gray, fontSize = 14.sp)

                    if (operator != null && operator.gcashNumber.isNotBlank()) {
                        Text(text = "Linked GCash: ${operator.gcashNumber}", color = Color(0xFF007DFE), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "Scanner : ", fontSize = 18.sp)
                        Text(
                            text = if (viewModel.isConnected) "Ready" else "Not Found",
                            fontSize = 18.sp,
                            color = if (viewModel.isConnected) Color(0xFF4CAF50) else Color.Red,
                            fontWeight = FontWeight.Bold
                        )
                        if (!viewModel.isConnected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { viewModel.connectArduino() }) { Text("Search", fontSize = 14.sp) }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Button(
                        onClick = { 
                            tempGcashNumber = operator?.gcashNumber ?: ""
                            viewModel.showGcashLinkDialog = true 
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007DFE)),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("LINK GCASH", color = Color.White)
                    }

                    if (!viewModel.isConnected && viewModel.scannerStatus != null) {
                        Text(text = viewModel.scannerStatus!!, fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    if (viewModel.scannedUid == null) {
                        Text(text = "Scan Card to Process Payment", fontSize = 20.sp, color = Color.Gray)
                    } else {
                        val scannedUser = viewModel.scannedUser
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "UID: ${viewModel.scannedUid}", fontSize = 16.sp, color = Color.Gray)

                            if (viewModel.paymentStatus != null) {
                                Spacer(modifier = Modifier.height(24.dp))
                                if (scannedUser != null) {
                                    Text(
                                        text = scannedUser.name,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }

                                viewModel.paymentStatus?.let { status ->
                                    LaunchedEffect(status) {
                                        if (status.contains("Paid") || status.contains("Registered")) {
                                            delay(5.seconds)
                                            viewModel.clearStatus()
                                        }
                                    }

                                    AlertDialog(
                                        onDismissRequest = { if (!status.contains("Processing")) viewModel.clearStatus() },
                                        title = {
                                            Text(
                                                text = when {
                                                    status.contains("Processing") -> "Processing"
                                                    status.contains("Paid") || status.contains("Registered") -> "Success"
                                                    status.contains("New Card") -> "System"
                                                    else -> "Notice"
                                                },
                                                color = when {
                                                    status.contains("Processing") -> Color.Gray
                                                    status.contains("Paid") || status.contains("Registered") -> Color(0xFF2E7D32)
                                                    status.contains("New Card") -> MaterialTheme.colorScheme.primary
                                                    else -> Color.Red
                                                }
                                            )
                                        },
                                        text = {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                                if (status.contains("Processing")) {
                                                    LottieAnimationView(resId = R.raw.processing, modifier = Modifier.size(100.dp))
                                                } else if (status.contains("Paid") || status.contains("Registered")) {
                                                    LottieAnimationView(resId = R.raw.success, modifier = Modifier.size(100.dp), iterations = 1)
                                                }

                                                Text(text = status, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                            }
                                        },
                                        confirmButton = {
                                            if (!status.contains("Processing")) {
                                                Button(onClick = { viewModel.clearStatus() }) { Text("OK") }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                    HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(text = "Recent Users", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 8.dp))

                    LazyColumn(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(users.filter { it.userID.isNotBlank() }) { user ->
                            UserListItem(user)
                        }
                    }
                }
            }
        }

        if (viewModel.showGcashLinkDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.showGcashLinkDialog = false },
                title = { Text("Link Receiving GCash Account") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Enter your 11-digit GCash number where payments will be sent:")
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = tempGcashNumber,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 11) {
                                    tempGcashNumber = input
                                }
                            },
                            label = { Text("GCash Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (tempGcashNumber.length == 11) {
                                    viewModel.linkClientGcash(tempGcashNumber)
                                    viewModel.showGcashLinkDialog = false
                                }
                            }),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { 
                        if (tempGcashNumber.length == 11) {
                            viewModel.linkClientGcash(tempGcashNumber)
                            viewModel.showGcashLinkDialog = false
                        }
                    }) { Text("LINK ACCOUNT") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.showGcashLinkDialog = false }) { Text("CANCEL") }
                }
            )
        }

        if (viewModel.showRegistrationDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.cancelRegistration() },
                title = { Text("New Card Detected") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("UID: ${viewModel.scannedUid}", fontSize = 14.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Enter name for this card:")
                        OutlinedTextField(
                            value = viewModel.registrationName,
                            onValueChange = { viewModel.registrationName = it },
                            placeholder = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { viewModel.registerNewUser() })
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Initial Balance: ₱1,000.00", fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.registerNewUser() }) { Text("Register") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.cancelRegistration() }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun UserListItem(user: UserAccount) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(text = user.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(text = "ID: ${user.userID}", fontSize = 12.sp, color = Color.Gray)
            }
            Text(
                text = "₱${String.format(Locale.US, "%.2f", user.balance)}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
