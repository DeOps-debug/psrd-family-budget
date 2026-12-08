package ru.psrd.familybudget

import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.psrd.familybudget.data.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.concurrent.TimeUnit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = PeriodicWorkRequestBuilder<RecurringPaymentsWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("psrd-recurring-payments", ExistingPeriodicWorkPolicy.KEEP, request)
        setContent { PsrdApp() }
    }
}

private enum class Section(val title: String) {
    HOME("Обзор"), OPERATIONS("Операции"), PLAN("План"), DIRECTORY("Справочники"), DEBTS("Долги"), GOALS("Цели"), ANALYTICS("Аналитика"), CALENDAR("Календарь"), BUDGETS("Бюджет"), RECEIPTS("Чеки")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PsrdApp(vm: FinanceViewModel = viewModel()) {
    var section by remember { mutableStateOf(Section.HOME) }
    var error by remember { mutableStateOf<String?>(null) }
    val entries by vm.entries.collectAsState()
    val balance by vm.balance.collectAsState()
    val categories by vm.categories.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val debts by vm.debts.collectAsState()
    val goals by vm.goals.collectAsState()
    val plans by vm.plans.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val recurringRules by vm.recurringRules.collectAsState()

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF6650A4),
            onPrimary = Color.White,
            secondary = Color(0xFF625B71),
            background = Color(0xFFFFFBFE),
            surface = Color(0xFFFFFBFE),
            surfaceVariant = Color(0xFFECE6F0)
        ),
        shapes = MaterialTheme.shapes.copy(
            extraLarge = RoundedCornerShape(24.dp),
            large = RoundedCornerShape(20.dp),
            medium = RoundedCornerShape(16.dp),
            small = RoundedCornerShape(12.dp)
        )
    ) {
        Scaffold(
            topBar = { TopAppBar(
                title = { Column {
                    Text("ПСРД")
                    Text("Семейный бюджет", style = MaterialTheme.typography.labelSmall)
                } },
                actions = {
                    var menuExpanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Все разделы")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        listOf(
                            Section.PLAN, Section.DIRECTORY, Section.DEBTS, Section.GOALS,
                            Section.BUDGETS, Section.RECEIPTS
                        ).forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.title) },
                                onClick = { section = item; menuExpanded = false }
                            )
                        }
                    }
                }
            ) },
            bottomBar = {
                var moreExpanded by remember { mutableStateOf(false) }
                NavigationBar {
                    listOf(Section.HOME, Section.OPERATIONS, Section.CALENDAR, Section.ANALYTICS).forEach { item ->
                        val icon = when (item) {
                            Section.HOME -> Icons.Default.Home
                            Section.OPERATIONS -> Icons.Default.ReceiptLong
                            Section.CALENDAR -> Icons.Default.CalendarMonth
                            else -> Icons.Default.Assessment
                        }
                        NavigationBarItem(
                            selected = section == item,
                            onClick = { section = item },
                            icon = { Icon(icon, contentDescription = item.title) },
                            label = { Text(item.title, maxLines = 1, softWrap = false) }
                        )
                    }
                    NavigationBarItem(
                        selected = section in listOf(Section.PLAN, Section.DIRECTORY, Section.DEBTS, Section.GOALS, Section.BUDGETS, Section.RECEIPTS),
                        onClick = { moreExpanded = true },
                        icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "Ещё") },
                        label = { Text("Ещё", maxLines = 1) }
                    )
                    DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                        listOf(Section.PLAN, Section.DIRECTORY, Section.DEBTS, Section.GOALS, Section.BUDGETS, Section.RECEIPTS).forEach { item ->
                            DropdownMenuItem(text = { Text(item.title) }, onClick = { section = item; moreExpanded = false })
                        }
                    }
                }
            }
        ) { padding ->
            when (section) {
                Section.HOME -> OverviewScreen(Modifier.padding(padding), balance, entries, accounts, debts, goals, { section = Section.OPERATIONS }, { uri -> vm.exportBackup(uri) { error = it } }, { uri -> vm.restoreBackup(uri) { error = it } })
                Section.OPERATIONS -> OperationsScreen(Modifier.padding(padding), entries, categories, accounts, vm, { error = it })
                Section.PLAN -> PlanScreen(Modifier.padding(padding), plans, recurringRules, vm, { error = it })
                Section.DIRECTORY -> DirectoryScreen(Modifier.padding(padding), categories, accounts, vm, { error = it })
                Section.DEBTS -> DebtsScreen(Modifier.padding(padding), debts, vm, { error = it })
                Section.GOALS -> GoalsScreen(Modifier.padding(padding), goals, vm, { error = it })
                Section.ANALYTICS -> AnalyticsScreen(Modifier.padding(padding), entries, categories)
                Section.CALENDAR -> CalendarScreen(Modifier.padding(padding), entries, plans)
                Section.BUDGETS -> BudgetScreen(Modifier.padding(padding), budgets, entries, categories, vm, { error = it })
                Section.RECEIPTS -> ReceiptScreen(Modifier.padding(padding), vm, { error = it })
            }
            error?.let {
                AlertDialog(onDismissRequest = { error = null },
                    confirmButton = { TextButton(onClick = { error = null }) { Text("Понятно") } },
                    title = { Text("Не удалось сохранить") }, text = { Text(it) })
            }
        }
    }
}

