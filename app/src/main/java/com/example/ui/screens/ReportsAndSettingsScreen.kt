package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AuditLog
import com.example.model.CreditTransaction
import com.example.model.Invoice
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.StoreConstants
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusSuccess
import com.example.viewmodel.SuperetteViewModel

@Composable
fun ReportsAndSettingsScreen(
    viewModel: SuperetteViewModel,
    storeConfig: StoreConfig,
    products: List<Product>,
    invoices: List<Invoice>,
    creditTransactions: List<CreditTransaction>,
    auditLogs: List<AuditLog>,
    modifier: Modifier = Modifier,
) {
    val todayKey = remember { StoreConstants.todayDayKey() }
    val todayInvoices = remember(invoices, todayKey) { invoices.filter { it.dayKey == todayKey } }
    val todayTxs = remember(creditTransactions, todayKey) { creditTransactions.filter { it.dayKey == todayKey } }

    val cashToday = remember(todayInvoices) {
        todayInvoices.filter { it.paymentMethod == "CASH" }.sumOf { it.totalDa }
    }
    val newDebtsToday = remember(todayTxs) {
        todayTxs.filter { it.txType == "DEBT" }.sumOf { it.amountDa }
    }
    val repaymentsToday = remember(todayTxs) {
        todayTxs.filter { it.txType == "PAYMENT" }.sumOf { it.amountDa }
    }
    val lowStockProducts = remember(products) { products.filter { it.isLowStock } }

    var storeName by remember { mutableStateOf(storeConfig.storeName) }
    var region by remember { mutableStateOf(storeConfig.region) }
    var defaultLimitText by remember { mutableStateOf(StoreConstants.formatQty(storeConfig.defaultCreditLimitDa)) }
    var overdueDaysText by remember { mutableStateOf(storeConfig.overdueDaysThreshold.toString()) }
    var ownerPin by remember { mutableStateOf(storeConfig.ownerPin) }

    LaunchedEffect(storeConfig) {
        storeName = storeConfig.storeName
        region = storeConfig.region
        defaultLimitText = StoreConstants.formatQty(storeConfig.defaultCreditLimitDa)
        overdueDaysText = storeConfig.overdueDaysThreshold.toString()
        ownerPin = storeConfig.ownerPin
    }

    var showEscalationDialog by remember { mutableStateOf(false) }

    if (showEscalationDialog) {
        EscalationDialog(
            onDismiss = { showEscalationDialog = false },
            onSubmit = { title, details ->
                viewModel.submitEscalation(title, details) {
                    showEscalationDialog = false
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Daily Report Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Assessment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("التقرير اليومي ($todayKey)", style = MaterialTheme.typography.titleLarge)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "${todayInvoices.size} فاتورة",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DailyMetricTile(
                            label = "إجمالي النقد",
                            value = StoreConstants.formatDa(cashToday),
                            accentColor = StatusSuccess,
                            modifier = Modifier.weight(1f),
                        )
                        DailyMetricTile(
                            label = "الديون الجديدة",
                            value = StoreConstants.formatDa(newDebtsToday),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DailyMetricTile(
                            label = "التسديدات",
                            value = StoreConstants.formatDa(repaymentsToday),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        DailyMetricTile(
                            label = "قريبة من النفاد",
                            value = "${lowStockProducts.size} منتج",
                            accentColor = if (lowStockProducts.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (lowStockProducts.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "تنبيه النفاد:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        lowStockProducts.take(6).forEach { prod ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(prod.nameAr, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${StoreConstants.formatQty(prod.quantity)} ${prod.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontFamily = JetBrainsMonoFontFamily,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Escalation Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إحالة وتصعيد لصاحب المحل",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "عند خلاف حول دين، فرق في الكمية، أو عطل في الباركود/الطابعة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showEscalationDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("escalate_owner_button"),
                    ) {
                        Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصعيد")
                    }
                }
            }
        }

        // Store Config Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("إعدادات السبيرة", style = MaterialTheme.typography.titleLarge)
                    }

                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("اسم السبيرة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = region,
                        onValueChange = { region = it },
                        label = { Text("المنطقة / الولاية") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = defaultLimitText,
                            onValueChange = { defaultLimitText = it },
                            label = { Text("حد الدين الافتراضي (DA)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = overdueDaysText,
                            onValueChange = { overdueDaysText = it },
                            label = { Text("أيام التأخير للتنبيه") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = ownerPin,
                        onValueChange = { ownerPin = it },
                        label = { Text("رمز تأكيد صاحب المحل للحذف (4+ أرقام)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = {
                            val lim = defaultLimitText.toDoubleOrNull() ?: 5000.0
                            val days = overdueDaysText.toLongOrNull() ?: 15L
                            viewModel.saveStoreConfig(
                                storeName = storeName,
                                region = region,
                                defaultCreditLimitDa = lim,
                                overdueDaysThreshold = days.coerceIn(1L, 365L),
                                ownerPin = ownerPin,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ الإعدادات")
                    }
                }
            }
        }

        // Recent Invoices
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("أحدث الفواتير (${invoices.size})", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (invoices.isEmpty()) {
            item {
                Text(
                    text = "لا توجد فواتير مسجلة بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(invoices.take(8), key = { it.id }) { inv ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (inv.paymentMethod == "CASH") "نقداً" else "كريدي: ${inv.customerName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (inv.paymentMethod == "CASH") StatusSuccess else MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = StoreConstants.formatDa(inv.totalDa),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                        }
                        Text(
                            text = inv.itemsPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${inv.invoiceNumber} • ${StoreConstants.formatDateTime(inv.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Audit & Deletion Logs
        if (auditLogs.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("سجل الحذف والتصعيد (${auditLogs.size})", style = MaterialTheme.typography.titleMedium)
                }
            }
            items(auditLogs.take(10), key = { it.id }) { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(log.targetName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = StoreConstants.formatShortDate(log.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            text = log.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyMetricTile(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = accentColor,
            )
        }
    }
}

@Composable
private fun EscalationDialog(
    onDismiss: () -> Unit,
    onSubmit: (title: String, details: String) -> Unit,
) {
    val presets = listOf(
        "خلاف مع زبون حول دين",
        "اختلاف الكمية بين النظام والرف",
        "عطل في جهاز الباركود أو الطابعة",
        "موقف يحتاج قرار صاحب المحل",
    )
    var title by remember { mutableStateOf(presets.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصعيد لصاحب المحل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("اختر نوع الموقف:", style = MaterialTheme.typography.labelLarge)
                presets.forEach { preset ->
                    AssistChip(
                        onClick = { title = preset },
                        label = { Text(preset) },
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الإحالة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("تفاصيل الموقف") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, details) },
                enabled = title.isNotBlank() && details.isNotBlank(),
            ) {
                Text("إرسال لصاحب المحل")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
