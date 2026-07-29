package com.example.rfidpaymentsys.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.rfidpaymentsys.data.dao.AuditLogDao
import com.example.rfidpaymentsys.data.dao.IncomeReportDao
import com.example.rfidpaymentsys.data.dao.TransactionDao
import com.example.rfidpaymentsys.data.dao.UserDao
import com.example.rfidpaymentsys.data.dao.ValidationLogDao
import com.example.rfidpaymentsys.data.entity.*

@Database(
    entities = [UserAccount::class, RfidCard::class, Transaction::class, AuditLog::class, ValidationLog::class, IncomeReport::class],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun transactionDao(): TransactionDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun validationLogDao(): ValidationLogDao
    abstract fun incomeReportDao(): IncomeReportDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rfid_payment_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}