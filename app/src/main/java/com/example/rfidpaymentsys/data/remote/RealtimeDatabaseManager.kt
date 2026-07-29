package com.example.rfidpaymentsys.data.remote

import android.util.Log
import com.example.rfidpaymentsys.data.entity.UserAccount
import com.example.rfidpaymentsys.data.entity.RfidCard
import com.example.rfidpaymentsys.data.entity.Transaction as AppTransaction
import com.example.rfidpaymentsys.data.entity.ValidationLog
import com.example.rfidpaymentsys.data.entity.IncomeReport
import com.example.rfidpaymentsys.data.entity.AuditLog
import com.google.firebase.database.*
import kotlinx.coroutines.tasks.await

class RealtimeDatabaseManager {
    
    companion object {
        private var isPersistenceSet = false
    }

    private val db: FirebaseDatabase by lazy {
        val instance = FirebaseDatabase.getInstance("https://rfidpaymentsys-default-rtdb.asia-southeast1.firebasedatabase.app/")
        if (!isPersistenceSet) {
            try {
                instance.setPersistenceEnabled(true)
                isPersistenceSet = true
            } catch (e: Exception) {
                Log.w("FirebaseDB", "Persistence error: ${e.message}")
            }
        }
        instance
    }
    
    private val rootRef by lazy { db.reference }

    fun uploadUserAccount(user: UserAccount) {
        val values = mapOf(
            "UserID" to user.userID,
            "Name" to user.name,
            "Role" to user.role,
            "ContactInfo" to user.contactInfo,
            "RegistrationDate" to user.registrationDate,
            "Password" to user.password,
            "GcashNumber" to user.gcashNumber,
            "Balance" to user.balance
        )
        rootRef.child("Users").child(user.userID).setValue(values)
    }

    fun uploadRfidCard(card: RfidCard) {
        val values = mapOf(
            "CardID" to card.cardID,
            "UserID" to card.userID,
            "LastReload" to card.lastReload,
            "Status" to card.status
        )
        rootRef.child("Cards").child(card.cardID).setValue(values)
    }

    fun updateUserBalance(userID: String, delta: Double) {
        rootRef.child("Users").child(userID).child("Balance").setValue(ServerValue.increment(delta))
    }

    fun uploadTransaction(transaction: AppTransaction) {
        val values = mapOf(
            "TransactionID" to transaction.transactionID,
            "UserID" to transaction.userID,
            "DriverID" to transaction.driverID,
            "Amount" to transaction.amount,
            "Method" to transaction.method,
            "Timestamp" to transaction.timestamp,
            "Status" to transaction.status,
            "SyncFlag" to transaction.syncFlag
        )
        rootRef.child("Transactions").child(transaction.transactionID.toString()).setValue(values)
    }

    fun uploadValidationLog(log: ValidationLog) {
        val values = mapOf(
            "ValidationID" to log.validationID,
            "TransactionID" to log.transactionID,
            "ValidatorID" to log.validatorID,
            "Result" to log.result,
            "Timestamp" to log.timestamp
        )
        val key = if (log.validationID != 0) log.validationID.toString() else rootRef.child("ValidationLogs").push().key
        key?.let { rootRef.child("ValidationLogs").child(it).setValue(values) }
    }

    fun uploadIncomeReport(report: IncomeReport) {
        val values = mapOf(
            "ReportID" to report.reportID,
            "DriverID" to report.driverID,
            "TotalAmount" to report.totalAmount,
            "DateGenerated" to report.dateGenerated,
            "Period" to report.period
        )
        val key = if (report.reportID != 0) report.reportID.toString() else rootRef.child("IncomeReports").push().key
        key?.let { rootRef.child("IncomeReports").child(it).setValue(values) }
    }

    fun uploadAuditLog(log: AuditLog) {
        val values = mapOf(
            "LogID" to log.id,
            "Action" to log.action,
            "Details" to log.details,
            "AdminUid" to log.adminUid,
            "Timestamp" to log.timestamp
        )
        rootRef.child("AuditLogs").push().setValue(values)
    }

    fun listenToGcashNumber(onUpdate: (String) -> Unit) {
        rootRef.child("Settings").child("GcashNumber").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onUpdate(snapshot.value?.toString() ?: "")
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    fun listenToUsers(onUpdate: (List<UserAccount>) -> Unit) {
        rootRef.child("Users").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<UserAccount>()
                for (child in snapshot.children) {
                    try {
                        val id = child.child("UserID").value?.toString() ?: child.key ?: ""
                        val name = child.child("Name").value?.toString() ?: ""
                        val role = child.child("Role").value?.toString() ?: "CLIENT"
                        val info = child.child("ContactInfo").value?.toString() ?: ""
                        val date = child.child("RegistrationDate").getValue(Long::class.java) ?: 0L
                        val pass = child.child("Password").value?.toString() ?: ""
                        val gcash = child.child("GcashNumber").value?.toString() ?: ""
                        val balance = when (val b = child.child("Balance").value) {
                            is Number -> b.toDouble()
                            is String -> b.toDoubleOrNull() ?: 0.0
                            else -> 0.0
                        }
                        
                        if (id.isNotBlank()) {
                            list.add(UserAccount(id, name, role, info, date, pass, gcash, balance))
                        }
                    } catch (_: Exception) {
                        Log.e("FirebaseDB", "Error parsing user account")
                    }
                }
                onUpdate(list)
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    fun listenToCards(onUpdate: (List<RfidCard>) -> Unit) {
        rootRef.child("Cards").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<RfidCard>()
                for (child in snapshot.children) {
                    try {
                        val cardID = child.child("CardID").value?.toString() ?: child.key ?: ""
                        val userID = child.child("UserID").value?.toString() ?: ""
                        val status = child.child("Status").value?.toString() ?: "ACTIVE"
                        val lastReload = when (val lr = child.child("LastReload").value) {
                            is Number -> lr.toLong()
                            is String -> lr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        
                        if (cardID.isNotBlank()) {
                            list.add(RfidCard(cardID, userID, lastReload, status))
                        }
                    } catch (_: Exception) {
                        Log.e("FirebaseDB", "Error parsing rfid card")
                    }
                }
                onUpdate(list)
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    suspend fun fetchAllCards(): List<RfidCard> {
        return try {
            val snapshot = rootRef.child("Cards").get().await()
            val list = mutableListOf<RfidCard>()
            for (child in snapshot.children) {
                val cardID = child.child("CardID").value?.toString() ?: child.key ?: ""
                val userID = child.child("UserID").value?.toString() ?: ""
                val status = child.child("Status").value?.toString() ?: "ACTIVE"
                val lastReload = when (val lr = child.child("LastReload").value) {
                    is Number -> lr.toLong()
                    is String -> lr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                if (cardID.isNotBlank()) {
                    list.add(RfidCard(cardID, userID, lastReload, status))
                }
            }
            list
        } catch (_: Exception) { emptyList() }
    }
}
