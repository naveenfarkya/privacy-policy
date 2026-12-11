package com.example.ui.owner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Admission
import com.example.data.model.Library
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryExpenseCategory
import com.example.data.remote.StudyAiMessage
import com.example.domain.AccountingEngine
import com.example.domain.AiTextFormatter
import com.example.domain.LibraryGrowthIdea
import com.example.domain.MonthlyProfitSummary
import com.example.domain.OwnerFinanceCalculator
import com.example.domain.OwnerStudentRosterHelper
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.rememberFormattedAiText
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDark
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TealTertiary

import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage

private fun growthQuickPromptsFor(language: AppLanguage): List<String> = when (language) {
    AppLanguage.ENGLISH -> listOf(
        "How can I fill empty seats faster?",
        "Write a WhatsApp promotion message",
        "Top 5 low-cost ideas to get more students",
        "Suggest shift plans & fee discount strategy",
        "How to reduce expenses and boost Net Profit?"
    )
    AppLanguage.HINDI -> listOf(
        "खाली सीटें जल्दी कैसे भरें?",
        "WhatsApp प्रचार संदेश लिखें",
        "कम खर्च में छात्र बढ़ाने के 5 उपाय",
        "शिफ्ट प्लान और फीस ऑफर रणनीति बताएं",
        "खर्च कम करके नेट प्रॉफिट कैसे बढ़ाएं?"
    )
    AppLanguage.HINGLISH -> listOf(
        "Khali seats jaldi kaise bharein?",
        "WhatsApp promo message banao",
        "Students badhane ke top 5 low-cost ideas",
        "Shift plans aur fee offer strategy batao",
        "Kharche kam karke Net Profit kaise badhayein?"
    )
}

