package com.harshvani.expensetracker.data

import android.content.Context
import androidx.room.AutoMigration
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
import com.harshvani.expensetracker.AutoBackup
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "expenses", indices = [Index("time"), Index("reference")])
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    /** Shop or person paid, as the message calls it, or what the user typed for an expense added by hand. */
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
    /** What the user calls the [merchant]. */
    val name: String? = null,
    /** The amount in the messages, if the user changed it, for example to their share of a bill. */
    val reportedPaise: Long? = null,
) {
    val isManual get() = reportedBy.isEmpty()

    /** Other reports of the payment and exported files have this amount, no matter what the user changed it to. */
    val originalPaise get() = reportedPaise ?: amountPaise

    fun withAmount(paise: Long) = copy(amountPaise = paise, reportedPaise = originalPaise.takeIf { it != paise && !isManual })
}

/** The category and name that the user chose for all payments to a shop. */
@Entity(tableName = "merchant_rules")
data class MerchantRule(
    @PrimaryKey @ColumnInfo(collate = ColumnInfo.NOCASE) val merchant: String,
    val category: Category? = null,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String? = null,
)

/** The part of an expense that totals need. */
class Spending(val time: Long, val amountPaise: Long, val category: Category)

/** A category that the user made. */
@Entity(tableName = "categories")
data class OwnCategory(@PrimaryKey val category: Category)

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

    @Query(
        "SELECT * FROM expenses WHERE NOT isDeleted AND (merchant LIKE :pattern ESCAPE '\\' OR name LIKE :pattern ESCAPE '\\' " +
            "OR reference LIKE :pattern ESCAPE '\\' OR category IN (:categories) OR amountPaise = :paise OR reportedPaise = :paise) " +
            "ORDER BY time DESC, id DESC",
    )
    fun search(pattern: String, categories: List<Category>, paise: Long?): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE id = :id AND NOT isDeleted")
    fun observe(id: Long): Flow<Expense?>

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

    @Query("SELECT * FROM expenses WHERE ifnull(reportedPaise, amountPaise) = :paise AND time BETWEEN :from AND :to")
    suspend fun findByAmount(paise: Long, from: Long, to: Long): List<Expense>

    @Query("SELECT * FROM merchant_rules WHERE merchant = :merchant")
    suspend fun ruleFor(merchant: String): MerchantRule?

    @Query("SELECT category FROM merchant_rules WHERE (merchant = :name OR name = :name) AND category IS NOT NULL LIMIT 1")
    suspend fun categoryFor(name: String): Category?

    @Query("SELECT category FROM expenses WHERE (merchant = :name OR name = :name COLLATE NOCASE) AND NOT isDeleted ORDER BY time DESC LIMIT 1")
    suspend fun lastCategoryFor(name: String): Category?

    @Query("SELECT * FROM merchant_rules")
    suspend fun allRules(): List<MerchantRule>

    @Upsert
    suspend fun saveRule(rule: MerchantRule)


    @Query("UPDATE expenses SET amountPaise = :amountPaise, reportedPaise = :reportedPaise, name = :name, category = :category WHERE id = :id")
    suspend fun change(id: Long, amountPaise: Long, reportedPaise: Long?, name: String?, category: Category)

    @Query("UPDATE expenses SET category = :category WHERE merchant = :merchant")
    suspend fun setCategoryForAll(merchant: String, category: Category)

    @Query("UPDATE expenses SET name = :name WHERE merchant = :merchant")
    suspend fun setNameForAll(merchant: String, name: String?)

    @Query("SELECT category FROM categories ORDER BY rowid")
    fun ownCategories(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY rowid")
    suspend fun allOwnCategories(): List<OwnCategory>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCategories(categories: List<OwnCategory>)

    @Query("UPDATE OR REPLACE categories SET category = :new WHERE category = :old")
    suspend fun replaceCategory(old: Category, new: Category)

    @Query("DELETE FROM categories WHERE category = :category")
    suspend fun deleteCategory(category: Category)

    @Query("UPDATE expenses SET category = :new WHERE category = :old")
    suspend fun replaceInExpenses(old: Category, new: Category)

    @Query("UPDATE merchant_rules SET category = :new WHERE category = :old")
    suspend fun replaceInRules(old: Category, new: Category)

    @Query("UPDATE OR REPLACE budgets SET category = :new WHERE category = :old")
    suspend fun replaceInBudgets(old: Category, new: Category)

    @Query("SELECT * FROM budgets")
    fun observeBudgets(): Flow<List<Budget>>

    @Query("SELECT * FROM budgets")
    suspend fun allBudgets(): List<Budget>

    @Upsert
    suspend fun saveBudget(budget: Budget)

    /** Leaves budgets alone that are set already. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBudgets(budgets: List<Budget>)

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun deleteBudget(category: Category)

    @Query("SELECT time, amountPaise, category FROM expenses WHERE time >= :from AND time < :to AND NOT isDeleted")
    fun observeSpending(from: Long, to: Long): Flow<List<Spending>>

    @Query("SELECT time, amountPaise, category FROM expenses WHERE time >= :from AND NOT isDeleted")
    suspend fun spendingSince(from: Long): List<Spending>

    @Query("SELECT * FROM seen_sms WHERE fingerprint = :fingerprint")
    suspend fun seen(fingerprint: String): SeenMessage?

    @Query("SELECT * FROM seen_sms")
    suspend fun allSeen(): List<SeenMessage>

    @Upsert
    suspend fun saveSeen(seen: SeenMessage)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAllSeen(seen: List<SeenMessage>)
}

class Converters {
    @TypeConverter
    fun toText(set: Set<String>): String = set.joinToString(",")

    @TypeConverter
    fun toSet(text: String): Set<String> = text.split(',').filter(String::isNotEmpty).toSet()

    @TypeConverter
    fun toText(category: Category): String = category.stored

    @TypeConverter
    fun toCategory(text: String): Category = Category.fromStored(text)
}

@Database(
    entities = [Expense::class, MerchantRule::class, SeenMessage::class, OwnCategory::class, Budget::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Converters::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun dao(): ExpenseDao

    companion object {
        fun create(context: Context): ExpenseDatabase =
            Room.databaseBuilder(context, ExpenseDatabase::class.java, "expenses.db")
                .addMigrations(ADD_REPORTERS)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) = AutoBackup.onNewDatabase(context)
                })
                .build()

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
