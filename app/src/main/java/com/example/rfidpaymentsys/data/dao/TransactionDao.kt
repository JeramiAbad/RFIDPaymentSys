package com.example.rfidpaymentsys.data.dao

import androidx.room.*
import com.example.rfidpaymentsys.data.entity.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE userUid = :uid ORDER BY timestamp DESC")
    fun getTransactionsForUser(uid: String): Flow<List<Transaction>>

    @Insert
    suspend fun insertTransaction(transaction: Transaction)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    @Query("DELETE FROM transactions WHERE type != 'DEDUCTION'")
    suspend fun deleteNonProfitTransactions()

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}