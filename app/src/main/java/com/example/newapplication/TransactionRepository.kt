package com.example.newapplication

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.coroutineScope

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val savingsDao: SavingsDao,
    private val budgetDao: BudgetDao,
    private val settingsDao: SettingsDao,
    private val categoryDao: CategoryDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val userId: String? get() = auth.currentUser?.uid

    // --- READ FLOWS (ROOM AS SINGLE SOURCE OF TRUTH) ---

    // Using explicit types in lambda { entities: List<T> -> ... } fixes the "Cannot infer type" error
    val allTransactions: Flow<List<Transaction>> = transactionDao.getAllTransactions()
        .map { entities: List<TransactionEntity> ->
            entities.map { it.toUIModel() }
        }

    val allGoals: Flow<List<SavingsGoal>> = savingsDao.getAllGoals()
        .map { entities: List<SavingsGoalEntity> ->
            entities.map { it.toUIModel() }
        }

    val allBudgets: Flow<List<CategoryBudget>> = budgetDao.getAllBudgets()
        .map { entities: List<CategoryBudgetEntity> ->
            entities.map { it.toUIModel() }
        }

    val user: Flow<UserEntity?> = settingsDao.getUser()

    val allSettings: Flow<SettingsEntity> = settingsDao.getSettings()
        .map { entity: SettingsEntity? ->
            entity ?: SettingsEntity()
        }

    val customCategories: Flow<List<String>> = categoryDao.getAllCategoryNames()

    suspend fun saveCustomCategory(name: String) {
        // Ensure you have a CategoryEntity class defined elsewhere
        categoryDao.insert(CategoryEntity(name))
    }

    // --- SAVE / UPDATE FUNCTIONS (FIREBASE SYNC) ---
    suspend fun insertTransaction(tx: Transaction) {
        // Save locally
        transactionDao.insertTransaction(tx.toEntity())
        // push to cloud
        pushTransactionToCloud(tx)

    }

    suspend fun insertGoal(goal: SavingsGoal) {
        // 1. Save locally
        savingsDao.insertGoal(goal.toEntity())
        // 2. Push to cloud
        pushGoalToCloud(goal)
    }

    suspend fun insertBudget(budget: CategoryBudget) {
        // 1. Save locally
        budgetDao.upsertBudget(budget.toEntity())
        // 2. Push to cloud
        pushBudgetToCloud(budget)
    }

    suspend fun upsertBudget(budget: CategoryBudget) = insertBudget(budget)

    suspend fun updateUser(user: UserEntity, newPass: String? = null) {
        // 1. Update Room Database
        settingsDao.insertUser(user)

        userId?.let { uid ->
            // 2. Update Firestore (Profile Data)
            firestore.collection("users").document(uid).set(user, SetOptions.merge())

            // 3. Update Firebase Auth (Login Credentials)
            val firebaseUser = auth.currentUser

            // Update Display Name
            val profileUpdates = com.google.firebase.auth.userProfileChangeRequest {
                displayName = user.username
            }
            firebaseUser?.updateProfile(profileUpdates)?.await()

            // Update Password if a new one was provided
            if (!newPass.isNullOrBlank()) {
                firebaseUser?.updatePassword(newPass)?.await()
            }
        }
    }

    suspend fun updateCredentials(newName: String, newPass: String) {
        val user = auth.currentUser

        // Update Username in Firebase Profile
        val profileUpdates = com.google.firebase.auth.userProfileChangeRequest {
            displayName = newName
        }
        user?.updateProfile(profileUpdates)?.await()

        // Update Password in Firebase Auth
        if (newPass.isNotEmpty()) {
            user?.updatePassword(newPass)?.await()
        }
    }

    suspend fun updateSettings(settings: SettingsEntity) {
        val singletonSettings = settings.copy(id = 0)
        settingsDao.upsertSettings(singletonSettings)
        userId?.let { uid ->
            firestore.collection("users").document(uid)
                .collection("app_settings").document("main")
                .set(singletonSettings, SetOptions.merge())
        }
    }

    // --- DELETE FUNCTIONS ---

    suspend fun deleteTransaction(tx: Transaction) {
        val entity = tx.toEntity()
        transactionDao.deleteTransaction(entity)
        userId?.let { uid ->
            firestore.collection("users").document(uid)
                .collection("transactions").document(entity.id).delete()
        }
    }

    suspend fun deleteGoalAndRevertTransactions(goal: SavingsGoal) {
        val uid = auth.currentUser?.uid ?: return

        // 1. Delete all transactions linked to this goal in Firebase
        val txQuery = firestore.collection("users").document(uid)
            .collection("transactions")
            .whereEqualTo("goalId", goal.id) // Only find logs for THIS goal
            .get()
            .await()

        txQuery.documents.forEach { doc ->
            doc.reference.delete().await()
        }

        // 2. Delete the transactions in Local Room
        transactionDao.deleteTransactionsByGoalId(goal.id)

        // 3. Delete the Goal in Firebase
        firestore.collection("users").document(uid)
            .collection("goals").document(goal.id)
            .delete()
            .await()

        // 4. Delete the Goal in Local Room
        savingsDao.deleteGoal(goal.toEntity())
    }

    suspend fun deleteGoal(goal: SavingsGoal) {
        val entity = goal.toEntity()
        savingsDao.deleteGoal(entity)
        userId?.let { uid ->
            firestore.collection("users").document(uid)
                .collection("goals").document(entity.id).delete()
        }
    }

    // FIREBASE PUSH FUNCTIONS
    // --- CLOUD SYNC FUNCTIONS ---
    suspend fun syncFromCloud() = coroutineScope {
        val uid = userId ?: return@coroutineScope
        try {
            // 1. Sync Transactions (MANUAL MAPPING FIX)
            val txSnapshot = firestore.collection("users").document(uid)
                .collection("transactions").get().await()
            txSnapshot.documents.forEach { doc ->
                val tx = Transaction(
                    id = doc.id,
                    title = doc.getString("title") ?: "",
                    amount = doc.getDouble("amount")?.toFloat() ?: 0f,
                    date = doc.getString("date") ?: "",
                    category = doc.getString("category") ?: "",
                    notes = doc.getString("notes") ?: "",
                    paymentMethod = doc.getString("paymentMethod") ?: "",
                    isRecurring = doc.getBoolean("isRecurring") ?: doc.getBoolean("recurring") ?: false,
                    isIncome = doc.getBoolean("isIncome") ?: doc.getBoolean("income") ?: false,
                    goalId = doc.getString("goalId")
                )
                transactionDao.insertTransaction(tx.toEntity())
            }

            // 2. Sync Goals (Manual mapping is safer here too)
            val goalSnapshot = firestore.collection("users").document(uid)
                .collection("goals").get().await()
            goalSnapshot.documents.forEach { doc ->
                val goal = SavingsGoal(
                    id = doc.id,
                    title = doc.getString("title") ?: "",
                    targetAmount = doc.getDouble("targetAmount")?.toFloat() ?: 0f,
                    savedAmount = doc.getDouble("savedAmount")?.toFloat() ?: 0f,
                    isDebt = doc.getBoolean("isDebt") ?: doc.getBoolean("debt") ?: false,
                    isLent = doc.getBoolean("isLent") ?: doc.getBoolean("lent") ?: false,
                    dueDate = doc.getString("dueDate") ?: ""
                )
                savingsDao.insertGoal(goal.toEntity())
            }

            // 3. Sync Budgets
            val budgetSnapshot = firestore.collection("users").document(uid)
                .collection("budgets").get().await()
            budgetSnapshot.documents.forEach { doc ->
                val budget = CategoryBudget(
                    id = doc.id,
                    category = doc.getString("category") ?: "",
                    limit = doc.getDouble("limit")?.toFloat() ?: 0f,
                    currentSpending = doc.getDouble("currentSpending")?.toFloat() ?: 0f
                )
                budgetDao.upsertBudget(budget.toEntity())
            }

            // 1. Push a new category to Firebase
            suspend fun saveCustomCategory(name: String) {
                // Save locally
                categoryDao.insert(CategoryEntity(name))

                // Push to cloud
                val uid = userId ?: return
                try {
                    firestore.collection("users").document(uid)
                        .collection("custom_categories").document(name)
                        .set(mapOf("name" to name)) // Simple map for storage
                        .await()
                } catch (e: Exception) { e.printStackTrace() }
            }

            // Sync Custom Categories
            val categorySnapshot = firestore.collection("users").document(uid)
                .collection("custom_categories").get().await()

            categorySnapshot.documents.forEach { doc ->
                val catName = doc.getString("name") ?: ""
                if (catName.isNotEmpty()) {
                    categoryDao.insert(CategoryEntity(catName))
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 1. To sync a Single Transaction
    private suspend fun pushTransactionToCloud(tx: Transaction) {
        val uid = auth.currentUser?.uid ?: return
        try {
            firestore.collection("users").document(uid)
                .collection("transactions").document(tx.id)
                .set(tx, SetOptions.merge())
                .await()
        } catch (e: Exception) { e.printStackTrace() }
    }

    // 2. To sync a Single Savings Goal
    private suspend fun pushGoalToCloud(goal: SavingsGoal) {
        val uid = auth.currentUser?.uid ?: return
        try {
            firestore.collection("users").document(uid)
                .collection("goals").document(goal.id)
                .set(goal, SetOptions.merge())
                .await()
        } catch (e: Exception) { e.printStackTrace() }
    }

    // 3. To sync a Single Budget
    private suspend fun pushBudgetToCloud(budget: CategoryBudget) {
        val uid = auth.currentUser?.uid ?: return
        try {
            firestore.collection("users").document(uid)
                .collection("budgets").document(budget.id) // budget.id is now a String UUID
                .set(budget, SetOptions.merge())
                .await()
        } catch (e: Exception) { e.printStackTrace() }
    }

    // --- SYSTEM FUNCTIONS ---

    suspend fun wipeAllData() {
        transactionDao.clearAllTransactions()
        savingsDao.clearAllGoals()
        budgetDao.clearAllBudgets()
        settingsDao.deleteUser()
    }
    suspend fun deleteAccount() {
        val uid = userId ?: return
        try {
            val userRef = firestore.collection("users").document(uid)
            // 1. Wipe sub-collections in Cloud
            val collections = listOf("transactions", "goals", "budgets", "app_settings")
            collections.forEach { coll ->
                val docs = userRef.collection(coll).get().await()
                for (doc in docs) {
                    doc.reference.delete().await()
                }
            }
            // 2. Delete Firestore Main Document
            firestore.collection("users").document(uid).delete().await()
            // 3. Clear Local Database
            wipeAllData()
            // 4. Delete the login credentials
            auth.currentUser?.delete()?.await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

}