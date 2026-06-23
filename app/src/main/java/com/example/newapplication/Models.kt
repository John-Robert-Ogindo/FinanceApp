package com.example.newapplication

import android.app.PendingIntent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.*
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.room.Entity
import androidx.room.PrimaryKey
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
// 1. Navigation & Alert Definitions
enum class Screen { Home, Transactions, AddTransaction, Savings, Analytics, Settings }
enum class AlertType { BUDGET_EXCEEDED, GOAL_REACHED, DEBT_DUE }

// --- UI MODELS ---
data class Transaction(
    val id: String = java.util.UUID.randomUUID().toString(), // Stable UUID for Firebase
    val title: String = "",
    val amount: Float = 0f,
    val date: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")),
    val category: String = "",
    val notes: String = "",
    val paymentMethod: String = "Cash",
    val tags: List<String> = emptyList(),
    val isRecurring: Boolean = false,
    val recurrenceInterval: String = "None",
    val isIncome: Boolean = false,
    val goalId: String? = null
//    val icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.Info
)
{
    val icon: androidx.compose.ui.graphics.vector.ImageVector
        get() = getIconForCategory(category)
}

data class SavingsGoal(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String = "",
    val targetAmount: Float = 0f,
    var savedAmount: Float = 0f,
    val isDebt: Boolean = false,
    val isLent: Boolean = false,
    val dueDate: String = ""
)

data class CategoryBudget(
    val id: String = java.util.UUID.randomUUID().toString(),
    val category: String = "",
    val limit: Float = 0f,
    val currentSpending: Float = 0f
)

data class FinancialAlert(
    val title: String = "",
    val message: String = "",
    val type: AlertType = AlertType.GOAL_REACHED
)

// --- DATABASE ENTITIES ---

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amount: Float,
    val date: String,
    val category: String,
    val notes: String,
    val paymentMethod: String,
    val isRecurring: Boolean,
    val recurrenceInterval: String,
    val isIncome: Boolean,
    val iconName: String = "Info",
    val tagsString: String = "",
    val goalId: String? = null
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val title: String,
    val targetAmount: Float,
    val savedAmount: Float,
    val isDebt: Boolean,
    val isLent: Boolean,
    val dueDate: String
)

@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey val id: String,
    val category: String,
    val budgetLimit: Float
)

// Add these to Models.kt if they are missing
@Entity(tableName = "app_settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 0, // Only one row ever exists
    val currencyCode: String = "KSH",
    val isDarkMode: Boolean = false,
    val useLargeFont: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val isBiometricEnabled: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val name: String
)

@Entity(tableName = "user_profile")
data class UserEntity(
    @PrimaryKey val email: String,
    val username: String,
    val passwordHash: String
)

// --- MAPPERS ---

fun Transaction.toEntity() = TransactionEntity(
    id = this.id,
    title = this.title,
    amount = this.amount,
    date = this.date,
    category = this.category,
    notes = this.notes,
    paymentMethod = this.paymentMethod,
    isRecurring = this.isRecurring,
    recurrenceInterval = this.recurrenceInterval,
    isIncome = this.isIncome,
    tagsString = this.tags.joinToString(","),
    goalId = this.goalId
)
fun TransactionEntity.toUIModel() = Transaction(
    id = this.id,
    title = this.title,
    amount = this.amount,
    date = this.date,
    category = this.category,
    notes = this.notes,
    paymentMethod = this.paymentMethod,
    isRecurring = this.isRecurring,
    recurrenceInterval = this.recurrenceInterval,
    isIncome = this.isIncome,
    tags = if (this.tagsString.isEmpty()) emptyList() else this.tagsString.split(","),
    goalId = this.goalId
)

// Savings Goal Mappers (Now passing the ID)
fun SavingsGoal.toEntity() = SavingsGoalEntity(
    id = this.id,
    title = this.title,
    targetAmount = this.targetAmount,
    savedAmount = this.savedAmount,
    isDebt = this.isDebt,
    isLent = this.isLent,
    dueDate = this.dueDate
)
fun SavingsGoalEntity.toUIModel() = SavingsGoal(
    id = id,
    title = title,
    targetAmount = targetAmount,
    savedAmount = savedAmount,
    isDebt = isDebt,
    isLent = isLent,
    dueDate = dueDate
)

// Budget Mappers (Now passing the ID)
fun CategoryBudget.toEntity() = CategoryBudgetEntity(
    id = this.id,
    category = this.category,
    budgetLimit = this.limit
)
fun CategoryBudgetEntity.toUIModel() = CategoryBudget(
    id = id,
    category = category,
    limit = budgetLimit,
    currentSpending = 0f
)

fun getIconForCategory(category: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when (category) {
        "Food" -> Icons.Default.Restaurant
        "Transport" -> Icons.Default.DirectionsCar
        "Shopping" -> Icons.Default.ShoppingBag
        "Salary" -> Icons.Default.Payments
        "Savings" -> Icons.Default.Savings
        "Health" -> Icons.Default.MedicalServices
        "Education" -> Icons.Default.School
        "Debt Recovery" -> Icons.AutoMirrored.Filled.AssignmentReturn
        else -> Icons.Default.Info
    }
}

fun showNotification(context: Context, title: String, message: String, enabled: Boolean) {
    if (!enabled) return // Problem 6: Honors the "Enable Notifications" toggle

    // Create an intent that opens the app when the notification is clicked
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    val pendingIntent = PendingIntent.getActivity(
        context, 0, intent,
        PendingIntent.FLAG_IMMUTABLE // Required for Android 12+
    )

    val builder = NotificationCompat.Builder(context, "FINANCE_ALERTS")
        .setSmallIcon(android.R.drawable.ic_dialog_info) // Uses a system icon for now
        .setContentTitle(title)
        .setContentText(message)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setDefaults(NotificationCompat.DEFAULT_ALL)   // Sound
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setAutoCancel(true)

    try {
        val managerCompat = NotificationManagerCompat.from(context)
        // Check if the USER has disabled notifications for this app in System Settings
        if (managerCompat.areNotificationsEnabled()) {
            with(managerCompat) {
                // Random ID ensures multiple notifications don't overwrite each other
                notify(java.util.Random().nextInt(), builder.build())
            }
        } else {
            // Log or Toast that system-level permissions are OFF
            android.util.Log.d("NOTIFY", "Notifications are disabled in Android System Settings")
        }
    } catch (e: SecurityException) {
        e.printStackTrace() // Handles cases where permission was revoked
    } catch (e: Exception) {
        // Catch-all for other notification delivery failures
        e.printStackTrace()
    }
}
fun formatCurrency(amount: Float): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
    }
    return formatter.format(amount)
}
