package com.example.newapplication.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.example.newapplication.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Context
import androidx.core.content.FileProvider
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.widget.Toast
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    allTransactions: List<Transaction>,
    settings: SettingsEntity,
    user: UserEntity?,
    auth: FirebaseAuth,
    onUpdateSettings: (SettingsEntity) -> Unit,
    onUpdateUser: (UserEntity) -> Unit,
    onDeleteAccount: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 0. About
            SyncStatusSection(auth = auth)
            SettingsHeader("About")
            SettingsItem(
                icon = Icons.Default.Info,
                title = "JR Finance",
                subtitle = "Finance Management App \nDeveloped by John Robert Ogindo \n" +
                        "Reg. no J17S/13137/2020",
                onClick = { /* Action */ }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

            // 1. Account Section
            SettingsHeader("Account")

            SettingsItem(
                icon = Icons.Default.Person,
                title = "User Profile",
                subtitle = user?.username ?: "Set up profile",
                onClick = { showProfileSheet = true }
            )
            SettingsItem(
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                title = "Logout",
                subtitle = "Securely sign out of your account",
                onClick = onLogout
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Preferences Section
            SettingsHeader("Preferences")

            SettingsToggleItem(
                icon = Icons.Default.Notifications,
                title = "Enable Notifications",
                checked = settings.notificationsEnabled,
                onCheckedChange = { isEnabled ->
                    onUpdateSettings(settings.copy(notificationsEnabled = isEnabled))
                }
            )
            SettingsToggleItem(
                icon = Icons.Default.Fingerprint,
                title = "Biometric Lock",
                checked = settings.isBiometricEnabled,
                onCheckedChange = { isEnabled ->
                    // This updates the database through your existing repository call
                    onUpdateSettings(settings.copy(isBiometricEnabled = isEnabled))
                }
            )

            SettingsToggleItem(
                icon = if (settings.isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                title = "Dark Mode",
                checked = settings.isDarkMode,
                onCheckedChange = { onUpdateSettings(settings.copy(isDarkMode = it)) }
            )

            SettingsToggleItem(
                icon = Icons.Default.TextFormat,
                title = "Large Fonts",
                checked = settings.useLargeFont,
                onCheckedChange = { onUpdateSettings(settings.copy(useLargeFont = it)) }
            )

            SettingsItem(
                icon = Icons.Default.Language,
                title = "Currency",
                subtitle = "Active: ${settings.currencyCode}",
                onClick = { showCurrencySheet = true }
            )

            Spacer(Modifier.height(16.dp))

            // --- EXPORT SECTION ---
            SettingsHeader("Export Data")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (allTransactions.isNotEmpty()) {
                            val csvData = exportTransactionsToCSV(allTransactions)
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, csvData)
                                type = "text/csv"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export CSV"))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = allTransactions.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("CSV")
                }

                Button(
                    onClick = {
                        if (allTransactions.isNotEmpty()) {
                            exportToPdf(context, allTransactions)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = allTransactions.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

            // 3. Danger Zone
            SettingsHeader("Danger Zone")
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true)
                    .copy(brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.error)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete Account")
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // --- SHEET & DIALOG LOGIC ---
    if (showProfileSheet) {
        ModalBottomSheet(onDismissRequest = { showProfileSheet = false }) {
            ProfileEditSheet(
                user = user,
                onDismiss = { showProfileSheet = false },
                onSave = { newName, newPass ->
                    val currentEmail = user?.email?:auth.currentUser?.email?: ""

                    val updatedUser = UserEntity(
                        email = currentEmail, // Use the new email entered
                        username = newName,
                        passwordHash = newPass
                    )

                    // 2. Push to local and cloud via Repository
                    onUpdateUser(updatedUser)
                    showProfileSheet = false
                }
            )
        }
    }

    if (showCurrencySheet) {
        ModalBottomSheet(onDismissRequest = { showCurrencySheet = false }) {
            val currencies = listOf("KSH", "USD", "EUR", "GBP", "JPY")
            Column(Modifier.padding(16.dp).navigationBarsPadding()) {
                Text("Select Currency", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                currencies.forEach { code ->
                    ListItem(
                        headlineContent = { Text(code) },
                        trailingContent = {
                            if (settings.currencyCode == code) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.clickable {
                            onUpdateSettings(settings.copy(currencyCode = code))
                            showCurrencySheet = false
                        }
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Account?") },
            text = { Text("This will permanently delete all data. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAccount(); showDeleteDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditSheet(
    user: UserEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit // Removed email from parameters
) {
    var name by remember { mutableStateOf(user?.username ?: "") }
    var password by remember { mutableStateOf(user?.passwordHash ?: "") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(16.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text("Account Details", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Username: ${user?.username ?: "Guest"}", fontWeight = FontWeight.Bold)
                // We keep email visible but un-editable
                Text("Login Email: ${user?.email ?: "Not set"}", style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Only allow changing the Name
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("New Username") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Person, null) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Only allow changing the Password
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("New Password") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Lock, null) },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(imageVector = image, contentDescription = null)
                }
            }
        )

        Button(
            onClick = { onSave(name, password) }, // Pass name and password
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            enabled = name.isNotEmpty()
        ) {
            Text("Update Account")
        }
    }
}

@Composable
fun SettingsHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun SettingsItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)            }
        }
    }
}

@Composable
fun SettingsToggleItem(icon: ImageVector, title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(16.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

fun exportTransactionsToCSV(transactions: List<Transaction>): String {
    val csvHeader = "Date,Title,Amount,Category,Payment Method,Notes,Type\n"
    val csvRows = transactions.joinToString("\n") { tx ->
        "${tx.date},${tx.title},${tx.amount},${tx.category},${tx.paymentMethod},${tx.notes},${if (tx.isIncome) "Income" else "Expense"}"
    }
    return csvHeader + csvRows
}

fun exportToPdf(context: Context, transactions: List<Transaction>) {
    try {
        val pdfDocument = PdfDocument()
        val paint = Paint()
        val titlePaint = Paint().apply {
            textSize = 18f
            isFakeBoldText = true
        }
        val textPaint = Paint().apply {
            textSize = 12f
        }

        var currentTransactionIndex = 0
        var pageNumber = 1

        // Loop to create multiple pages if necessary
        while (currentTransactionIndex < transactions.size) {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            // Draw Header on every page
            canvas.drawText("JR Finance - Transaction Report (Page $pageNumber)", 50f, 50f, titlePaint)

            var y = 100f
            val maxY = 800f // Margin at bottom

            // Draw rows until page is full
            while (y < maxY && currentTransactionIndex < transactions.size) {
                val tx = transactions[currentTransactionIndex]
                val type = if (tx.isIncome) "[+]" else "[-]"
                val line = "$type ${tx.date} | ${tx.title} | ${tx.amount}"

                canvas.drawText(line, 50f, y, textPaint)
                y += 25f
                currentTransactionIndex++
            }

            pdfDocument.finishPage(page)
            pageNumber++
        }

        // Save to cache directory
        val file = File(context.cacheDir, "JR_Finance_Report.pdf")
        file.outputStream().use { output ->
            pdfDocument.writeTo(output)
        }
        pdfDocument.close()

        // Generate URI using FileProvider
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider", // Must match Manifest
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Share Report via..."))

    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "Error generating PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}
@Composable
fun SyncStatusSection(auth: FirebaseAuth) {
    val isCloudActive = auth.currentUser != null

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCloudActive)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isCloudActive) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = null,
                tint = if (isCloudActive) Color(0xFF2E7D32) else Color(0xFFE65100)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = if (isCloudActive) "Cloud Sync Active" else "Offline Mode",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isCloudActive) "Your data is backed up to ${auth.currentUser?.email ?: "Anonymous Cloud"}"
                    else "Sign in to backup your data",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

