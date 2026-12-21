package com.spendsense.poco.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.spendsense.poco.domain.parser.RuleMatchType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Query("UPDATE categories SET monthlyBudget = :budget WHERE id = :id")
    suspend fun updateBudget(id: String, budget: Double?)

    @Query("DELETE FROM categories WHERE id = :id AND isSystem = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestampMs DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestampMs BETWEEN :startMs AND :endMs ORDER BY timestampMs DESC, id DESC")
    fun observeInRange(startMs: Long, endMs: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE categoryId = :categoryId ORDER BY timestampMs DESC, id DESC")
    fun observeByCategory(categoryId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE categoryId = 'unknown' ORDER BY timestampMs DESC, id DESC")
    fun observeUnknown(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = 'unknown'")
    fun observeUnknownCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE categoryId = 'unknown'")
    suspend fun getUnknownSnapshot(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE dedupeKey = :dedupeKey)")
    suspend fun existsByDedupeKey(dedupeKey: String): Boolean

    @Query("SELECT dedupeKey FROM transactions")
    suspend fun getAllDedupeKeys(): List<String>

    @Query("SELECT * FROM transactions ORDER BY timestampMs DESC")
    suspend fun getAllSnapshot(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(transactions: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE isDemo = 1")
    suspend fun deleteDemoTransactions()

    @Query("SELECT COUNT(*) FROM transactions WHERE isDemo = 1")
    fun observeDemoCount(): Flow<Int>

    @Query("UPDATE transactions SET categoryId = 'unknown', isReviewed = 0 WHERE categoryId = :oldCategoryId")
    suspend fun reassignCategoryToUnknown(oldCategoryId: String)
}

@Dao
interface CategoryRuleDao {
    @Query("SELECT * FROM category_rules ORDER BY hitCount DESC, updatedAtMs DESC")
    fun observeAll(): Flow<List<CategoryRuleEntity>>

    @Query("SELECT * FROM category_rules")
    suspend fun getAll(): List<CategoryRuleEntity>

    @Query("SELECT * FROM category_rules WHERE matchType = :matchType AND pattern = :pattern LIMIT 1")
    suspend fun findByKey(matchType: RuleMatchType, pattern: String): CategoryRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: CategoryRuleEntity): Long

    @Update
    suspend fun update(rule: CategoryRuleEntity)

    @Query("UPDATE category_rules SET hitCount = hitCount + :delta, updatedAtMs = :now WHERE id = :ruleId")
    suspend fun incrementHitCount(ruleId: Long, delta: Int = 1, now: Long = System.currentTimeMillis())

    @Query("UPDATE category_rules SET isEnabled = :enabled, updatedAtMs = :now WHERE id = :ruleId")
    suspend fun setEnabled(ruleId: Long, enabled: Boolean, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM category_rules WHERE id = :ruleId")
    suspend fun deleteById(ruleId: Long)

    @Query("UPDATE category_rules SET categoryId = 'unknown' WHERE categoryId = :oldCategoryId")
    suspend fun reassignRulesToUnknown(oldCategoryId: String)
}
