package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
                    ledger != null -> EntryForm(state.loading, focus = true) { entry, editing, reset ->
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
                listOf("Journal", "Contacts", "Archive").forEachIndexed { index, text ->
                    NavigationBarItem(selected = screen == index, onClick = { screen = index },
                        icon = { Icon(listOf(Icons.Rounded.EditNote, Icons.Rounded.People, Icons.Rounded.BarChart)[index], null) }, label = { Text(text) })
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(key(screen) { rememberScrollState() }).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(44.dp)
                    .clip(MaterialTheme.shapes.medium).background(Color(0xFF183B33)))
                Text("Lenden", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
                if (state.signedIn) {
                    IconButton(onClick = viewModel::refresh, enabled = !state.loading) { Icon(Icons.Rounded.Refresh, "Refresh") }
                    var signOut by remember { mutableStateOf(false) }
                    IconButton(onClick = { signOut = true }, enabled = !state.loading) { Icon(Icons.Rounded.Logout, "Sign out") }
                    if (signOut) AlertDialog(onDismissRequest = { signOut = false }, title = { Text("Sign out of Lenden?") },
                        text = { Text("This clears the widget on this device. Your ledger stays on the server.") },
                        confirmButton = { TextButton(enabled = !state.loading, onClick = { signOut = false; screen = 0; viewModel.signOut() }) { Text("Sign out") } },
                        dismissButton = { TextButton(onClick = { signOut = false }) { Text("Cancel") } })
                }
            }
            LedgerStatus(state)
            when {
                !state.signedIn -> SignIn(state, viewModel)
                state.setup -> SetupForm(state, viewModel)
                ledger != null -> when (screen) {
                    0 -> {
                        Summary(ledger)
                        OutlinedCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("Add expense", style = MaterialTheme.typography.titleLarge)
                                EntryForm(state.loading) { entry, editing, reset -> viewModel.saveExpense(entry, editing, reset) }
                            }
                        }
                        Text("Recent activity", style = MaterialTheme.typography.titleLarge)
                        EntryList(ledger.entries.take(4), ledger, state, viewModel)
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
    Image(painterResource(R.drawable.ledger_art), null, Modifier.size(96.dp, 70.dp))
    Text("Sign in to Lenden", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true,
        enabled = !state.loading, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth())
    OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
        enabled = !state.loading, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
    Button(enabled = !state.loading && email.contains("@") && password.isNotEmpty(),
        onClick = { viewModel.signIn(email, password) { password = "" } },
        modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
}

@Composable
private fun SetupForm(state: LedgerUiState, viewModel: LedgerViewModel) {
    var amount by rememberSaveable { mutableStateOf("") }
    val validAmount = parseAmount(amount, allowZero = true)
    Text("Enter the cash you have on hand.")
    AmountField(amount, { amount = it })
    Button(enabled = validAmount != null && !state.loading, onClick = { validAmount?.let { viewModel.setStart(it) } }) {
        Text("Start ledger")
    }
}

@Composable
private fun AmountField(value: String, changed: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value, changed, isError = value.isNotBlank() && parseAmount(value, true) == null,
        supportingText = if (value.isNotBlank() && parseAmount(value, true) == null) { { Text("Use up to 12 digits and two decimal places.") } } else null,
        label = { Text("Amount") }, prefix = { Text("BDT ") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier.fillMaxWidth())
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryForm(
    loading: Boolean, existing: Entry? = null, person: Person? = null,
    initialKind: String = "food", focus: Boolean = false, save: (Entry, Boolean, () -> Unit) -> Unit
) {
    val debt = person != null || existing?.debt == true
    var id by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.id ?: entryId()) }
    var amount by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.amount?.toString().orEmpty()) }
    var note by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var kind by rememberSaveable(existing?.id, person?.id, initialKind) { mutableStateOf(existing?.category ?: initialKind) }
    var method by rememberSaveable(existing?.id, person?.id) { mutableStateOf(existing?.method?.ifBlank { "Cash" } ?: "Cash") }
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focus) { if (focus) { delay(180); requester.requestFocus(); keyboard?.show() } }
    AmountField(amount, { amount = it }, Modifier.focusRequester(requester))
    if (debt) Choice("Type", kind, linkedMapOf("Received" to "Received", "Gave" to "Given")) { kind = it }
    else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.forEach { (key, label) ->
            FilterChip(selected = key == kind, onClick = { kind = key }, label = { Text(label) },
                leadingIcon = { Icon(categoryIcon(key), null, Modifier.size(16.dp), tint = categoryColor(key)) })
        }
    }
    if (debt) Choice("Method", method, paymentMethods) { method = it }
    OutlinedTextField(note, { note = it.take(300) }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val valid = parseAmount(amount)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(modifier = Modifier.weight(1f), enabled = !loading && valid != null, onClick = {
            val value = valid ?: return@Button
            save(Entry(id, value, kind, note.trim(), existing?.created,
                person?.id ?: existing?.personId.orEmpty(), if (debt) method else ""), existing != null) {
                if (existing == null) { id = entryId(); amount = ""; note = "" }
            }
        }) { Text(if (existing != null || debt) "Save" else if (kind == "income") "Save income" else "Save expense") }
    }
}

