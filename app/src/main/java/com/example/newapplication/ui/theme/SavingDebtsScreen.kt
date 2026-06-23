package com.example.newapplication.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import com.example.newapplication.*
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsDebtsScreen(
    goals: List<SavingsGoal>,
    currencyCode: String,
    onLogTransaction: (Transaction) -> Unit,
    onSaveGoal: (SavingsGoal) -> Unit,
    onUpdateGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (SavingsGoal) -> Unit,
    notificationsEnabled: Boolean
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTabIndex by remember { mutableStateOf(0) }
    var showSheet by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<SavingsGoal?>(null) }
    val tabs = listOf("All", "Savings", "Debts")
    val context = LocalContext.current // Access context for notifications

    // Filtering logic remains the same
    val filteredGoals = goals.filter { goal ->
        val matchesSearch = goal.title.contains(searchQuery, ignoreCase = true)
        val matchesTab = when (selectedTabIndex) {
            1 -> !goal.isDebt
            2 -> goal.isDebt
            else -> true
        }
        matchesSearch && matchesTab
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showSheet = true }) {
                Icon(Icons.Default.Add, "Add New")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // Search Bar & Tabs UI code
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("Search goals or names...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(title) }
                    )
                }
            }

            if (filteredGoals.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("No items found.", color = Color.Gray)
                }
            } else {
                LazyColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                    item { Spacer(Modifier.height(8.dp)) }
                    items(filteredGoals, key = { it.id }) { item ->
                        // Pass a simpler onClick to trigger the update sheet
                        SavingsDebtCard(
                            item = item,
                            currencyCode = currencyCode,
                            onClick = { selectedItem = item }
                        )
                    }
                }
            }
        }
    }

    // --- SAVE TO DATABASE ---
    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            AddGoalOrDebtSheet(
                currencyCode = currencyCode,
                onSave = { name, amount, isDebt, isLent, dueDate ->
                    onSaveGoal(SavingsGoal(
                        title = name,
                        targetAmount = amount,
                        savedAmount = 0f,
                        isDebt = isDebt,
                        isLent = isLent,
                        dueDate = dueDate
                    ))
                    showSheet = false
                })
        }
    }

    // --- UPDATE IN DATABASE ---
    if (selectedItem != null) {
        ModalBottomSheet(onDismissRequest = { selectedItem = null }) {
            UpdateAmountSheet(
                item = selectedItem!!,
                currencyCode = currencyCode,
                onUpdate = { amount ->
                    val oldSavedAmount = selectedItem!!.savedAmount
                    val newSavedAmount = oldSavedAmount + amount

                    val updatedGoal = selectedItem!!.copy(savedAmount = newSavedAmount)
                    onUpdateGoal(updatedGoal)

                    // Automatically log the transaction
                    val isRecovery = updatedGoal.isLent
                    onLogTransaction(Transaction(
                        title = if (isRecovery) "Recovered from: ${updatedGoal.title}" else "Paid to: ${updatedGoal.title}",
                        amount = amount,
                        date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM, HH:mm")),
                        category = if (isRecovery) "Debt Recovery" else "Debt Repayment",
                        isIncome = isRecovery,
                        goalId = updatedGoal.id
                    ))
                    // 2. CHECK FOR GOAL REACHED NOTIFICATION
                    if (notificationsEnabled) {
                        val progressBefore = (oldSavedAmount / updatedGoal.targetAmount)
                        val progressAfter = (newSavedAmount / updatedGoal.targetAmount)

                        when {
                            // Completion Case
                            progressAfter >= 1.0f && progressBefore < 1.0f -> {
                                val (title, msg) = when {
                                    !updatedGoal.isDebt -> "Goal Achieved! 🏆" to "Congratulations! You've saved the full amount for ${updatedGoal.title}."
                                    updatedGoal.isLent -> "Loan Recovered! 💰" to "${updatedGoal.title} has fully paid you back."
                                    else -> "Debt Cleared! ✅" to "Great job! You've fully paid off your debt to ${updatedGoal.title}."
                                }
                                showNotification(context, title, msg, true)
                            }

                            // Milestone Cases (Savings Only)
                            !updatedGoal.isDebt -> {
                                val milestone = when {
                                    progressAfter >= 0.75f && progressBefore < 0.75f -> "75%"
                                    progressAfter >= 0.50f && progressBefore < 0.50f -> "50%"
                                    progressAfter >= 0.25f && progressBefore < 0.25f -> "25%"
                                    else -> null
                                }
                                milestone?.let {
                                    showNotification(
                                        context,
                                        "Savings Milestone! 🌟",
                                        "You've saved $it of your goal for ${updatedGoal.title}!",
                                        true
                                    )
                                }
                            }
                        }
                    }
                    selectedItem = null
                }
            )
        }
    }
    // --- LOGIC TO CHECK DUE DATES ---
    // This runs once when the screen is opened to warn about upcoming debts
    LaunchedEffect(goals) {
        if (notificationsEnabled) {
            goals.filter { it.isDebt && it.dueDate.isNotEmpty() && it.savedAmount < it.targetAmount }
                .forEach { debt ->
                    checkAndNotifyDueDate(context, debt)
                }
        }
    }
}
@Composable
fun SavingsDebtCard(item: SavingsGoal, currencyCode: String, onClick: () -> Unit, ) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (item.isDebt) MaterialTheme.colorScheme.outlineVariant else Color.Transparent
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(item.title, fontWeight = FontWeight.Bold)
                // Small subtle badge instead of whole card color
                val (label, color) = when {
                    !item.isDebt -> "Goal" to MaterialTheme.colorScheme.primary
                    item.isLent -> "Lent" to Color(0xFF4CAF50)
                    else -> "Owed" to Color(0xFFF44336)
                }
                Text(label, color = color, style = MaterialTheme.typography.labelSmall)
            }

            LinearProgressIndicator(
                progress = { (item.savedAmount / item.targetAmount).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                color = if (item.isDebt && !item.isLent) Color(0xFFE57373) else Color(0xFF81C784)
            )

            val statusText = if (item.isLent) "Recovered" else if (item.isDebt) "Paid" else "Saved"
            Text("$currencyCode ${formatCurrency(item.savedAmount)} $statusText of ${formatCurrency(item.targetAmount)}")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoalOrDebtSheet(currencyCode: String, onSave: (String, Float, Boolean, Boolean, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var isDebt by remember { mutableStateOf(false) }
    var isLent by remember { mutableStateOf(false) }
    var dueDate by remember { mutableStateOf("") }

    // --- DATE PICKER STATE ---
    val datePickerState = rememberDatePickerState()
    var showDatePicker by remember { mutableStateOf(false) }

    // Logic to show the Calendar Dialog
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedDate = datePickerState.selectedDateMillis?.let {
                        java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(it)
                    } ?: ""
                    dueDate = selectedDate
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(Modifier.padding(16.dp).imePadding().verticalScroll(rememberScrollState())) {
        Text("Track New Item", style = MaterialTheme.typography.titleLarge)

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Type: ${if (isDebt) "Debt/Loan" else "Savings Goal"}")
            Spacer(Modifier.weight(1f))
            Switch(checked = isDebt, onCheckedChange = { isDebt = it })
        }

        if (isDebt) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                Text(if (isLent) "Someone owes me (Lent)" else "I owe someone (Borrowed)")
                Spacer(Modifier.weight(1f))
                Checkbox(checked = isLent, onCheckedChange = { isLent = it })
            }

            // --- CLICKABLE DATE FIELD ---
            OutlinedTextField(
                value = dueDate,
                onValueChange = { }, // Read only, so we leave this empty
                label = { Text("Due Date") },
                modifier = Modifier.fillMaxWidth(),
                readOnly = true, // Prevents keyboard from popping up
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = "Select Date")
                    }
                },
                // This makes the whole text field clickable to open the calendar
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    .also { interactionSource ->
                        LaunchedEffect(interactionSource) {
                            interactionSource.interactions.collect {
                                if (it is androidx.compose.foundation.interaction.PressInteraction.Release) {
                                    showDatePicker = true
                                }
                            }
                        }
                    }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text(if (isDebt) "Person/Entity Name" else "Goal Name") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = amount, onValueChange = { amount = it },
            label = { Text("Total Amount") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            prefix = { Text("$currencyCode ") }
        )

        Button(
            onClick = { onSave(name, amount.toFloatOrNull() ?: 0f, isDebt, isLent, dueDate) },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            enabled = name.isNotEmpty() && amount.isNotEmpty()
        ) { Text("Create") }
    }
}
@Composable
fun UpdateAmountSheet(item: SavingsGoal, currencyCode: String, onUpdate: (Float) -> Unit) {
    var amountText by remember { mutableStateOf("") }
    val sheetTitle = when {
        item.isLent -> "Payment from ${item.title}" // Someone paying you back
        item.isDebt -> "Pay towards ${item.title}" // You paying someone
        else -> "Save for ${item.title}"           // Standard savings goal
    }
    val buttonLabel = when {
        item.isLent -> "Confirm Recovery"
        item.isDebt -> "Confirm Payment"
        else -> "Confirm Deposit"
    }

    Column(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .imePadding()
    ) {
        Text(
            text = sheetTitle,
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Enter Amount ($currencyCode)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            prefix = { Text("$currencyCode ") }
        )

        Button(
            onClick = {
                val amt = amountText.toFloatOrNull() ?: 0f
                if (amt > 0) onUpdate(amt)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            enabled = amountText.isNotEmpty()
        ) {
            Text(buttonLabel)
        }
    }
}

private fun checkAndNotifyDueDate(context: Context, debt: SavingsGoal) {
    try {
        val formatter = java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy")
        val dueDate = LocalDate.parse(debt.dueDate, formatter)
        val today = LocalDate.now()
        val daysUntilDue = ChronoUnit.DAYS.between(today, dueDate)

        if (daysUntilDue in 0..3) {
            val title = if (daysUntilDue == 0L) "Due Today! ⚠️" else "Due in $daysUntilDue Days"
            val message = if (debt.isLent) {
                "Time to collect ${debt.targetAmount - debt.savedAmount} from ${debt.title}."
            } else {
                "Don't forget to pay ${debt.title}. Remaining: ${debt.targetAmount - debt.savedAmount}."
            }

            showNotification(context, title, message, true)
        }
    } catch (e: Exception) { /* Handle parse error */ }
}