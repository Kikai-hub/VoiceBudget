package com.voicebudget.data.backup

import com.voicebudget.data.database.CategoryBudgetLimitEntity
import com.voicebudget.data.database.CustomCategoryEntity
import com.voicebudget.data.database.FinancialGoalEntity
import com.voicebudget.data.database.RecurringTransactionEntity
import com.voicebudget.data.database.TransactionEntity
import com.voicebudget.data.database.WalletEntity
import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.RecurrenceFrequency
import com.voicebudget.domain.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject

/** Everything a user would lose with the phone: wallets, transactions, goals, categories, limits, recurring rules. */
data class BackupSnapshot(
    val wallets: List<WalletEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<FinancialGoalEntity>,
    val customCategories: List<CustomCategoryEntity>,
    val budgetLimits: List<CategoryBudgetLimitEntity>,
    val recurring: List<RecurringTransactionEntity>,
)

class InvalidBackupException(message: String) : IllegalArgumentException(message)

/**
 * Versioned JSON format. Decoding validates the whole file before anything touches the database
 * (enum names, finite non-negative amounts, references between tables), so a damaged or foreign
 * file is rejected as a whole instead of half-restored.
 */
object BackupJson {
    const val FORMAT = "voicebudget-backup"
    const val VERSION = 1

