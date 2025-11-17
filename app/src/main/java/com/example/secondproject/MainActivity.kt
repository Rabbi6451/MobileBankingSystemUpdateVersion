package com.example.secondproject

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

data class Transaction(
    val id: String = "",
    val userId: String = "",
    val type: String = "", // "send", "add", "cashout"
    val amount: Double = 0.0,
    val date: String = "",
    val timestamp: Long = 0,
    val description: String = "",
    val transactionId: String = "",
    val recipientId: String = ""
)

data class UserAccount(
    val userId: String = "",
    val email: String = "",
    val balance: Double = 0.0,
    val accountNumber: String = "",
    val createdAt: Long = 0
)

class MainActivity : AppCompatActivity() {
    private var balance = 0.0
    private val transactions = mutableListOf<Transaction>()

    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var balanceText: TextView
    private lateinit var accountNumberText: TextView
    private lateinit var contentContainer: LinearLayout
    private lateinit var sendButton: Button
    private lateinit var addButton: Button
    private lateinit var cashoutButton: Button
    private lateinit var historyButton: Button
    private lateinit var logoutButton: Button
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // In MainActivity onCreate(), add:
        FirebaseFirestore.setLoggingEnabled(true)

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // Check if user is logged in
        if (auth.currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)
        initializeViews()
        loadUserData()
        showHomeScreen()
    }

    private fun initializeViews() {
        balanceText = findViewById(R.id.balanceText)
        accountNumberText = findViewById(R.id.accountNumberText)
        contentContainer = findViewById(R.id.contentContainer)
        sendButton = findViewById(R.id.sendButton)
        addButton = findViewById(R.id.addButton)
        cashoutButton = findViewById(R.id.cashoutButton)
        historyButton = findViewById(R.id.historyButton)
        logoutButton = findViewById(R.id.logoutButton)
        progressBar = findViewById(R.id.progressBar)

        sendButton.setOnClickListener { showSendMoneyScreen() }
        addButton.setOnClickListener { showAddMoneyScreen() }
        cashoutButton.setOnClickListener { showCashoutScreen() }
        historyButton.setOnClickListener { showHistoryScreen() }
        logoutButton.setOnClickListener { logout() }
    }

    private fun loadUserData() {
        val userId = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE

        Log.d("MainActivity", "Loading user data for: $userId")

        // Load user account data
        firestore.collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener { document ->
                Log.d("MainActivity", "Document exists: ${document.exists()}")

                if (document.exists()) {
                    val account = document.toObject(UserAccount::class.java)
                    balance = account?.balance ?: 0.0

                    Log.d("MainActivity", "Loaded balance: $balance")

                    accountNumberText.text = "Account: ${account?.accountNumber ?: "N/A"}"
                    updateBalance()
                } else {
                    Log.d("MainActivity", "Creating new account")
                    createUserAccount()
                }
                loadTransactions()
            }
            .addOnFailureListener { e ->
                progressBar.visibility = View.GONE
                Log.e("MainActivity", "Error loading account: ${e.message}", e)
                Toast.makeText(this, "Error loading account: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun createUserAccount() {
        val userId = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email ?: ""
        val accountNumber = "ACC${System.currentTimeMillis().toString().takeLast(10)}"

        val account = UserAccount(
            userId = userId,
            email = email,
            balance = 1000.0, // Initial balance
            accountNumber = accountNumber,
            createdAt = System.currentTimeMillis()
        )

        firestore.collection("users")
            .document(userId)
            .set(account)
            .addOnSuccessListener {
                balance = 1000.0
                accountNumberText.text = "Account: $accountNumber"
                updateBalance()

                // Add initial transaction
                addInitialTransaction()
            }
    }

    private fun addInitialTransaction() {
        val userId = auth.currentUser?.uid ?: return
        val transactionId = "TXN${System.currentTimeMillis()}"

        val transaction = Transaction(
            id = firestore.collection("transactions").document().id,
            userId = userId,
            type = "add",
            amount = 1000.0,
            date = getCurrentDate(),
            timestamp = System.currentTimeMillis(),
            description = "Initial Balance",
            transactionId = transactionId,
            recipientId = ""
        )

        firestore.collection("transactions")
            .document(transaction.id)
            .set(transaction)
    }

    private fun loadTransactions() {
        val userId = auth.currentUser?.uid ?: return

        firestore.collection("transactions")
            .whereEqualTo("userId", userId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { documents ->
                progressBar.visibility = View.GONE
                transactions.clear()
                for (document in documents) {
                    val transaction = document.toObject(Transaction::class.java)
                    transactions.add(transaction)
                }
            }
            .addOnFailureListener { e ->
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Error loading transactions: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateBalance() {
        balanceText.text = String.format("$%.0f", balance)
    }

    private fun updateBalanceInFirebase(newBalance: Double, onSuccess: () -> Unit) {
        val userId = auth.currentUser?.uid ?: return

        firestore.collection("users")
            .document(userId)
            .update("balance", newBalance)
            .addOnSuccessListener {
                balance = newBalance
                updateBalance()
                onSuccess()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error updating balance: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun saveTransaction(transaction: Transaction, onSuccess: () -> Unit) {
        firestore.collection("transactions")
            .document(transaction.id)
            .set(transaction)
            .addOnSuccessListener {
                transactions.add(0, transaction)
                onSuccess()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error saving transaction: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun getCurrentDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun generateTransactionId(): String {
        return "TXN${System.currentTimeMillis()}${(1000..9999).random()}"
    }

    private fun generateCashoutId(): String {
        return "CO${System.currentTimeMillis().toString().takeLast(6)}${(1000..9999).random()}"
    }

    private fun showHomeScreen() {
        contentContainer.removeAllViews()
    }

    private fun showSendMoneyScreen() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.send_money_layout, contentContainer, false)

        val recipientInput = view.findViewById<EditText>(R.id.recipientInput)
        val amountInput = view.findViewById<EditText>(R.id.amountInput)
        val sendBtn = view.findViewById<Button>(R.id.confirmSendButton)
        val backBtn = view.findViewById<Button>(R.id.backButton)

        sendBtn.setOnClickListener {
            val recipient = recipientInput.text.toString()
            val amountStr = amountInput.text.toString()

            if (recipient.isEmpty()) {
                Toast.makeText(this, "Please enter recipient account number", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (amountStr.isEmpty()) {
                Toast.makeText(this, "Please enter amount", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = try {
                amountStr.toInt().toDouble()
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "Please enter integer number only", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            if (amount <= 0) {
                Toast.makeText(this, "Amount must be greater than 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (amount > balance) {
                Toast.makeText(this, "Insufficient balance", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            progressBar.visibility = View.VISIBLE

            // Check if recipient exists
            firestore.collection("users")
                .whereEqualTo("accountNumber", recipient)
                .get()
                .addOnSuccessListener { documents ->
                    if (documents.isEmpty) {
                        progressBar.visibility = View.GONE
                        Toast.makeText(this, "Recipient account not found", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }

                    val recipientDoc = documents.documents[0]
                    val recipientId = recipientDoc.id
                    val recipientBalance = recipientDoc.getDouble("balance") ?: 0.0

                    // Update sender balance
                    val newSenderBalance = balance - amount
                    updateBalanceInFirebase(newSenderBalance) {
                        // Update recipient balance
                        firestore.collection("users")
                            .document(recipientId)
                            .update("balance", recipientBalance + amount)

                        // Save transaction for sender
                        val transactionId = generateTransactionId()
                        val transaction = Transaction(
                            id = firestore.collection("transactions").document().id,
                            userId = auth.currentUser?.uid ?: "",
                            type = "send",
                            amount = amount,
                            date = getCurrentDate(),
                            timestamp = System.currentTimeMillis(),
                            description = "Sent to $recipient",
                            transactionId = transactionId,
                            recipientId = recipientId
                        )

                        saveTransaction(transaction) {
                            // Save transaction for recipient
                            val recipientTransaction = Transaction(
                                id = firestore.collection("transactions").document().id,
                                userId = recipientId,
                                type = "add",
                                amount = amount,
                                date = getCurrentDate(),
                                timestamp = System.currentTimeMillis(),
                                description = "Received from ${accountNumberText.text}",
                                transactionId = transactionId,
                                recipientId = auth.currentUser?.uid ?: ""
                            )

                            firestore.collection("transactions")
                                .document(recipientTransaction.id)
                                .set(recipientTransaction)

                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "Successfully sent $${String.format("%.0f", amount)}", Toast.LENGTH_SHORT).show()
                            showHomeScreen()
                        }
                    }
                }
                .addOnFailureListener { e ->
                    progressBar.visibility = View.GONE
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        backBtn.setOnClickListener { showHomeScreen() }
        contentContainer.addView(view)
    }

    private fun showAddMoneyScreen() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.add_money_layout, contentContainer, false)

        val amountInput = view.findViewById<EditText>(R.id.addAmountInput)
        val addBtn = view.findViewById<Button>(R.id.confirmAddButton)
        val backBtn = view.findViewById<Button>(R.id.backButtonAdd)

        addBtn.setOnClickListener {
            val amountStr = amountInput.text.toString()

            if (amountStr.isEmpty()) {
                Toast.makeText(this, "Please enter amount", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = try {
                amountStr.toInt().toDouble()
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "Please enter integer number only", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            if (amount <= 0) {
                Toast.makeText(this, "Amount must be greater than 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            progressBar.visibility = View.VISIBLE
            val newBalance = balance + amount

            updateBalanceInFirebase(newBalance) {
                val transactionId = generateTransactionId()
                val transaction = Transaction(
                    id = firestore.collection("transactions").document().id,
                    userId = auth.currentUser?.uid ?: "",
                    type = "add",
                    amount = amount,
                    date = getCurrentDate(),
                    timestamp = System.currentTimeMillis(),
                    description = "Money Added",
                    transactionId = transactionId,
                    recipientId = ""
                )

                saveTransaction(transaction) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this, "Successfully added $${String.format("%.0f", amount)}", Toast.LENGTH_SHORT).show()
                    showHomeScreen()
                }
            }
        }

        backBtn.setOnClickListener { showHomeScreen() }
        contentContainer.addView(view)
    }

    private fun showCashoutScreen() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.cashout_layout, contentContainer, false)

        val amountInput = view.findViewById<EditText>(R.id.cashoutAmountInput)
        val availableText = view.findViewById<TextView>(R.id.availableBalanceText)
        val cashoutBtn = view.findViewById<Button>(R.id.confirmCashoutButton)
        val backBtn = view.findViewById<Button>(R.id.backButtonCashout)

        availableText.text = "Available Balance: $${String.format("%.0f", balance)}"

        cashoutBtn.setOnClickListener {
            val amountStr = amountInput.text.toString()

            if (amountStr.isEmpty()) {
                Toast.makeText(this, "Please enter amount", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = try {
                amountStr.toInt().toDouble()
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "Please enter integer number only", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            if (amount <= 0) {
                Toast.makeText(this, "Amount must be greater than 0", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (amount > balance) {
                Toast.makeText(this, "Insufficient balance", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            progressBar.visibility = View.VISIBLE
            val newBalance = balance - amount
            val cashoutId = generateCashoutId()

            updateBalanceInFirebase(newBalance) {
                val transaction = Transaction(
                    id = firestore.collection("transactions").document().id,
                    userId = auth.currentUser?.uid ?: "",
                    type = "cashout",
                    amount = amount,
                    date = getCurrentDate(),
                    timestamp = System.currentTimeMillis(),
                    description = "Cash Out",
                    transactionId = cashoutId,
                    recipientId = ""
                )

                saveTransaction(transaction) {
                    progressBar.visibility = View.GONE
                    showCashoutIdDialog(cashoutId, amount)
                    showHomeScreen()
                }
            }
        }

        backBtn.setOnClickListener { showHomeScreen() }
        contentContainer.addView(view)
    }

    private fun showCashoutIdDialog(cashoutId: String, amount: Double) {
        val dialogView = layoutInflater.inflate(R.layout.cashout_success_dialog, null)
        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        val cashoutIdText = dialogView.findViewById<TextView>(R.id.cashoutIdText)
        val amountText = dialogView.findViewById<TextView>(R.id.cashoutAmountText)
        val okButton = dialogView.findViewById<Button>(R.id.okButton)
        val copyButton = dialogView.findViewById<Button>(R.id.copyButton)

        cashoutIdText.text = cashoutId
        amountText.text = "$${String.format("%.0f", amount)}"

        okButton.setOnClickListener {
            dialog.dismiss()
        }

        copyButton.setOnClickListener {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText("Cashout ID", cashoutId)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Cashout ID copied!", Toast.LENGTH_SHORT).show()
        }

        dialog.show()
    }

    private fun showHistoryScreen() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.history_layout, contentContainer, false)

        val recyclerView = view.findViewById<RecyclerView>(R.id.transactionsRecyclerView)
        val backBtn = view.findViewById<Button>(R.id.backButtonHistory)
        val refreshBtn = view.findViewById<Button>(R.id.refreshButton)

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = TransactionAdapter(transactions)

        refreshBtn.setOnClickListener {
            loadTransactions()
            Toast.makeText(this, "Refreshing...", Toast.LENGTH_SHORT).show()
        }

        backBtn.setOnClickListener { showHomeScreen() }
        contentContainer.addView(view)
    }

    private fun logout() {
        auth.signOut()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}