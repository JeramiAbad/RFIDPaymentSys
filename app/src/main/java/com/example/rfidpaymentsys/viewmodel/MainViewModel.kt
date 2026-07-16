package com.example.rfidpaymentsys.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rfidpaymentsys.data.entity.Transaction
import com.example.rfidpaymentsys.data.entity.User
import com.example.rfidpaymentsys.data.repository.UserRepository
import com.example.rfidpaymentsys.data.remote.RealtimeDatabaseManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.Locale
import android.content.Context
import android.util.Log
import kotlin.time.Duration.Companion.seconds

import java.io.File
import java.io.FileWriter

class MainViewModel(
    private val repository: UserRepository,
    private val realtimeManager: RealtimeDatabaseManager = RealtimeDatabaseManager(),
) : ViewModel() {
    
    // Callbacks for Activity interaction
    var onResponseToArduino: ((String) -> Unit)? = null
    var onConnectRequested: (() -> Unit)? = null

    init {
        // DATABASE IS THE BOSS: Listen to cloud and force local Room to match
        realtimeManager.listenToUsers { cloudUsers ->
            viewModelScope.launch {
                repository.syncUsers(cloudUsers)
            }
        }
    }

    var isConnected by mutableStateOf(value = false)
    var scannedUid by mutableStateOf<String?>(null)
    var currentUser by mutableStateOf<User?>(null)
    var paymentStatus by mutableStateOf<String?>(null)
    
    // Scan process state
    private var isProcessing = false
    
    var showRegistrationDialog by mutableStateOf(value = false)
    var registrationName by mutableStateOf("")

    var adminStatus by mutableStateOf<String?>(null)
    var currentScreen by mutableStateOf("HOME")

    val allUsers: StateFlow<List<User>> = repository.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<Transaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateConnectionStatus(connected: Boolean) {
        isConnected = connected
    }

    fun connectArduino() {
        onConnectRequested?.invoke()
    }

    fun onUidScanned(data: String) {
        if (isProcessing || showRegistrationDialog) return

        val cleanData = data.uppercase().replace(Regex("[^A-Z0-9:]"), "").trim()
        if (!cleanData.contains("CARD:")) return

        val uid = cleanData.substringAfter("CARD:").trim()
        val invalidKeywords = listOf("TIMEOUT", "SUCCESS", "FAILED", "READY", "ERROR")
        if (uid.isEmpty() || invalidKeywords.contains(uid)) return

        isProcessing = true
        scannedUid = uid
        currentUser = null 
        adminStatus = null
        
        viewModelScope.launch {
            try {
                paymentStatus = "Processing... Please wait 5 seconds"
                delay(5.seconds)

                val user = repository.getUserByUid(uid)
                if (user != null) {
                    currentUser = user
                    processAutomaticDeduction(user, 15.0)
                } else {
                    showRegistrationDialog = true
                    registrationName = ""
                }
            } catch (e: Exception) {
                paymentStatus = "Error processing card"
                isProcessing = false
            }
        }
    }
    
    fun registerNewUser() {
        val uid = scannedUid ?: return
        val name = registrationName.ifBlank { "New User" }
        
        viewModelScope.launch {
            try {
                val newUser = User(uid = uid.uppercase(), name = name, balance = 1000.0)
                // PUSH TO BOSS
                realtimeManager.uploadUser(newUser)
                
                val regTransaction = Transaction(userUid = uid.uppercase(), amount = 1000.0, type = "INITIAL_DEPOSIT")
                repository.insertTransaction(regTransaction)
                realtimeManager.uploadTransaction(regTransaction)
                
                currentUser = newUser
                showRegistrationDialog = false
                paymentStatus = "Registered: $name with ₱1,000.00"
                onResponseToArduino?.invoke("APPROVED\n")
            } catch (e: Exception) {
                isProcessing = false
            }
        }
    }

    fun cancelRegistration() {
        showRegistrationDialog = false
        scannedUid = null
        isProcessing = false
    }
    
    fun clearStatus() {
        paymentStatus = null
        isProcessing = false
    }

    private suspend fun processAutomaticDeduction(user: User, amount: Double) {
        if (user.balance < amount) {
            paymentStatus = "Insufficient Balance (₱${String.format(Locale.US, "%.2f", amount)} needed)"
            onResponseToArduino?.invoke("DECLINED\n")
            return
        }
        
        // 1. Update Local (Best Guess)
        val updatedUser = user.copy(balance = user.balance - amount)
        repository.updateUser(updatedUser)
        currentUser = updatedUser
        
        // 2. TELL THE BOSS TO DO THE MATH (Atomic)
        realtimeManager.updateBalanceInCloud(user.uid, -amount)
        
        // 3. Record History
        val transaction = Transaction(userUid = user.uid, amount = amount, type = "DEDUCTION")
        repository.insertTransaction(transaction)
        realtimeManager.uploadTransaction(transaction)
        
        paymentStatus = "Payment Received: ₱${String.format(Locale.US, "%.2f", amount)}"
        onResponseToArduino?.invoke("APPROVED\n")
        
        // Note: The 'init' listener will eventually receive the TRUE balance 
        // from the server and override Room again automatically.
    }

    fun topUpBalance(user: User, amount: Double) {
        viewModelScope.launch {
            // TELL THE BOSS TO ADD MONEY
            realtimeManager.updateBalanceInCloud(user.uid, amount)
            
            val transaction = Transaction(userUid = user.uid, amount = amount, type = "TOP_UP")
            repository.insertTransaction(transaction)
            realtimeManager.uploadTransaction(transaction)
            
            adminStatus = "Topped up ₱${String.format(Locale.US, "%.2f", amount)} for ${user.name}"
        }
    }

    fun resetTransactionsKeepProfit() {
        viewModelScope.launch {
            adminStatus = "Resetting logs..."
            try {
                repository.deleteNonProfitTransactions()
                realtimeManager.syncAllTransactions(allTransactions.value)
                adminStatus = "Logs reset: Kept only Profit (Deductions)"
            } catch (e: Exception) {
                adminStatus = "Reset failed: ${e.message}"
            }
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            adminStatus = "Clearing all logs..."
            try {
                repository.deleteAllTransactions()
                realtimeManager.syncAllTransactions(emptyList())
                adminStatus = "All transaction logs cleared"
            } catch (e: Exception) {
                adminStatus = "Clear failed: ${e.message}"
            }
        }
    }

    fun updateUserName(user: User, newName: String) {
        viewModelScope.launch {
            val updatedUser = user.copy(name = newName)
            realtimeManager.uploadUser(updatedUser)
            adminStatus = "Updated name for ${user.uid}"
        }
    }

    fun deleteUser(user: User) {
        viewModelScope.launch {
            repository.deleteUser(user)
            adminStatus = "Deleted user ${user.uid} locally"
        }
    }

    fun navigateTo(screen: String) {
        currentScreen = screen
        adminStatus = null
        paymentStatus = null
    }

    fun exportToCsv(context: Context) {
        viewModelScope.launch {
            try {
                val users = allUsers.value
                val transactions = allTransactions.value
                val dir = context.getExternalFilesDir(null)
                val file = File(dir, "export_${System.currentTimeMillis()}.csv")
                
                FileWriter(file).use { writer ->
                    writer.append("USERS\nUID,Name,Balance\n")
                    users.forEach { writer.append("${it.uid},${it.name},${it.balance}\n") }
                    writer.append("\nTRANSACTIONS\nID,UID,Amount,Type,Timestamp\n")
                    transactions.forEach { writer.append("${it.id},${it.userUid},${it.amount},${it.type},${it.timestamp}\n") }
                    writer.flush()
                }
                adminStatus = "Exported to: ${file.absolutePath}"
            } catch (e: Exception) {
                adminStatus = "Export failed: ${e.message}"
            }
        }
    }

    fun refreshFromServer() {
        viewModelScope.launch {
            adminStatus = "Refreshing from Server..."
            try {
                val cloudUsers = realtimeManager.fetchAllUsers()
                repository.syncUsers(cloudUsers)
                adminStatus = "DATABASE OVERRIDE SUCCESSFUL"
            } catch (e: Exception) {
                adminStatus = "Refresh Failed: ${e.message}"
            }
        }
    }

    fun addUser(uid: String, name: String, balance: Double) {
        viewModelScope.launch {
            val newUser = User(uid = uid.uppercase(), name = name, balance = balance)
            // Push to Cloud (Boss)
            realtimeManager.uploadUser(newUser)
            
            val transaction = Transaction(userUid = uid.uppercase(), amount = balance, type = "DEPOSIT")
            repository.insertTransaction(transaction)
            realtimeManager.uploadTransaction(transaction)
        }
    }
}
