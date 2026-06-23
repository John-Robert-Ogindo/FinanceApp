package com.example.newapplication.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import com.example.newapplication.*


@Composable
fun AnalyticsScreen(
    transactions: List<Transaction>,
    budgetList: List<CategoryBudget>,
    currencyCode: String
) {
    // 1. DYNAMIC DATA GROUPING (Issue 1 & 2)
    // Group transactions by "Month Year" (e.g., "Jan 2026")
    val monthlyStats = transactions.groupBy { tx ->
        // Assuming date format "04 Jan, 04:00", we split to get "Jan"
        // In a real app, you'd include the year too
        tx.date.split(" ")
            .getOrNull(1)
            ?.replace(",", "")
            ?.trim()
            ?.take(3)
            ?.replaceFirstChar { it.uppercase() } ?: "Other"
    }.mapValues { (_, txs) ->
        val inc = txs.filter { it.isIncome }.sumOf { it.amount.toDouble() }.toFloat()
        val exp = txs.filter { !it.isIncome }.sumOf { it.amount.toDouble() }.toFloat()
        inc to exp
    }

    // Define month order for sorting
    val monthOrder = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    val sortedMonthlyStats = monthlyStats.toList()
        .sortedBy { (month, _) -> monthOrder.indexOf(month) }
        .toMap()

    val expenses = transactions.filter { !it.isIncome }
    val totalExpense = expenses.sumOf { it.amount.toDouble() }.toFloat()

    val categoryTotals = expenses.groupBy { it.category }
        .mapValues { it.value.sumOf { tx -> tx.amount.toDouble() }.toFloat() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Text("Financial Reports", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        // 1. MONTHLY COMPARISON CHART (Issue 2)
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Monthly Income vs Expenses", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    MonthlyComparisonChart(sortedMonthlyStats)
                }
            }
        }

        // 2. PIE CHART
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Spending Breakdown (%)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    if (totalExpense > 0) {
                        SimplePieChart(categoryTotals, totalExpense)
                    } else {
                        Text("No expenses logged", color = Color.Gray)
                    }
                }
            }
        }

        // 3. DYNAMIC BUDGET PROGRESS (Issue 1 & 3)
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                DynamicBudgetSection(transactions, budgetList = budgetList, currencyCode = currencyCode)
            }
        }
    }
}

@Composable
fun MonthlyComparisonChart(monthlyStats: Map<String, Pair<Float, Float>>) {
    // Determine the highest value to scale the bars correctly
    val globalMax = monthlyStats.values.flatMap { listOf(it.first, it.second) }.maxOrNull() ?: 1f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // Sort months if possible, or display as they come
        monthlyStats.forEach { (month, data) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.height(180.dp), contentAlignment = Alignment.BottomCenter) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Income Bar
                        BarVertical(value = data.first, maxVal = globalMax, color = Color(0xFF81C784))
                        // Expense Bar
                        BarVertical(value = data.second, maxVal = globalMax, color = Color(0xFFE57373))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(month, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun BarVertical(value: Float, maxVal: Float, color: Color) {
    val heightFactor = (value / maxVal).coerceIn(0.05f, 1f) // Ensure tiny bars are still visible
    Box(
        modifier = Modifier
            .width(16.dp)
            .fillMaxHeight(heightFactor)
            .background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
    )
}

@Composable
fun DynamicBudgetSection(
    transactions: List<Transaction>,
    budgetList: List<CategoryBudget>,
    currencyCode: String
) {
    val currentMonth = java.time.LocalDate.now().month.name.take(3)

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text("Active Budgets", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))

        if (budgetList.isEmpty()) {
            Text("No budgets set for $currentMonth. Add some in settings!", color = Color.Gray)
        }

        budgetList.forEach { budget ->
            // 1. Calculate how much was spent ONLY for this specific budget's category
            val spent = transactions.filter {
                !it.isIncome &&
                        it.category == budget.category &&
                        it.date.contains(currentMonth, true)
            }.sumOf { it.amount.toDouble() }.toFloat()

            // 2. Use the ACTUAL limit from the budget object
            val limit = budget.limit
            val progress = if (limit > 0) (spent / limit).coerceIn(0f, 1.1f) else 0f

            // 3. UI Color Logic
            val isPositiveGoal = budget.category == "Savings" || budget.category == "Debt Recovery"
            val barColor = when {
                isPositiveGoal && progress >= 1f -> Color(0xFF4CAF50) // Green for savings reached
                !isPositiveGoal && progress >= 1f -> Color(0xFFF44336) // Red for overspending
                !isPositiveGoal && progress >= 0.8f -> Color(0xFFFF9800) // Orange for nearing limit
                else -> MaterialTheme.colorScheme.primary
            }

            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(budget.category, fontWeight = FontWeight.Medium)
                    Text("$currencyCode ${formatCurrency(spent)} / $currencyCode ${formatCurrency(limit)}")
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { progress.coerceAtMost(1f) }, // Clamp visual bar at 100%
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = barColor,
                    trackColor = barColor.copy(alpha = 0.2f)
                )

                if (progress > 1f && !isPositiveGoal) {
                    Text("Budget Exceeded by $currencyCode ${formatCurrency(spent - limit)}!",
                        color = Color(0xFFF44336), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun SimplePieChart(data: Map<String, Float>, total: Float) {
    if (total <= 0f) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("No data to display", color = Color.Gray)
        }
        return
    }
    val colors = listOf(Color(0xFF6200EE), Color(0xFF03DAC5), Color(0xFFFFB74D), Color(0xFFE57373), Color(0xFF4FC3F7))

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.size(150.dp)) {
            var startAngle = 0f
            data.values.forEachIndexed { index, value ->
                val sweepAngle = (value / total) * 360f
                drawArc(
                    color = colors[index % colors.size],
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = true
                )
                startAngle += sweepAngle
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Legend
        Column {
            data.keys.forEachIndexed { index, label ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(colors[index % colors.size]))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, fontSize = 12.sp)
                }
            }
        }
    }
}
