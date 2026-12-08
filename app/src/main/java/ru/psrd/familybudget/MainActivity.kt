package ru.psrd.familybudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.psrd.familybudget.data.FinanceEntry
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PsrdApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PsrdApp(vm: FinanceViewModel = viewModel()) {
    var showEntry by remember { mutableStateOf(false) }
    val entries by vm.entries.collectAsState()
    val balance by vm.balance.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = {
                Column {
                    Text("ПСРД")
                    Text("Семейный бюджет", style = MaterialTheme.typography.labelSmall)
                }
            }) },
            floatingActionButton = {
                FloatingActionButton(onClick = { showEntry = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить запись")
                }
            }
        ) { padding ->
            if (showEntry) {
                EntryForm(
                    modifier = Modifier.padding(padding),
                    onClose = { showEntry = false },
                    onSave = { title, amount, income ->
                        vm.add(title, amount, income) { error = it }
                        showEntry = false
                    }
                )
            } else {
                HomeScreen(
                    modifier = Modifier.padding(padding),
                    balance = balance,
                    entries = entries,
                    onAdd = { showEntry = true },
                    onDelete = vm::delete
                )
            }
            error?.let {
                AlertDialog(
                    onDismissRequest = { error = null },
                    confirmButton = { TextButton(onClick = { error = null }) { Text("Понятно") } },
                    title = { Text("Проверка записи") },
                    text = { Text(it) }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    balance: Long,
    entries: List<FinanceEntry>,
    onAdd: () -> Unit,
    onDelete: (String) -> Unit
) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Текущий баланс", style = MaterialTheme.typography.titleMedium)
        Text(money(balance), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(20.dp))
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Пока нет записей", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text("Создай свои категории и операции самостоятельно. Ничего не заполнено заранее.")
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onAdd) { Text("Добавить первую запись") }
                }
            }
        } else {
            Text("История операций", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(if (entry.kind == "INCOME") "Доход" else "Расход",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                (if (entry.kind == "INCOME") "+" else "−") + money(entry.amountMinor),
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { onDelete(entry.id) }) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryForm(
    modifier: Modifier,
    onClose: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var kind by remember { mutableStateOf("Расход") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Новая запись", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Доход", "Расход").forEach { value ->
                FilterChip(selected = kind == value, onClick = { kind = value }, label = { Text(value) })
            }
        }
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("Название — введи сам") }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = amount, onValueChange = { amount = it },
            label = { Text("Сумма в рублях") }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onSave(title, amount, kind == "Доход") },
            enabled = title.isNotBlank() && amount.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Сохранить") }
        TextButton(onClick = onClose) { Text("Отмена") }
    }
}

private fun money(minor: Long): String {
    val value = minor / 100.0
    return NumberFormat.getCurrencyInstance(Locale("ru", "RU")).format(value)
}
