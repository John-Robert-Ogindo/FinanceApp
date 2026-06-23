package com.example.newapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.example.newapplication.ui.theme.*
import kotlinx.coroutines.launch
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.room.Room
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.firebase.auth.FirebaseAuth
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat


class MainActivity : FragmentActivity () {

    // 1. Initialize Database & Firebase
    private val db by lazy {
        Room.databaseBuilder(applicationContext, AppDatabase::class.java, "jr_finance_db")
            .fallbackToDestructiveMigration()
            .build()
    }
    private val firestore by lazy { Firebase.firestore }
    private val auth by lazy { Firebase.auth }

    private val repository by lazy {
        TransactionRepository(
            transactionDao = db.transactionDao(),
            savingsDao = db.savingsDao(),
            budgetDao = db.budgetDao(),
            settingsDao = db.settingsDao(),
            categoryDao = db.categoryDao(),
            firestore = firestore,
            auth = auth
        )
    }
    private val isBiometricallyAuthenticated = mutableStateOf(false)
    // 2. Permission Launcher (Must be initialized at class level)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            // Optional: Show a message that notifications are disabled
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 3. Handle Splash Screen
        installSplashScreen()
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        checkNotificationPermission()
        enableEdgeToEdge()

        setContent {
            val settings by repository.allSettings.collectAsState(initial = SettingsEntity())
            val user by repository.user.collectAsState(initial = null)
            val authState by remember {mutableStateOf(auth)}

            val biometricDone by isBiometricallyAuthenticated

            NewApplicationTheme(darkTheme = settings.isDarkMode, dynamicColor = false) {
                val customTypography = MaterialTheme.typography.copy(
                    bodyLarge = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = if (settings.useLargeFont) 20.sp else 16.sp
                    )
                )
                Surface(color = MaterialTheme.colorScheme.background) {
                    MaterialTheme(typography = customTypography) {
                        AppNavigationGate(
                            repository,
                            settings,
                            auth,
                            user,
                            isBiometricDone = biometricDone,
                            onTriggerBiometric = { showBiometricPrompt()}
                        )
                    }
                }
            }
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "JR Finance Alerts"
            val descriptionText = "Notifications for budgets and goals"
            val importance = android.app.NotificationManager.IMPORTANCE_HIGH
            val channel = android.app.NotificationChannel("FINANCE_ALERTS", name, importance).apply {
                description = descriptionText
            }
            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    private fun showBiometricPrompt() {
        val executor = androidx.core.content.ContextCompat.getMainExecutor(this)
        val biometricPrompt = androidx.biometric.BiometricPrompt(this, executor,
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    isBiometricallyAuthenticated.value = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    // Handle error (e.g., user canceled)
                }
            })

        val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle("Biometric Login")
            .setSubtitle("Log in using your fingerprint")
            .setNegativeButtonText("Cancel")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}

