package com.bankflow.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.bankflow.app.data.db.BankFlowDatabase
import com.bankflow.app.data.entity.CategoryEntity
import com.bankflow.app.data.entity.MerchantRuleEntity
import com.bankflow.app.data.entity.TransactionEntity
import com.bankflow.app.domain.CategoryClassifier
import com.bankflow.app.notification.NotificationActionReceiver
import com.bankflow.app.notification.TransactionNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compact dialog-themed activity triggered directly by the notification OTHER action.
 * Dynamically loads all Room categories, allows inline creation of new categories,
 * saves the chosen category, records a local MerchantRule correction, and closes cleanly.
 */
class QuickCategoryPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val txnId = intent.getLongExtra(NotificationActionReceiver.EXTRA_TXN_ID, -1L)
        if (txnId <= 0L) {
            finish()
            return
        }

        val db = BankFlowDatabase.getInstance(this)
        setContent {
            val categories by db.categoryDao().observeAll().collectAsState(initial = emptyList())
            var transaction by remember { mutableStateOf<TransactionEntity?>(null) }
            var newCategoryName by remember { mutableStateOf("") }
            var showCreateForm by remember { mutableStateOf(false) }

            LaunchedEffect(txnId) {
                transaction = withContext(Dispatchers.IO) { db.transactionDao().getById(txnId) }
            }

            MaterialTheme {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Select Category", style = MaterialTheme.typography.titleMedium)
                        transaction?.let { txn ->
                            Text(
                                text = "${txn.merchantName} · ₹${txn.amount} · ${txn.bankName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(12.dp))

                        if (!showCreateForm) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.heightIn(max = 320.dp)
                            ) {
                                items(categories, key = { it.id }) { cat ->
                                    OutlinedButton(
                                        onClick = { applyCategoryAndFinish(db, transaction, cat.id) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(cat.name, maxLines = 1)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = { showCreateForm = true }) {
                                Text("+ Create New Category")
                            }
                        } else {
                            OutlinedTextField(
                                value = newCategoryName,
                                onValueChange = { newCategoryName = it },
                                label = { Text("New category name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showCreateForm = false }) { Text("Back") }
                                Button(onClick = {
                                    val trimmed = newCategoryName.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val customId = "cat_custom_${System.currentTimeMillis()}"
                                        lifecycleScope.launch(Dispatchers.IO) {
                                            db.categoryDao().upsert(
                                                CategoryEntity(customId, trimmed, "Tag", "#0F766E", false, "EXPENSE")
                                            )
                                            applyCategoryAndFinish(db, transaction, customId)
                                        }
                                    }
                                }) { Text("Save & Apply") }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyCategoryAndFinish(
        db: BankFlowDatabase,
        txn: TransactionEntity?,
        categoryId: String
    ) {
        if (txn == null) return
        lifecycleScope.launch(Dispatchers.IO) {
            db.transactionDao().confirmWithCategory(txn.id, categoryId)
            val normalized = CategoryClassifier.normalize(txn.merchantName)
            if (normalized.isNotBlank() && normalized != "UNKNOWN") {
                val existing = db.merchantRuleDao().findUserRule(normalized)
                db.merchantRuleDao().upsert(
                    MerchantRuleEntity(
                        id = existing?.id ?: 0,
                        normalizedMerchant = normalized,
                        categoryId = categoryId,
                        source = "USER_CORRECTION",
                        hitCount = (existing?.hitCount ?: 0) + 1,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            TransactionNotificationManager.cancel(this@QuickCategoryPickerActivity, txn.id)
            withContext(Dispatchers.Main) { finish() }
        }
    }
}