@Composable
private fun OverviewScreen(
    modifier: Modifier, balance: Long, entries: List<FinanceEntry>,
    accounts: List<FinanceAccount>, debts: List<FinanceDebt>, goals: List<FinanceGoal>, onAdd: () -> Unit,
    onExportBackup: (Uri) -> Unit, onImportBackup: (Uri) -> Unit
) {
    val context = LocalContext.current
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreUri = uri
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write("Дата;Тип;Название;Сумма;Комментарий\n")
                    entries.sortedBy { it.occurredAt }.forEach { entry ->
                        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(entry.occurredAt))
                        val kind = if (entry.kind == "INCOME") "Доход" else "Расход"
                        writer.write(listOf(date, kind, entry.title, (entry.amountMinor / 100.0).toString(), entry.note)
                            .joinToString(";") { csv(it) } + "\n")
                    }
                }
            }
        }
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("Общий баланс", style = MaterialTheme.typography.titleMedium)
                Text(money(balance), style = MaterialTheme.typography.headlineLarge)
                Text("Начальные остатки счетов + доходы − расходы", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryTile("Операции", entries.size.toString(), Modifier.weight(1f))
            SummaryTile("Счета", accounts.size.toString(), Modifier.weight(1f))
            SummaryTile("Долги", debts.size.toString(), Modifier.weight(1f))
        }
        Text("Последние операции", style = MaterialTheme.typography.titleLarge)
        if (entries.isEmpty()) EmptyHint("Записей пока нет. Добавь первую операцию.") else
            entries.take(5).forEach { EntryRow(it, {}, false) }
        Text("Финансовые цели: ${goals.size}", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Добавить доход или расход") }
        OutlinedButton(onClick = { exportLauncher.launch("psrd-operations.csv") }, modifier = Modifier.fillMaxWidth()) {
            Text("Экспортировать историю в CSV")
        }
        OutlinedButton(onClick = { backupExportLauncher.launch("psrd-backup.json") }, modifier = Modifier.fillMaxWidth()) {
            Text("Создать полную резервную копию")
        }
        OutlinedButton(onClick = { backupImportLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text("Восстановить из копии")
        }
    }
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Восстановить данные?") },
            text = { Text("Текущие записи на этом устройстве будут заменены данными из резервной копии. Перед продолжением убедись, что выбрал нужный файл.") },
            confirmButton = { TextButton(onClick = { onImportBackup(uri); restoreUri = null }) { Text("Восстановить") } },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun SummaryTile(title: String, value: String, modifier: Modifier) {
    Card(modifier) { Column(Modifier.padding(12.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.titleLarge)
    } }
}

@Composable
private fun OperationsScreen(
    modifier: Modifier, entries: List<FinanceEntry>, categories: List<FinanceCategory>,
    accounts: List<FinanceAccount>, vm: FinanceViewModel, onError: (String) -> Unit
) {
    var kind by remember { mutableStateOf("Расход") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date())) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var accountId by remember { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("Новая операция", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(kind == "Доход", { kind = "Доход"; categoryId = null }, label = { Text("Доход") })
            FilterChip(kind == "Расход", { kind = "Расход"; categoryId = null }, label = { Text("Расход") })
        }
        OutlinedTextField(title, { title = it }, label = { Text("Название операции") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(date, { date = it }, label = { Text("Дата ДД.ММ.ГГГГ") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(note, { note = it }, label = { Text("Комментарий (необязательно)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Категория", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(categoryId == null, { categoryId = null }, label = { Text("Без категории") })
            categories.filter { it.kind == "BOTH" || it.kind == if (kind == "Доход") "INCOME" else "EXPENSE" }.forEach {
                FilterChip(categoryId == it.id, { categoryId = it.id }, label = { Text(it.name) })
            }
        }
        Text("Счёт", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(accountId == null, { accountId = null }, label = { Text("Не выбран") })
            accounts.forEach { FilterChip(accountId == it.id, { accountId = it.id }, label = { Text(it.name) }) }
        }
        Button(onClick = {
            vm.add(title, amount, kind == "Доход", categoryId, accountId, note, date, onError)
            title = ""; amount = ""; note = ""; date = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date()); categoryId = null; accountId = null
        }, enabled = title.isNotBlank() && amount.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Сохранить операцию") }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text("История операций", style = MaterialTheme.typography.titleLarge)
        if (entries.isEmpty()) EmptyHint("История пока пустая") else
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entries, key = { it.id }) { EntryRow(it, { vm.delete(it.id) }, true) }
            }
    }
}

@Composable
private fun EntryRow(entry: FinanceEntry, onDelete: () -> Unit, allowDelete: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                Text(SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(entry.occurredAt)), style = MaterialTheme.typography.bodySmall)
                if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodySmall)
            }
            Text((if (entry.kind == "INCOME") "+" else "−") + money(entry.amountMinor),
                color = if (entry.kind == "INCOME") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            if (allowDelete) TextButton(onClick = onDelete) { Text("Удалить") }
        }
    }
}

