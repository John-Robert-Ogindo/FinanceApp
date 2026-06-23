package com.example.newapplication.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newapplication.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    transactions: List<Transaction>,
    currencyCode: String,
    onNavigateToAdd: () -> Unit
) {
    // --- STATE ---
    var searchQuery by remember { mutableStateOf("") }
    var selectedTabIndex by remember { mutableStateOf(0) }
    var viewingTx by remember { mutableStateOf<Transaction?>(null) }

    // Advanced Filter States
    var showFilterSheet by remember { mutableStateOf(false) }
    var minAmount by remember { mutableStateOf(0f) }
    var maxAmount by remember { mutableStateOf(500000f) } // Default high ceiling
    var selectedMethod by remember { mutableStateOf("All") }

    val tabs = listOf("All", "Income", "Expense")

    // --- ENHANCED FILTER LOGIC ---
    val filteredTransactions = transactions.filter { tx ->
        val matchesSearch = tx.title.contains(searchQuery, ignoreCase = true) ||
                tx.category.contains(searchQuery, ignoreCase = true)

        val matchesTab = when (selectedTabIndex) {
            1 -> tx.isIncome
            2 -> !tx.isIncome
            else -> true
        }

        val matchesAmount = if (maxAmount >= 500000f) {
            tx.amount >= minAmount
        } else {
            tx.amount in minAmount..maxAmount
        }
        val matchesMethod = if (selectedMethod == "All") true else tx.paymentMethod == selectedMethod

        matchesSearch && matchesTab && matchesAmount && matchesMethod
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onNavigateToAdd) { Icon(Icons.Default.Add, null) }
        }
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {

            // 1. SEARCH BAR WITH FILTER BUTTON
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Search...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(Modifier.width(8.dp))

                // --- THE FILTER TRIGGER ---
                IconButton(
                    onClick = { showFilterSheet = true },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (selectedMethod != "All" || minAmount > 0)
                            MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    )
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = "Filter")
                }
            }

            // 2. TABS
            PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(title) }
                    )
                }
            }

            // 3. THE LIST
            if (filteredTransactions.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("No matches found.")
                }
            } else {
                LazyColumn {
                    items(filteredTransactions) { tx ->
                        ListItem(
                            modifier = Modifier.clickable { viewingTx = tx },
                            headlineContent = { Text(tx.title) },
                            supportingContent = { Text("${tx.category} • ${tx.date}") },
                            trailingContent = {
                                Text(
                                    text = if (tx.isIncome) "+ $currencyCode ${formatCurrency(tx.amount)}" else "- $currencyCode ${formatCurrency(tx.amount)}",
                                    color = if (tx.isIncome) Color(0xFF4CAF50) else Color(0xFFF44336),
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = tx.icon,
                                    contentDescription = null,
                                    tint = if (tx.isIncome) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    // --- ADVANCED FILTER BOTTOM SHEET ---
    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(Modifier.padding(24.dp).fillMaxWidth().padding(bottom = 32.dp)) {
                Text("Filter Transactions", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(24.dp))

                // Amount Range
                val displayMax = if (maxAmount >= 500000f) "500,000+" else formatCurrency(maxAmount.toInt().toFloat())
                Text("Amount: $currencyCode ${formatCurrency(minAmount.toInt().toFloat())} — $displayMax",
                    style = MaterialTheme.typography.labelLarge)
                RangeSlider(
                    value = minAmount..maxAmount,
                    onValueChange = { range ->
                        minAmount = range.start
                        maxAmount = range.endInclusive
                    },
                    valueRange = 0f..500000f, // The slider UI still goes to 500k
                    steps = 10
                )

                Spacer(Modifier.height(16.dp))

                // Payment Method
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                val methods = listOf("All", "M-Pesa", "Cash", "Bank", "Card")
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    methods.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method) }
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = {
                        minAmount = 0f
                        maxAmount = 500000f
                        selectedMethod = "All"
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reset Filters")
                }
            }
        }
    }

    // Detail sheet
    if (viewingTx != null) {
        ModalBottomSheet(onDismissRequest = { viewingTx = null }) {
            Column(Modifier.padding(24.dp).fillMaxWidth().padding(bottom = 32.dp)) {
                Text(viewingTx!!.title, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "$currencyCode ${formatCurrency(viewingTx!!.amount)}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = if (viewingTx!!.isIncome) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary
                )
                HorizontalDivider(Modifier.padding(vertical = 16.dp))

                DetailRow(Icons.Default.Category, "Category", viewingTx!!.category)
                DetailRow(Icons.Default.Payments, "Method", viewingTx!!.paymentMethod)
                DetailRow(Icons.AutoMirrored.Filled.Notes, "Notes", viewingTx!!.notes.ifEmpty { "No notes added" })
                if (viewingTx!!.isRecurring) {
                    DetailRow(Icons.Default.Refresh, "Repeat", "Monthly")
                }
            }
        }
    }
}

@Composable
fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = Color.Gray)
            Text(text = value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
    }
}