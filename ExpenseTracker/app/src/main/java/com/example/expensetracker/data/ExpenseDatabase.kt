package com.example.expensetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ExpenseEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var instance: ExpenseDatabase? = null

        /** v1 had a yearly archive table. Everything is kept now: move any archived rows back, then drop it. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT INTO expenses (amountMinor, note, dateEpochDay, createdAtMillis) " +
                        "SELECT amountMinor, note, dateEpochDay, createdAtMillis FROM yearly_archive"
                )
                db.execSQL("DROP TABLE yearly_archive")
            }
        }

        fun get(context: Context): ExpenseDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExpenseDatabase::class.java,
                    "expenses.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