@Composable
private fun DirectoryScreen(
    modifier: Modifier, categories: List<FinanceCategory>, accounts: List<FinanceAccount>,
    vm: FinanceViewModel, onError: (String) -> Unit
) {
    var dialog by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("EXPENSE") }
    var opening by remember { mutableStateOf("0") }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Мои категории", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { dialog = "category"; name = "" }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (categories.isEmpty()) EmptyHint("Категории не созданы. Добавь свои — приложение ничего не заполняет за тебя.")
        categories.forEach { category -> ListItem(headlineContent = { Text(category.name) }, supportingContent = { Text(when(category.kind) { "INCOME" -> "Доходы"; "EXPENSE" -> "Расходы"; else -> "Доходы и расходы" }) }, trailingContent = { DeleteAction { vm.deleteCategory(category.id) } }) }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Мои счета", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { dialog = "account"; name = ""; opening = "0" }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (accounts.isEmpty()) EmptyHint("Счета пока не добавлены")
        accounts.forEach { account -> ListItem(headlineContent = { Text(account.name) }, supportingContent = { Text("Начальный остаток: ${money(account.openingBalanceMinor)}") }, trailingContent = { DeleteAction { vm.deleteAccount(account.id) } }) }
    }
    if (dialog.isNotEmpty()) AlertDialog(
        onDismissRequest = { dialog = "" },
        title = { Text(if (dialog == "category") "Новая категория" else "Новый счёт") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
            if (dialog == "category") {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(kind == "EXPENSE", { kind = "EXPENSE" }, label = { Text("Расход") })
                    FilterChip(kind == "INCOME", { kind = "INCOME" }, label = { Text("Доход") })
                    FilterChip(kind == "BOTH", { kind = "BOTH" }, label = { Text("Оба") })
                }
            } else OutlinedTextField(opening, { opening = it }, label = { Text("Начальный остаток, ₽") }, singleLine = true)
        } },
        confirmButton = { TextButton(onClick = {
            if (dialog == "category") vm.addCategory(name, kind, onError) else vm.addAccount(name, opening, onError)
            dialog = ""
        }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } }
    )
}

