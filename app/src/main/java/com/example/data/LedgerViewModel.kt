package com.example.data

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("ledger_prefs", Context.MODE_PRIVATE)

    companion object {
        const val INITIAL_CASH = 142680.0
        const val PAST_RECEIVED_SETUP = 216750.0
        const val PAST_GAVE_SETUP = 32775.0
        const val SECURITY_PIN = "0852"
    }

    var initialCashSetting: Double
        get() = prefs.getFloat("initial_cash", 142680.0f).toDouble()
        set(value) {
            prefs.edit().putFloat("initial_cash", value.toFloat()).apply()
        }

    var pastReceivedSetupSetting: Double
        get() = prefs.getFloat("past_received_setup", 216750.0f).toDouble()
        set(value) {
            prefs.edit().putFloat("past_received_setup", value.toFloat()).apply()
        }

    var pastGaveSetupSetting: Double
        get() = prefs.getFloat("past_gave_setup", 32775.0f).toDouble()
        set(value) {
            prefs.edit().putFloat("past_gave_setup", value.toFloat()).apply()
        }

    var securityPinSetting: String
        get() = prefs.getString("security_pin", "0852") ?: "0852"
        set(value) {
            prefs.edit().putString("security_pin", value).apply()
        }

    private val _people = MutableStateFlow<List<Person>>(emptyList())
    val people: StateFlow<List<Person>> = _people.asStateFlow()

    private val _transactions = MutableStateFlow<List<Transaction>>(emptyList())
    val transactions: StateFlow<List<Transaction>> = _transactions.asStateFlow()

    private val _expenses = MutableStateFlow<List<PersonalExpense>>(emptyList())
    val expenses: StateFlow<List<PersonalExpense>> = _expenses.asStateFlow()

    // Loading State
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Error State
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // Status Message for user tracking
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        syncAll()
    }

    fun syncAll() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val peopleResponse = PocketBaseClient.service.getPeople()
                val trxResponse = PocketBaseClient.service.getTransactions()
                val expensesResponse = PocketBaseClient.service.getPersonalExpenses()

                if (peopleResponse.isSuccessful && peopleResponse.body() != null) {
                    _people.value = peopleResponse.body()!!.items
                } else {
                    _errorMessage.value = "Failed to load people ledger: ${peopleResponse.message()}"
                }

                if (trxResponse.isSuccessful && trxResponse.body() != null) {
                    _transactions.value = trxResponse.body()!!.items
                } else {
                    _errorMessage.value = "Failed to load transactions history: ${trxResponse.message()}"
                }

                if (expensesResponse.isSuccessful && expensesResponse.body() != null) {
                    _expenses.value = expensesResponse.body()!!.items
                } else {
                    _errorMessage.value = "Failed to load expenses log: ${expensesResponse.message()}"
                }

            } catch (e: Exception) {
                Log.e("LedgerViewModel", "Error fetching from network", e)
                _errorMessage.value = "Network error: ${e.localizedMessage ?: "Could not connect to database"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    // Helper functions for Month and Year matches
    fun isCurrentMonth(createdString: String?): Boolean {
        if (createdString == null) return false
        val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val currentYearMonth = sdf.format(Date())
        return createdString.startsWith(currentYearMonth)
    }

    // Mathematical Core Engine derived states
    fun getTransactionsSum(type: String): Double {
        return _transactions.value
            .filter { it.trx_type.equals(type, ignoreCase = true) }
            .sumOf { it.amountDouble }
    }

    fun getExpensesTotalByCategory(isIncome: Boolean): Double {
        return _expenses.value
            .filter {
                if (isIncome) {
                    it.category.equals("income", ignoreCase = true)
                } else {
                    !it.category.equals("income", ignoreCase = true)
                }
            }
            .sumOf { it.amountDouble }
    }

    fun getCurrentMonthPersonalSpend(): Double {
        return _expenses.value
            .filter {
                !it.category.equals("income", ignoreCase = true) && isCurrentMonth(it.created)
            }
            .sumOf { it.amountDouble }
    }

    fun getOwedToMe(): Double {
        return _people.value
            .filter { it.balance < 0 }
            .sumOf { kotlin.math.abs(it.balance) }
    }

    fun getWeOwe(): Double {
        return _people.value
            .filter { it.balance > 0 }
            .sumOf { it.balance }
    }

    fun getActiveReceived(): Double = getTransactionsSum("Received") - pastReceivedSetupSetting
    fun getActiveGave(): Double = getTransactionsSum("Gave") - pastGaveSetupSetting

    fun getCurrentCash(): Double {
        val totalIncome = getExpensesTotalByCategory(isIncome = true)
        val totalExpenses = getExpensesTotalByCategory(isIncome = false)
        return initialCashSetting + totalIncome - totalExpenses + getActiveReceived() - getActiveGave()
    }

    fun getNetGlobalBalance(): Double {
        return getCurrentCash() - getWeOwe() + getOwedToMe()
    }

    // Validate PIN for sensitive operations
    fun validatePin(pin: String): Boolean {
        return pin == securityPinSetting
    }

    // destructive write 1: Add profile / Create Person
    fun addPerson(
        name: String,
        initialBalance: Double,
        pin: String,
        photo: String? = null,
        onSuccess: () -> Unit
    ) {
        if (!validatePin(pin)) {
            _statusMessage.value = "PIN verification failed! Profile creation rejected."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                // Construct completely dynamic map payload
                val body = mutableMapOf<String, Any>()
                body["name"] = name
                body["net_balance"] = initialBalance
                
                // If no image file is provided, completely exclude the photo key from the request map instead of sending empty string
                if (!photo.isNullOrBlank()) {
                    body["photo"] = photo
                }

                val response = PocketBaseClient.service.createPerson(body)
                if (response.isSuccessful) {
                    _statusMessage.value = "Successfully created profile for '$name'!"
                    syncAll()
                    onSuccess()
                } else {
                    _statusMessage.value = "Error creating profile: ${getDetailedError(response)}"
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _statusMessage.value = "Network error creating profile: ${e.localizedMessage}"
                _isLoading.value = false
            }
        }
    }

    // destructive write 2: Modify / Edit person's net balance manually
    fun updatePersonBalance(id: String, name: String, newBalance: Double, pin: String, onSuccess: () -> Unit) {
        if (!validatePin(pin)) {
            _statusMessage.value = "PIN verification failed! Manual modification rejected."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val body = mutableMapOf<String, Any>()
                body["net_balance"] = newBalance
                val response = PocketBaseClient.service.updatePerson(id, body)
                if (response.isSuccessful) {
                    _statusMessage.value = "Updated balance sheet of '$name'!"
                    syncAll()
                    onSuccess()
                } else {
                    _statusMessage.value = "Error updating balance: ${getDetailedError(response)}"
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _statusMessage.value = "Network error: ${e.localizedMessage}"
                _isLoading.value = false
            }
        }
    }

    private fun getDetailedError(response: retrofit2.Response<*>?): String {
        if (response == null) return "Connection error / Timeout"
        val code = response.code()
        val msg = response.message()
        val errorBody = try {
            val bodyStr = response.errorBody()?.string()
            if (bodyStr != null) {
                Log.e("LedgerViewModel", "PocketBase validation failure error JSON: $bodyStr")
            }
            bodyStr
        } catch (e: Exception) {
            Log.e("LedgerViewModel", "Failed to read error body", e)
            null
        }
        return if (!errorBody.isNullOrBlank()) {
            "HTTP $code ($msg): $errorBody"
        } else {
            "HTTP $code ($msg)"
        }
    }

    // Non-destructive write: Enter Transactions
    fun addTransaction(
        amount: Double,
        type: String, // "Gave" or "Received"
        method: String, // "Cash", "Bkash", or "3rd party"
        note: String,
        personId: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val safeNote = note.ifBlank { "N/A" }

                // Robust sequential try-catch fallback list in the exact specified order
                val relationFieldAttempts = listOf(
                    "people_id" to personId,
                    "people_id" to listOf(personId),
                    "person_id" to personId,
                    "person_id" to listOf(personId),
                    "person" to personId,
                    "person" to listOf(personId)
                )

                var finalResponse: retrofit2.Response<Transaction>? = null
                var lastError: String = ""

                for ((idx, attempt) in relationFieldAttempts.withIndex()) {
                    try {
                        Log.d("LedgerViewModel", "Trying transaction payload #${idx + 1}")
                        
                        // Construct completely dynamic, clean map payload
                        val payload = mutableMapOf<String, Any>()
                        payload["amount"] = amount
                        payload["trx_type"] = type
                        payload["method"] = method
                        payload["note"] = safeNote
                        payload[attempt.first] = attempt.second

                        val response = PocketBaseClient.service.createTransaction(payload)
                        finalResponse = response
                        if (response.isSuccessful) {
                            Log.d("LedgerViewModel", "Transaction saved successfully! scenario: #${idx + 1}")
                            break
                        } else {
                            lastError = getDetailedError(response)
                            Log.w("LedgerViewModel", "Scenario #${idx + 1} failed: $lastError")
                        }
                    } catch (e: Exception) {
                        lastError = "Exception: ${e.localizedMessage}"
                        Log.e("LedgerViewModel", "Scenario #${idx + 1} nested exception", e)
                    }
                }

                if (finalResponse != null && finalResponse.isSuccessful) {
                    _statusMessage.value = "Lending Transaction added successfully!"
                    onSuccess()
                    
                    // Automatically update person's net balance of ledger according to transaction math.
                    val person = _people.value.find { it.id == personId }
                    if (person != null) {
                        val adjBalance = if (type == "Gave") person.balance - amount else person.balance + amount
                        // Automatically update person balance silently
                        val patchBody = mutableMapOf<String, Any>()
                        patchBody["net_balance"] = adjBalance
                        PocketBaseClient.service.updatePerson(personId, patchBody)
                    }
                    syncAll()
                } else {
                    _statusMessage.value = "Error posting lending transaction: $lastError"
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _statusMessage.value = "Network error posting transaction: ${e.localizedMessage}"
                _isLoading.value = false
            }
        }
    }

    // destructive write 3: Delete Transaction (Requires PIN)
    fun deleteTransaction(id: String, pin: String, onSuccess: () -> Unit) {
        if (!validatePin(pin)) {
            _statusMessage.value = "PIN verification failed! Deletion rejected."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val transactionObj = _transactions.value.find { it.id == id }
                val response = PocketBaseClient.service.deleteTransaction(id)
                if (response.isSuccessful) {
                    _statusMessage.value = "Deleted lending log."
                    
                    // Revert the person balance math if found!
                    if (transactionObj != null) {
                        val personId = transactionObj.resolvedPersonId
                        val person = _people.value.find { it.id == personId }
                        if (person != null) {
                            val amount = transactionObj.amountDouble
                            val type = transactionObj.trx_type
                            // Revert: If it was Gave, previously we subtracted 'amount', so now we add it back.
                            // If it was Received, we added 'amount' previously, so now we subtract it.
                            val revertedBalance = if (type == "Gave") person.balance + amount else person.balance - amount
                            val patchBody = mutableMapOf<String, Any>()
                            patchBody["net_balance"] = revertedBalance
                            PocketBaseClient.service.updatePerson(personId, patchBody)
                        }
                    }
                    syncAll()
                    onSuccess()
                } else {
                    _statusMessage.value = "Error deleting transaction: ${response.message()}"
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _statusMessage.value = "Network error: ${e.localizedMessage}"
                _isLoading.value = false
            }
        }
    }

    // Non-destructive write: Add Personal Expense
    fun addPersonalExpense(amount: Double, category: String, note: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val body = mutableMapOf<String, Any>()
                body["amount"] = amount
                body["category"] = category
                val safeNote = note.ifBlank { "N/A" }
                body["note"] = safeNote

                val response = PocketBaseClient.service.createPersonalExpense(body)
                if (response.isSuccessful) {
                    _statusMessage.value = "Personal entry added!"
                    syncAll()
                    onSuccess()
                } else {
                    _statusMessage.value = "Error posting expense: ${response.message()}"
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _statusMessage.value = "Network error: ${e.localizedMessage}"
                _isLoading.value = false
            }
        }
    }

    // destructive write 4: Delete Personal Expense (Requires PIN)
    fun deletePersonalExpense(id: String, pin: String, onSuccess: () -> Unit) {
        if (!validatePin(pin)) {
            _statusMessage.value = "PIN verification failed! Expense deletion rejected."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val response = PocketBaseClient.service.deletePersonalExpense(id)
                if (response.isSuccessful) {
                    _statusMessage.value = "Deleted personal log entry."
                    syncAll()
                    onSuccess()
                } else {
                    _statusMessage.value = "Error deleting expense: ${response.message()}"
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _statusMessage.value = "Network error: ${e.localizedMessage}"
                _isLoading.value = false
            }
        }
    }
}
