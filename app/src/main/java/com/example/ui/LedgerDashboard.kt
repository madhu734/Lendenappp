package com.example.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.*
import kotlinx.coroutines.delay

@Composable
fun LedgerDashboard(
    viewModel: LedgerViewModel = viewModel(), quick: Boolean = false, onClose: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(0) }
    val ledger = state.ledger
    if (quick) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 5.dp,
            modifier = Modifier.widthIn(max = 450.dp).fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Add expense", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onClose, enabled = !state.loading) { Text("Close") }
                }
                LedgerStatus(state)
                when {
                    !state.signedIn -> SignIn(state, viewModel)
                    state.setup -> SetupForm(state, viewModel)
                    ledger != null -> EntryForm(ledger, state.loading, focus = true) { entry, editing, reset ->
                        viewModel.saveExpense(entry, editing) { reset(); onClose() }
                    }
                    !state.loading -> Button(onClick = viewModel::refresh) { Text("Refresh ledger") }
                }
            }
        }
        return
    }
    Scaffold(
        bottomBar = {
            if (ledger != null) NavigationBar {
                listOf("Add expense", "Balances", "History").forEachIndexed { index, text ->
                    NavigationBarItem(selected = screen == index, onClick = { screen = index },
                        icon = { Text(listOf("+", "↔", "≡")[index]) }, label = { Text(text) })
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Lenden", style = MaterialTheme.typography.headlineMedium)
                if (state.signedIn) TextButton(enabled = !state.loading, onClick = { screen = 0; viewModel.signOut() }) { Text("Sign out") }
            }
            LedgerStatus(state)
            when {
                !state.signedIn -> SignIn(state, viewModel)
                state.setup -> SetupForm(state, viewModel)
                ledger != null -> when (screen) {
                    0 -> {
                        Card {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("Add expense", style = MaterialTheme.typography.titleLarge)
                                EntryForm(ledger, state.loading) { entry, editing, reset -> viewModel.saveExpense(entry, editing, reset) }
                            }
                        }
                        Summary(ledger)
                    }
                    1 -> PeopleScreen(ledger, state, viewModel)
                    else -> HistoryScreen(ledger, state, viewModel)
                }
                !state.loading -> Button(onClick = viewModel::refresh) { Text("Refresh ledger") }
            }
        }
    }
}

@Composable
private fun LedgerStatus(state: LedgerUiState) {
    if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (state.message.isNotEmpty()) Text(state.message,
        color = if (state.failure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
}

@Composable
private fun SignIn(state: LedgerUiState, viewModel: LedgerViewModel) {
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    if (state.otpRequested) {
        OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text("Email code") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Button(enabled = !state.loading && code.length == 6, onClick = { viewModel.confirmCode(code) }, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
        TextButton(enabled = !state.loading, onClick = { code = ""; viewModel.resetCode() }) { Text("Change email or get a new code") }
    } else {
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
        Button(enabled = !state.loading && email.contains("@"), onClick = { viewModel.requestCode(email) },
            modifier = Modifier.fillMaxWidth()) { Text("Send sign-in code") }
    }
}

@Composable
private fun SetupForm(state: LedgerUiState, viewModel: LedgerViewModel) {
    var amount by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(today()) }
    val validAmount = amount.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
    Text("Enter the cash you had on reset day.")
    AmountField(amount, { amount = it })
    DateControl(day, { day = it })
    Button(enabled = validAmount != null && !state.loading, onClick = { validAmount?.let { viewModel.setStart(it, day) } }) {
        Text("Start ledger")
    }
}

@Composable
private fun AmountField(value: String, changed: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value, changed, label = { Text("Amount") }, prefix = { Text("BDT ") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier.fillMaxWidth())
}

@Composable
private fun DateControl(day: String, changed: (String) -> Unit, minimum: String = "") {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val parts = day.split("-").map(String::toInt)
        DatePickerDialog(context, { _, year, month, date ->
            val selected = "%04d-%02d-%02d".format(java.util.Locale.US, year, month + 1, date)
            if (selected >= minimum && selected <= today()) changed(selected)
        }, parts[0], parts[1] - 1, parts[2]).apply {
            datePicker.maxDate = System.currentTimeMillis()
            if (minimum.isNotEmpty()) {
                val min = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(minimum)
                if (min != null) datePicker.minDate = min.time
            }
        }.show()
    }) { Text(day) }
}