@Composable
private fun DebtsScreen(modifier: Modifier, debts: List<FinanceDebt>, vm: FinanceViewModel, onError: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var creditor by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Обязательства", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { show = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
            }
        }
        if (debts.isEmpty()) EmptyHint("Долгов и обязательств пока нет. Добавляй только свои.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(debts, key = { it.id }) { debt ->
                var payDialog by remember { mutableStateOf(false) }
                var payment by remember { mutableStateOf("") }
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(debt.name, style = MaterialTheme.typography.titleMedium)
                    if (debt.creditor.isNotBlank()) Text(debt.creditor)
                    Text("Остаток: ${money(debt.remainingAmountMinor)}")
                    debt.paymentDay?.let { Text("День платежа: $it") }
                    if (debt.note.isNotBlank()) Text(debt.note, style = MaterialTheme.typography.bodySmall)
                    DeleteAction { vm.deleteDebt(debt.id) }
                    if (debt.remainingAmountMinor > 0) OutlinedButton(onClick = { payDialog = true }) { Text("Внести платёж") }
                    else Text("Обязательство закрыто", color = MaterialTheme.colorScheme.primary)
                } }
                if (payDialog) AlertDialog(
                    onDismissRequest = { payDialog = false },
                    title = { Text("Погашение: ${debt.name}") },
                    text = { OutlinedTextField(payment, { payment = it }, label = { Text("Сумма платежа, ₽") }) },
                    confirmButton = { TextButton(onClick = { vm.payDebt(debt, payment, onError); payDialog = false }) { Text("Провести") } },
                    dismissButton = { TextButton(onClick = { payDialog = false }) { Text("Отмена") } }
                )
            }
        }
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Новое обязательство") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название") })
            OutlinedTextField(creditor, { creditor = it }, label = { Text("Кому должны (необязательно)") })
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма остатка, ₽") })
            OutlinedTextField(day, { day = it }, label = { Text("День платежа 1–31 (необязательно)") })
            OutlinedTextField(note, { note = it }, label = { Text("Примечание") })
        } },
        confirmButton = { TextButton(onClick = { vm.addDebt(name, creditor, amount, day, note, onError); show = false }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = { show = false }) { Text("Отмена") } }
    )
}

@Composable
private fun GoalsScreen(modifier: Modifier, goals: List<FinanceGoal>, vm: FinanceViewModel, onError: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Финансовые цели", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { show = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (goals.isEmpty()) EmptyHint("Целей пока нет. Создай цель и укажи сумму.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(goals, key = { it.id }) { goal ->
                var contributionDialog by remember { mutableStateOf(false) }
                var contribution by remember { mutableStateOf("") }
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(goal.name, style = MaterialTheme.typography.titleMedium)
                    Text("Нужно накопить: ${money(goal.targetAmountMinor)}")
                    LinearProgressIndicator(
                        progress = { (goal.savedAmountMinor.toFloat() / goal.targetAmountMinor.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Накоплено: ${money(goal.savedAmountMinor)}")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { contributionDialog = true }) { Text("Пополнить") }
                        DeleteAction { vm.deleteGoal(goal.id) }
                    }
                } }
                if (contributionDialog) AlertDialog(
                    onDismissRequest = { contributionDialog = false },
                    title = { Text("Пополнение цели: ${goal.name}") },
                    text = { OutlinedTextField(contribution, { contribution = it }, label = { Text("Сумма, ₽") }) },
                    confirmButton = { TextButton(onClick = { vm.addGoalSavings(goal, contribution, onError); contributionDialog = false }) { Text("Добавить") } },
                    dismissButton = { TextButton(onClick = { contributionDialog = false }) { Text("Отмена") } }
                )
            }
        }
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false }, title = { Text("Новая цель") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название цели") })
            OutlinedTextField(target, { target = it }, label = { Text("Целевая сумма, ₽") })
        } },
        confirmButton = { TextButton(onClick = { vm.addGoal(name, target, onError); show = false }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = { show = false }) { Text("Отмена") } }
    )
}


@Composable
private fun DeleteAction(onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Удалить запись?") },
        text = { Text("Это действие нельзя отменить.") },
        confirmButton = { TextButton(onClick = { onDelete(); confirm = false }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } }
    )
}