// --- APP NAVIGATION GATE ---
@Composable
fun AppNavigationGate(
    repository: TransactionRepository,
    settings: SettingsEntity?,
    auth: FirebaseAuth,
    user: UserEntity?,
    isBiometricDone: Boolean, // Pass the state from MainActivity
    onTriggerBiometric: () -> Unit // Callback to trigger the prompt
//    authState: FirebaseAuth
) {
    // 1. Branding State
    var showWelcome by remember { mutableStateOf(true) }

    // 2. Logic to dismiss Welcome Screen
    LaunchedEffect(Unit) {
        // Give the user 2 seconds to see the "JR Finance App" logo
        kotlinx.coroutines.delay(2000)
        showWelcome = false
    }

    if (showWelcome || settings == null) {
        WelcomeScreen()
    }else{
        val currentUser = auth.currentUser
        // Determine the name to show: Room first, then Firebase, then "User"
        val displayName = remember(user, currentUser) {
            user?.username ?: currentUser?.displayName ?: "User"
        }
        // Check if the user has a profile in Room
        var isLoggedIn by remember { mutableStateOf(currentUser != null) }

        // Logic: If user profile exists in Room, we consider them "logged in"
        // to the UI experience.
        LaunchedEffect(user) {
            // sync firebase
            if (auth.currentUser != null) {
                isLoggedIn = true
                repository.syncFromCloud()
            } else {
                isLoggedIn = false
            }
        }

        if (!isLoggedIn) {
            AuthScreen(
                auth = auth, // Your FirebaseAuth instance
                repository = repository, // Your TransactionRepository instance
                onLoginSuccess = { isLoggedIn = true }
            )
        } else {
            // If logged in but biometric hasn't happened yet, show a lock or prompt
            val needsBiometric = settings.isBiometricEnabled && !isBiometricDone
            if (needsBiometric) {
                LaunchedEffect(Unit) { onTriggerBiometric() }

                // Optional: Show a "Locked" screen while waiting for fingerprint
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        Text("App Locked", style = MaterialTheme.typography.headlineMedium)
                        Button(onClick = { onTriggerBiometric() }) {
                            Text("Unlock with Fingerprint")
                        }
                    }
                }
            } else {
                MainAppContainer(
                    repository = repository,
                    settings = settings,
                    user = user,
                    userName = displayName,
                    auth = auth,
                    onLogout = { isLoggedIn = false }
                )
            }
        }
    }
}


