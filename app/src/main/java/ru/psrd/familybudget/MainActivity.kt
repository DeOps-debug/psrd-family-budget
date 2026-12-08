package ru.psrd.familybudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PsrdApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PsrdApp() {
    var showEntry by remember { mutableStateOf(false) }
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
            if (showEntry) EntryDraft(Modifier.padding(padding)) { showEntry = false }
            else EmptyHome(Modifier.padding(padding)) { showEntry = true }
        }
    }
}

@Composable
private fun EmptyHome(modifier: Modifier = Modifier, onAdd: () -> Unit) {
    Column(modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Начните с чистого листа", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Здесь будут ваши доходы, расходы, обязательства и баланс. Никакие категории и суммы не добавляются заранее.")
        Spacer(Modifier.height(20.dp))
        Button(onClick = onAdd) { Text("Добавить первую запись") }
    }
}

@Composable
private fun EntryDraft(modifier: Modifier = Modifier, onClose: () -> Unit) {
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
        OutlinedTextField(title, { title = it }, label = { Text("Название — введи сам") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(amount, { amount = it }, label = { Text("Сумма") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text("Черновик интерфейса. Постоянное сохранение будет подключено к локальной базе данных.")
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onClose) { Text("Назад") }
    }
}
