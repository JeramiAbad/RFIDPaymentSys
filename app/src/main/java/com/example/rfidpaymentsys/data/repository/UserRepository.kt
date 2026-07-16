package com.example.rfidpaymentsys.data.repository

import com.example.rfidpaymentsys.data.dao.TransactionDao
import com.example.rfidpaymentsys.data.dao.UserDao
import com.example.rfidpaymentsys.data.entity.Transaction
import com.example.rfidpaymentsys.data.entity.User
import kotlinx.coroutines.flow.Flow

class UserRepository(
    private val userDao: UserDao,
    private val transactionDao: TransactionDao
) {
    val allUsers: Flow<List<User>> = userDao.getAllUsers()

    suspend fun getUserByUid(uid: String): User? {
        return userDao.getUserByUid(uid)
    }

    suspend fun insertUser(user: User) {
        userDao.insertUser(user)
    }

    suspend fun updateUser(user: User) {
        userDao.updateUser(user)
    }

    suspend fun deleteUser(user: User) {
        userDao.deleteUser(user)
    }

    suspend fun syncUsers(cloudUsers: List<User>) {
        if (cloudUsers.isEmpty()) {
            userDao.deleteAll()
        } else {
            // Update/Insert all cloud users
            cloudUsers.forEach { userDao.insertUser(it) }
            // Remove any local users that are NOT in the cloud list
            val cloudUids = cloudUsers.map { it.uid }
            userDao.deleteAllExcept(cloudUids)
        }
    }

    suspend fun insertTransaction(transaction: Transaction) {
        transactionDao.insertTransaction(transaction)
    }

    fun getTransactionsForUser(uid: String): Flow<List<Transaction>> {
        return transactionDao.getTransactionsForUser(uid)
    }

    val allTransactions: Flow<List<Transaction>> = transactionDao.getAllTransactions()

    suspend fun deleteNonProfitTransactions() {
        transactionDao.deleteNonProfitTransactions()
    }

    suspend fun deleteAllTransactions() {
        transactionDao.deleteAllTransactions()
    }
}