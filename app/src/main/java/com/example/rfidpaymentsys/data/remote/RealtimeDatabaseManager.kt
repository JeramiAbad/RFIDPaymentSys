package com.example.rfidpaymentsys.data.remote

import android.util.Log
import com.example.rfidpaymentsys.data.entity.Transaction
import com.example.rfidpaymentsys.data.entity.User
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.ServerValue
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
                Log.w("FirebaseDB", "Persistence already enabled")
            }
        }
        instance
    }
    
    private val rootRef by lazy { db.reference }

    fun uploadUser(user: User) {
        // Pushes the entire user object (Boss setup)
        rootRef.child("users").child(user.uid).setValue(user)
    }

    /**
     * Subtracts/Adds an amount on the server. The Database is the Boss of the math.
     * This works perfectly even when offline.
     */
    fun updateBalanceInCloud(uid: String, delta: Double) {
        rootRef.child("users").child(uid).child("balance").setValue(ServerValue.increment(delta))
    }

    fun uploadTransaction(transaction: Transaction) {
        rootRef.child("transactions").child(transaction.id.toString()).setValue(transaction)
    }

    suspend fun fetchAllUsers(): List<User> {
        return try {
            val snapshot = rootRef.child("users").get().await()
            parseUsers(snapshot)
        } catch (e: Exception) {
            Log.e("FirebaseDB", "Error fetching users", e)
            emptyList()
        }
    }

    suspend fun syncAllTransactions(transactions: List<Transaction>) {
        try {
            rootRef.child("transactions").removeValue().await()
            if (transactions.isNotEmpty()) {
                val transactionsMap = transactions.associateBy { it.id.toString() }
                rootRef.child("transactions").updateChildren(transactionsMap).await()
            }
        } catch (e: Exception) {
            Log.e("FirebaseDB", "Error syncing transactions", e)
        }
    }
    
    fun listenToUsers(onUpdate: (List<User>) -> Unit) {
        rootRef.child("users").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onUpdate(parseUsers(snapshot))
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDB", "Listener cancelled: ${error.message}")
            }
        })
    }

    private fun parseUsers(snapshot: DataSnapshot): List<User> {
        val usersList = mutableListOf<User>()
        for (child in snapshot.children) {
            try {
                val uid = child.child("uid").value?.toString() ?: child.key ?: ""
                val name = child.child("name").value?.toString() ?: ""
                val balance = when (val b = child.child("balance").value) {
                    is Number -> b.toDouble()
                    is String -> b.toDoubleOrNull() ?: 0.0
                    else -> 0.0
                }
                if (uid.isNotBlank()) {
                    usersList.add(User(uid, name, balance))
                }
            } catch (e: Exception) {
                Log.e("FirebaseDB", "Error parsing user", e)
            }
        }
        return usersList
    }
}
