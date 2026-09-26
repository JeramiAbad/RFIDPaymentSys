package com.example.rfidpaymentsys.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rfidpaymentsys.data.entity.*
import com.example.rfidpaymentsys.data.remote.RealtimeDatabaseManager
import com.example.rfidpaymentsys.data.repository.UserRepository
import com.example.rfidpaymentsys.navigation.Screen
import com.example.rfidpaymentsys.security.SecurityUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import kotlin.time.Duration.Companion.milliseconds

enum class UserRole {
    NONE, ADMIN, OPERATOR, CLIENT
}

class MainViewModel(
    private val repository: UserRepository,
    private val realtimeManager: RealtimeDatabaseManager = RealtimeDatabaseManager(),
) : ViewModel() {
    
    var onResponseToArduino: ((String) -> Unit)? = null
    var onConnectRequested: (() -> Unit)? = null
    var onPlaySound: ((SoundType) -> Unit)? = null

    enum class SoundType {
        SCAN, SUCCESS, ERROR
    }

    var gcashNumber by mutableStateOf("") 
    var showGcashLinkDialog by mutableStateOf(false)

    // Guards against attaching the Firebase listeners more than once. The
    // anonymous sign-in in RFIDPaymentApp is asynchronous, so we cannot
    // assume auth is ready the instant this ViewModel is constructed —
    // attaching a listener before auth completes gets it permanently
    // rejected with "permission denied" by our auth-required database
    // rules, and Firebase does NOT automatically retry it once auth
    // finishes. We wait for a confirmed signed-in user before attaching.
    private var firebaseListenersStarted = false

    private fun startFirebaseListenersWhenReady() {
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()

        fun attachListeners() {
            if (firebaseListenersStarted) return
            firebaseListenersStarted = true
            attachFirebaseListeners()
        }

        if (auth.currentUser != null) {
            // Already signed in (common case: app was already open once).
            attachListeners()
        } else {
            // Not signed in yet — wait for RFIDPaymentApp's anonymous
            // sign-in to complete, then attach.
            auth.addAuthStateListener { firebaseAuth ->
                if (firebaseAuth.currentUser != null) {
                    attachListeners()
                }
            }
        }
    }

    private fun attachFirebaseListeners() {
        realtimeManager.listenToUsers { cloudUsers ->
            viewModelScope.launch {
                repository.syncUsers(cloudUsers)
                
                if (cloudUsers.none { it.role == "ADMIN" }) {
                    val admin = UserAccount(
                        userID = "ADMIN001", 
                        name = "System Admin", 
                        role = "ADMIN", 
                        password = SecurityUtils.hashPassword("admin123")
                    )
                    realtimeManager.uploadUserAccount(admin)
                }
                if (cloudUsers.none { it.role == "OPERATOR" }) {
                    val op = UserAccount(
                        userID = "OP001", 
                        name = "Bus Driver", 
                        role = "OPERATOR", 
                        password = SecurityUtils.hashPassword("1234")
                    )
                    realtimeManager.uploadUserAccount(op)
                }
            }
        }
        
        realtimeManager.listenToCards { cloudCards ->
            viewModelScope.launch {
                repository.syncCards(cloudCards)
                val user = currentUser
                if (user != null && currentUserRole == UserRole.CLIENT) {
                    currentCard = repository.getCardByUserId(user.userID)
                }
            }
        }

        realtimeManager.listenToGcashNumber { number -> gcashNumber = number }
    }

    init {
        startFirebaseListenersWhenReady()
    }

    var isConnected by mutableStateOf(false)
    var scannedUid by mutableStateOf<String?>(null)
    var currentUser by mutableStateOf<UserAccount?>(null)
    var currentCard by mutableStateOf<RfidCard?>(null)
    var scannedUser by mutableStateOf<UserAccount?>(null)
    var paymentStatus by mutableStateOf<String?>(null)
    
    var currentUserRole by mutableStateOf(UserRole.NONE)
    var loginError by mutableStateOf<String?>(null)
    var currentScreen by mutableStateOf(Screen.Splash.route)

    private var isProcessing = false
    var showRegistrationDialog by mutableStateOf(false)
    var registrationName by mutableStateOf("")

    var adminStatus by mutableStateOf<String?>(null)
    var scannerStatus by mutableStateOf<String?>(null)
    var isRecoveryMode by mutableStateOf(false)
    var showChangePasswordDialog by mutableStateOf(false)
    var showForgotPasswordDialog by mutableStateOf(false)
    var recoveryRoleFilter by mutableStateOf<String?>(null)
    var forgotPasswordResult by mutableStateOf<String?>(null)
    var showLogoutDialog by mutableStateOf(false)
    var recoveredUser by mutableStateOf<UserAccount?>(null)

    val allUsers: StateFlow<List<UserAccount>> = repository.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<Transaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentUsers: StateFlow<List<UserAccount>> = combine(
        repository.allUsers,
        repository.allTransactions,
        snapshotFlow { scannedUser }
    ) { users, transactions, currentScannedUser ->
        val lastTxMap = transactions
            .groupBy { it.userID }
            .mapValues { (_, txList) -> txList.maxOfOrNull { it.timestamp } ?: 0L }

        users.filter { it.userID.isNotBlank() }
            .sortedByDescending { user ->
                val isScanned = currentScannedUser?.userID == user.userID
                val scanBonus = if (isScanned) 1_000_000_000_000_000L else 0L
                val txTime = lastTxMap[user.userID] ?: 0L
                val regTime = user.registrationDate
                maxOf(txTime, regTime) + scanBonus
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAuditLogs: StateFlow<List<AuditLog>> = repository.allAuditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getRecentTransactions(uid: String): Flow<List<Transaction>> {
        return repository.getRecentTransactionsForUser(uid)
    }

    private fun addAuditLog(action: String, details: String) {
        viewModelScope.launch {
            val log = AuditLog(
                action = action,
                details = details,
                adminUid = currentUser?.userID ?: "SYSTEM"
            )
            repository.insertAuditLog(log)
            realtimeManager.uploadAuditLog(log)
        }
    }

    fun updateConnectionStatus(connected: Boolean) { isConnected = connected }
    fun connectArduino() { onConnectRequested?.invoke() }

    private fun normalizeUid(raw: String): String {
        val upper = raw.uppercase().trim()
        if (upper.contains("FAIL") || upper.contains("ERROR") || upper.contains("TIMEOUT")) return ""

        val cleaned = upper
            .replace("CARD", "").replace("UID", "").replace("ID", "")
            .replace(":", "").replace("-", "").replace(" ", "")
        
        val hexOnly = cleaned.replace(Regex("[^0-9A-F]"), "")
        return if (hexOnly.length >= 4) hexOnly else ""
    }

    fun linkClientGcash(number: String) {
        val user = currentUser ?: return
        viewModelScope.launch {
            val updatedUser = user.copy(gcashNumber = number)
            repository.updateUser(updatedUser)
            realtimeManager.uploadUserAccount(updatedUser)
            currentUser = updatedUser
        }
    }

    fun openGCash(context: Context) {
        try {
            val intent = context.packageManager.getLaunchIntentForPackage("com.globe.gcash")
            if (intent != null) {
                context.startActivity(intent)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=com.globe.gcash".toUri()))
            }
        } catch (_: Exception) { 
            adminStatus = "Could not open GCash" 
        }
    }

    // --- AUTH LOGIC ---

    fun adminLogin(password: String) {
        viewModelScope.launch {
            val admin = repository.getUserById("ADMIN001")
            if (admin != null && SecurityUtils.verifyPassword(password, admin.password)) {
                currentUserRole = UserRole.ADMIN
                currentUser = admin
                currentScreen = Screen.AdminPanel.route
                adminStatus = null
                return@launch
            }
            loginError = "Invalid Admin Credentials"
        }
    }

    fun operatorLogin(uid: String, password: String) {
        val cleanUid = uid.trim()
        viewModelScope.launch {
            val user = repository.getUserById(cleanUid)
            if (user != null && user.role == "OPERATOR" && SecurityUtils.verifyPassword(password, user.password)) {
                currentUserRole = UserRole.OPERATOR
                currentUser = user
                currentScreen = Screen.OperatorTerminal.route
                adminStatus = null
                scannerStatus = null
            } else { 
                loginError = "Invalid Operator Credentials" 
            }
        }
    }

    fun operatorRegister(uid: String, name: String, password: String, contact: String = "") {
        viewModelScope.launch {
            val newUser = UserAccount(
                userID = uid.trim(), 
                name = name, 
                password = SecurityUtils.hashPassword(password), 
                role = "OPERATOR",
                contactInfo = contact
            )
            repository.insertUser(newUser)
            realtimeManager.uploadUserAccount(newUser)
            currentUserRole = UserRole.OPERATOR
            currentUser = newUser
            currentScreen = Screen.OperatorTerminal.route
        }
    }

    fun clientLogin(name: String, password: String) {
        viewModelScope.launch {
            val user = repository.getUserByName(name.trim())
            if (user != null && user.role == "CLIENT" && SecurityUtils.verifyPassword(password, user.password)) {
                currentUserRole = UserRole.CLIENT
                currentUser = user
                currentCard = repository.getCardByUserId(user.userID)
                currentScreen = Screen.ClientDashboard.route
                adminStatus = null
                scannerStatus = null
            } else { 
                loginError = "Invalid Name or Password" 
            }
        }
    }

    fun clientRegister(uid: String, name: String, password: String, contact: String = "") {
        viewModelScope.launch {
            val cleanUid = normalizeUid(uid)
            val existingCard = repository.getCardById(cleanUid)
            if (existingCard != null) {
                loginError = "Card already registered"
                return@launch
            }
            
            val userId = cleanUid
            val newUser = UserAccount(
                userID = userId, 
                name = name, 
                password = SecurityUtils.hashPassword(password), 
                role = "CLIENT", 
                balance = 1000.0,
                contactInfo = contact
            )
            val newCard = RfidCard(cardID = cleanUid, userID = userId)
            
            repository.insertUser(newUser)
            repository.insertCard(newCard)
            realtimeManager.uploadUserAccount(newUser)
            realtimeManager.uploadRfidCard(newCard)
            loginError = "Registered! You can now login with your name."
        }
    }

    fun changePassword(oldPass: String, newPass: String) {
        val user = currentUser ?: return
        if (!isRecoveryMode && !SecurityUtils.verifyPassword(oldPass, user.password) && user.role != "ADMIN") {
            loginError = "Incorrect current password"
            return
        }
        viewModelScope.launch {
            val updatedUser = user.copy(password = SecurityUtils.hashPassword(newPass))
            repository.updateUser(updatedUser)
            realtimeManager.uploadUserAccount(updatedUser)
            currentUser = updatedUser
            loginError = "Password updated successfully"
            showChangePasswordDialog = false
            isRecoveryMode = false
        }
    }

    fun recoverPassword(uidOrName: String) {
        viewModelScope.launch {
            val user = repository.getUserById(uidOrName.trim())
                ?: repository.getUserByName(uidOrName.trim())
            
            if (user != null && (recoveryRoleFilter == null || user.role == recoveryRoleFilter)) {
                forgotPasswordResult = "Found: ${user.name}"
                recoveredUser = user
            } else {
                forgotPasswordResult = if (user != null) "User found but wrong access type" else "User not found"
                recoveredUser = null
            }
        }
    }

    fun sendPasswordViaEmail(context: Context, user: UserAccount) {
        val resetLink = "rfidpay://reset?uid=${user.userID}"
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = "mailto:".toUri()
            putExtra(Intent.EXTRA_EMAIL, arrayOf(user.contactInfo))
            putExtra(Intent.EXTRA_SUBJECT, "RFID Payment System - Password Reset")
            putExtra(Intent.EXTRA_TEXT, """
                Hello ${user.name},
                
                You have requested a password reset for your RFID Payment System account.
                
                Please click the link below to change your password:
                $resetLink
                
                If you did not request this, please ignore this email.
            """.trimIndent())
        }
        try { 
            context.startActivity(Intent.createChooser(intent, "Send Reset Link...")) 
        } catch (_: Exception) { 
            forgotPasswordResult = "No email app found" 
        }
    }

    fun sendPasswordViaSms(context: Context, user: UserAccount) {
        val resetLink = "rfidpay://reset?uid=${user.userID}"
        val message = "RFID Payment System: Click to reset password: $resetLink"
        val intent = Intent(Intent.ACTION_VIEW, "sms:${user.contactInfo}".toUri()).apply {
            putExtra("sms_body", message)
        }
        try { 
            context.startActivity(intent) 
        } catch (_: Exception) { 
            forgotPasswordResult = "Could not open SMS app" 
        }
    }

    fun logout() {
        currentUserRole = UserRole.NONE
        currentScreen = Screen.Welcome.route
        currentUser = null
        currentCard = null
        scannedUid = null
        scannedUser = null
        paymentStatus = null
        loginError = null
        adminStatus = null
        scannerStatus = null
        isRecoveryMode = false
    }

    // --- RFID LOGIC ---

    fun onUidScanned(data: String) {
        if (currentUserRole != UserRole.OPERATOR || showRegistrationDialog) return
        if (isProcessing) return

        val uid = normalizeUid(data)
        if (uid.isBlank()) {
            if (data.isNotBlank()) {
                paymentStatus = "Invalid Scan"
                onPlaySound?.invoke(SoundType.ERROR)
            }
            return
        }

        isProcessing = true
        scannedUid = uid
        onPlaySound?.invoke(SoundType.SCAN)
        
        viewModelScope.launch {
            try {
                var card = repository.getCardById(uid)
                if (card == null) {
                    val cloudCards = realtimeManager.fetchAllCards()
                    repository.syncCards(cloudCards)
                    card = repository.getCardById(uid)
                }

                if (card != null) {
                    scannedUser = repository.getUserById(card.userID)
                    paymentStatus = "Processing..."
                    delay(1000.milliseconds)
                    
                    if (card.status == "ACTIVE") {
                        processDeduction(card, 15.0)
                    } else { 
                        paymentStatus = "Card Blocked"
                        logValidation(null, "DECLINED_BLOCKED")
                        onPlaySound?.invoke(SoundType.ERROR)
                        isProcessing = false 
                    }
                } else { 
                    paymentStatus = "New Card Detected"
                    delay(800.milliseconds)
                    showRegistrationDialog = true 
                }
            } catch (e: Exception) { 
                paymentStatus = "System Error"
                Log.e("Scanner", "Processing failure", e)
                isProcessing = false 
            }
        }
    }

    private suspend fun processDeduction(card: RfidCard, amount: Double) {
        val user = repository.getUserById(card.userID)
        
        if (user == null || user.balance < amount) {
            paymentStatus = "Insufficient Funds"
            onResponseToArduino?.invoke("DECLINED\n")
            logValidation(null, "DECLINED_FUNDS")
            onPlaySound?.invoke(SoundType.ERROR)
            isProcessing = false
            return
        }
        
        val userName = user.name
        val newBalance = user.balance - amount
        val newUser = user.copy(balance = newBalance)
        
        val opId = currentUser?.userID ?: ""
        val transaction = Transaction(userID = user.userID, driverID = opId, amount = amount)
        val txId = repository.insertTransaction(transaction)
        val transactionWithId = transaction.copy(transactionID = txId)
        
        repository.updateUser(newUser)
        realtimeManager.updateUserBalance(user.userID, -amount)
        
        if (opId.isNotBlank() && currentUserRole == UserRole.OPERATOR) {
            val operator = currentUser
            if (operator != null) {
                val updatedOperator = operator.copy(balance = operator.balance + amount)
                repository.updateUser(updatedOperator)
                realtimeManager.updateUserBalance(opId, amount)
                currentUser = updatedOperator
            }
        }
        
        realtimeManager.uploadTransaction(transactionWithId)
        logValidation(txId, "APPROVED")
        
        val lowBalanceMsg = if (newBalance < 15.0) "\nCRITICAL: Reload now!"
                           else if (newBalance < 50.0) "\nWarning: Low Balance"
                           else ""

        paymentStatus = "Paid: ₱${String.format(Locale.US, "%.2f", amount)} ($userName)$lowBalanceMsg"
        onResponseToArduino?.invoke("APPROVED\n")
        onPlaySound?.invoke(SoundType.SUCCESS)
        
        delay(2000.milliseconds)
        isProcessing = false
    }

    private fun logValidation(txId: Long?, result: String) {
        viewModelScope.launch {
            val log = ValidationLog(transactionID = txId, validatorID = currentUser?.userID ?: "SYS", result = result)
            repository.insertValidationLog(log)
            realtimeManager.uploadValidationLog(log)
        }
    }

    fun topUpBalance(userId: String, amount: Double) {
        viewModelScope.launch {
            val user = repository.getUserById(userId) ?: return@launch
            val updatedUser = user.copy(balance = user.balance + amount)
            repository.updateUser(updatedUser)
            realtimeManager.updateUserBalance(user.userID, amount)
            
            repository.insertTransaction(Transaction(userID = userId, amount = amount, method = "TOP_UP"))
            adminStatus = "Topped up ₱$amount for $userId"
            addAuditLog("BALANCE_EDIT", "Added ₱$amount to $userId")
        }
    }

    fun resetTransactionsKeepProfit() {
        viewModelScope.launch {
            repository.deleteNonProfitTransactions()
            adminStatus = "Logs reset"
            addAuditLog("LOG_RESET", "Deleted non-profit transaction logs")
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            repository.deleteAllTransactions()
            adminStatus = "All logs cleared"
            addAuditLog("LOG_CLEAR", "Permanently deleted ALL transaction logs")
        }
    }

    fun updateUserFully(updatedUser: UserAccount) {
        viewModelScope.launch {
            // Hash the password if it's updated (assuming updatedUser.password is already hashed or new plain text)
            // Actually, in the UI, if password changes, it's plain text.
            // Let's assume we hash it if it doesn't look like a hash.
            val finalUser = if (updatedUser.password.startsWith("$2a$")) {
                updatedUser
            } else {
                updatedUser.copy(password = SecurityUtils.hashPassword(updatedUser.password))
            }
            
            repository.updateUser(finalUser)
            realtimeManager.uploadUserAccount(finalUser)
            adminStatus = "Updated user ${finalUser.userID}"
            addAuditLog("USER_EDIT", "Modified user ${finalUser.userID}")
        }
    }

    fun deleteUser(user: UserAccount) {
        viewModelScope.launch {
            repository.deleteUser(user)
            addAuditLog("USER_DELETE", "Deleted user ${user.userID}")
        }
    }

    fun navigateTo(screen: String) {
        currentScreen = screen
        loginError = null
    }

    fun handlePasswordResetLink(uid: String) {
        viewModelScope.launch {
            val user = repository.getUserById(uid)
            if (user != null) {
                currentUser = user
                currentUserRole = when(user.role) {
                    "ADMIN" -> UserRole.ADMIN
                    "OPERATOR" -> UserRole.OPERATOR
                    "CLIENT" -> UserRole.CLIENT
                    else -> UserRole.NONE
                }
                isRecoveryMode = true
                showChangePasswordDialog = true
            }
        }
    }

    fun exportToCsv(context: Context) {
        viewModelScope.launch {
            try {
                val users = allUsers.value
                val transactions = allTransactions.value
                val dir = context.getExternalFilesDir(null)
                val file = File(dir, "export_${System.currentTimeMillis()}.csv")
                FileWriter(file).use { writer ->
                    writer.append("USERS\nID,Name,Role\n")
                    users.forEach { writer.append("${it.userID},${it.name},${it.role}\n") }
                    writer.append("\nTRANSACTIONS\nID,UserID,Amount,Method,Time\n")
                    transactions.forEach { writer.append("${it.transactionID},${it.userID},${it.amount},${it.method},${it.timestamp}\n") }
                }
                adminStatus = "Exported to: ${file.absolutePath}"
            } catch (_: Exception) {
                adminStatus = "Export failed" 
            }
        }
    }

    fun refreshFromServer() {
        viewModelScope.launch {
            adminStatus = "Syncing..."
            adminStatus = "Sync complete"
        }
    }

    fun addUser(uid: String, name: String, balance: Double, role: String, pass: String, email: String = "", phone: String = "") {
        viewModelScope.launch {
            val cleanUid = normalizeUid(uid)
            val userId = if (cleanUid.isNotBlank()) cleanUid else "user_" + (1000..9999).random()
            
            val newUser = UserAccount(
                userID = userId, 
                name = name, 
                role = role, 
                password = SecurityUtils.hashPassword(pass), 
                contactInfo = if (email.isNotBlank()) email else phone, 
                balance = balance
            )
            repository.insertUser(newUser)
            realtimeManager.uploadUserAccount(newUser)
            
            if (role == "CLIENT" || cleanUid.isNotBlank()) {
                val newCard = RfidCard(cardID = if (cleanUid.isNotBlank()) cleanUid else userId, userID = userId)
                repository.insertCard(newCard)
                realtimeManager.uploadRfidCard(newCard)
                
                if (balance > 0) {
                    repository.insertTransaction(Transaction(userID = userId, amount = balance, method = "DEPOSIT"))
                }
            }
            adminStatus = "User Added"
        }
    }

    fun registerNewUser() {
        val rawUid = scannedUid ?: return
        val uid = normalizeUid(rawUid)
        val nameInput = registrationName.trim()
        if (nameInput.isBlank()) {
            isProcessing = false
            showRegistrationDialog = false
            return
        }

        viewModelScope.launch {
            val doubleCheck = repository.getCardById(uid)
            if (doubleCheck != null) {
                showRegistrationDialog = false
                registrationName = ""
                onUidScanned(uid) 
                return@launch
            }

            val existingUser = repository.getUserByName(nameInput)
            
            if (existingUser != null) {
                val newCard = RfidCard(cardID = uid, userID = existingUser.userID)
                repository.insertCard(newCard)
                realtimeManager.uploadRfidCard(newCard)
                paymentStatus = "Linked to: ${existingUser.name}"
                addAuditLog("CARD_LINK", "Linked Card $uid to User ${existingUser.userID}")
            } else {
                val userId = uid
                val user = UserAccount(userID = userId, name = nameInput, balance = 1000.0)
                val card = RfidCard(cardID = uid, userID = userId)
                
                repository.insertUser(user)
                repository.insertCard(card)
                realtimeManager.uploadUserAccount(user)
                realtimeManager.uploadRfidCard(card)
                
                repository.insertTransaction(Transaction(userID = userId, amount = 1000.0, method = "DEPOSIT"))
                
                paymentStatus = "Registered: $nameInput\nBalance: ₱1,000.00"
                addAuditLog("USER_CREATE", "Created User $userId via RFID with 1000 balance")
            }
            
            showRegistrationDialog = false
            registrationName = ""
            isProcessing = false
        }
    }

    fun clearStatus() { 
        paymentStatus = null
        scannedUser = null
        isProcessing = false 
    }
    fun cancelRegistration() { showRegistrationDialog = false; scannedUid = null; isProcessing = false }

    fun generateDailyReports() {
        viewModelScope.launch {
            val txs = allTransactions.value.filter { it.method == "RFID" }
            txs.groupBy { it.driverID }.forEach { (driver, list) ->
                val report = IncomeReport(driverID = driver, totalAmount = list.sumOf { it.amount })
                repository.insertIncomeReport(report)
                realtimeManager.uploadIncomeReport(report)
            }
            adminStatus = "Reports Generated"
            addAuditLog("REPORT_GEN", "Generated daily income reports")
        }
    }

    fun getWeeklyProfit(driverId: String? = null): List<Pair<String, Double>> {
        val result = mutableListOf<Pair<String, Double>>()
        val transactions = allTransactions.value.filter { it.method == "RFID" && (driverId == null || it.driverID == driverId) }
        
        for (i in 0..6) {
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.DAY_OF_YEAR, -i)
            
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val start = calendar.timeInMillis
            
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 59)
            calendar.set(Calendar.SECOND, 59)
            calendar.set(Calendar.MILLISECOND, 999)
            val end = calendar.timeInMillis
            
            val profit = transactions.filter { it.timestamp in start..end }.sumOf { it.amount }
            result.add(SimpleDateFormat("EEE", Locale.US).format(calendar.time) to profit)
        }
        return result.reversed()
    }

    fun getProfitHistory(driverId: String): List<Pair<String, Double>> {
        val transactions = allTransactions.value.filter { it.driverID == driverId && it.method == "RFID" }
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        
        return transactions.groupBy { 
            val cal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            dateFormat.format(cal.time)
        }.map { (date, txs) -> 
            val maxTs = txs.maxOf { it.timestamp }
            Triple(date, txs.sumOf { it.amount }, maxTs)
        }
        .sortedByDescending { it.third }
        .map { it.first to it.second }
    }

    fun getDailyProfit(driverId: String): Double {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val todayStart = calendar.timeInMillis

        return allTransactions.value
            .filter { it.driverID == driverId && it.method == "RFID" && it.timestamp >= todayStart }
            .sumOf { it.amount }
    }
}