@Composable
private fun EmptyHint(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun money(minor: Long): String =
    NumberFormat.getCurrencyInstance(Locale("ru", "RU")).format(minor / 100.0)

private fun csv(value: String): String {
    val quote = 34.toChar().toString()
    return quote + value.replace(quote, quote + quote) + quote
}


@Composable
private fun PlanScreen(modifier: Modifier, plans: List<PlannedPayment>, recurringRules: List<RecurringRule>, vm: FinanceViewModel, onError: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var recurringDialog by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf("Расход") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date())) }
    var note by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("План доходов и расходов", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { recurringDialog = true }) { Text("Повтор") }
                Button(onClick = { show = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
            }
        }
        Text("Запланированные операции не меняют текущий баланс, пока ты не отметишь их выполненными.", style = MaterialTheme.typography.bodySmall)
        if (plans.isEmpty()) EmptyHint("План пока пуст. Добавь ожидаемый доход или будущий платёж.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(plans, key = { it.id }) { plan ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(plan.title, style = MaterialTheme.typography.titleMedium)
                            Text(if (plan.kind == "INCOME") "+${money(plan.amountMinor)}" else "−${money(plan.amountMinor)}",
                                color = if (plan.kind == "INCOME") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                        Text("Дата: ${SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date(plan.dueAt))}")
                        if (plan.note.isNotBlank()) Text(plan.note, style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            if (plan.paid) Text("Выполнено", color = MaterialTheme.colorScheme.primary)
                            else OutlinedButton(onClick = { vm.markPlanPaid(plan, onError) }) { Text("Выполнить") }
                            DeleteAction { vm.deletePlan(plan.id) }
                        }
                    }
                }
            }
            if (recurringRules.isNotEmpty()) {
                item {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Повторяющиеся операции", style = MaterialTheme.typography.titleLarge)
                }
                items(recurringRules, key = { "recurring-${it.id}" }) { rule ->
                    ListItem(
                        headlineContent = { Text(rule.title) },
                        supportingContent = { Text("${money(rule.amountMinor)} · ${when(rule.interval) { "DAY" -> "каждые дни"; "WEEK" -> "каждые недели"; "MONTH" -> "каждые месяцы"; else -> "каждые годы" }} · следующая дата ${SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date(rule.nextRunAt))}") },
                        trailingContent = { Row(verticalAlignment = Alignment.CenterVertically) { Text(if (rule.active) "Вкл." else "Выкл."); DeleteAction { vm.deleteRecurringRule(rule.id) } } }
                    )
                }
            }
        }
    }
    if (recurringDialog) RecurringRuleDialog(vm, onError, { recurringDialog = false })
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Запланированная операция") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(kind == "Доход", { kind = "Доход" }, label = { Text("Доход") })
                FilterChip(kind == "Расход", { kind = "Расход" }, label = { Text("Расход") })
            }
            OutlinedTextField(title, { title = it }, label = { Text("Название") })
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") })
            OutlinedTextField(date, { date = it }, label = { Text("Дата ДД.ММ.ГГГГ") })
            OutlinedTextField(note, { note = it }, label = { Text("Комментарий") })
        } },
        confirmButton = { TextButton(onClick = {
            vm.addPlan(title, amount, kind == "Доход", date, note, onError)
            show = false; title = ""; amount = ""; note = ""
        }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = { show = false }) { Text("Отмена") } }
    )
}


