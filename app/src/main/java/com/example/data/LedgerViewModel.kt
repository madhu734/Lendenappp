package com.example.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.widget.LendenWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LedgerUiState(
    val signedIn: Boolean = false, val loading: Boolean = false, val setup: Boolean = false,
    val otpRequested: Boolean = false, val ledger: Ledger? = null,
    val message: String = "", val failure: Boolean = false
)

class LedgerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LedgerRepository(application)
    private val mutable = MutableStateFlow(LedgerUiState(signedIn = repository.hasSession()))
    val state = mutable.asStateFlow()
    private var otpId: String? = null

    init {
        if (mutable.value.signedIn) runAction { repository.refreshToken(); loadLedger() }
        else LendenWidget.clear(application)
    }

    private fun runAction(action: suspend () -> Unit) {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, message = "", failure = false) }
        viewModelScope.launch {
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (error is LedgerApiError && (error.status == 401 || error.status == 403) && mutable.value.signedIn) {
                    signOut()
                    mutable.update { it.copy(message = "Sign in again.", failure = true) }
                } else {
                    mutable.update { it.copy(message = "Something went wrong. Try again.", failure = true) }
                }
            } finally {
                mutable.update { it.copy(loading = false) }
            }
        }
    }
    private suspend fun loadLedger() {
        val ledger = repository.load()
        mutable.update { it.copy(signedIn = true, setup = ledger == null, ledger = ledger) }
    }
    private suspend fun reportSaved(message: String) {
        try { loadLedger(); mutable.update { it.copy(message = message) } }
        catch (error: Exception) {
            if (error is CancellationException || error is LedgerApiError && (error.status == 401 || error.status == 403)) throw error
            mutable.update { it.copy(message = "$message Refresh to update the list.") }
        }
    }

    fun requestCode(email: String) = runAction {
        otpId = repository.requestCode(email)
        mutable.update { it.copy(otpRequested = true, message = "Check your email for the sign-in code.") }
    }
    fun confirmCode(code: String) = runAction {
        val id = otpId ?: return@runAction
        repository.confirmCode(id, code)
        mutable.update { it.copy(signedIn = true, otpRequested = false) }
        loadLedger()
    }
    fun resetCode() { otpId = null; mutable.update { it.copy(otpRequested = false, message = "") } }
    fun signOut() { repository.signOut(); otpId = null; mutable.value = LedgerUiState() }
    fun refresh() = runAction { loadLedger() }
    fun setStart(amount: Double, day: String) = runAction { repository.saveStart(amount, day); loadLedger() }
    fun saveExpense(entry: Entry, existing: Boolean, onSaved: () -> Unit) = runAction {
        repository.saveEntry(entry, existing)
        reportSaved("Entry saved.")
        onSaved()
    }
    fun addPerson(name: String, onSaved: () -> Unit) = runAction {
        repository.addPerson(name)
        reportSaved("Contact added.")
        onSaved()
    }
    fun saveOpening(person: Person, amount: Double, onSaved: () -> Unit) = runAction {
        repository.saveOpening(person, amount)
        reportSaved("Opening balance saved.")
        onSaved()
    }
}