private fun categoryIcon(key: String): ImageVector = when (key) {
    "food" -> Icons.Rounded.Restaurant
    "transport" -> Icons.Rounded.DirectionsBus
    "shopping" -> Icons.Rounded.ShoppingBag
    "income", "Received" -> Icons.Rounded.SouthWest
    "Gave" -> Icons.Rounded.NorthEast
    else -> Icons.Rounded.LocalOffer
}

private fun categoryColor(key: String) = when (key) {
    "food" -> Color(0xFFA34923)
    "transport" -> Color(0xFF365F9A)
    "shopping" -> Color(0xFF7D4F93)
    "income", "Received" -> Color(0xFF147459)
    else -> Color(0xFF8A6333)
}

@Composable
private fun Summary(ledger: Ledger) {
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
        .background(Brush.horizontalGradient(listOf(Color(0xFF133D34), Color(0xFF24594B))))
        .padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Cash balance", color = Color(0xFFD2E4D8))
                Text(money(ledger.cash), style = MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Serif, color = Color.White)
            }
            Image(painterResource(R.drawable.ledger_art), null, Modifier.size(78.dp, 58.dp))
        }
        HorizontalDivider(color = Color.White.copy(alpha = .2f))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            listOf("Spent today" to today(), "This month" to today().take(7)).forEach { (label, period) ->
                Column(Modifier.weight(1f)) {
                    Text(label, color = Color(0xFFD2E4D8), style = MaterialTheme.typography.labelMedium)
                    Text(money(ledger.spending(period)), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PeopleScreen(ledger: Ledger, state: LedgerUiState, model: LedgerViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var action by rememberSaveable { mutableStateOf("") }
    val selected = ledger.people.find { it.id == selectedId }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Contacts", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { action = "person" }) { Text("+ Add contact") }
    }
    BalanceTotals(ledger)
    OutlinedTextField(query, { query = it }, label = { Text("Find a contact") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    ledger.people.filter { it.name.contains(query.trim(), true) }.forEach { person ->
        OutlinedCard(onClick = { selectedId = person.id; action = "details" }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    Text(person.name.trim().take(1).uppercase())
                    person.photoUrl?.let { url ->
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(url)
                            .memoryCachePolicy(CachePolicy.DISABLED).diskCachePolicy(CachePolicy.DISABLED).build(),
                        contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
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
                        Button(onClick = { action = "Received" }) { Text(if (selected.balance < 0) "Record repayment" else "Money received") }
                        OutlinedButton(onClick = { action = "Gave" }) { Text("Money given") }
                        OutlinedButton(onClick = { action = "opening" }) { Text("Opening balance") }
                        EntryList(ledger.entries.filter { it.personId == selected.id }, ledger, state, model)
                    }
                    selected != null && action == "opening" -> {
                        var value by rememberSaveable { mutableStateOf(kotlin.math.abs(selected.opening).toString()) }
                        var direction by rememberSaveable { mutableStateOf(if (selected.opening > 0) "pay" else "receive") }
                        Choice("Opening balance", direction, linkedMapOf("receive" to "To collect", "pay" to "To pay")) { direction = it }
                        AmountField(value, { value = it })
                        val amount = parseAmount(value, allowZero = true)
                        Button(enabled = amount != null && !state.loading, onClick = {
                            amount?.let { model.saveOpening(selected, if (direction == "receive") -it else it) { action = "details" } }
                        }) { Text("Save") }
                    }
                    selected != null -> EntryForm(state.loading, person = selected, initialKind = action) { entry, existing, reset ->
                        model.saveExpense(entry, existing) { reset(); action = "details" }
                    }
                }
            }
        })
    }
}

private fun balanceLabel(person: Person): String = when {
    person.balance < 0 -> "To collect · " + money(-person.balance)
    person.balance > 0 -> "To pay · " + money(person.balance)
    else -> "Settled"
}

@Composable
private fun BalanceTotals(ledger: Ledger) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("To collect" to ledger.receivable, "To pay" to ledger.payable).forEach { (label, value) ->
            Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                color = if (label == "To collect") Color(0xFFDDEFE4) else Color(0xFFF6E6D5)) {
                Column(Modifier.padding(12.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                    Text(money(value), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EntryList(entries: List<Entry>, ledger: Ledger, state: LedgerUiState, model: LedgerViewModel) {
    var editing by remember { mutableStateOf<Entry?>(null) }
    if (entries.isEmpty()) Text("No entries yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    var limit by rememberSaveable(entries.firstOrNull()?.id, entries.size) { mutableIntStateOf(30) }
    entries.take(limit).forEach { entry ->
        val title = if (entry.debt) ledger.contactsById[entry.personId]?.name ?: "Contact" else categories[entry.category] ?: "Other"
        val color = categoryColor(entry.category)
        OutlinedCard(onClick = { editing = entry }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = CircleShape, color = color.copy(alpha = .12f)) {
                    Icon(categoryIcon(entry.category), null, Modifier.padding(8.dp).size(18.dp), tint = color)
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    Text(listOf(entry.timeLabel, entry.note).filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                Text((if (entry.addsCash) "+" else "−") + money(entry.amount.cents()), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Rounded.Edit, "Edit entry", Modifier.size(17.dp))
            }
        }
    }
    if (entries.size > limit) OutlinedButton(onClick = { limit += 30 }, modifier = Modifier.fillMaxWidth()) {
        Text("Show more (" + (entries.size - limit) + " remaining)")
    }
    editing?.let { entry ->
        EntryEditor(entry, state, close = { editing = null },
            save = { changed -> model.saveExpense(changed, true) { editing = null } },
            delete = { model.deleteEntry(entry) { editing = null } })
    }
}

@Composable
internal fun EntryEditor(entry: Entry, state: LedgerUiState, close: () -> Unit,
    save: (Entry) -> Unit, delete: () -> Unit) {
    val fields = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var confirming by rememberSaveable(entry.id) { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (!state.loading) close() },
        title = { Text(if (confirming) "Delete entry?" else "Edit entry") },
        confirmButton = {
            if (confirming) TextButton(enabled = !state.loading, onClick = delete) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            } else TextButton(enabled = !state.loading, onClick = close) { Text("Close") }
        }, dismissButton = {
            TextButton(enabled = !state.loading, onClick = { confirming = !confirming }) {
                Text(if (confirming) "Cancel" else "Delete entry",
                    color = if (confirming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.failure) LedgerStatus(state)
            if (confirming) Text("Remove the " + money(entry.amount.cents()) + " entry from " + entry.timeLabel + "? Your totals will update.")
            else fields.SaveableStateProvider(entry.id) {
                EntryForm(state.loading, entry) { changed, _, _ -> save(changed) }
            }
        } })
}

private fun monthLabel(month: String): String {
    val parser = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
    return java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US).format(parser.parse(month)!!)
}

@Composable
private fun HistoryScreen(ledger: Ledger, state: LedgerUiState, viewModel: LedgerViewModel) {
    val current = today().take(7)
    var month by rememberSaveable { mutableStateOf(current) }
    val months = (ledger.entries.map { it.day.take(7) } + current + month).distinct().sortedDescending()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Monthly archive", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = viewModel::refresh, enabled = !state.loading) { Text("Refresh") }
    }
    Choice("Month", month, months.associateWith(::monthLabel)) { month = it }
    val shown = ledger.entries.filter { it.day.startsWith(month) }
    val breakdown = shown.filter { !it.debt && !it.addsCash }.groupBy { it.category }
        .mapValues { (_, entries) -> entries.sumOf { it.amount.cents() } }.toList().sortedByDescending { it.second }
    val total = breakdown.sumOf { it.second }
    val income = shown.filter { !it.debt && it.addsCash }.sumOf { it.amount.cents() }
    OutlinedCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Total spending", style = MaterialTheme.typography.labelLarge)
            Text(money(total), style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
            Text("Income  " + money(income), color = MaterialTheme.colorScheme.primary)
            breakdown.forEach { (category, value) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(categories[category] ?: "Other"); Text(money(value))
                }
                LinearProgressIndicator(progress = { if (total > 0) value.toFloat() / total else 0f },
                    color = categoryColor(category), modifier = Modifier.fillMaxWidth())
            }
            if (total == 0L) Text("No spending this month.")
        }
    }
    Text("Entries", style = MaterialTheme.typography.titleLarge)
    var query by rememberSaveable(month) { mutableStateOf("") }
    OutlinedTextField(query, { query = it }, label = { Text("Search this month") },
        singleLine = true, modifier = Modifier.fillMaxWidth(), trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
        })
    val term = query.trim()
    val filtered = if (term.isEmpty()) shown else shown.filter { item ->
        listOf(item.note, item.method, categories[item.category] ?: item.category,
            ledger.contactsById[item.personId]?.name.orEmpty(), item.amount.toString())
            .any { it.contains(term, ignoreCase = true) }
    }
    if (term.isNotEmpty()) Text(filtered.size.toString() + " matches · Totals cover the whole month")
    EntryList(filtered, ledger, state, viewModel)
}
