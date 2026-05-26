package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerDashboard(
    viewModel: LedgerViewModel = viewModel()
) {
    val context = LocalContext.current
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    val people by viewModel.people.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val expenses by viewModel.expenses.collectAsState()

    // UI state
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Quick Entry, 1: Live Logs, 2: People Network
    var showBreakdownSheet by remember { mutableStateOf(false) }
    var selectedPersonForDetails by remember { mutableStateOf<Person?>(null) }
    var showCreatePersonDialog by remember { mutableStateOf(false) }

    // PIN Verification dialog tracking
    var showPinDialog by remember { mutableStateOf(false) }
    var pinDialogTitle by remember { mutableStateOf("") }
    var onPinVerifiedAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var enteredPin by remember { mutableStateOf("") }

    // Floating message logs
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearStatus()
        }
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    // Helper for PIN Trigger
    val triggerPinVerification: (String, () -> Unit) -> Unit = { title, action ->
        pinDialogTitle = title
        onPinVerifiedAction = action
        enteredPin = ""
        showPinDialog = true
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Ledger Icon",
                            tint = GoldPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Madhu's Finance",
                            fontWeight = FontWeight.Bold,
                            color = CloudWhite,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.syncAll() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh data",
                            tint = GoldPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SpaceObsidian,
                    titleContentColor = CloudWhite
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = { viewModel.syncAll() },
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLoading && people.isEmpty()) {
                // SKELETON LOADER SCREEN
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = GoldPrimary, strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Synchronizing ledger metrics...",
                        color = SkyGray,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // 1. STICKY FLOATING HEADER - CURRENT CASH & CONTEXT PILL
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                        border = BorderStroke(1.dp, BorderDark),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "CURRENT CASH PROFILE",
                                color = SkyGray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "৳",
                                        color = GoldPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                    Text(
                                        text = String.format(Locale.getDefault(), "%,.2f", viewModel.getCurrentCash()),
                                        color = CloudWhite,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }

                                val netGlobal = viewModel.getNetGlobalBalance()
                                val isSurplus = netGlobal >= 0
                                Button(
                                    onClick = { showBreakdownSheet = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSurplus) EmeraldSuccess.copy(alpha = 0.15f) else VelvetDeficit.copy(alpha = 0.15f)
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isSurplus) EmeraldSuccess else VelvetDeficit
                                    ),
                                    modifier = Modifier
                                        .testTag("global_balance_pill")
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isSurplus) EmeraldSuccess else VelvetDeficit)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSurplus) {
                                                "+" + formatCurrencyShort(netGlobal) + " (উদ্বৃত্ত)"
                                            } else {
                                                formatCurrencyShort(netGlobal) + " (ঘাটতি)"
                                            },
                                            color = if (isSurplus) EmeraldSuccess else VelvetDeficit,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. PRIMARY STATS - BENTO GRID
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Spanning Top Bento: নিজস্ব খরচ (Month)
                        val spendAmount = viewModel.getCurrentMonthPersonalSpend()
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(125.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                            border = BorderStroke(1.dp, BorderDark)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                // Background blur spotlight simulation
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (20).dp, y = (-20).dp)
                                        .size(100.dp)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    GoldPrimary.copy(alpha = 0.15f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "নিজস্ব খরচ (Current Month)",
                                            color = SkyGray,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Icon(
                                            imageVector = Icons.Default.TrendingDown,
                                            contentDescription = null,
                                            tint = GoldPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = formatCurrency(spendAmount),
                                            color = CloudWhite,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        
                                        Spacer(modifier = Modifier.height(8.dp))
                                        
                                        // Custom Bento Progress Bar
                                        val budget = 25000.0
                                        val fraction = (spendAmount / budget).coerceIn(0.0, 1.0).toFloat()
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(CircleShape)
                                                .background(BorderDark)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(fraction)
                                                    .background(GoldPrimary)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Budget limit: ৳25,000",
                                                color = SkyGray,
                                                fontSize = 9.sp
                                            )
                                            Text(
                                                text = "${(fraction * 100).toInt()}% used",
                                                color = GoldPrimary,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom side-by-side bentos
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Left Bento: আমি ঋণী (I Owe)
                            val iOweCount = people.count { it.balance > 0 }
                            val weOweAmount = viewModel.getWeOwe()
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedTab = 2 },
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                                border = BorderStroke(1.dp, BorderDark)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "আমি ঋণী",
                                        color = VelvetDeficit,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        text = formatCurrency(weOweAmount),
                                        color = CloudWhite,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "$iOweCount active debt${if (iOweCount == 1) "" else "s"}",
                                        color = SkyGray,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            // Right Bento: আমি পাবো (Owed to Me)
                            val owedToMeCount = people.count { it.balance < 0 }
                            val owedToMeAmount = viewModel.getOwedToMe()
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedTab = 2 },
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                                border = BorderStroke(1.dp, BorderDark)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "আমি পাবো",
                                        color = EmeraldSuccess,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        text = formatCurrency(owedToMeAmount),
                                        color = CloudWhite,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "$owedToMeCount people owe me",
                                        color = SkyGray,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 3. TAB NAVIGATION CONTROL
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = SpaceObsidian,
                        contentColor = GoldPrimary,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = GoldPrimary
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Quick Entry", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                            icon = { Icon(Icons.Default.AddCircleOutline, contentDescription = "Add") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Live logs", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                            icon = { Icon(Icons.Default.ListAlt, contentDescription = "Logs") }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("People", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                            icon = { Icon(Icons.Default.Group, contentDescription = "People") }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 4. TABBED CONTENT CONTAINER
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            fadeIn() togetherWith fadeOut()
                        },
                        label = "TabTransition"
                    ) { targetTab ->
                        when (targetTab) {
                            0 -> QuickEntryPanel(
                                viewModel = viewModel,
                                openCreatePersonDialog = { showCreatePersonDialog = true }
                            )
                            1 -> LiveLogsLedgerScreen(
                                viewModel = viewModel,
                                triggerPinVerification = triggerPinVerification
                            )
                            2 -> PeopleNetworkGridScreen(
                                viewModel = viewModel,
                                onPersonSelected = { selectedPersonForDetails = it }
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
            }
        }
    }

    // BOTTOM BREAKDOWN SHEET
    if (showBreakdownSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBreakdownSheet = false },
            containerColor = SpaceObsidian,
            contentColor = CloudWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Ledger Balance Sheet Breakdown",
                    color = GoldPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Divider(color = BorderDark, thickness = 1.dp)
                Spacer(modifier = Modifier.height(16.dp))

                BreakdownRow(label = "INITIAL CASH (প্রারম্ভিক ক্যাশ)", value = viewModel.initialCashSetting)
                BreakdownRow(label = "Total Income (+) [ব্যক্তিগত]", value = viewModel.getExpensesTotalByCategory(isIncome = true), categoryText = "income")
                BreakdownRow(label = "Total Expense (-) [ব্যক্তিগত]", value = -viewModel.getExpensesTotalByCategory(isIncome = false))
                
                Spacer(modifier = Modifier.height(8.dp))
                Divider(color = BorderDark, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(8.dp))

                val totalReceived = viewModel.getTransactionsSum("Received")
                val activeReceived = viewModel.getActiveReceived()
                BreakdownRow(label = "Total Received from DB", value = totalReceived)
                BreakdownRow(label = "Less: Past Received Setup", value = -viewModel.pastReceivedSetupSetting)
                BreakdownRow(label = "Active Received (চলতি প্রাপ্ত)", value = activeReceived, categoryText = "income")

                Spacer(modifier = Modifier.height(8.dp))
                Divider(color = BorderDark, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(8.dp))

                val totalGave = viewModel.getTransactionsSum("Gave")
                val activeGave = viewModel.getActiveGave()
                BreakdownRow(label = "Total Gave to DB", value = totalGave)
                BreakdownRow(label = "Less: Past Gave Setup", value = -viewModel.pastGaveSetupSetting)
                BreakdownRow(label = "Active Gave (চলতি প্রদান)", value = -activeGave)

                Spacer(modifier = Modifier.height(12.dp))
                Divider(color = GoldPrimary, thickness = 1.5.dp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("CURRENT CASH (চলতি ক্যাশ)", fontWeight = FontWeight.Bold, color = CloudWhite, fontSize = 15.sp)
                    Text(formatCurrency(viewModel.getCurrentCash()), fontWeight = FontWeight.Bold, color = GoldPrimary, fontSize = 15.sp)
                }

                BreakdownRow(label = "I Will Receive (+) (আমি পাবো)", value = viewModel.getOwedToMe(), categoryText = "income")
                BreakdownRow(label = "I Owe Them (-) (আমি ঋণী)", value = -viewModel.getWeOwe())

                Spacer(modifier = Modifier.height(12.dp))
                Divider(color = GoldPrimary, thickness = 2.dp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("NET GLOBAL BALANCE (উদ্বৃত্ত/ঘাটতি)", fontWeight = FontWeight.Black, color = CloudWhite, fontSize = 16.sp)
                    val net = viewModel.getNetGlobalBalance()
                    Text(
                        text = formatCurrency(net),
                        fontWeight = FontWeight.Black,
                        color = if (net >= 0) EmeraldSuccess else VelvetDeficit,
                        fontSize = 18.sp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // PERSON HISTORICAL LEDGER SHEET
    selectedPersonForDetails?.let { person ->
        ModalBottomSheet(
            onDismissRequest = { selectedPersonForDetails = null },
            containerColor = SpaceObsidian,
            contentColor = CloudWhite
        ) {
            PersonHistoryLedgerSheet(
                person = person,
                viewModel = viewModel,
                triggerPinVerification = triggerPinVerification,
                onDismiss = { selectedPersonForDetails = null }
            )
        }
    }

    // CREATE NEW PERSON PROFILE DIALOG
    if (showCreatePersonDialog) {
        CreatePersonDialog(
            onDismiss = { showCreatePersonDialog = false },
            triggerPinVerification = triggerPinVerification,
            viewModel = viewModel
        )
    }

    // SECURE PIN ENTRY GATEWAY DIALOG
    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = CharcoalSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = "Security PIN", tint = VelvetDeficit)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verification Required", color = CloudWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Column {
                    Text(
                        text = pinDialogTitle,
                        color = SkyGray,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { if (it.length <= 4) enteredPin = it },
                        label = { Text("4-digit Security PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VelvetDeficit,
                            unfocusedBorderColor = BorderDark,
                            unfocusedLabelColor = SkyGray,
                            focusedLabelColor = VelvetDeficit,
                            focusedTextColor = CloudWhite,
                            unfocusedTextColor = CloudWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPinDialog = false
                        if (viewModel.validatePin(enteredPin)) {
                            onPinVerifiedAction?.invoke()
                        } else {
                            Toast.makeText(context, "Incorrect PIN!", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VelvetDeficit),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Verify Access")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPinDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = SkyGray)
                }
            }
        )
    }
}

