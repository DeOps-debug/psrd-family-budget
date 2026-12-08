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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.psrd.familybudget.data.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PsrdApp() }
    }
}

private enum class Section(val title: String) {
    HOME("Обзор"), OPERATIONS("Операции"), PLAN("План"), DIRECTORY("Справочники"), DEBTS("Долги"), GOALS("Цели"), ANALYTICS("Аналитика")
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

    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Column {
                Text("ПСРД")
                Text("Семейный бюджет", style = MaterialTheme.typography.labelSmall)
            } }) },
            bottomBar = {
                NavigationBar {
                    Section.values().forEach { item ->
                        val icon = when (item) {
                            Section.HOME -> Icons.Default.Home
                            Section.OPERATIONS -> Icons.Default.ReceiptLong
                            Section.PLAN -> Icons.Default.EventNote
                            Section.DIRECTORY -> Icons.Default.Category
                            Section.DEBTS -> Icons.Default.AccountBalanceWallet
                            Section.GOALS -> Icons.Default.Flag
                            Section.ANALYTICS -> Icons.Default.Assessment
                        }
                        NavigationBarItem(
                            selected = section == item,
                            onClick = { section = item },
                            icon = { Icon(icon, contentDescription = item.title) },
                            label = { Text(item.title) }
                        )
                    }
                }
            }
        ) { padding ->
            when (section) {
                Section.HOME -> OverviewScreen(Modifier.padding(padding), balance, entries, accounts, debts, goals, { section = Section.OPERATIONS }, { uri -> vm.exportBackup(uri) { error = it } }, { uri -> vm.restoreBackup(uri) { error = it } })
                Section.OPERATIONS -> OperationsScreen(Modifier.padding(padding), entries, categories, accounts, vm, { error = it })
                Section.PLAN -> PlanScreen(Modifier.padding(padding), plans, vm, { error = it })
                Section.DIRECTORY -> DirectoryScreen(Modifier.padding(padding), categories, accounts, vm, { error = it })
                Section.DEBTS -> DebtsScreen(Modifier.padding(padding), debts, vm, { error = it })
                Section.GOALS -> GoalsScreen(Modifier.padding(padding), goals, vm, { error = it })
                Section.ANALYTICS -> AnalyticsScreen(Modifier.padding(padding), entries, categories)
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        categories.forEach { ListItem(headlineContent = { Text(it.name) }, supportingContent = { Text(when(it.kind) { "INCOME" -> "Доходы"; "EXPENSE" -> "Расходы"; else -> "Доходы и расходы" }) }) }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Мои счета", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { dialog = "account"; name = ""; opening = "0" }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (accounts.isEmpty()) EmptyHint("Счета пока не добавлены")
        accounts.forEach { ListItem(headlineContent = { Text(it.name) }, supportingContent = { Text("Начальный остаток: ${money(it.openingBalanceMinor)}") }) }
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
            Button(onClick = { show = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (debts.isEmpty()) EmptyHint("Долгов и обязательств пока нет. Добавляй только свои.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(debts, key = { it.id }) { debt ->
                var payDialog by remember { mutableStateOf(false) }
                var payment by remember { mutableStateOf("") }
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(debt.name, style = MaterialTheme.typography.titleMedium)
                    if (debt.creditor.isNotBlank()) Text(debt.creditor)
                    Text("Остаток: \${money(debt.remainingAmountMinor)}")
                    debt.paymentDay?.let { Text("День платежа: $it") }
                    if (debt.note.isNotBlank()) Text(debt.note, style = MaterialTheme.typography.bodySmall)
                    if (debt.remainingAmountMinor > 0) OutlinedButton(onClick = { payDialog = true }) { Text("Внести платёж") }
                    else Text("Обязательство закрыто", color = MaterialTheme.colorScheme.primary)
                } }
                if (payDialog) AlertDialog(
                    onDismissRequest = { payDialog = false },
                    title = { Text("Погашение: \${debt.name}") },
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
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(goals, key = { it.id }) { goal ->
                var contributionDialog by remember { mutableStateOf(false) }
                var contribution by remember { mutableStateOf("") }
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(goal.name, style = MaterialTheme.typography.titleMedium)
                    Text("Нужно накопить: \${money(goal.targetAmountMinor)}")
                    LinearProgressIndicator(
                        progress = { (goal.savedAmountMinor.toFloat() / goal.targetAmountMinor.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Накоплено: \${money(goal.savedAmountMinor)}")
                    OutlinedButton(onClick = { contributionDialog = true }) { Text("Добавить к накоплениям") }
                } }
                if (contributionDialog) AlertDialog(
                    onDismissRequest = { contributionDialog = false },
                    title = { Text("Пополнение цели: \${goal.name}") },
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
private fun PlanScreen(modifier: Modifier, plans: List<PlannedPayment>, vm: FinanceViewModel, onError: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf("Расход") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date())) }
    var note by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("План доходов и расходов", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { show = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        Text("Запланированные операции не меняют текущий баланс, пока ты не отметишь их выполненными.", style = MaterialTheme.typography.bodySmall)
        if (plans.isEmpty()) EmptyHint("План пока пуст. Добавь ожидаемый доход или будущий платёж.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        if (plan.paid) Text("Выполнено", color = MaterialTheme.colorScheme.primary)
                        else OutlinedButton(onClick = { vm.markPlanPaid(plan, onError) }) { Text("Отметить выполненным") }
                    }
                }
            }
        }
    }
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
