package com.example.newapplication.ui.theme

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import com.example.newapplication.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    customCategories: List<String>,
    onSaveNewCategory: (String) -> Unit,
    onBack: () -> Unit,
    onSave: (Transaction) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Food") }
    var notes by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("M-Pesa") }
    var isRecurring by remember { mutableStateOf(false) }
    var isIncome by remember { mutableStateOf(false) }

    var showCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryInput by remember { mutableStateOf("") }

    val paymentMethods = listOf("Cash", "M-Pesa", "Bank", "Card")
    val builtInExpenses = listOf("Food", "Rent", "Transport", "Shopping", "Utilities", "Health", "Education")
    // Merge built-in with custom (removing duplicates just in case)
    val expenseCategories = (builtInExpenses + customCategories).distinct()
//    val expenseCategories = listOf("Food", "Rent", "Transport", "Shopping", "Utilities", "Health", "Education")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Transaction", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Amount Input
            OutlinedTextField(
                value = amount,
                onValueChange = { if (it.all { char -> char.isDigit() || char == '.' }) amount = it },
                label = { Text("Amount") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = LocalTextStyle.current.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                prefix = { Text("Ksh ") },
                singleLine = true
            )

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Description") },
                placeholder = { Text("e.g. Lunch") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // Expense Categories
            Text("Expense Categories", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                expenseCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat && !isIncome,
                        onClick = {
                            selectedCategory = cat
                            isIncome = false
                        },
                        label = { Text(cat) }
//                        leadingIcon = if (selectedCategory == cat && !isIncome) {
//                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
//                        } else null
                    )
                }
                AssistChip(
                    onClick = { showCategoryDialog = true },
                    label = { Text("Custom +") },
                    colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = MaterialTheme.colorScheme.primary)
                )
            }

            // --- POPUP DIALOG TO ENTER CUSTOM CATEGORY ---
            if (showCategoryDialog) {
                AlertDialog(
                    onDismissRequest = { showCategoryDialog = false },
                    title = { Text("New Category") },
                    text = {
                        OutlinedTextField(
                            value = newCategoryInput,
                            onValueChange = { newCategoryInput = it },
                            label = { Text("Category Name") },
                            singleLine = true
                        )
                    },
                    confirmButton = {
                        Button(onClick = {
                            if (newCategoryInput.isNotBlank()) {
                                onSaveNewCategory(newCategoryInput)
                                selectedCategory = newCategoryInput // Auto-select it
                                isIncome = false
                                newCategoryInput = ""
                                showCategoryDialog = false
                            }
                        }) { Text("Add") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCategoryDialog = false }) { Text("Cancel") }
                    }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Income Categories
            Text("Income Sources", style = MaterialTheme.typography.labelLarge, color = Color(0xFF2E7D32))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Salary", "Business", "Gift").forEach { incomeCat ->
                    FilterChip(
                        selected = selectedCategory == incomeCat && isIncome,
                        onClick = {
                            selectedCategory = incomeCat
                            isIncome = true
                        },
                        label = { Text(incomeCat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFE8F5E9),
                            selectedLabelColor = Color(0xFF2E7D32)
                        )
                    )
                }
            }

            // Payment Method
            Text("Payment Method", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                paymentMethods.forEach { method ->
                    InputChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(method) }
                    )
                }
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (Optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            // Recurring Switch
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Recurring Transaction", fontWeight = FontWeight.Medium)
                    }
                    Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                }
            }

            Spacer(Modifier.weight(1f))

            // Save Button
            Button(
                onClick = {
                    val finalAmount = amount.toFloatOrNull() ?: 0f
                    if (finalAmount > 0) {
                        onSave(
                            Transaction(
                                // id is generated automatically by UUID in the data class
                                title = title.ifBlank { selectedCategory },
                                amount = finalAmount,
                                date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")),                                category = selectedCategory,
                                notes = notes,
                                paymentMethod = paymentMethod,
                                isRecurring = isRecurring,
                                isIncome = isIncome
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = amount.isNotBlank()
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save Transaction", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}