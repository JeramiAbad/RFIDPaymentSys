package com.example.rfidpaymentsys.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userUid: String = "",
    val amount: Double = 0.0,
    val type: String = "", // "DEDUCTION" or "DEPOSIT"
    val timestamp: Long = System.currentTimeMillis()
)
