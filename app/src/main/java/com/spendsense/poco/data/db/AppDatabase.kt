package com.spendsense.poco.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.spendsense.poco.domain.parser.SystemCategoryIds

@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        CategoryRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryRuleDao(): CategoryRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(
                id = SystemCategoryIds.FOOD,
                name = "Food & Dining",
                iconKey = "restaurant",
                colorHex = 0xFFFF8A4C,
                isSystem = false,
                sortOrder = 1
            ),
            CategoryEntity(
                id = SystemCategoryIds.GROCERIES,
                name = "Groceries",
                iconKey = "shopping_basket",
                colorHex = 0xFF34D399,
                isSystem = false,
                sortOrder = 2
            ),
            CategoryEntity(
                id = SystemCategoryIds.HEALTH,
                name = "Health & Medical",
                iconKey = "medical",
                colorHex = 0xFFFB7185,
                isSystem = false,
                sortOrder = 3
            ),
            CategoryEntity(
                id = SystemCategoryIds.GAMING,
                name = "Video Gaming",
                iconKey = "gamepad",
                colorHex = 0xFFA78BFA,
                isSystem = false,
                sortOrder = 4
            ),
            CategoryEntity(
                id = SystemCategoryIds.SHOPPING,
                name = "Shopping",
                iconKey = "shopping_bag",
                colorHex = 0xFF38BDF8,
                isSystem = false,
                sortOrder = 5
            ),
            CategoryEntity(
                id = SystemCategoryIds.TRANSPORT,
                name = "Transport & Fuel",
                iconKey = "directions_car",
                colorHex = 0xFFFACC15,
                isSystem = false,
                sortOrder = 6
            ),
            CategoryEntity(
                id = SystemCategoryIds.BILLS,
                name = "Bills & Utilities",
                iconKey = "receipt",
                colorHex = 0xFF2DD4BF,
                isSystem = false,
                sortOrder = 7
            ),
            CategoryEntity(
                id = SystemCategoryIds.ENTERTAINMENT,
                name = "Entertainment",
                iconKey = "movie",
                colorHex = 0xFFF472B6,
                isSystem = false,
                sortOrder = 8
            ),
            CategoryEntity(
                id = SystemCategoryIds.CASH_ATM,
                name = "Cash & ATM",
                iconKey = "payments",
                colorHex = 0xFF4ADE80,
                isSystem = false,
                sortOrder = 9
            ),
            CategoryEntity(
                id = SystemCategoryIds.EDUCATION,
                name = "Education & Work",
                iconKey = "school",
                colorHex = 0xFF60A5FA,
                isSystem = false,
                sortOrder = 10
            ),
            CategoryEntity(
                id = SystemCategoryIds.TRANSFERS,
                name = "Transfers & Self",
                iconKey = "swap_horiz",
                colorHex = 0xFF94A3B8,
                isSystem = true,
                excludeFromSpendTotals = true,
                sortOrder = 90
            ),
            CategoryEntity(
                id = SystemCategoryIds.INCOME,
                name = "Income & Refunds",
                iconKey = "trending_up",
                colorHex = 0xFF10B981,
                isSystem = true,
                excludeFromSpendTotals = true,
                sortOrder = 91
            ),
            CategoryEntity(
                id = SystemCategoryIds.UNKNOWN,
                name = "Unknown",
                iconKey = "help",
                colorHex = 0xFFFBBF24,
                isSystem = true,
                excludeFromSpendTotals = false,
                sortOrder = 99
            )
        )

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "spendsense.db"
            ).build()
        }
    }
}