@Composable
private fun AnalyticsScreen(
    modifier: Modifier,
    entries: List<FinanceEntry>,
    categories: List<FinanceCategory>
) {
    val income = entries.filter { it.kind == "INCOME" }.sumOf { it.amountMinor }
    val expense = entries.filter { it.kind == "EXPENSE" }.sumOf { it.amountMinor }
    val categoryNames = categories.associate { it.id to it.name }
    val expenseGroups = entries.filter { it.kind == "EXPENSE" }
        .groupBy { it.categoryId }
        .map { (id, rows) -> (id?.let { categoryNames[it] } ?: "Без категории") to rows.sumOf { it.amountMinor } }
        .sortedByDescending { it.second }
    val incomeGroups = entries.filter { it.kind == "INCOME" }
        .groupBy { it.categoryId }
        .map { (id, rows) -> (id?.let { categoryNames[it] } ?: "Без категории") to rows.sumOf { it.amountMinor } }
        .sortedByDescending { it.second }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Аналитика", style = MaterialTheme.typography.headlineSmall)
        Text("Сводка по всем сохранённым операциям", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryTile("Доходы", money(income), Modifier.weight(1f))
            SummaryTile("Расходы", money(expense), Modifier.weight(1f))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Разница доходов и расходов", style = MaterialTheme.typography.titleMedium)
                Text(money(income - expense), style = MaterialTheme.typography.headlineMedium,
                    color = if (income >= expense) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Text("Это результат операций, без начальных остатков счетов", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Расходы по категориям", style = MaterialTheme.typography.titleLarge)
        if (expenseGroups.isEmpty()) EmptyHint("Пока нет расходов для анализа")
        expenseGroups.forEach { (name, amount) ->
            ListItem(
                headlineContent = { Text(name) },
                supportingContent = { Text(money(amount)) },
                trailingContent = {
                    val share = if (expense > 0) (amount * 100 / expense).coerceIn(0, 100).toInt() else 0
                    Text("$share%")
                }
            )
        }
        Text("Доходы по категориям", style = MaterialTheme.typography.titleLarge)
        if (incomeGroups.isEmpty()) EmptyHint("Пока нет доходов для анализа")
        incomeGroups.forEach { (name, amount) ->
            ListItem(headlineContent = { Text(name) }, supportingContent = { Text(money(amount)) })
        }
        Text("Операций учтено: ${entries.size}", style = MaterialTheme.typography.bodySmall)
    }
}


@Composable
private fun CalendarScreen(modifier: Modifier, entries: List<FinanceEntry>, plans: List<PlannedPayment>) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val bounds = remember(monthOffset) {
        val start = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }
        val end = (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        start.timeInMillis to end.timeInMillis
    }
    val monthTitle = remember(monthOffset) {
        SimpleDateFormat("LLLL yyyy", Locale("ru")).format(Date(bounds.first)).replaceFirstChar { it.uppercase(Locale("ru")) }
    }
    val monthEntries = entries.filter { it.occurredAt >= bounds.first && it.occurredAt < bounds.second }
    val monthPlans = plans.filter { !it.paid && it.dueAt >= bounds.first && it.dueAt < bounds.second }
    val rows = (monthEntries.map { Triple(it.occurredAt, it.title, if (it.kind == "INCOME") it.amountMinor else -it.amountMinor) } +
        monthPlans.map { Triple(it.dueAt, "План: " + it.title, if (it.kind == "INCOME") it.amountMinor else -it.amountMinor) }).sortedBy { it.first }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Календарь операций", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { monthOffset-- }) { Text("‹") }
            Text(monthTitle, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { monthOffset++ }) { Text("›") }
        }
        val income = rows.filter { it.third > 0 }.sumOf { it.third }
        val expense = rows.filter { it.third < 0 }.sumOf { -it.third }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryTile("Доходы", money(income), Modifier.weight(1f))
            SummaryTile("Расходы", money(expense), Modifier.weight(1f))
        }
        if (rows.isEmpty()) EmptyHint("В этом месяце операций и запланированных платежей нет")
        else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(rows, key = { "${it.first}-${it.second}" }) { row ->
                ListItem(
                    headlineContent = { Text(row.second) },
                    supportingContent = { Text(SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date(row.first))) },
                    trailingContent = { Text((if (row.third >= 0) "+" else "−") + money(kotlin.math.abs(row.third)), color = if (row.third >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
                )
            }
        }
    }
}

@Composable
private fun BudgetScreen(
    modifier: Modifier,
    budgets: List<BudgetLimit>,
    entries: List<FinanceEntry>,
    categories: List<FinanceCategory>,
    vm: FinanceViewModel,
    onError: (String) -> Unit
) {
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var period by remember { mutableStateOf("MONTH") }
    val now = Calendar.getInstance()
    val monthStart = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    val weekStart = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Бюджеты и лимиты", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { show = true }) { Icon(Icons.Default.Add, null); Text("Лимит") }
        }
        Text("Расходы за текущий период сравниваются с установленными лимитами.", style = MaterialTheme.typography.bodySmall)
        if (budgets.isEmpty()) EmptyHint("Лимитов пока нет. Создай первый бюджет.")
        budgets.forEach { budget ->
            val start = if (budget.period == "WEEK") weekStart else monthStart
            val spent = entries.filter { it.kind == "EXPENSE" && it.occurredAt >= start && (budget.categoryId == null || it.categoryId == budget.categoryId) }
                .sumOf { it.amountMinor }
            val ratio = spent.toDouble() / budget.amountMinor.toDouble()
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(budget.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        DeleteAction { vm.deleteBudget(budget.id) }
                    }
                    Text((budget.categoryId?.let { id -> categories.firstOrNull { it.id == id }?.name } ?: "Все категории") + " · " + if (budget.period == "WEEK") "Неделя" else "Месяц")
                    Text("Потрачено: ${money(spent)} из ${money(budget.amountMinor)}")
                    LinearProgressIndicator(progress = { ratio.coerceIn(0.0, 1.0).toFloat() }, modifier = Modifier.fillMaxWidth(), color = if (ratio > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Text(if (ratio > 1) "Превышение на ${money(spent - budget.amountMinor)}" else "Осталось ${money(budget.amountMinor - spent)}", color = if (ratio > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Новый лимит") },
        text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название бюджета") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма лимита, ₽") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(period == "MONTH", { period = "MONTH" }, label = { Text("Месяц") })
                FilterChip(period == "WEEK", { period = "WEEK" }, label = { Text("Неделя") })
            }
            Text("Категория (необязательно)", style = MaterialTheme.typography.labelLarge)
            FilterChip(categoryId == null, { categoryId = null }, label = { Text("Все расходы") })
            categories.filter { it.kind != "INCOME" }.forEach { category ->
                FilterChip(categoryId == category.id, { categoryId = category.id }, label = { Text(category.name) })
            }
        } },
        confirmButton = { TextButton(onClick = { vm.addBudget(name, categoryId, amount, period, onError); show = false }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = { show = false }) { Text("Отмена") } }
    )
}

