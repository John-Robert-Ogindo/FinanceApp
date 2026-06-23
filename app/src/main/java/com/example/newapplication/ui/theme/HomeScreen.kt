package com.example.newapplication.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newapplication.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.collections.isNotEmpty
import com.google.firebase.auth.FirebaseAuth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    userName: String, // Corrected parameter syntax
    goalsList: List<SavingsGoal>,
    allTransactions: List<Transaction>,
    budgetList: List<CategoryBudget>,
    currencyCode: String,
    auth: FirebaseAuth,
    onAutoLogTransaction: (Transaction) -> Unit,
    onNavigateToAdd: () -> Unit,
    onNavigateToSavings: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSaveGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (SavingsGoal) -> Unit,
    onUpdateGoal: (SavingsGoal) -> Unit,
    onSaveBudget: (CategoryBudget) -> Unit
) {
    val scope = rememberCoroutineScope()
    var showSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    var selectedGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showBudgetSheet by remember { mutableStateOf(false) }

    // Logic Calculations
    val currentMonthName = java.time.format.DateTimeFormatter.ofPattern("MMMM").format(java.time.LocalDate.now())
    val totalIncome = allTransactions.filter { it.isIncome }.sumOf { it.amount.toDouble() }.toFloat()
    val totalExpense = allTransactions.filter { !it.isIncome }.sumOf { it.amount.toDouble() }.toFloat()
    val currentBalance = totalIncome - totalExpense

    val actualSavingsGoals = goalsList.filter { !it.isDebt && !it.isLent }
    val totalTarget = actualSavingsGoals.sumOf { it.targetAmount.toDouble() }.toFloat()
    val totalSaved = actualSavingsGoals.sumOf { it.savedAmount.toDouble() }.toFloat()

    val activeAlerts = getActiveAlerts(allTransactions, budgetList, goalsList)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 20.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Goal")
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 0. Personalized Greeting
            item {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    val greetingName = when {
                        !userName.isNullOrBlank() -> userName
                        auth.currentUser?.displayName != null -> auth.currentUser?.displayName
                        else -> "User"
                    }

                    Text(
                        text = "Welcome, $greetingName!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 1. Alerts Section
            if (activeAlerts.isNotEmpty()) {
                item {
                    Text("Alerts", style = MaterialTheme.typography.titleSmall, color = Color.Gray)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeAlerts.forEach { alert ->
                            AlertBanner(alert)
                        }
                    }
                }
            }

            // 2. Main Balance Card
            item {
                MainBalanceCard(
                    balance = formatCurrency(currentBalance),
                    income = formatCurrency(totalIncome),
                    expense = formatCurrency(totalExpense),
                    currencyCode = currencyCode
                )
            }

            // 3. Savings Summary
            item {
                TotalGoalSummary(
                    totalTarget = totalTarget,
                    currentSaved = totalSaved,
                    currencyCode = currencyCode
                )
            }

            // 4. Monthly Budgets
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Monthly Budgets", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { showBudgetSheet = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Budgets", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (budgetList.isEmpty()) {
                            Text("No budgets set. Tap the edit icon to add one!", color = Color.Gray)
                        }
                        budgetList.forEach { budget ->
                            val currentSpent = allTransactions
                                .filter { it.category == budget.category && !it.isIncome }
                                .sumOf { it.amount.toDouble() }.toFloat()

                            BudgetProgressItem(budget.copy(currentSpending = currentSpent), currencyCode = currencyCode)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }

            // 5. Savings Goals List
            item { Text("Savings Goals", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }

            if (actualSavingsGoals.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Savings, null, modifier = Modifier.size(64.dp), tint = Color.LightGray)
                        Text("No savings goals yet.", color = Color.Gray)
                    }
                }
            } else {
                items(actualSavingsGoals) { goal ->
                    SavingsGoalItem(
                        goal = goal,
                        currencyCode = currencyCode,
                        onClick = { selectedGoal = goal }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) } // Padding for FAB
        }
    }

    // --- Bottom Sheets ---

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }, sheetState = sheetState) {
            AddGoalSheetContent(
                currencyCode = currencyCode,
                onSave = { name, amount ->
                    val target = amount.toFloatOrNull() ?: 0f
                    if (name.isNotEmpty() && target > 0) {
                        onSaveGoal(SavingsGoal(title = name, targetAmount = target, savedAmount = 0f))
                    }
                    showSheet = false
                }
            )
        }
    }

    if (selectedGoal != null) {
        ModalBottomSheet(onDismissRequest = { selectedGoal = null }, sheetState = sheetState) {
            EditGoalSheetContent(
                goal = selectedGoal!!,
                currencyCode = currencyCode,
                onDelete = {
                    onDeleteGoal(selectedGoal!!)
                    selectedGoal = null
                },
                onUpdate = { newTitle, addAmount ->
                    val extra = addAmount.toFloatOrNull() ?: 0f
                    val updatedGoal = selectedGoal!!.copy(
                        title = newTitle,
                        savedAmount = selectedGoal!!.savedAmount + extra
                    )
                    onUpdateGoal(updatedGoal)
                    if (extra > 0) {
                        val autoDate = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM, HH:mm"))
                        onAutoLogTransaction(Transaction(title = "Saved towards $newTitle", amount = extra, date = autoDate, category = "Savings"))
                    }
                    selectedGoal = null
                }
            )
        }
    }

    if (showBudgetSheet) {
        ModalBottomSheet(onDismissRequest = { showBudgetSheet = false }) {
            AddEditBudgetSheet(
                existingBudgets = budgetList,
                currencyCode = currencyCode,
                onSave = { category, limit ->
                    onSaveBudget(CategoryBudget(category = category, limit = limit))
                    showBudgetSheet = false
                }
            )
        }
    }
}