@Composable
private fun Choice(label: String, current: String, values: Map<String, String>, changed: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("$label · " + (values[current] ?: current)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            values.forEach { (value, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = { changed(value); expanded = false })
            }
        }
    }
}

@Composable
private fun EntryForm(
    ledger: Ledger, loading: Boolean, existing: Entry? = null, person: Person? = null,
    initialKind: String = "food", focus: Boolean = false, save: (Entry, Boolean, () -> Unit) -> Unit
) {
    val debt = person != null || existing?.debt == true
    var id by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.id ?: entryId()) }
    var amount by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.amount?.toString().orEmpty()) }
    var note by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var day by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.day ?: today()) }
    var kind by rememberSaveable(existing?.id, person?.id, initialKind) { mutableStateOf(existing?.category ?: initialKind) }
    var method by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.method?.ifBlank { "Cash" } ?: "Cash") }
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focus) { if (focus) { delay(180); requester.requestFocus(); keyboard?.show() } }
    AmountField(amount, { amount = it }, Modifier.focusRequester(requester))
    Choice(if (debt) "Type" else "Category", kind,
        if (debt) linkedMapOf("Received" to "Received", "Gave" to "Given") else categories) { kind = it }
    if (debt) Choice("Method", method, paymentMethods) { method = it }
    OutlinedTextField(note, { note = it.take(300) }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val valid = amount.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.01 }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DateControl(day, { day = it }, ledger.startDate)
        Button(modifier = Modifier.weight(1f), enabled = !loading && valid != null, onClick = {
            val value = valid ?: return@Button
            save(Entry(id, value, kind, note.trim(), day, existing?.created.orEmpty(),
                person?.id ?: existing?.personId.orEmpty(), if (debt) method else ""), existing != null) {
                if (existing == null) { id = entryId(); amount = ""; note = "" }
            }
        }) { Text(if (existing != null || debt) "Save" else if (kind == "income") "Save income" else "Save expense") }
    }
}

@Composable
private fun Summary(ledger: Ledger) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Cash balance")
            Text(money(ledger.cash), style = MaterialTheme.typography.headlineLarge)
            Text("Today's spending " + money(ledger.spending(today())))
            Text("This month's spending " + money(ledger.spending(today().take(7))))
            Text("Owed to you " + money(ledger.receivable) + "  ·  You owe " + money(ledger.payable))
        }
    }
}

