package com.bankflow.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bankflow.app.ui.viewmodel.BankFlowViewModel

@Composable
fun BankFlowScreenRouter(dest: BottomDest, vm: BankFlowViewModel) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val prefs by vm.preferences.collectAsState()

    val nonTransfers = remember(transactions) { transactions.filterNot { it.isSelfTransfer } }
    val totalIncome = nonTransfers.filter { it.type == "CREDIT" }.sumOf { it.amount }
    val totalExpense = nonTransfers.filter { it.type == "DEBIT" }.sumOf { it.amount }

    when (dest) {
        BottomDest.Home -> LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Net Cash Flow", style = MaterialTheme.typography.labelMedium)
                        Text("₹${totalIncome - totalExpense}", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Income: +₹$totalIncome · Expenses: -₹$totalExpense")
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = vm::simulateTestSms) {
                            Text("Test Sample Bank SMS Notification")
                        }
                    }
                }
            }
            items(transactions.take(10), key = { it.id }) { txn ->
                ListItem(
                    headlineContent = { Text(txn.merchantName) },
                    supportingContent = { Text("${txn.bankName} · ${txn.paymentMethod} · ${txn.status}") },
                    trailingContent = {
                        Text(if (txn.type == "CREDIT") "+₹${txn.amount}" else "-₹${txn.amount}")
                    }
                )
                HorizontalDivider()
            }
        }
        BottomDest.Transactions -> LazyColumn(contentPadding = PaddingValues(16.dp)) {
            items(transactions, key = { it.id }) { txn ->
                ListItem(
                    headlineContent = { Text(txn.merchantName) },
                    supportingContent = { Text("${txn.bankName} ${txn.maskedAccount} · ${txn.paymentMethod}") },
                    trailingContent = { Text("₹${txn.amount}") }
                )
                HorizontalDivider()
            }
        }
        BottomDest.Analytics -> Column(modifier = Modifier.padding(16.dp)) {
            Text("Analytics & Reports", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text("Total Income: ₹$totalIncome")
            Text("Total Expenses: ₹$totalExpense")
        }
        BottomDest.Categories -> LazyColumn(contentPadding = PaddingValues(16.dp)) {
            items(categories, key = { it.id }) { cat ->
                ListItem(headlineContent = { Text(cat.name) }, supportingContent = { Text(cat.kind) })
                HorizontalDivider()
            }
        }
        BottomDest.Settings -> Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Settings", style = MaterialTheme.typography.titleLarge)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Transaction Confirmation Notifications")
                Switch(checked = prefs.confirmationNotificationsEnabled, onCheckedChange = vm::toggleNotifications)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Dark Theme")
                Switch(checked = prefs.darkTheme, onCheckedChange = vm::toggleDarkTheme)
            }
            Button(onClick = vm::simulateTestSms) { Text("Send Test SMS Notification") }
            OutlinedButton(onClick = vm::clearAllLocalData) { Text("Clear Local Data") }
        }
    }
}