@Composable
fun getActiveAlerts(
    transactions: List<Transaction>,
    budgets: List<CategoryBudget>,
    goals: List<SavingsGoal>
): List<FinancialAlert> {
    val alerts = mutableListOf<FinancialAlert>()
    val currentMonth = java.text.SimpleDateFormat("MMM", java.util.Locale.getDefault()).format(java.util.Date())

    // 1. Check Budgets (Exceeded or Reached)
    budgets.forEach { budget ->
        val spent = transactions
            .filter { it.category == budget.category && it.date.contains(currentMonth) && !it.isIncome }
            .sumOf { it.amount.toDouble() }.toFloat()

        if (spent > budget.limit) {
            alerts.add(FinancialAlert("Budget Exceeded", "You've gone over your ${budget.category} limit!", AlertType.BUDGET_EXCEEDED))
        } else if (spent == budget.limit && spent > 0) {
            alerts.add(FinancialAlert("Budget Reached", "Perfect! You've hit your ${budget.category} limit exactly.", AlertType.GOAL_REACHED))
        }
    }

    // 2. Check Debts (Due Date logic)
    val today = java.util.Calendar.getInstance()
    goals.filter { it.isDebt && it.savedAmount < it.targetAmount }.forEach { debt ->
        // Assuming debt.dueDate is a String like "15 Jan, 2026"
        // For now, let's assume we check if the month matches and it's not fully paid
        if (debt.dueDate.contains(currentMonth)) {
            alerts.add(FinancialAlert("Debt Due Soon", "${debt.title} is due this month!", AlertType.DEBT_DUE))
        }
    }

    return alerts
}

