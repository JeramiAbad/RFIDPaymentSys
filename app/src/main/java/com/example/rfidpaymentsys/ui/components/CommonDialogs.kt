package com.example.rfidpaymentsys.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rfidpaymentsys.viewmodel.MainViewModel
import com.example.rfidpaymentsys.viewmodel.UserRole

@Composable
fun ForgotPasswordDialog(viewModel: MainViewModel) {
    if (viewModel.showForgotPasswordDialog) {
        var uidOrName by remember { mutableStateOf("") }
        val user = viewModel.recoveredUser
        val result = viewModel.forgotPasswordResult
        val context = LocalContext.current

        AlertDialog(
            onDismissRequest = {
                viewModel.showForgotPasswordDialog = false
                viewModel.forgotPasswordResult = null
                viewModel.recoveredUser = null
                viewModel.recoveryRoleFilter = null
            },
            title = {
                val filter = viewModel.recoveryRoleFilter
                val label = when(filter) {
                    "ADMIN" -> "Admin"
                    "OPERATOR" -> "Operator"
                    "CLIENT" -> "Member"
                    else -> "Account"
                }
                Text(text = "Recover $label Password")
            },
            text = {
                Column {
                    val filter = viewModel.recoveryRoleFilter
                    val label = when(filter) {
                        "ADMIN" -> "Admin ID"
                        "OPERATOR" -> "Operator ID or Name"
                        "CLIENT" -> "Member ID or Name"
                        else -> "ID or Name"
                    }
                    Text(text = "Enter your $label to recover your password.")
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = uidOrName,
                        onValueChange = { uidOrName = it },
                        label = { Text(text = "ID or Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (result != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = result,
                            color = if (result.contains("Found")) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )

                        if (user != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            if (user.contactInfo.isNotBlank()) {
                                Button(
                                    onClick = {
                                        if (user.contactInfo.contains("@")) {
                                            viewModel.sendPasswordViaEmail(context, user)
                                        } else {
                                            viewModel.sendPasswordViaSms(context, user)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                ) {
                                    Text(text = "SEND TO ${user.contactInfo}")
                                }
                            } else {
                                Text(
                                    text = "No contact info found for this user. Contact Admin.",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (user == null) {
                    Button(onClick = { viewModel.recoverPassword(uidOrName) }) {
                        Text(text = "RECOVER")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.showForgotPasswordDialog = false
                    viewModel.forgotPasswordResult = null
                    viewModel.recoveredUser = null
                    viewModel.recoveryRoleFilter = null
                }) {
                    Text(text = "CLOSE")
                }
            }
        )
    }
}

@Composable
fun ChangePasswordDialog(viewModel: MainViewModel) {
    if (viewModel.showChangePasswordDialog) {
        var oldPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var localError by remember { mutableStateOf<String?>(null) }
        val role = viewModel.currentUserRole

        AlertDialog(
            onDismissRequest = { viewModel.showChangePasswordDialog = false },
            title = {
                Text(text = "Change Password")
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (role != UserRole.ADMIN && !viewModel.isRecoveryMode) {
                        OutlinedTextField(
                            value = oldPass,
                            onValueChange = { oldPass = it },
                            label = { Text(text = "Current Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text(text = "New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        label = { Text(text = "Confirm New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    localError?.let {
                        Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newPass != confirmPass) {
                        localError = "New passwords don't match"
                    } else if (newPass.length < 4) {
                        localError = "Password too short"
                    } else {
                        viewModel.changePassword(oldPass, newPass)
                    }
                }) {
                    Text(text = "UPDATE")
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    viewModel.showChangePasswordDialog = false 
                    viewModel.isRecoveryMode = false
                }) {
                    Text(text = "CANCEL")
                }
            }
        )
    }
}

@Composable
fun LogoutConfirmationDialog(viewModel: MainViewModel) {
    if (viewModel.showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showLogoutDialog = false },
            title = {
                Text(text = "Confirm Logout")
            },
            text = {
                Text(text = "Are you sure you want to log out?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.showLogoutDialog = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text(text = "LOGOUT", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.showLogoutDialog = false }) {
                    Text(text = "CANCEL")
                }
            }
        )
    }
}