// ------------------- INNER SCREENS & COMPONENT VIEWS -------------------

@Composable
fun StatCard(
    title: String,
    amount: Double,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String
) {
    Card(
        modifier = Modifier
            .width(180.dp)
            .height(125.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, BorderDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = SkyGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(14.dp))
                }
            }

            Column {
                Text(
                    text = formatCurrency(amount),
                    color = accentColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(description, color = SkyGray.copy(alpha = 0.7f), fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun HelpDivider() {
    Divider(color = BorderDark, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
fun QuickEntryPanel(
    viewModel: LedgerViewModel,
    openCreatePersonDialog: () -> Unit
) {
    var formTypeTab by remember { mutableIntStateOf(0) } // 0: Personal Expense, 1: Lending/Transaction

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Toggle Buttons inside Entry Panel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CharcoalSurface)
                .padding(4.dp)
        ) {
            Button(
                onClick = { formTypeTab = 0 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (formTypeTab == 0) SpaceObsidian else Color.Transparent
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Text(
                    "Personal Spend",
                    fontWeight = FontWeight.Bold,
                    color = if (formTypeTab == 0) GoldPrimary else SkyGray
                )
            }

            Button(
                onClick = { formTypeTab = 1 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (formTypeTab == 1) SpaceObsidian else Color.Transparent
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Text(
                    "Lending / Client",
                    fontWeight = FontWeight.Bold,
                    color = if (formTypeTab == 1) GoldPrimary else SkyGray
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (formTypeTab == 0) {
            // PERSONAL EXPENSE ENTRY FORM
            PersonalExpenseForm(viewModel)
        } else {
            // LENDING / TRANSACTION ENTRY FORM
            LendingTransactionForm(
                viewModel = viewModel,
                openCreatePersonDialog = openCreatePersonDialog
            )
        }
    }
}

@Composable
fun PersonalExpenseForm(viewModel: LedgerViewModel) {
    var amount by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("food") }
    var note by remember { mutableStateOf("") }
    val categories = listOf("income", "food", "transport", "shopping", "extra")
    var categoryExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, BorderDark)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Add Personal Ledger Record", color = GoldPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (টাকা)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = "Taka", tint = GoldPrimary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = CloudWhite,
                    unfocusedTextColor = CloudWhite,
                    unfocusedLabelColor = SkyGray
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Custom Dropdown Box for Category
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = selectedCategory.replaceFirstChar { it.titlecase() },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = {
                        IconButton(onClick = { categoryExpanded = !categoryExpanded }) {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "categories", tint = GoldPrimary)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = CloudWhite,
                        unfocusedTextColor = CloudWhite,
                        unfocusedLabelColor = SkyGray
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .background(CharcoalSurface)
                ) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.replaceFirstChar { it.titlecase() }, color = CloudWhite) },
                            onClick = {
                                selectedCategory = cat
                                categoryExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Memo Note (অপশনাল)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = CloudWhite,
                    unfocusedTextColor = CloudWhite,
                    unfocusedLabelColor = SkyGray
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val amtVal = amount.toDoubleOrNull()
                    if (amtVal == null || amtVal <= 0) {
                        return@Button
                    }
                    viewModel.addPersonalExpense(amtVal, selectedCategory, note) {
                        amount = ""
                        note = ""
                        selectedCategory = "food"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_expense_button")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Check, contentDescription = "Submit")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Post Expense Entry", color = SpaceObsidian, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LendingTransactionForm(
    viewModel: LedgerViewModel,
    openCreatePersonDialog: () -> Unit
) {
    val people by viewModel.people.collectAsState()

    var amount by remember { mutableStateOf("") }
    var selectedPerson by remember { mutableStateOf<Person?>(null) }
    var transactionType by remember { mutableStateOf("Gave") } // "Gave" or "Received"
    var paymentMethod by remember { mutableStateOf("Cash") } // "Cash", "Bkash", or "3rd party"
    var note by remember { mutableStateOf("") }

    var personDropdownExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, BorderDark)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Post Lending Transaction", color = GoldPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                
                TextButton(
                    onClick = openCreatePersonDialog,
                    colors = ButtonDefaults.textButtonColors(contentColor = GoldPrimary),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Add Client", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Client", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Person Selector dropdown list
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = selectedPerson?.name ?: "Select Client Profile",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Client Profile") },
                    trailingIcon = {
                        IconButton(onClick = { personDropdownExpanded = !personDropdownExpanded }) {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "people selector", tint = GoldPrimary)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = CloudWhite,
                        unfocusedTextColor = CloudWhite,
                        unfocusedLabelColor = SkyGray
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                DropdownMenu(
                    expanded = personDropdownExpanded,
                    onDismissRequest = { personDropdownExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .background(CharcoalSurface)
                ) {
                    if (people.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No client profiles found! Click New Client.", color = SkyGray) },
                            onClick = { personDropdownExpanded = false }
                        )
                    } else {
                        people.forEach { person ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(person.name, color = CloudWhite)
                                        Text(
                                            text = if (person.balance < 0) "৳" + formatCurrencyShort(abs(person.balance)) + " পাবো" else "৳" + formatCurrencyShort(person.balance) + " ঋণী",
                                            color = if (person.balance < 0) EmeraldSuccess else VelvetDeficit,
                                            fontSize = 11.sp
                                        )
                                    }
                                },
                                onClick = {
                                    selectedPerson = person
                                    personDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (টাকা)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = "Taka", tint = GoldPrimary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = CloudWhite,
                    unfocusedTextColor = CloudWhite,
                    unfocusedLabelColor = SkyGray
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Segmented Transaction Type: Gave vs Received
            Text("Ledger Action Style", color = SkyGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SpaceObsidian)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = { transactionType = "Gave" },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (transactionType == "Gave") VelvetDeficit.copy(alpha = 0.2f) else Color.Transparent
                    ),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (transactionType == "Gave") VelvetDeficit else Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Gave (আমি দিয়েছি)", color = if (transactionType == "Gave") VelvetDeficit else SkyGray, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = { transactionType = "Received" },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (transactionType == "Received") EmeraldSuccess.copy(alpha = 0.2f) else Color.Transparent
                    ),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (transactionType == "Received") EmeraldSuccess else Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Received (পেয়েছি)", color = if (transactionType == "Received") EmeraldSuccess else SkyGray, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Method selection: Cash, bKash, 3rd party
            Text("Payment Method Channel", color = SkyGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Cash", "Bkash", "3rd party").forEach { method ->
                    val isSelected = paymentMethod.equals(method, ignoreCase = true)
                    Button(
                        onClick = { paymentMethod = method },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) GoldPrimary else CharcoalSurfaceLight
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = method,
                            color = if (isSelected) SpaceObsidian else CloudWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Memo Note (অপশনাল)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = CloudWhite,
                    unfocusedTextColor = CloudWhite,
                    unfocusedLabelColor = SkyGray
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val amtVal = amount.toDoubleOrNull()
                    if (amtVal == null || amtVal <= 0) return@Button
                    val personId = selectedPerson?.id ?: return@Button

                    viewModel.addTransaction(amtVal, transactionType, paymentMethod, note, personId) {
                        amount = ""
                        note = ""
                        selectedPerson = null
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(12.dp),
                enabled = selectedPerson != null && amount.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_transaction_button")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.DoneAll, contentDescription = "Submit lending record")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Post Lending Entry", color = SpaceObsidian, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LiveLogsLedgerScreen(
    viewModel: LedgerViewModel,
    triggerPinVerification: (String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val transactions by viewModel.transactions.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val people by viewModel.people.collectAsState()

    // Filtered exclusively for current running month
    val curMonthTrx = remember(transactions) {
        transactions.filter { viewModel.isCurrentMonth(it.created) }
    }
    val curMonthExpenses = remember(expenses) {
        expenses.filter { viewModel.isCurrentMonth(it.created) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Live Ledger logs - " + SimpleDateFormat("MMMM yyyy", Locale.US).format(Date()),
            color = GoldPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
            border = BorderStroke(1.dp, BorderDark)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Personal Spend Log (চলতি মাসের ব্যক্তিগত খরচ)",
                    fontWeight = FontWeight.Bold,
                    color = CloudWhite,
                    fontSize = 13.sp
                )
                HelpDivider()

                if (curMonthExpenses.isEmpty()) {
                    Text(
                        text = "No personal spend entries logged this month.",
                        color = SkyGray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                } else {
                    curMonthExpenses.forEach { expense ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_item_${expense.id}")
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (expense.category.equals("income", ignoreCase = true)) {
                                                    EmeraldSuccess.copy(alpha = 0.15f)
                                                } else {
                                                    GoldPrimary.copy(alpha = 0.15f)
                                                }
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = expense.category.replaceFirstChar { it.titlecase() },
                                            color = if (expense.category.equals("income", ignoreCase = true)) EmeraldSuccess else GoldPrimary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = expense.note.takeIf { !it.isNullOrBlank() } ?: "Personal Entry",
                                        color = CloudWhite,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatTimestamp(expense.created),
                                    color = SkyGray,
                                    fontSize = 10.sp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (expense.category.equals("income", ignoreCase = true)) {
                                        "+" + formatCurrencyShort(expense.amountDouble)
                                    } else {
                                        "-" + formatCurrencyShort(expense.amountDouble)
                                    },
                                    color = if (expense.category.equals("income", ignoreCase = true)) EmeraldSuccess else CloudWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                IconButton(
                                    onClick = {
                                        triggerPinVerification("Verify PIN '${viewModel.securityPinSetting}' to delete personal expense of " + formatCurrencyShort(expense.amountDouble)) {
                                            viewModel.deletePersonalExpense(expense.id, viewModel.securityPinSetting) {}
                                        }
                                    },
                                    modifier = Modifier
                                        .testTag("delete_expense_${expense.id}")
                                        .size(36.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = VelvetDeficit, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Divider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
            border = BorderStroke(1.dp, BorderDark)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Lending / Client Transactions Log",
                    fontWeight = FontWeight.Bold,
                    color = CloudWhite,
                    fontSize = 13.sp
                )
                HelpDivider()

                if (curMonthTrx.isEmpty()) {
                    Text(
                        text = "No lending transactions logged this month.",
                        color = SkyGray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                } else {
                    curMonthTrx.forEach { trx ->
                        val matchedPerson = people.find { it.id == trx.resolvedPersonId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transaction_item_${trx.id}")
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = matchedPerson?.name ?: "Unknown Client",
                                    color = CloudWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (trx.trx_type.equals("Gave", ignoreCase = true)) VelvetDeficit.copy(alpha = 0.15f) else EmeraldSuccess.copy(alpha = 0.15f)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = trx.trx_type,
                                            color = if (trx.trx_type.equals("Gave", ignoreCase = true)) VelvetDeficit else EmeraldSuccess,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = trx.note.takeIf { !it.isNullOrBlank() } ?: "Lending entry [${trx.method}]",
                                        color = SkyGray,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatTimestamp(trx.created),
                                    color = SkyGray,
                                    fontSize = 9.sp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatCurrencyShort(trx.amountDouble),
                                    color = if (trx.trx_type.equals("Gave", ignoreCase = true)) VelvetDeficit else EmeraldSuccess,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                IconButton(
                                    onClick = {
                                        triggerPinVerification("Verify PIN '${viewModel.securityPinSetting}' to delete transaction of " + formatCurrencyShort(trx.amountDouble)) {
                                            viewModel.deleteTransaction(trx.id, viewModel.securityPinSetting) {}
                                        }
                                    },
                                    modifier = Modifier
                                        .testTag("delete_transaction_${trx.id}")
                                        .size(36.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = VelvetDeficit, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Divider(color = BorderDark.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun PeopleNetworkGridScreen(
    viewModel: LedgerViewModel,
    onPersonSelected: (Person) -> Unit
) {
    val people by viewModel.people.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "People Network (" + people.size + ")",
                color = GoldPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Tap cards to open logs",
                color = SkyGray,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (people.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No profiles connected yet.\nUse Quick Entry > New Client to create profiles.",
                    color = SkyGray,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    fontSize = 13.sp
                )
            }
        } else {
            // Re-designed beautiful smartphone viewport people grid
            people.chunked(2).forEach { rowList ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowList.forEach { person ->
                        Box(modifier = Modifier.weight(1f)) {
                            PersonGridCard(person = person, onClick = { onPersonSelected(person) })
                        }
                    }
                    if (rowList.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun PersonGridCard(
    person: Person,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("person_card_${person.id}")
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, BorderDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Profile image or initials fallback
            val photoUrl = if (!person.photo.isNullOrBlank()) {
                "https://efljudb.duckdns.org/api/files/people/${person.id}/${person.photo}"
            } else null

            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, GoldPrimary, CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GoldPrimary.copy(alpha = 0.15f))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val initials = person.name.take(2).uppercase()
                    Text(
                        text = initials,
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = person.name,
                color = CloudWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            val holdsBalance = person.balance
            val isOwed = holdsBalance < 0 // Negative is Owed to me (আমি পাবো)
            val balanceColor = if (isOwed) EmeraldSuccess else if (holdsBalance > 0) VelvetDeficit else SkyGray

            Text(
                text = if (isOwed) {
                    "আমি পাবো: " + formatCurrencyShort(abs(holdsBalance))
                } else if (holdsBalance > 0) {
                    "আমি ঋণী: " + formatCurrencyShort(holdsBalance)
                } else {
                    "পরিশোধিত"
                },
                color = balanceColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PersonHistoryLedgerSheet(
    person: Person,
    viewModel: LedgerViewModel,
    triggerPinVerification: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val transactions by viewModel.transactions.collectAsState()
    val personalHistory = remember(transactions) {
        transactions.filter { it.resolvedPersonId == person.id }
    }

    var showEditBalanceState by remember { mutableStateOf(false) }
    var overrideBalanceValue by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Contact header info
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(GoldPrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(person.name.take(2).uppercase(), color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(person.name, color = CloudWhite, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                val holds = person.balance
                val owed = holds < 0
                Text(
                    text = if (owed) "আমি পাবো (আমি পাওনাদার): " + formatCurrency(abs(holds)) else if (holds > 0) "আমি ঋণী (পরিশোধ করতে হবে): " + formatCurrency(holds) else "পরিশোধিত হিসাব",
                    color = if (owed) EmeraldSuccess else if (holds > 0) VelvetDeficit else SkyGray,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Divider(color = BorderDark, thickness = 1.dp)
        Spacer(modifier = Modifier.height(16.dp))

        // Balance override panel (Requires PIN)
        if (!showEditBalanceState) {
            Button(
                onClick = {
                    overrideBalanceValue = person.balance.toString()
                    showEditBalanceState = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurfaceLight),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.End)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Manual edit balance", modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Manual Balance Override", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceLight),
                border = BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Overwrite Net Balance Manually",
                        color = GoldPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Negative value (<0) represents money they owe us. Positive value (>0) represents money we owe them.",
                        color = SkyGray,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = overrideBalanceValue,
                            onValueChange = { overrideBalanceValue = it },
                            label = { Text("Balance Sheet Val") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = CloudWhite,
                                unfocusedTextColor = CloudWhite,
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = BorderDark
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val bal = overrideBalanceValue.toDoubleOrNull() ?: return@Button
                                triggerPinVerification("Verify manual override of ledger balance for " + person.name) {
                                    viewModel.updatePersonBalance(person.id, person.name, bal, viewModel.securityPinSetting) {
                                        showEditBalanceState = false
                                        onDismiss()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VelvetDeficit),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Apply")
                        }
                    }
                    TextButton(
                        onClick = { showEditBalanceState = false },
                        modifier = Modifier.align(Alignment.End).minimumInteractiveComponentSize()
                    ) {
                        Text("Cancel", color = SkyGray, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Account History Logs", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        if (personalHistory.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No transactions logged under this client name.", color = SkyGray, fontSize = 12.sp)
            }
        } else {
            personalHistory.forEach { trx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (trx.trx_type.equals("Gave", ignoreCase = true)) VelvetDeficit.copy(alpha = 0.15f) else EmeraldSuccess.copy(alpha = 0.15f)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = trx.trx_type,
                                    color = if (trx.trx_type.equals("Gave", ignoreCase = true)) VelvetDeficit else EmeraldSuccess,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = trx.note.takeIf { !it.isNullOrBlank() } ?: "Lending entry",
                                color = CloudWhite,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Method: ${trx.method} • " + formatTimestamp(trx.created),
                            color = SkyGray,
                            fontSize = 10.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatCurrency(trx.amountDouble),
                            color = if (trx.trx_type.equals("Gave", ignoreCase = true)) VelvetDeficit else EmeraldSuccess,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        IconButton(
                            onClick = {
                                triggerPinVerification("Verify deletion of transaction: ${trx.trx_type} ${formatCurrencyShort(trx.amountDouble)}") {
                                    viewModel.deleteTransaction(trx.id, viewModel.securityPinSetting) {
                                        onDismiss()
                                    }
                                }
                            },
                            modifier = Modifier
                                .testTag("delete_transaction_${trx.id}")
                                .size(36.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = VelvetDeficit, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Divider(color = BorderDark, thickness = 0.5.dp)
            }
        }
    }
}

@Composable
fun CreatePersonDialog(
    onDismiss: () -> Unit,
    triggerPinVerification: (String, () -> Unit) -> Unit,
    viewModel: LedgerViewModel
) {
    var name by remember { mutableStateOf("") }
    var initialBalanceStr by remember { mutableStateOf("0") }
    var selectOweState by remember { mutableStateOf(false) } // False: Owed to me (balance < 0), True: We owe them (balance > 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        title = { Text("Create Client Profile", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Client Full Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CloudWhite,
                        unfocusedTextColor = CloudWhite,
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderDark
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = initialBalanceStr,
                    onValueChange = { initialBalanceStr = it },
                    label = { Text("Initial Balance") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CloudWhite,
                        unfocusedTextColor = CloudWhite,
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = BorderDark
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("How to record this initial balance?", color = SkyGray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SpaceObsidian)
                        .padding(2.dp)
                ) {
                    Button(
                        onClick = { selectOweState = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!selectOweState) EmeraldSuccess.copy(alpha = 0.2f) else Color.Transparent
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text(
                            "They owe me (আমি পাবো)",
                            color = if (!selectOweState) EmeraldSuccess else SkyGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Button(
                        onClick = { selectOweState = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectOweState) VelvetDeficit.copy(alpha = 0.2f) else Color.Transparent
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text(
                            "I owe them (আমি ঋণী)",
                            color = if (selectOweState) VelvetDeficit else SkyGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val initialBalanceRaw = initialBalanceStr.toDoubleOrNull() ?: 0.0
                    val finalBalance = if (selectOweState) initialBalanceRaw else -initialBalanceRaw

                    triggerPinVerification("Verify PIN '${viewModel.securityPinSetting}' to create new profile of client '$name'") {
                        viewModel.addPerson(name, finalBalance, viewModel.securityPinSetting) {
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier
                    .testTag("create_profile_button")
                    .minimumInteractiveComponentSize()
            ) {
                Text("Confirm Profile", color = SpaceObsidian, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel", color = SkyGray)
            }
        }
    )
}

// ------------------- AUXILIARY FORMATTERS -------------------

fun formatCurrency(amount: Double): String {
    return String.format(Locale.getDefault(), "৳%,.2f", amount)
}

fun formatCurrencyShort(amount: Double): String {
    return String.format(Locale.getDefault(), "৳%,.0f", amount)
}

fun formatTimestamp(createdString: String?): String {
    if (createdString == null) return "Unknown date"
    try {
        // Parse PocketBase style UTC timestamps, e.g. "2026-05-25T10:45:32.123Z" or "2026-05-25 10:45:32"
        val trimmed = createdString.substringBefore(".")
        val sdfSource = if (trimmed.contains("T")) {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        } else {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        }
        val date = sdfSource.parse(trimmed) ?: return createdString
        return SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(date)
    } catch (e: Exception) {
        return createdString
    }
}

data class BreakdownRowParams(val label: String, val value: Double, val categoryText: String? = null)

@Composable
fun BreakdownRow(label: String, value: Double, categoryText: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = SkyGray, fontSize = 13.sp)
        Text(
            text = formatCurrency(value),
            color = if (categoryText == "income" || value > 0) EmeraldSuccess else if (value < 0) VelvetDeficit else CloudWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}
