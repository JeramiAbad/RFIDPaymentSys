package com.example.rfidpaymentsys.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rfidpaymentsys.navigation.Screen
import com.example.rfidpaymentsys.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAuthScreen(viewModel: MainViewModel) {
    var password by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Portal") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateTo(Screen.Welcome.route) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            Text("Admin Login", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                isError = viewModel.loginError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { viewModel.adminLogin(password) })
            )
            if (viewModel.loginError != null) {
                Text(viewModel.loginError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = { viewModel.adminLogin(password) },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("LOGIN AS ADMIN")
            }
            TextButton(onClick = { 
                viewModel.recoveryRoleFilter = "ADMIN"
                viewModel.showForgotPasswordDialog = true 
            }) {
                Text("Forgot Password?")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperatorAuthScreen(viewModel: MainViewModel) {
    var isLoginTab by remember { mutableStateOf(true) }
    var uid by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Operator Access") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateTo(Screen.Welcome.route) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(selectedTabIndex = if (isLoginTab) 0 else 1) {
                Tab(selected = isLoginTab, onClick = { isLoginTab = true; viewModel.loginError = null; localError = null }) {
                    Text("LOGIN", modifier = Modifier.padding(16.dp))
                }
                Tab(selected = !isLoginTab, onClick = { isLoginTab = false; viewModel.loginError = null; localError = null }) {
                    Text("REGISTER", modifier = Modifier.padding(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (isLoginTab) {
                Text("Operator Login", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = uid,
                    onValueChange = { uid = it },
                    label = { Text("Operator UID") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { viewModel.operatorLogin(uid, password) })
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = { viewModel.operatorLogin(uid, password) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("LOGIN")
                }
                TextButton(onClick = { 
                    viewModel.recoveryRoleFilter = "OPERATOR"
                    viewModel.showForgotPasswordDialog = true 
                }) {
                    Text("Forgot Password?")
                }
            } else {
                Text("Operator Registration", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = uid,
                    onValueChange = { uid = it },
                    label = { Text("Kiosk UID") },
                    placeholder = { Text("Enter UID from Kiosk") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("Recovery Phone or Email") },
                    placeholder = { Text("For password recovery") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (password != confirmPassword) {
                            localError = "Passwords do not match"
                        } else if (password.length < 4) {
                            localError = "Password too short"
                        } else if (name.isBlank()) {
                            localError = "Name cannot be empty"
                        } else if (uid.isBlank()) {
                            localError = "UID cannot be empty"
                        } else {
                            localError = null
                            viewModel.operatorRegister(uid, name, password, contact)
                        }
                    })
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { 
                        if (password != confirmPassword) {
                            localError = "Passwords do not match"
                        } else if (password.length < 4) {
                            localError = "Password too short"
                        } else if (name.isBlank()) {
                            localError = "Name cannot be empty"
                        } else if (uid.isBlank()) {
                            localError = "UID cannot be empty"
                        } else {
                            localError = null
                            viewModel.operatorRegister(uid, name, password, contact)
                        }
                    }, 
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("REGISTER & START")
                }
            }

            val displayError = localError ?: viewModel.loginError
            if (displayError != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = displayError,
                    color = if (displayError.contains("Registered")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientAuthScreen(viewModel: MainViewModel) {
    var isRegistering by remember { mutableStateOf(false) }
    var uid by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Client Access") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateTo(Screen.Welcome.route) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (isRegistering) "Register Card" else "Client Login", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(24.dp))

            if (isRegistering) {
                Text("Type your RFID UID to begin", fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = uid,
                    onValueChange = { uid = it },
                    label = { Text("RFID UID") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("Recovery Phone or Email") },
                    placeholder = { Text("For password recovery") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (isRegistering) {
                        viewModel.clientRegister(uid, name, password, contact)
                    } else {
                        viewModel.clientLogin(name, password)
                    }
                })
            )
            
            Spacer(modifier = Modifier.height(24.dp))

            if (isRegistering) {
                Button(
                    onClick = { viewModel.clientRegister(uid, name, password, contact) },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("REGISTER & SET PASSWORD")
                }
                TextButton(onClick = { isRegistering = false; viewModel.loginError = null }) {
                    Text("Already registered? Login here")
                }
            } else {
                Button(
                    onClick = { viewModel.clientLogin(name, password) },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("LOGIN")
                }
                TextButton(onClick = { 
                    viewModel.recoveryRoleFilter = "CLIENT"
                    viewModel.showForgotPasswordDialog = true 
                }) {
                    Text("Forgot Password?")
                }
                TextButton(onClick = { isRegistering = true; viewModel.loginError = null }) {
                    Text("New User? Register with UID")
                }
            }

            if (viewModel.loginError != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = viewModel.loginError!!,
                    color = if (viewModel.loginError!!.contains("Registered") || viewModel.loginError!!.contains("success")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
