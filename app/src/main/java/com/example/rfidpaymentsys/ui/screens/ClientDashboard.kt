package com.example.rfidpaymentsys.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rfidpaymentsys.data.entity.Transaction
import com.example.rfidpaymentsys.viewmodel.MainViewModel
import java.util.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.rfidpaymentsys.data.entity.RfidCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDashboard(viewModel: MainViewModel) {
    val user = viewModel.currentUser
    val recentTransactions by if (user != null) {
        viewModel.getRecentTransactions(user.userID).collectAsState(emptyList())
    } else {
        remember { mutableStateOf(emptyList<Transaction>()) }
    }
    val context = LocalContext.current
    var showBalanceDialog by remember { mutableStateOf(false) }
    var showLinkGcashDialog by remember { mutableStateOf(false) }
    var gcashNumber by remember { mutableStateOf(user?.gcashNumber ?: "") }

    BackHandler {
        viewModel.showLogoutDialog = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Client Dashboard") },
                actions = {
                    IconButton(onClick = { viewModel.showLogoutDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(32.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (user != null) {
                Text(text = "Welcome,", fontSize = 24.sp, color = MaterialTheme.colorScheme.secondary)
                Text(text = user.name, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                if (user.balance < 50.0) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (user.balance < 15.0) "CRITICAL: Insufficient for next ride!"
                                       else "Warning: Low Balance. Please reload soon.",
                                color = Color.Red,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (user.gcashNumber.isNotBlank()) {
                    Text(text = "Linked GCash: ${user.gcashNumber}", fontSize = 14.sp, color = Color.Gray, modifier = Modifier.padding(top = 8.dp))
                }

                Spacer(modifier = Modifier.height(48.dp))

                Button(
                    onClick = { showBalanceDialog = true },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("CHECK BALANCE", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { showLinkGcashDialog = true },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("LINK GCASH", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { viewModel.openGCash(context) },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007DFE))
                ) {
                    Icon(Icons.Default.QrCode, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("LOAD VIA GCASH", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(onClick = { viewModel.showChangePasswordDialog = true }) {
                    Text("Change Password")
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(text = "RECENT ACTIVITY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
                Spacer(modifier = Modifier.height(8.dp))
                
                if (recentTransactions.isEmpty()) {
                    Text("No recent activity.", color = Color.Gray, fontSize = 14.sp)
                } else {
                    val dateFormat = java.text.SimpleDateFormat("MMM dd, HH:mm", Locale.US)
                    recentTransactions.forEach { tx ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(text = if (tx.method == "RFID") "Ride/Payment" else tx.method, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text(text = dateFormat.format(java.util.Date(tx.timestamp)), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                }
                                Text(
                                    text = if (tx.method == "RFID") "- ₱${String.format("%.2f", tx.amount)}" else "+ ₱${String.format("%.2f", tx.amount)}",
                                    color = if (tx.method == "RFID") Color.Red else Color(0xFF2E7D32),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                Text("User not found. Please login again.")
            }
        }

        if (showBalanceDialog && user != null) {
            AlertDialog(
                onDismissRequest = { showBalanceDialog = false },
                title = { Text("Current Balance") },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(text = "₱${String.format(Locale.US, "%.2f", user.balance)}", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    }
                },
                confirmButton = { Button(onClick = { showBalanceDialog = false }) { Text("CLOSE") } }
            )
        }

        if (showLinkGcashDialog && user != null) {
            AlertDialog(
                onDismissRequest = { showLinkGcashDialog = false },
                title = { Text("Link GCash Account") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Enter your 11-digit GCash number:")
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = gcashNumber,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 11) {
                                    gcashNumber = input
                                }
                            },
                            label = { Text("GCash Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (gcashNumber.length == 11) {
                            viewModel.linkClientGcash(gcashNumber)
                            showLinkGcashDialog = false
                        }
                    }) { Text("SAVE") }
                },
                dismissButton = { TextButton(onClick = { showLinkGcashDialog = false }) { Text("CANCEL") } }
            )
        }
    }
}
