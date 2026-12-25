package com.harshvani.expensetracker.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    /** Text of the SMS and notifications that reported the payment, or empty if it was added by hand. */
    val message: String,
    /** Who reported the payment: "sms" or the package name of an app. Empty if it was added by hand. */
    @ColumnInfo(defaultValue = "") val reportedBy: Set<String> = emptySet(),
    /** Deleted payments are only hidden, so that they don't come back when something else reports them too. */
    @ColumnInfo(defaultValue = "0") val isDeleted: Boolean = false,
) {
    val isManual get() = reportedBy.isEmpty()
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
 * Every SMS normally shows up both ways, so the higher number is the real count. Unlike
 * comparing timestamps, this can't list a payment twice, whichever way it shows up first.
 * Notifications are kept here too, but those only arrive.
 */
@Entity(tableName = "seen_sms")
data class SeenMessage(
    @PrimaryKey val fingerprint: String,
    val live: Int = 0,
    val inbox: Int = 0,
) {
    val count get() = maxOf(live, inbox)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE time >= :from AND time < :to AND NOT isDeleted ORDER BY time DESC, id DESC")
    fun observe(from: Long, to: Long): Flow<List<Expense>>

    @Query("SELECT EXISTS(SELECT 1 FROM expenses WHERE NOT isDeleted)")
    fun hasExpenses(): Flow<Boolean>

    @Query("SELECT * FROM expenses ORDER BY id")
    suspend fun all(): List<Expense>

    @Upsert
    suspend fun save(expense: Expense)

    @Insert
    suspend fun addAll(expenses: List<Expense>)

    @Update
    suspend fun updateAll(expenses: List<Expense>)

    @Delete
    suspend fun delete(expense: Expense)

    @Query("SELECT * FROM expenses WHERE reference = :reference LIMIT 1")
    suspend fun findByReference(reference: String): Expense?

    @Query("SELECT * FROM expenses WHERE amountPaise = :amountPaise AND time BETWEEN :from AND :to")
    suspend fun findByAmount(amountPaise: Long, from: Long, to: Long): List<Expense>

    @Query("SELECT category FROM merchant_rules WHERE merchant = :merchant")
    suspend fun categoryFor(merchant: String): Category?

    @Query("SELECT category FROM expenses WHERE merchant = :merchant AND NOT isDeleted ORDER BY time DESC LIMIT 1")
    suspend fun lastCategoryFor(merchant: String): Category?

    @Query("SELECT * FROM merchant_rules")
    suspend fun allRules(): List<MerchantRule>

    @Upsert
    suspend fun saveRule(rule: MerchantRule)

    /** Leaves shops alone that have a rule already. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addRules(rules: List<MerchantRule>)

    @Query("UPDATE expenses SET category = :category WHERE id = :id")
    suspend fun setCategory(id: Long, category: Category)

    @Query("UPDATE expenses SET category = :category WHERE merchant = :merchant")
    suspend fun setCategoryForAll(merchant: String, category: Category)

    @Query("SELECT * FROM seen_sms WHERE fingerprint = :fingerprint")
    suspend fun seen(fingerprint: String): SeenMessage?

    @Query("SELECT * FROM seen_sms")
    suspend fun allSeen(): List<SeenMessage>

    @Upsert
    suspend fun saveSeen(seen: SeenMessage)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAllSeen(seen: List<SeenMessage>)
}

class SetConverter {
    @TypeConverter
    fun toText(set: Set<String>): String = set.joinToString(",")

    @TypeConverter
    fun toSet(text: String): Set<String> = text.split(',').filter(String::isNotEmpty).toSet()
}

@Database(entities = [Expense::class, MerchantRule::class, SeenMessage::class], version = 2)
@TypeConverters(SetConverter::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun dao(): ExpenseDao

    companion object {
        fun create(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context, ExpenseDatabase::class.java, "expenses.db").addMigrations(ADD_REPORTERS).build()

        private val ADD_REPORTERS = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN reportedBy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                // Version 1 only read SMS. An expense without one was added by hand.
                db.execSQL("UPDATE expenses SET reportedBy = 'sms' WHERE message != ''")
            }
        }
    }
}