@Composable
private fun PeopleScreen(ledger: Ledger, state: LedgerUiState, model: LedgerViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var action by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Entry?>(null) }
    val selected = ledger.people.find { it.id == selectedId }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Balances", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { action = "person" }) { Text("+ Add contact") }
    }
    OutlinedTextField(query, { query = it }, label = { Text("Find a contact") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    ledger.people.filter { it.name.contains(query.trim(), true) }.forEach { person ->
        OutlinedCard(onClick = { selectedId = person.id; action = "details" }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                person.photoUrl?.let { url ->
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(url)
                            .memoryCachePolicy(CachePolicy.DISABLED).diskCachePolicy(CachePolicy.DISABLED).build(),
                        contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(40.dp).clip(CircleShape)
                    )
                }
                Column {
                    Text(person.name, style = MaterialTheme.typography.titleMedium)
                    Text(balanceLabel(person))
                }
            }
        }
    }
    if (action.isNotEmpty()) {
        AlertDialog(onDismissRequest = { if (!state.loading) action = "" }, title = {
            Text(if (action == "person") "Add contact" else selected?.name.orEmpty())
        }, confirmButton = { TextButton(enabled = !state.loading, onClick = { action = "" }) { Text("Close") } }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.failure) LedgerStatus(state)
                when {
                    action == "person" -> {
                        var name by rememberSaveable { mutableStateOf("") }
                        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                        Button(enabled = name.isNotBlank() && !state.loading, onClick = { model.addPerson(name.trim()) { action = "" } }) { Text("Save") }
                    }
                    selected != null && action == "details" -> {
                        Text(balanceLabel(selected))
                        Button(onClick = { editing = null; action = "Received" }) { Text(if (selected.balance < 0) "Record repayment" else "Money received") }
                        OutlinedButton(onClick = { editing = null; action = "Gave" }) { Text("Money given") }
                        OutlinedButton(onClick = { action = "opening" }) { Text("Opening balance") }
                        ledger.entries.filter { it.personId == selected.id }.take(15).forEach { entry ->
                            TextButton(onClick = { editing = entry; action = entry.category }) {
                                Text(entry.day + " · " + (if (entry.addsCash) "Received " else "Given ") + money(entry.amount.cents()))
                            }
                        }
                    }
                    selected != null && action == "opening" -> {
                        var value by rememberSaveable { mutableStateOf(kotlin.math.abs(selected.opening).toString()) }
                        var direction by rememberSaveable { mutableStateOf(if (selected.opening > 0) "pay" else "receive") }
                        Choice("Opening balance", direction, linkedMapOf("receive" to "Owed to me", "pay" to "I owe")) { direction = it }
                        AmountField(value, { value = it })
                        val amount = value.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
                        Button(enabled = amount != null && !state.loading, onClick = {
                            amount?.let { model.saveOpening(selected, if (direction == "receive") -it else it) { action = "details" } }
                        }) { Text("Save") }
                    }
                    selected != null -> EntryForm(ledger, state.loading, editing, selected, action) { entry, existing, reset ->
                        model.saveExpense(entry, existing) { reset(); action = "details" }
                    }
                }
            }
        })
    }
}

private fun balanceLabel(person: Person): String = when {
    person.balance < 0 -> "Owed to you " + money(-person.balance)
    person.balance > 0 -> "You owe " + money(person.balance)
    else -> "Settled"
}

@Composable
private fun HistoryScreen(ledger: Ledger, state: LedgerUiState, viewModel: LedgerViewModel) {
    var month by rememberSaveable { mutableStateOf(today().take(7)) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("History", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = viewModel::refresh, enabled = !state.loading) { Text("Refresh") }
    }
    OutlinedTextField(month, { month = it.take(7) }, label = { Text("Month (YYYY-MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val shown = ledger.entries.filter { it.day.startsWith(month) }
    Text("Expense " + money(ledger.spending(month)))
    if (shown.isEmpty()) Text("No entries for this period.")
    shown.forEach { entry ->
        val person = ledger.people.find { it.id == entry.personId }
        OutlinedCard(onClick = { editing = entry }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text((if (entry.debt) person?.name.orEmpty() + " · " + (if (entry.addsCash) "Received" else "Given") else categories[entry.category].orEmpty()) +
                    "  " + money(entry.amount.cents()), style = MaterialTheme.typography.titleMedium)
                Text(listOf(entry.day, entry.note).filter(String::isNotBlank).joinToString(" · "))
            }
        }
    }
    editing?.let { entry ->
        AlertDialog(onDismissRequest = { if (!state.loading) editing = null }, title = { Text("Edit entry") },
            confirmButton = { TextButton(onClick = { editing = null }, enabled = !state.loading) { Text("Close") } },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.failure) LedgerStatus(state)
                EntryForm(ledger, state.loading, entry) { changed, existing, reset ->
                    viewModel.saveExpense(changed, existing) { reset(); editing = null }
                }
            } })
    }
}