// --- MAIN CONTAINER ---
@Composable
fun MainAppContainer(
    repository: TransactionRepository,
    settings: SettingsEntity,
    user: UserEntity?,
    userName: String,
    auth: FirebaseAuth,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var currentScreen by remember { mutableStateOf(Screen.Home) }

    val allTransactions by repository.allTransactions.collectAsState(initial = null)
    val goalsList by repository.allGoals.collectAsState(initial = null)
    val budgetList by repository.allBudgets.collectAsState(initial = null)

    val scope = rememberCoroutineScope()

    if (allTransactions == null || goalsList == null || budgetList == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        val transactions = allTransactions!!
        val goals = goalsList!!
        val budgets = budgetList!!

        // Handle Recurring Transactions Logic
        LaunchedEffect(allTransactions) {
            val today = java.time.LocalDateTime.now()
            val currentMonth = today.format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy"))
            val recurringTemplates = allTransactions!!.filter { it.isRecurring }

            recurringTemplates.forEach { template ->
                val alreadyLoggedThisMonth = allTransactions!!.any {
                    it.title == template.title && it.date.contains(currentMonth)
                }

                if (!alreadyLoggedThisMonth) {
                    val newRecurringTx = template.copy(
                        id = java.util.UUID.randomUUID().toString(),
                        date = today.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")),
                        isRecurring = false
                    )
                    repository.insertTransaction(newRecurringTx)
                }
            }
        }

        Scaffold(
            bottomBar = {
                if (currentScreen != Screen.AddTransaction) {
                    BottomNavigationBar(
                        currentScreen = currentScreen,
                        onHomeClick = { currentScreen = Screen.Home },
                        onLogsClick = { currentScreen = Screen.Transactions },
                        onSavingsClick = { currentScreen = Screen.Savings },
                        onAnalyticsClick = { currentScreen = Screen.Analytics },
                        onSettingsClick = { currentScreen = Screen.Settings }
                    )
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues)) {
                when (currentScreen) {
                    Screen.Home -> HomeScreen(
                        userName = userName,
                        goalsList = goals,
                        allTransactions = transactions,
                        budgetList = budgets,
                        currencyCode = settings.currencyCode,
                        auth = auth,
                        onAutoLogTransaction = { tx -> scope.launch { repository.insertTransaction(tx) } },
                        onSaveGoal = { goal -> scope.launch { repository.insertGoal(goal) } },
                        onDeleteGoal = { goal -> scope.launch { repository.deleteGoal(goal) } },
                        onUpdateGoal = { goal -> scope.launch { repository.insertGoal(goal) } },
                        onSaveBudget = { budget -> scope.launch { repository.upsertBudget(budget) } },
                        onNavigateToAdd = { currentScreen = Screen.AddTransaction },
                        onNavigateToSavings = { currentScreen = Screen.Savings },
                        onNavigateToAnalytics = { currentScreen = Screen.Analytics },
                        onNavigateToSettings = { currentScreen = Screen.Settings }
                    )

                    Screen.Transactions -> TransactionsScreen(
                        transactions = allTransactions!!,
                        currencyCode = settings.currencyCode,
                        onNavigateToAdd = { currentScreen = Screen.AddTransaction }
                    )

                    Screen.AddTransaction -> {
                        // 1. Collect the custom categories from the repository
                        val userCats by repository.customCategories.collectAsState(initial = emptyList())

                        AddTransactionScreen(
                            customCategories = userCats,
                            onSaveNewCategory = { name ->
                                scope.launch { repository.saveCustomCategory(name) }
                            },
                            onBack = { currentScreen = Screen.Transactions },
                            onSave = { newTransaction -> // Renamed to match your internal logic
                                // 2. Capture local, non-nullable copies for the calculation
                                val currentTransactions = allTransactions ?: emptyList()
                                val currentBudgets = budgetList ?: emptyList()

                                scope.launch {
                                    // 3. Calculate budget status using the local reference
                                    val existingSpent = currentTransactions
                                        .filter { it.category == newTransaction.category && !it.isIncome }
                                        .sumOf { it.amount.toDouble() }
                                        .toFloat()

                                    val totalWithNew = existingSpent + newTransaction.amount

                                    // 4. Save the transaction to the database
                                    repository.insertTransaction(newTransaction)

                                    // 5. Restore your Notification Logic
                                    if (!newTransaction.isIncome) {
                                        val budget = currentBudgets.find { it.category == newTransaction.category }
                                        if (budget != null) {
                                            if (totalWithNew >= budget.limit) {
                                                showNotification(
                                                    context = context,
                                                    title = "Budget Exceeded! ⚠️",
                                                    message = "Spent: ${settings.currencyCode} ${totalWithNew}. Limit: ${budget.limit}",
                                                    enabled = settings.notificationsEnabled
                                                )
                                            }
                                        }
                                    }
                                }
                                // Navigate back after launching the save process
                                currentScreen = Screen.Transactions
                            }
                        )
                    }

                    Screen.Savings -> SavingsDebtsScreen(
                        goals = goalsList!!,
                        currencyCode = settings.currencyCode,
                        notificationsEnabled = settings.notificationsEnabled,
                        onLogTransaction = { tx -> scope.launch { repository.insertTransaction(tx) } },
                        onSaveGoal = { goal -> scope.launch { repository.insertGoal(goal) } },
                        onDeleteGoal = { goal ->
                                            scope.launch {
                                                repository.deleteGoalAndRevertTransactions(goal)
                                            }
                                       },
                        onUpdateGoal = { goal -> scope.launch { repository.insertGoal(goal) } }
                    )

                    Screen.Analytics -> AnalyticsScreen(
                        transactions = transactions,
                        budgetList = budgets,
                        currencyCode = settings.currencyCode
                    )

                    Screen.Settings -> SettingsScreen(
                        allTransactions = allTransactions!!,
                        settings = settings,
                        user = user,
                        auth = auth,
                        onUpdateSettings = { newSettings -> scope.launch { repository.updateSettings(newSettings) } },
                        onUpdateUser = { newUser -> scope.launch { repository.updateUser(newUser) } },
                        onDeleteAccount = {
                            scope.launch {
                                repository.deleteAccount()
                                auth.currentUser?.delete()?.addOnCompleteListener { task ->
                                    if (task.isSuccessful) {
                                        onLogout() // Move back to AuthScreen
                                    }
                                }
                            }
                        },
                        onLogout = {
                            scope.launch {
                                // 1. Sign out of Firebase using the class-level 'auth' variable
                                repository.wipeAllData()
                                auth.signOut()
                                // 2. Call the callback passed into MainAppContainer
                                onLogout()
                            }
                        }
                    )
                }
            }
        }
    }
}