    fun encode(snapshot: BackupSnapshot, createdAt: Long): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("createdAt", createdAt)
        put("wallets", snapshot.wallets.toJson { w ->
            put("id", w.id); put("name", w.name); put("currency", w.currency)
            put("createdAt", w.createdAt); put("orderIndex", w.orderIndex)
        })
        put("transactions", snapshot.transactions.toJson { t ->
            put("id", t.id); put("amount", t.amount); put("type", t.type); put("category", t.category)
            put("description", t.description); put("createdAt", t.createdAt); putOpt("goalId", t.goalId)
            putOpt("customCategoryId", t.customCategoryId); put("walletId", t.walletId)
            putOpt("transferGroupId", t.transferGroupId); putOpt("transferDirection", t.transferDirection)
        })
        put("goals", snapshot.goals.toJson { g ->
            put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount)
            put("targetYear", g.targetYear); put("targetMonth", g.targetMonth); put("createdAt", g.createdAt)
            put("savedAmount", g.savedAmount); put("walletId", g.walletId)
        })
        put("customCategories", snapshot.customCategories.toJson { c ->
            put("id", c.id); put("name", c.name); put("type", c.type); put("icon", c.icon); put("color", c.color)
        })
        put("budgetLimits", snapshot.budgetLimits.toJson { l ->
            put("id", l.id); putOpt("category", l.category); putOpt("customCategoryId", l.customCategoryId)
            put("monthlyLimit", l.monthlyLimit); put("walletId", l.walletId)
        })
        put("recurring", snapshot.recurring.toJson { r ->
            put("id", r.id); put("amount", r.amount); put("type", r.type); put("category", r.category)
            putOpt("customCategoryId", r.customCategoryId); put("description", r.description)
            put("walletId", r.walletId); put("frequency", r.frequency); put("startDate", r.startDate)
            put("nextRunAt", r.nextRunAt); putOpt("endDate", r.endDate); put("active", r.active)
        })
    }.toString()

    fun decode(text: String): BackupSnapshot {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw InvalidBackupException("Not a JSON file")
        }
        if (root.optString("format") != FORMAT) throw InvalidBackupException("Not a VoiceBudget backup")
        val version = root.optInt("version", -1)
        if (version < 1 || version > VERSION) throw InvalidBackupException("Unsupported backup version $version")

        return try {
            val wallets = root.items("wallets") { o ->
                WalletEntity(
                    id = o.getLong("id"), name = o.getString("name"), currency = o.getString("currency"),
                    createdAt = o.getLong("createdAt"), orderIndex = o.optInt("orderIndex", 0),
                )
            }
            val customCategories = root.items("customCategories") { o ->
                CustomCategoryEntity(
                    id = o.getLong("id"), name = o.getString("name"), type = o.getString("type").also(::requireType),
                    icon = o.getString("icon"), color = o.getLong("color"),
                )
            }
            val goals = root.items("goals") { o ->
                FinancialGoalEntity(
                    id = o.getLong("id"), name = o.getString("name"), targetAmount = o.amount("targetAmount"),
                    targetYear = o.getInt("targetYear"), targetMonth = o.getInt("targetMonth"),
                    createdAt = o.getLong("createdAt"), savedAmount = o.amount("savedAmount"), walletId = o.getLong("walletId"),
                )
            }
            val transactions = root.items("transactions") { o ->
                TransactionEntity(
                    id = o.getLong("id"), amount = o.amount("amount"), type = o.getString("type").also(::requireType),
                    category = o.getString("category").also(::requireCategory), description = o.optString("description"),
                    createdAt = o.getLong("createdAt"), goalId = o.optLongOrNull("goalId"),
                    customCategoryId = o.optLongOrNull("customCategoryId"), walletId = o.getLong("walletId"),
                    transferGroupId = o.optStringOrNull("transferGroupId"),
                    transferDirection = o.optStringOrNull("transferDirection"),
                )
            }
            val budgetLimits = root.items("budgetLimits") { o ->
                CategoryBudgetLimitEntity(
                    id = o.getLong("id"), category = o.optStringOrNull("category")?.also(::requireCategory),
                    customCategoryId = o.optLongOrNull("customCategoryId"), monthlyLimit = o.amount("monthlyLimit"),
                    walletId = o.getLong("walletId"),
                )
            }
            val recurring = root.items("recurring") { o ->
                RecurringTransactionEntity(
                    id = o.getLong("id"), amount = o.amount("amount"), type = o.getString("type").also(::requireType),
                    category = o.getString("category").also(::requireCategory),
                    customCategoryId = o.optLongOrNull("customCategoryId"), description = o.optString("description"),
                    walletId = o.getLong("walletId"),
                    frequency = o.getString("frequency").also { RecurrenceFrequency.valueOf(it) },
                    startDate = o.getLong("startDate"), nextRunAt = o.getLong("nextRunAt"),
                    endDate = o.optLongOrNull("endDate"), active = o.optBoolean("active", true),
                )
            }
            BackupSnapshot(wallets, transactions, goals, customCategories, budgetLimits, recurring)
                .also(::checkReferences)
        } catch (e: InvalidBackupException) {
            throw e
        } catch (e: Exception) {
            throw InvalidBackupException("Damaged backup: ${e.message}")
        }
    }

    private fun checkReferences(s: BackupSnapshot) {
        if (s.wallets.isEmpty()) throw InvalidBackupException("Backup has no wallets")
        val walletIds = s.wallets.map { it.id }.toSet()
        val categoryIds = s.customCategories.map { it.id }.toSet()
        val goalIds = s.goals.map { it.id }.toSet()
        fun bad(what: String): Nothing = throw InvalidBackupException("Broken reference: $what")
        s.transactions.forEach {
            if (it.walletId !in walletIds) bad("transaction ${it.id} → wallet")
            if (it.customCategoryId != null && it.customCategoryId !in categoryIds) bad("transaction ${it.id} → category")
            if (it.goalId != null && it.goalId !in goalIds) bad("transaction ${it.id} → goal")
        }
        s.recurring.forEach { if (it.walletId !in walletIds) bad("recurring ${it.id} → wallet") }
        s.budgetLimits.forEach { if (it.walletId !in walletIds) bad("limit ${it.id} → wallet") }
    }

    private fun requireType(value: String) { TransactionType.valueOf(value) }
    private fun requireCategory(value: String) { Category.valueOf(value) }

    private fun JSONObject.amount(key: String): Double {
        val v = getDouble(key)
        if (!v.isFinite() || v < 0) throw InvalidBackupException("Invalid amount in $key")
        return v
    }

    private fun JSONObject.optLongOrNull(key: String): Long? = if (has(key) && !isNull(key)) getLong(key) else null
    private fun JSONObject.optStringOrNull(key: String): String? = if (has(key) && !isNull(key)) getString(key) else null

    private inline fun <T> JSONObject.items(key: String, parse: (JSONObject) -> T): List<T> {
        val array = optJSONArray(key) ?: return emptyList()
        return List(array.length()) { parse(array.getJSONObject(it)) }
    }

    private inline fun <T> List<T>.toJson(fill: JSONObject.(T) -> Unit): JSONArray =
        JSONArray().also { array -> forEach { item -> array.put(JSONObject().apply { fill(item) }) } }
}
