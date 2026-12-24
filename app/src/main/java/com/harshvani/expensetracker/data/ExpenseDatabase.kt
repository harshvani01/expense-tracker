package com.harshvani.expensetracker.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "expenses", indices = [Index("time"), Index("reference")])
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val merchant: String?,
    val category: Category,
    val time: Long,
    val account: String?,
    val reference: String?,
    /** The SMS the expense came from, or empty if it was added by hand. */
    val message: String,
) {
    val isManual get() = message.isEmpty()
}

/** The user's own choice of category for a shop. */
@Entity(tableName = "merchant_rules")
data class MerchantRule(
    @PrimaryKey @ColumnInfo(collate = ColumnInfo.NOCASE) val merchant: String,
    val category: Category,
)

/**
 * How often a message was seen on arrival and in the inbox.
 *
 * Every message normally shows up both ways, so the higher number is the real count. Unlike
 * comparing timestamps, this can't list a payment twice, whichever way it shows up first.
 */
@Entity(tableName = "seen_sms")
data class SeenSms(
    @PrimaryKey val fingerprint: String,
    val live: Int = 0,
    val inbox: Int = 0,
) {
    val count get() = maxOf(live, inbox)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE time >= :from AND time < :to ORDER BY time DESC, id DESC")
    fun observe(from: Long, to: Long): Flow<List<Expense>>

    @Query("SELECT EXISTS(SELECT 1 FROM expenses)")
    fun hasExpenses(): Flow<Boolean>

    @Upsert
    suspend fun save(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)

    @Query("SELECT * FROM expenses WHERE reference = :reference LIMIT 1")
    suspend fun findByReference(reference: String): Expense?

    @Query("SELECT * FROM expenses WHERE amountPaise = :amountPaise AND account = :account AND time BETWEEN :from AND :to")
    suspend fun findSimilar(amountPaise: Long, account: String, from: Long, to: Long): List<Expense>

    @Query("SELECT category FROM merchant_rules WHERE merchant = :merchant")
    suspend fun categoryFor(merchant: String): Category?

    @Query("SELECT category FROM expenses WHERE merchant = :merchant ORDER BY time DESC LIMIT 1")
    suspend fun lastCategoryFor(merchant: String): Category?

    @Upsert
    suspend fun saveRule(rule: MerchantRule)

    @Query("UPDATE expenses SET category = :category WHERE id = :id")
    suspend fun setCategory(id: Long, category: Category)

    @Query("UPDATE expenses SET category = :category WHERE merchant = :merchant")
    suspend fun setCategoryForAll(merchant: String, category: Category)

    @Query("SELECT * FROM seen_sms WHERE fingerprint = :fingerprint")
    suspend fun seen(fingerprint: String): SeenSms?

    @Query("SELECT * FROM seen_sms")
    suspend fun allSeen(): List<SeenSms>

    @Upsert
    suspend fun saveSeen(seen: SeenSms)
}

@Database(entities = [Expense::class, MerchantRule::class, SeenSms::class], version = 1)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun dao(): ExpenseDao

    companion object {
        fun create(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context, ExpenseDatabase::class.java, "expenses.db").build()
    }
}