private fun LibraryExpenseCategory.localizedLabel(language: AppLanguage): String = when (this) {
    LibraryExpenseCategory.RENT -> language.pick("Rent", "किराया", "Rent")
    LibraryExpenseCategory.CLEANING -> language.pick("Cleaning", "सफाई", "Safai")
    LibraryExpenseCategory.WATER -> language.pick("Water", "पानी", "Pani")
    LibraryExpenseCategory.INTERNET -> language.pick("Wi-Fi / Internet", "वाई-फाई / नेट", "Wi-Fi / Net")
    LibraryExpenseCategory.ELECTRICITY -> language.pick("Electricity", "बिजली", "Bijli")
    LibraryExpenseCategory.STAFF -> language.pick("Staff Salary", "स्टाफ वेतन", "Staff Salary")
    LibraryExpenseCategory.MAINTENANCE -> language.pick("Maintenance", "रखरखाव", "Maintenance")
    LibraryExpenseCategory.OTHER -> language.pick("Other Expense", "अन्य खर्च", "Other Expense")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerProfitAndGrowthScreen(
    initialTab: Int,
    library: Library?,
    admissions: List<Admission>,
    expenses: List<LibraryExpense>,
    busy: Boolean,
    growthAiMessages: List<StudyAiMessage>,
    growthAiStreaming: String?,
    growthAiLoading: Boolean,
    growthAiError: String?,
    onSaveExpense: (
        existingId: String?,
        monthKey: String,
        category: LibraryExpenseCategory,
        title: String,
        amount: Long,
        note: String,
        recurring: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onCopyRecurringExpenses: (sourceMonth: String, targetMonth: String) -> Unit,
    onAskGrowthAi: (question: String, activeStudents: Long, summary: MonthlyProfitSummary) -> Unit,
    onClearGrowthAi: () -> Unit,
    onDismissGrowthAiError: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val todayMonth = remember { OwnerFinanceCalculator.currentMonthKey() }
    var selectedMonth by rememberSaveable { mutableStateOf(todayMonth) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<LibraryExpense?>(null) }
    var preselectedCategory by remember { mutableStateOf(LibraryExpenseCategory.RENT) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    val activeStudentsCount = remember(admissions, library?.id) {
        OwnerStudentRosterHelper.countUniqueActiveStudents(admissions, libraryId = library?.id ?: "")
    }

    val summary = remember(selectedMonth, admissions, expenses, activeStudentsCount) {
        OwnerFinanceCalculator.calculateMonthlySummary(
            monthKey = selectedMonth,
            admissions = admissions,
            expenses = expenses,
            activeStudentsCount = activeStudentsCount
        )
    }

    val prevMonthKey = remember(selectedMonth) {
        OwnerFinanceCalculator.shiftMonthKey(selectedMonth, -1)
    }
    val prevMonthRecurringCount = remember(expenses, prevMonthKey) {
        expenses.count { it.expenseMonth == prevMonthKey && it.recurring }
    }

    ConfirmActionDialog(
        pending = pendingConfirm,
        onDismiss = { pendingConfirm = null }
    )

    if (showExpenseDialog) {
        AddEditExpenseDialog(
            monthLabel = summary.monthLabel,
            existing = editingExpense,
            initialCategory = editingExpense?.parsedCategory ?: preselectedCategory,
            busy = busy,
            onDismiss = {
                showExpenseDialog = false
                editingExpense = null
            },
            onSave = { category, title, amount, note, recurring ->
                val expId = editingExpense?.id?.takeIf { it.isNotBlank() }
                onSaveExpense(expId, selectedMonth, category, title, amount, note, recurring) {
                    showExpenseDialog = false
                    editingExpense = null
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("owner_profit_growth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    val lang = LocalAppLanguage.current
                    Column {
                        Text(
                            text = lang.pick("Profit & Growth", "लाभ और विकास", "Profit & Growth"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IndigoDark
                        )
                        Text(
                            text = library?.libraryName?.ifBlank { "My Library" } ?: "My Library",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("owner_tab_net_profit"),
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Net Profit", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("owner_tab_grow_library"),
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grow Library", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }

            if (selectedTab == 0) {
                OwnerNetProfitContent(
                    summary = summary,
                    todayMonth = todayMonth,
                    prevMonthKey = prevMonthKey,
                    prevMonthRecurringCount = prevMonthRecurringCount,
                    activeStudentsCount = activeStudentsCount,
                    busy = busy,
                    onPrevMonth = { selectedMonth = OwnerFinanceCalculator.shiftMonthKey(selectedMonth, -1) },
                    onNextMonth = { selectedMonth = OwnerFinanceCalculator.shiftMonthKey(selectedMonth, +1) },
                    onJumpToCurrentMonth = { selectedMonth = todayMonth },
                    onAddExpenseWithCategory = { category ->
                        editingExpense = null
                        preselectedCategory = category
                        showExpenseDialog = true
                    },
                    onEditExpense = { exp ->
                        editingExpense = exp
                        showExpenseDialog = true
                    },
                    onDeleteExpense = { exp ->
                        pendingConfirm = PendingConfirmation(
                            title = "Delete Expense?",
                            message = "Remove ${exp.displayTitle()} (${AccountingEngine.formatInr(exp.amount)}) from ${summary.monthLabel}?",
                            isDestructive = true,
                            onConfirm = { onDeleteExpense(exp.id) }
                        )
                    },
                    onCopyLastMonthFixed = {
                        val prevLabel = OwnerFinanceCalculator.formatMonthLabel(prevMonthKey)
                        pendingConfirm = PendingConfirmation(
                            title = "Copy Fixed Expenses?",
                            message = "Copy $prevMonthRecurringCount fixed monthly expense(s) (Rent, Cleaning, Water, Wi-Fi, etc.) from $prevLabel to ${summary.monthLabel}?",
                            onConfirm = { onCopyRecurringExpenses(prevMonthKey, selectedMonth) }
                        )
                    }
                )
            } else {
                OwnerGrowLibraryContent(
                    context = context,
                    library = library,
                    activeStudentsCount = activeStudentsCount,
                    summary = summary,
                    aiMessages = growthAiMessages,
                    aiStreaming = growthAiStreaming,
                    aiLoading = growthAiLoading,
                    aiError = growthAiError,
                    onAskAi = { q -> onAskGrowthAi(q, activeStudentsCount, summary) },
                    onClearAi = {
                        pendingConfirm = PendingConfirmation(
                            title = "Clear Advisor Chat?",
                            message = "Start a fresh AI Library Growth conversation?",
                            isDestructive = true,
                            onConfirm = onClearGrowthAi
                        )
                    },
                    onDismissAiError = onDismissGrowthAiError
                )
            }
        }
    }
}

@Composable
private fun OwnerNetProfitContent(
    summary: MonthlyProfitSummary,
    todayMonth: String,
    prevMonthKey: String,
    prevMonthRecurringCount: Int,
    activeStudentsCount: Long,
    busy: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onAddExpenseWithCategory: (LibraryExpenseCategory) -> Unit,
    onEditExpense: (LibraryExpense) -> Unit,
    onDeleteExpense: (LibraryExpense) -> Unit,
    onCopyLastMonthFixed: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Month Switcher Bar
        item(key = "month_switcher") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("profit_prev_month_button")
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Month")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = summary.monthLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IndigoDark
                        )
                        if (summary.monthKey != todayMonth) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = onJumpToCurrentMonth,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("This Month", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("profit_next_month_button")
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month")
                    }
                }
            }
        }

        // Hero Net Profit Summary Card
        item(key = "net_profit_hero") {
            val gradientColors = if (summary.isProfit) {
                listOf(Color(0xFF0E6B50), Color(0xFF148F6B))
            } else {
                listOf(Color(0xFF9B1C1C), Color(0xFFC81E1E))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(gradientColors))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (summary.isProfit) {
                                    "Net Monthly Profit • ${summary.monthLabel}"
                                } else {
                                    "Net Monthly Loss • ${summary.monthLabel}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatSignedInr(summary.netProfitInr),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        if (summary.receivedInr > 0L) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "${summary.profitMarginPercent}% Margin",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Fees Received",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = AccountingEngine.formatInr(summary.receivedInr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${summary.receivedCount} paid receipt(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Total Expenses",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = AccountingEngine.formatInr(summary.totalExpensesInr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${summary.monthExpenses.size} bill(s) added",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }

                    val footerParts = buildList {
                        if (summary.pendingCashDueInr > 0L) {
                            add("Cash Due Pending: ${AccountingEngine.formatInr(summary.pendingCashDueInr)}")
                        }
                        if (activeStudentsCount > 0L) {
                            add("Per Student Profit: ${formatSignedInr(summary.perActiveStudentProfitInr)}")
                        }
                    }
                    if (footerParts.isNotEmpty()) {
                        Text(
                            text = footerParts.joinToString("  •  "),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.90f)
                        )
                    }
                }
            }
        }

        // Primary Add Expense + Copy Last Month Row
        item(key = "expense_actions_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onAddExpenseWithCategory(LibraryExpenseCategory.RENT) },
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_add_expense_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Expense")
                }
                if (prevMonthRecurringCount > 0) {
                    OutlinedButton(
                        onClick = onCopyLastMonthFixed,
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_copy_last_month_expenses_button")
                    ) {
                        Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy ${OwnerFinanceCalculator.formatMonthLabel(prevMonthKey).substringBefore(" ")}", maxLines = 1)
                    }
                }
            }
        }

        // 1-Tap Quick Add Expense Category Bar
        item(key = "quick_category_row") {
            val lang = LocalAppLanguage.current
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = lang.pick("Quick Add Monthly Expenses", "मासिक खर्च तुरंत जोड़ें", "Quick Add Monthly Expenses"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = IndigoDark
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LibraryExpenseCategory.entries, key = { it.name }) { cat ->
                        SuggestionChip(
                            onClick = { onAddExpenseWithCategory(cat) },
                            icon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = IndigoPrimary
                                )
                            },
                            label = { Text(cat.localizedLabel(lang), style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        }

        // Category Breakdown Visual Card
        if (summary.categoryTotals.isNotEmpty()) {
            item(key = "expense_category_breakdown") {
                StudySpaceCard {
                    Text(
                        text = "Expense Breakdown (${summary.monthLabel})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IndigoDark
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        summary.categoryTotals.forEach { catTotal ->
                            val pct = (catTotal.shareFraction * 100f).toInt()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = categoryIcon(catTotal.category),
                                            contentDescription = null,
                                            tint = IndigoPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = catTotal.category.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = "${AccountingEngine.formatInr(catTotal.totalInr)} ($pct%)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoDark
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { catTotal.shareFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = IndigoPrimary,
                                    trackColor = IndigoContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expense Entries List
        item(key = "expenses_list_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Added Expenses (${summary.monthExpenses.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = IndigoDark
                )
                if (summary.totalExpensesInr > 0L) {
                    Text(
                        text = "Total: ${AccountingEngine.formatInr(summary.totalExpensesInr)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = StatusError
                    )
                }
            }
        }

        if (summary.monthExpenses.isEmpty()) {
            item(key = "empty_expenses") {
                val lang = LocalAppLanguage.current
                EmptyStateCard(
                    title = lang.pick(
                        "No Expenses Added for ${summary.monthLabel}",
                        "${summary.monthLabel} के लिए कोई खर्च नहीं जोड़ा गया",
                        "No Expenses Added for ${summary.monthLabel}"
                    ),
                    message = lang.pick(
                        "Add your Rent, Cleaning, Water, Wi-Fi, Electricity & other bills above to calculate your exact Monthly Net Profit automatically.",
                        "अपना सटीक मासिक नेट प्रॉफिट जानने के लिए ऊपर किराया, सफाई, पानी, वाई-फाई, बिजली व अन्य बिल जोड़ें।",
                        "Apna exact Monthly Net Profit dekhne ke liye upar Rent, Safai, Pani, Wi-Fi, Bijli aur baaki bills add karein."
                    ),
                    icon = Icons.Rounded.ReceiptLong
                )
            }
        } else {
            items(summary.monthExpenses, key = { it.id }) { exp ->
                ExpenseEntryRow(
                    expense = exp,
                    onEdit = { onEditExpense(exp) },
                    onDelete = { onDeleteExpense(exp) }
                )
            }
        }
    }
}

@Composable
private fun ExpenseEntryRow(
    expense: LibraryExpense,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = IndigoContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(expense.parsedCategory),
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.displayTitle(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = IndigoDark
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = expense.parsedCategory.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (expense.recurring) {
                        StatusPill(text = "Fixed", tone = StatusTone.INFO)
                    }
                }
                if (expense.note.isNotBlank()) {
                    Text(
                        text = expense.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = AccountingEngine.formatInr(expense.amount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = StatusError
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit expense",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete expense",
                            tint = StatusError,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditExpenseDialog(
    monthLabel: String,
    existing: LibraryExpense?,
    initialCategory: LibraryExpenseCategory,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (LibraryExpenseCategory, String, Long, String, Boolean) -> Unit
) {
    var category by remember(existing, initialCategory) { mutableStateOf(initialCategory) }
    var amountText by remember(existing) { mutableStateOf(existing?.amount?.takeIf { it > 0L }?.toString() ?: "") }
    var titleText by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var noteText by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var recurring by remember(existing, initialCategory) {
        mutableStateOf(existing?.recurring ?: initialCategory.defaultRecurring)
    }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = if (existing == null) "Add Expense ($monthLabel)" else "Edit Expense ($monthLabel)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Select Expense Category",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = IndigoDark
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LibraryExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (existing == null) {
                                    recurring = cat.defaultRecurring
                                }
                            },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = raw.filter { it.isDigit() }.take(8)
                        localError = null
                    },
                    label = { Text("Amount (₹) *") },
                    placeholder = { Text("e.g. 8000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it.take(100) },
                    label = { Text("Label / Vendor (Optional)") },
                    placeholder = { Text(category.localHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardCapitalization.Words.let { KeyboardOptions(capitalization = it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_title_input")
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(300) },
                    label = { Text("Note (Optional)") },
                    placeholder = { Text("Paid via Cash / UPI, bill number, etc.") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fixed Monthly Expense",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Copy to next month in 1 tap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }

                if (!localError.isNullOrBlank()) {
                    Text(
                        text = localError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        localError = "Please enter a valid amount greater than ₹0."
                        return@Button
                    }
                    onSave(category, titleText.trim(), amt, noteText.trim(), recurring)
                },
                modifier = Modifier.testTag("expense_save_button")
            ) {
                Text(if (existing == null) "Save Expense" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnerGrowLibraryContent(
    context: Context,
    library: Library?,
    activeStudentsCount: Long,
    summary: MonthlyProfitSummary,
    aiMessages: List<StudyAiMessage>,
    aiStreaming: String?,
    aiLoading: Boolean,
    aiError: String?,
    onAskAi: (String) -> Unit,
    onClearAi: () -> Unit,
    onDismissAiError: () -> Unit
) {
    var questionDraft by rememberSaveable { mutableStateOf("") }
    val playbook = remember(library, activeStudentsCount, summary) {
        OwnerFinanceCalculator.buildGrowthPlaybook(library, activeStudentsCount, summary)
    }

    val totalSeats = (library?.totalSeats ?: 0L).coerceAtLeast(0L)
    val emptySeats = (totalSeats - activeStudentsCount).coerceAtLeast(0L)
    val monthlyFee = (library?.monthlyFee ?: 0L).takeIf { it > 0L } ?: 600L
    val extraPotential = emptySeats * monthlyFee

    val sendQuestion: () -> Unit = {
        val clean = questionDraft.trim()
        if (clean.isNotBlank() && !aiLoading) {
            questionDraft = ""
            onAskAi(clean)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Revenue Opportunity Card
        item(key = "growth_opportunity_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(IndigoPrimary, PurpleAccent)))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (emptySeats > 0L) "$emptySeats Empty Seats Opportunity" else "100% Seat Occupancy!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        StatusPill(
                            text = "$activeStudentsCount/$totalSeats Filled",
                            tone = if (emptySeats == 0L) StatusTone.SUCCESS else StatusTone.WARNING
                        )
                    }
                    Text(
                        text = if (emptySeats > 0L) {
                            "Filling these $emptySeats empty seats can add up to +${AccountingEngine.formatInr(extraPotential)}/month extra income!"
                        } else {
                            "Your seats are full! Launch Morning/Afternoon/Night shifts to boost monthly profit without extra rent."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }

        // Interactive AI Library Growth Advisor
        item(key = "growth_ai_advisor_card") {
            StudySpaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = IndigoContainer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "AI Library Growth Advisor",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IndigoDark
                            )
                            Text(
                                text = "Get personalized Hindi/English promotion ideas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (aiMessages.isNotEmpty()) {
                        IconButton(onClick = onClearAi, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear AI chat",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val lang = LocalAppLanguage.current
                val quickPrompts = remember(lang) { growthQuickPromptsFor(lang) }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPrompts.forEach { prompt ->
                        SuggestionChip(
                            onClick = { if (!aiLoading) onAskAi(prompt) },
                            label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (aiMessages.isNotEmpty() || aiLoading) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        aiMessages.forEach { msg ->
                            GrowthAiMessageBubble(
                                context = context,
                                text = msg.text,
                                isUser = msg.isUser,
                                isStreaming = false
                            )
                        }
                        if (aiLoading) {
                            if (!aiStreaming.isNullOrBlank()) {
                                GrowthAiMessageBubble(
                                    context = context,
                                    text = aiStreaming,
                                    isUser = false,
                                    isStreaming = true
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "Preparing custom growth ideas for your library...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (!aiError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ErrorBanner(message = aiError)
                    val lastQ = aiMessages.lastOrNull { it.isUser }?.text
                    if (!lastQ.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                onDismissAiError()
                                onAskAi(lastQ)
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = questionDraft,
                        onValueChange = { questionDraft = it.take(400) },
                        placeholder = { Text("Ask how to promote or grow students...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendQuestion() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_growth_ai_input")
                    )
                    Surface(
                        onClick = sendQuestion,
                        enabled = questionDraft.trim().isNotBlank() && !aiLoading,
                        shape = CircleShape,
                        color = if (questionDraft.trim().isNotBlank() && !aiLoading) IndigoPrimary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("owner_growth_ai_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Ask Growth Advisor",
                                tint = if (questionDraft.trim().isNotBlank() && !aiLoading) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Playbook Section Header
        item(key = "playbook_header") {
            Text(
                text = "Proven Library Promotion Playbook",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = IndigoDark
            )
        }

        items(playbook, key = { it.id }) { idea ->
            GrowthPlaybookCard(
                context = context,
                idea = idea
            )
        }
    }
}

@Composable
private fun GrowthAiMessageBubble(
    context: Context,
    text: String,
    isUser: Boolean,
    isStreaming: Boolean
) {
    val formatted = if (!isUser) {
        rememberFormattedAiText(rawText = text, headingColor = IndigoDark)
    } else null

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isUser) IndigoPrimary else IndigoContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (!isUser) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isStreaming) "Growth Advisor • typing..." else "Growth Advisor",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = IndigoPrimary
                    )
                    if (!isStreaming && text.isNotBlank()) {
                        Row {
                            IconButton(
                                onClick = { copyTextToClipboard(context, AiTextFormatter.cleanPlainText(text)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            IconButton(
                                onClick = { sharePromoText(context, AiTextFormatter.cleanPlainText(text)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share",
                                    tint = StatusSuccess,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            if (formatted != null) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun GrowthPlaybookCard(
    context: Context,
    idea: LibraryGrowthIdea
) {
    StudySpaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(text = idea.tag, tone = StatusTone.INFO)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = idea.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = IndigoDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = idea.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            idea.steps.forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. $step",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (!idea.shareableMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { sharePromoText(context, idea.shareableMessage) },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Promo", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { copyTextToClipboard(context, idea.shareableMessage) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy")
                }
            }
        }
    }
}

private fun categoryIcon(category: LibraryExpenseCategory): ImageVector = when (category) {
    LibraryExpenseCategory.RENT -> Icons.Rounded.HomeWork
    LibraryExpenseCategory.CLEANING -> Icons.Rounded.CleaningServices
    LibraryExpenseCategory.WATER -> Icons.Rounded.WaterDrop
    LibraryExpenseCategory.INTERNET -> Icons.Rounded.Wifi
    LibraryExpenseCategory.ELECTRICITY -> Icons.Rounded.Bolt
    LibraryExpenseCategory.STAFF -> Icons.Rounded.Groups
    LibraryExpenseCategory.MAINTENANCE -> Icons.Rounded.Build
    LibraryExpenseCategory.OTHER -> Icons.Rounded.ReceiptLong
}

private fun formatSignedInr(amount: Long): String = when {
    amount < 0L -> "-${AccountingEngine.formatInr(-amount)}"
    else -> AccountingEngine.formatInr(amount)
}

private fun copyTextToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("StudySpace", text))
    Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
}

private fun sharePromoText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(sendIntent, "Share Library Promotion"))
    } catch (_: Exception) {
        copyTextToClipboard(context, text)
    }
}
