package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.CreditTransaction
import com.example.model.Customer
import com.example.model.OverpaymentAction
import com.example.model.RepaymentMethod
import com.example.model.StoreConfig
import com.example.model.StoreConstants
import com.example.ui.components.OwnerConfirmDeleteDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusSuccess
import com.example.viewmodel.SuperetteViewModel

private enum class CustomerFilter(val label: String) {
    ALL("الكل"),
    OVER_LIMIT("متجاوزو الحد"),
    OVERDUE("متأخرون"),
}

@Composable
fun CustomersScreen(
    viewModel: SuperetteViewModel,
    customers: List<Customer>,
    creditTransactions: List<CreditTransaction>,
    storeConfig: StoreConfig,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CustomerFilter.ALL) }
    var showCustomerEditor by remember { mutableStateOf<Customer?>(null) }
    var creatingCustomer by remember { mutableStateOf(false) }
    var statementCustomer by remember { mutableStateOf<Customer?>(null) }
    var debtDialogCustomer by remember { mutableStateOf<Customer?>(null) }
    var paymentDialogCustomer by remember { mutableStateOf<Customer?>(null) }
    var deletingTx by remember { mutableStateOf<CreditTransaction?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }

    val totalDebt = remember(customers) {
        customers.sumOf { it.debtBalanceDa.coerceAtLeast(0.0) }
    }
    val overLimitCount = remember(customers) { customers.count { it.exceedsLimit } }
    val overdueCount = remember(customers, storeConfig) {
        customers.count { it.isOverdue(storeConfig.overdueDaysThreshold) }
    }

    val filtered = remember(search, filter, customers, storeConfig) {
        val q = search.trim()
        customers.filter { c ->
            val matchQuery = q.isEmpty() ||
                c.name.contains(q, ignoreCase = true) ||
                c.phone.contains(q, ignoreCase = true)
            val matchFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.OVER_LIMIT -> c.exceedsLimit
                CustomerFilter.OVERDUE -> c.isOverdue(storeConfig.overdueDaysThreshold)
            }
            matchQuery && matchFilter
        }
    }

    // Keep statementCustomer synced with latest snapshot
    val activeStatementCustomer = remember(statementCustomer, customers) {
        statementCustomer?.let { sel -> customers.firstOrNull { it.id == sel.id } ?: sel }
    }

    if (creatingCustomer || showCustomerEditor != null) {
        CustomerEditorDialog(
            initial = showCustomerEditor,
            defaultLimitDa = storeConfig.defaultCreditLimitDa,
            onDismiss = {
                creatingCustomer = false
                showCustomerEditor = null
            },
            onSave = { name, phone, limit ->
                viewModel.upsertCustomer(
                    existing = showCustomerEditor,
                    name = name,
                    phone = phone,
                    creditLimitDa = limit,
                ) {
                    creatingCustomer = false
                    showCustomerEditor = null
                }
            },
        )
    }

    if (activeStatementCustomer != null) {
        val custTxs = remember(activeStatementCustomer, creditTransactions) {
            creditTransactions.filter { it.customerId == activeStatementCustomer.id }
        }
        CustomerStatementDialog(
            customer = activeStatementCustomer,
            transactions = custTxs,
            overdueThreshold = storeConfig.overdueDaysThreshold,
            onDismiss = { statementCustomer = null },
            onEditCustomer = { showCustomerEditor = activeStatementCustomer },
            onAddDebt = { debtDialogCustomer = activeStatementCustomer },
            onPayDebt = { paymentDialogCustomer = activeStatementCustomer },
            onDeleteTx = { tx -> deletingTx = tx },
        )
    }

    if (debtDialogCustomer != null) {
        val cust = debtDialogCustomer!!
        RecordManualDebtDialog(
            customer = cust,
            onDismiss = { debtDialogCustomer = null },
            onConfirm = { amount, note ->
                viewModel.recordManualDebt(cust, amount, note) {
                    debtDialogCustomer = null
                }
            },
        )
    }

    if (paymentDialogCustomer != null) {
        val cust = paymentDialogCustomer!!
        RecordPaymentDialog(
            customer = cust,
            onDismiss = { paymentDialogCustomer = null },
            onConfirm = { amount, method, overAction, note ->
                viewModel.recordDebtPayment(cust, amount, method, overAction, note) {
                    paymentDialogCustomer = null
                }
            },
        )
    }

    if (deletingTx != null) {
        val tx = deletingTx!!
        OwnerConfirmDeleteDialog(
            title = "حذف عملية كريدي",
            description = "سيتم حذف حركة بقيمة ${StoreConstants.formatDa(tx.amountDa)} للزبون ${tx.customerName} وتعديل الرصيد وحفظها في سجل الحذف.",
            pinError = pinError,
            onDismiss = {
                deletingTx = null
                pinError = null
            },
            onConfirm = { pin, reason ->
                viewModel.deleteCreditTxWithOwnerPin(
                    tx = tx,
                    enteredPin = pin,
                    reason = reason,
                    onSuccess = {
                        deletingTx = null
                        pinError = null
                    },
                    onInvalidPin = {
                        pinError = "رمز صاحب المحل غير صحيح."
                    },
                )
            },
        )
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { creatingCustomer = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("add_customer_fab"),
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "إضافة زبون جديد")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Credit Summary Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "إجمالي الديون (الكريدي)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = StoreConstants.formatDa(totalDebt),
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "متجاوزو الحد: $overLimitCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (overLimitCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "متأخرون (+${storeConfig.overdueDaysThreshold} يوم): $overdueCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (overdueCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("ابحث عن زبون بالاسم أو الهاتف...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CustomerFilter.entries.forEach { f ->
                    val count = when (f) {
                        CustomerFilter.ALL -> customers.size
                        CustomerFilter.OVER_LIMIT -> overLimitCount
                        CustomerFilter.OVERDUE -> overdueCount
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} ($count)") },
                    )
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "سجل الكريدي فارغ",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "أضف زبوناً جديداً لتسجيل الديون والتسديدات ومراقبة حد الكريدي بدقة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                ) {
                    items(filtered, key = { it.id }) { cust ->
                        val overdue = cust.isOverdue(storeConfig.overdueDaysThreshold)
                        Card(
                            onClick = { statementCustomer = cust },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cust.name,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        if (cust.phone.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.Phone,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = cust.phone,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        color = when {
                                            cust.debtBalanceDa > 0.0 -> MaterialTheme.colorScheme.secondaryContainer
                                            cust.debtBalanceDa < 0.0 -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = if (cust.debtBalanceDa < 0.0) {
                                                "رصيد مسبق ${StoreConstants.formatDa(-cust.debtBalanceDa)}"
                                            } else {
                                                StoreConstants.formatDa(cust.debtBalanceDa)
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }

                                if (cust.exceedsLimit || overdue) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (cust.exceedsLimit) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.WarningAmber,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "تجاوز الحد (${StoreConstants.formatDa(cust.creditLimitDa)})",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                    )
                                                }
                                            }
                                        }
                                        if (overdue) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Schedule,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "متأخر عن السداد",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "آخر عملية: ${StoreConstants.formatShortDate(cust.lastTransactionAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { debtDialogCustomer = cust },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("دين +", style = MaterialTheme.typography.labelMedium)
                                        }
                                        Button(
                                            onClick = { paymentDialogCustomer = cust },
                                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("تسديد", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerEditorDialog(
    initial: Customer?,
    defaultLimitDa: Double,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, limit: Double) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var limitText by remember {
        mutableStateOf(
            StoreConstants.formatQty(initial?.creditLimitDa ?: defaultLimitDa)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة زبون جديد" else "تعديل بيانات الزبون") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الزبون *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف (اختياري)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("حد الدين المسموح (DA)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val limit = limitText.toDoubleOrNull() ?: defaultLimitDa
                    if (name.isNotBlank()) {
                        onSave(name.trim(), phone.trim(), limit.coerceAtLeast(0.0))
                    }
                },
                enabled = name.isNotBlank(),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun CustomerStatementDialog(
    customer: Customer,
    transactions: List<CreditTransaction>,
    overdueThreshold: Long,
    onDismiss: () -> Unit,
    onEditCustomer: () -> Unit,
    onAddDebt: () -> Unit,
    onPayDebt: () -> Unit,
    onDeleteTx: (CreditTransaction) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("كشف زبون: ${customer.name}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "الرصيد: ${StoreConstants.formatDa(customer.debtBalanceDa)} | الحد: ${StoreConstants.formatDa(customer.creditLimitDa)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (customer.exceedsLimit || customer.isOverdue(overdueThreshold)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                IconButton(onClick = onEditCustomer) {
                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل الزبون")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Table header: التاريخ | العملية | المبلغ | الرصيد
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text("التاريخ", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1.1f))
                        Text("العملية", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1.1f))
                        Text("المبلغ", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text("الرصيد", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                }

                if (transactions.isEmpty()) {
                    Text(
                        text = "لا توجد حركات مسجلة لهذا الزبون بعد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(transactions, key = { it.id }) { tx ->
                            val opLabel = when (tx.txType) {
                                "DEBT" -> "دين"
                                "PAYMENT" -> "تسديد"
                                else -> "إرجاع"
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = StoreConstants.formatShortDate(tx.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1.1f),
                                        )
                                        Text(
                                            text = opLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (tx.txType == "DEBT") MaterialTheme.colorScheme.secondary else StatusSuccess,
                                            modifier = Modifier.weight(0.9f),
                                        )
                                        Text(
                                            text = StoreConstants.formatQty(tx.amountDa),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = StoreConstants.formatQty(tx.balanceAfterDa),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { onDeleteTx(tx) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "حذف العملية",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    if (tx.itemsNote.isNotBlank()) {
                                        Text(
                                            text = tx.itemsNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onAddDebt,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تسجيل دين")
                    }
                    Button(
                        onClick = onPayDebt,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تسديد")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

@Composable
private fun RecordManualDebtDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onConfirm: (amountDa: Double, note: String) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amountVal = amountText.toDoubleOrNull() ?: 0.0
    val projected = customer.debtBalanceDa + amountVal
    val exceeds = customer.creditLimitDa > 0.0 && projected > customer.creditLimitDa

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل دين على ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "الرصيد الحالي: ${StoreConstants.formatDa(customer.debtBalanceDa)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (DA)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("المنتجات المأخوذة أو ملاحظة") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (amountVal > 0.0) {
                    Text(
                        text = "الرصيد الجديد سيكون: ${StoreConstants.formatDa(projected)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (exceeds) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
                if (exceeds) {
                    Text(
                        text = "تنبيه: سيتجاوز الزبون حد الدين المسموح (${StoreConstants.formatDa(customer.creditLimitDa)}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amountVal, note) },
                enabled = amountVal > 0.0,
            ) {
                Text("حفظ الدين")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun RecordPaymentDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onConfirm: (
        amountDa: Double,
        method: RepaymentMethod,
        overpaymentAction: OverpaymentAction,
        note: String,
    ) -> Unit,
) {
    var amountText by remember {
        mutableStateOf(
            if (customer.debtBalanceDa > 0.0) StoreConstants.formatQty(customer.debtBalanceDa) else ""
        )
    }
    var method by remember { mutableStateOf(RepaymentMethod.CASH) }
    var overpaymentAction by remember { mutableStateOf(OverpaymentAction.RETURN_CHANGE) }
    var note by remember { mutableStateOf("") }

    val paidVal = amountText.toDoubleOrNull() ?: 0.0
    val isOverpaying = paidVal > customer.debtBalanceDa && paidVal > 0.0
    val excess = (paidVal - customer.debtBalanceDa).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسديد دين: ${customer.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "الدين الحالي: ${StoreConstants.formatDa(customer.debtBalanceDa)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ المدفوع (DA)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("طريقة الدفع:", style = MaterialTheme.typography.labelLarge)
                RepaymentMethod.entries.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { method = m },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = method == m, onClick = { method = m })
                        Text(m.labelAr, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (isOverpaying) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "دفع الزبون مبلغاً أكبر من دينه بفارق ${StoreConstants.formatDa(excess)}. كيف تريد التعامل مع الفرق؟",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { overpaymentAction = OverpaymentAction.RETURN_CHANGE },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = overpaymentAction == OverpaymentAction.RETURN_CHANGE,
                                    onClick = { overpaymentAction = OverpaymentAction.RETURN_CHANGE },
                                )
                                Text("إرجاع الباقي للزبون (الرصيد = 0 DA)", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { overpaymentAction = OverpaymentAction.KEEP_AS_ADVANCE },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = overpaymentAction == OverpaymentAction.KEEP_AS_ADVANCE,
                                    onClick = { overpaymentAction = OverpaymentAction.KEEP_AS_ADVANCE },
                                )
                                Text("الاحتفاظ بالفرق كرصيد مسبق للزبون", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else if (paidVal > 0.0) {
                    Text(
                        text = "الرصيد المتبقي بعد التسديد: ${StoreConstants.formatDa((customer.debtBalanceDa - paidVal).coerceAtLeast(0.0))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusSuccess,
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(paidVal, method, overpaymentAction, note) },
                enabled = paidVal > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
            ) {
                Text("تأكيد التسديد")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