@Composable
fun AlertBanner(alert: FinancialAlert) {
    val color = when (alert.type) {
        AlertType.BUDGET_EXCEEDED -> MaterialTheme.colorScheme.error
        AlertType.DEBT_DUE -> Color(0xFFF57C00) // Orange
        AlertType.GOAL_REACHED -> Color(0xFF4CAF50) // Green
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when(alert.type) {
                    AlertType.BUDGET_EXCEEDED -> Icons.Default.Warning
                    AlertType.DEBT_DUE -> Icons.Default.Event
                    AlertType.GOAL_REACHED -> Icons.Default.CheckCircle
                },
                contentDescription = null,
                tint = color
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(alert.title, fontWeight = FontWeight.Bold, color = color, fontSize = 14.sp)
                Text(alert.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun MainBalanceCard(balance: String, income: String, expense: String, currencyCode: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Total Balance", color = Color.White.copy(alpha = 0.7f))
            Text("$currencyCode $balance", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)

            Spacer(modifier = Modifier.height(24.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                FinanceIndicator(label = "Income", amount = income, color = Color(0xFF81C784), currencyCode = currencyCode)
                FinanceIndicator(label = "Expense", amount = expense, color = Color(0xFFE57373), currencyCode = currencyCode)
            }
        }
    }
}

@Composable
fun TotalGoalSummary(totalTarget: Float, currentSaved: Float, currencyCode: String) {
    // Calculate the percentage for the circle (0.0 to 1.0)
    val progressRatio = if (totalTarget > 0f) currentSaved / totalTarget else 0f

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Overall Goal Progress", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("$currencyCode ${formatCurrency(currentSaved)} of $currencyCode ${formatCurrency(totalTarget)}", fontWeight = FontWeight.Bold)
            }
            CircularProgressIndicator(
                progress = { progressRatio },
                modifier = Modifier.size(40.dp),
                strokeWidth = 4.dp,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun SavingsGoalItem(goal: SavingsGoal, currencyCode: String, onClick: ()-> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            . padding(vertical = 8.dp)
            // makes the whole card a button (clickable)
            .clickable{ onClick()},
//        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(goal.title, fontWeight = FontWeight.Bold)
                Text("$currencyCode ${formatCurrency(goal.targetAmount)}", color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            // progress bar
            LinearProgressIndicator(
                progress = { goal.savedAmount / goal.targetAmount },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                strokeCap = StrokeCap.Round
            )
            Text(
                "${((goal.savedAmount/goal.targetAmount)*100).toInt()}% saved",
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun BottomNavigationBar(
    currentScreen: Screen,
    onHomeClick: () -> Unit,
    onLogsClick: () -> Unit,
    onSavingsClick: () -> Unit,
    onAnalyticsClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    NavigationBar(
        containerColor = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            icon = { Icon(Icons.Default.Home, "Home") },
            label = { Text("Home") },
            selected = currentScreen == Screen.Home,
            onClick = onHomeClick
        )
        NavigationBarItem(
            icon = { Icon(Icons.AutoMirrored.Filled.List, "Transactions") },
            label = { Text("Logs") },
            selected = currentScreen == Screen.Transactions,
            onClick = onLogsClick
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.Star, "Savings") },
            label = { Text("Savings") },
            selected = currentScreen == Screen.Savings,
            onClick = onSavingsClick)
        NavigationBarItem(
            icon = { Icon(Icons.Default.Info, "Analytics") },
            label = { Text("Analytics") },
            selected = currentScreen == Screen.Analytics,
            onClick = onAnalyticsClick)
        NavigationBarItem(
            icon = { Icon(Icons.Default.Settings, "Settings") },
            label = { Text("Settings") },
            selected = currentScreen == Screen.Settings,
            onClick = onSettingsClick)
    }
}

@Composable
fun FinanceIndicator(label: String, amount: String, color: Color, currencyCode: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
        Text("$currencyCode $amount", color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
fun AddGoalSheetContent(onSave: (String, String) -> Unit, currencyCode: String) {
    var goalName by remember { mutableStateOf("") }
    var goalAmount by remember { mutableStateOf("") }

    Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
        Text("New Savings Goal", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = goalName,
            onValueChange = { goalName = it },
            label = { Text("Goal Name") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = goalAmount,
            onValueChange = { goalAmount = it },
            label = { Text("Amount ($currencyCode)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Button(
            onClick = { onSave(goalName, goalAmount) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            enabled = goalName.isNotEmpty() && goalAmount.isNotEmpty()
        ) {
            Text("Save Goal")
        }
    }
}

@Composable
fun EditGoalSheetContent(
    goal: SavingsGoal,
    currencyCode: String,
    onDelete: () -> Unit,
    onUpdate: (String, String) -> Unit
) {
    var editTitle by remember { mutableStateOf(goal.title) }
    var addAmount by remember { mutableStateOf("") }

    Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
        Text("Edit ${goal.title}", style = MaterialTheme.typography.headlineSmall)

        OutlinedTextField(
            value = editTitle,
            onValueChange = { editTitle = it },
            label = { Text("Goal Title") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = addAmount,
            onValueChange = { addAmount = it },
            label = { Text("Add to Savings ($currencyCode)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Button(
            onClick = { onUpdate(editTitle, addAmount) },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        ) {
            Text("Update Goal")
        }

        TextButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Text("Delete Goal")
        }
    }
}

@Composable
fun BudgetProgressItem(budget: CategoryBudget, currencyCode: String) {
    val actualProgress = budget.currentSpending / budget.limit
    val progressDisplay = actualProgress.coerceIn(0f, 1f)

    val isPositiveGoal = budget.category == "Savings" ||
            budget.category == "Debt Recovery" ||
            budget.category == "Salary"

    // THE IMPROVED COLOR LOGIC
    val barColor = when {
        // 1. Savings/Goals: 100% or more is ALWAYS Green
        isPositiveGoal && actualProgress >= 1f -> Color(0xFF4CAF50)

        // 2. Expenses: Over 100% is Red (Warning)
        !isPositiveGoal && actualProgress > 1f -> Color(0xFFF44336)

        // 3. Expenses: Exactly 100% is Green (Perfect Budgeting!)
        !isPositiveGoal && actualProgress == 1f -> Color(0xFF4CAF50)

        // 4. Anything else is the standard theme color
        else -> MaterialTheme.colorScheme.primary
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(budget.category, fontWeight = FontWeight.Bold)

            val statusText = when {
                actualProgress > 1f && !isPositiveGoal -> "Over Budget!"
                actualProgress >= 1f -> "Target Reached!"
                else -> "$currencyCode ${formatCurrency(budget.currentSpending)} / ${formatCurrency(budget.limit)}"
            }

            Text(
                text = statusText,
                color = if (actualProgress >= 1f) barColor else Color.Gray,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (actualProgress >= 1f) FontWeight.Bold else FontWeight.Normal
            )
        }

        Spacer(Modifier.height(4.dp))

        LinearProgressIndicator(
            progress = { progressDisplay },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
            color = barColor,
            trackColor = barColor.copy(alpha = 0.2f),
            strokeCap = StrokeCap.Round
        )
    }
}
@Composable
fun AddEditBudgetSheet(
    existingBudgets: List<CategoryBudget>,
    onSave: (String, Float) -> Unit,
    currencyCode: String
) {
    var selectedCategory by remember { mutableStateOf("Food") }
    var limitAmount by remember { mutableStateOf("") }
    val categories = listOf("Food", "Rent", "Transport", "Shopping", "Utilities", "Health", "Entertainment")

    Column(Modifier.padding(24.dp).fillMaxWidth()) {
        Text("Manage Budget", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        Text("Select Category", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = {
                        selectedCategory = cat
                        // If budget exists for this, pre-fill the amount
                        val existing = existingBudgets.find { it.category == cat }
                        limitAmount = existing?.limit?.toInt()?.toString() ?: ""
                    },
                    label = { Text(cat) }
                )
                Spacer(Modifier.width(8.dp))
            }
        }

        OutlinedTextField(
            value = limitAmount,
            onValueChange = { limitAmount = it },
            label = { Text("Monthly Limit ($currencyCode)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            prefix = { Text("$currencyCode ") }
        )

        Button(
            onClick = {
                val limit = limitAmount.toFloatOrNull() ?: 0f
                if (limit > 0) onSave(selectedCategory, limit)
            },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            enabled = limitAmount.isNotEmpty()
        ) {
            Text("Set Budget Limit")
        }
    }
}