@Composable
private fun RecurringRuleDialog(vm: FinanceViewModel, onError: (String) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var income by remember { mutableStateOf(false) }
    var interval by remember { mutableStateOf("MONTH") }
    var count by remember { mutableStateOf("1") }
    var date by remember { mutableStateOf(SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date())) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Повторяющаяся операция") },
        text = { Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(!income, { income = false }, label = { Text("Расход") })
                FilterChip(income, { income = true }, label = { Text("Доход") })
            }
            OutlinedTextField(title, { title = it }, label = { Text("Название") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, singleLine = true)
            Text("Повторять", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("DAY" to "Дни", "WEEK" to "Недели", "MONTH" to "Месяцы", "YEAR" to "Годы").forEach { (key, label) ->
                    FilterChip(interval == key, { interval = key }, label = { Text(label) })
                }
            }
            OutlinedTextField(count, { count = it }, label = { Text("Каждые N интервалов") }, singleLine = true)
            OutlinedTextField(date, { date = it }, label = { Text("Первая дата ДД.ММ.ГГГГ") }, singleLine = true)
            OutlinedTextField(note, { note = it }, label = { Text("Комментарий") })
            Text("При запуске приложения просроченные повторения будут добавлены в план будущих операций.", style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = { vm.addRecurring(title, amount, income, interval, count, date, note, onError); onDismiss() }) { Text("Создать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}


@Composable
private fun ReceiptScreen(modifier: Modifier, vm: FinanceViewModel, onError: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<ReceiptScanResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Покупка по чеку") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date())) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true
            result = null
            scope.launch {
                runCatching { ReceiptProcessor.scan(context, uri) }
                    .onSuccess { scan ->
                        result = scan
                        scan.fiscalAmountMinor?.let { amount = BigDecimal.valueOf(it, 2).toPlainString() }
                    }
                    .onFailure { onError(it.message ?: "Не удалось распознать чек") }
                busy = false
            }
        }
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Сканирование чека", style = MaterialTheme.typography.headlineSmall)
        Text("Выбери фотографию чека. ПСРД попробует прочитать QR-код и распознать русский текст прямо на устройстве.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { picker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) "Распознаю чек…" else "Выбрать фото чека")
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        result?.let { scan ->
            Text("QR-код", style = MaterialTheme.typography.titleMedium)
            Text(scan.qrText ?: "QR-код не найден на фотографии", style = MaterialTheme.typography.bodySmall)
            Text(if (scan.fiscalAmountMinor != null) "Сумма из QR: ${money(scan.fiscalAmountMinor)}" else "Сумма из QR не извлечена — введи её вручную")
            Text("Распознанный текст", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(scan.recognizedText, {}, modifier = Modifier.fillMaxWidth(), readOnly = true, minLines = 5)
            HorizontalDivider()
            Text("Проверь данные перед добавлением в расходы", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(title, { title = it }, label = { Text("Название операции") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(date, { date = it }, label = { Text("Дата ДД.ММ.ГГГГ") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                vm.add(title, amount, false, null, null, "Добавлено по фото чека", date, onError)
            }, enabled = amount.isNotBlank() && title.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text("Добавить расход")
            }
        }
    }
}
