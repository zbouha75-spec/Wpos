package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CartItem
import com.example.model.Customer
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.StoreConstants
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.ProductEditorDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusSuccess
import com.example.viewmodel.ScanLookupResult
import com.example.viewmodel.SuperetteViewModel

@Composable
fun PosScreen(
    viewModel: SuperetteViewModel,
    products: List<Product>,
    customers: List<Customer>,
    storeConfig: StoreConfig,
    cartItems: List<CartItem>,
    scanLookup: ScanLookupResult,
    isBusy: Boolean,
    modifier: Modifier = Modifier,
) {
    var searchOrBarcode by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var showQuickAddBarcode by remember { mutableStateOf<String?>(null) }
    var showCreditCustomerDialog by remember { mutableStateOf(false) }

    val matchingProducts = remember(searchOrBarcode, products) {
        val q = searchOrBarcode.trim()
        if (q.isEmpty()) emptyList()
        else products.filter {
            it.barcode.contains(q, ignoreCase = true) ||
                it.nameAr.contains(q, ignoreCase = true) ||
                it.nameFr.contains(q, ignoreCase = true)
        }.take(6)
    }

    val totalDa = remember(cartItems) { cartItems.sumOf { it.lineTotalDa } }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { code ->
                showScanner = false
                searchOrBarcode = code
                viewModel.scanOrLookupBarcode(code, autoAddToCart = true)
            },
            onDismiss = { showScanner = false },
        )
    }

    if (showQuickAddBarcode != null) {
        ProductEditorDialog(
            prefillBarcode = showQuickAddBarcode!!,
            findDuplicate = { code, ignoreId -> viewModel.findDuplicateBarcodeProduct(code, ignoreId) },
            onDismiss = { showQuickAddBarcode = null },
            onSave = { barcode, nameAr, nameFr, category, pPrice, sPrice, qty, low, unit ->
                viewModel.addProduct(
                    barcode = barcode,
                    nameAr = nameAr,
                    nameFr = nameFr,
                    category = category,
                    purchasePriceDa = pPrice,
                    sellingPriceDa = sPrice,
                    quantity = qty,
                    lowStockThreshold = low,
                    unit = unit,
                    addToCartAfterSave = true,
                    onSuccess = {
                        showQuickAddBarcode = null
                        searchOrBarcode = ""
                    },
                )
            },
        )
    }

    if (showCreditCustomerDialog) {
        SelectCreditCustomerDialog(
            customers = customers,
            invoiceTotalDa = totalDa,
            defaultLimitDa = storeConfig.defaultCreditLimitDa,
            onDismiss = { showCreditCustomerDialog = false },
            onCreateNewCustomer = { name, phone, limit ->
                viewModel.upsertCustomer(
                    existing = null,
                    name = name,
                    phone = phone,
                    creditLimitDa = limit,
                ) { created ->
                    showCreditCustomerDialog = false
                    viewModel.checkoutCredit(created)
                }
            },
            onConfirmCustomer = { selected ->
                showCreditCustomerDialog = false
                viewModel.checkoutCredit(selected)
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Barcode + quick product search row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchOrBarcode,
                onValueChange = { searchOrBarcode = it },
                placeholder = { Text("امسح الباركود أو اكتب اسم المنتج...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (searchOrBarcode.isNotBlank()) {
                            viewModel.scanOrLookupBarcode(searchOrBarcode.trim(), autoAddToCart = true)
                        }
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("pos_barcode_search_input"),
            )
            Button(
                onClick = { showScanner = true },
                modifier = Modifier
                    .height(54.dp)
                    .testTag("pos_scan_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "مسح الباركود بالكاميرا")
                Spacer(modifier = Modifier.width(6.dp))
                Text("مسح")
            }
        }

        // Instant barcode scan lookup card (Name | Price | Available)
        when (scanLookup) {
            is ScanLookupResult.Found -> {
                val p = scanLookup.product
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (scanLookup.stockWarning != null) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${p.displayTitle} | ${StoreConstants.formatDa(p.sellingPriceDa)} | المتوفر: ${StoreConstants.formatQty(p.quantity)} ${p.unit}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (scanLookup.stockWarning != null) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.clearScanLookup() }) {
                                Text("إخفاء")
                            }
                        }
                        if (scanLookup.stockWarning != null) {
                            Text(
                                text = scanLookup.stockWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            is ScanLookupResult.NotFound -> {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الباركود غير مسجل: ${scanLookup.barcode}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "أدخل اسم المنتج وسعره لإضافته فوراً للفاتورة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Button(
                            onClick = { showQuickAddBarcode = scanLookup.barcode },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                        ) {
                            Text("تسجيل سريع")
                        }
                    }
                }
            }

            ScanLookupResult.Idle -> Unit
        }

        // Quick matching chips if typing
        if (matchingProducts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                matchingProducts.forEach { prod ->
                    AssistChip(
                        onClick = {
                            viewModel.addProductToCart(prod, 1.0)
                            searchOrBarcode = ""
                        },
                        label = {
                            Text(
                                "${prod.nameAr} • ${StoreConstants.formatDa(prod.sellingPriceDa)}",
                                maxLines = 1,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }

        // Invoice table header
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "المنتج",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1.8f),
                )
                Text(
                    text = "الكمية",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.2f),
                )
                Text(
                    text = "السعر",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.9f),
                )
                Text(
                    text = "المجموع",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Cart lines or quick-pick empty state
        Box(modifier = Modifier.weight(1f)) {
            if (cartItems.isEmpty()) {
                if (products.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCartCheckout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "الفاتورة جاهزة",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "أضف منتجاتك أولاً من تبويب المنتجات أو امسح باركود منتج جديد لبدء البيع.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        item {
                            Text(
                                text = "إضافة سريعة من المخزون (اضغط للإضافة للفاتورة):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(products.take(12), key = { it.id }) { prod ->
                            Card(
                                onClick = { viewModel.addProductToCart(prod, 1.0) },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${prod.barcode} • المتوفر: ${StoreConstants.formatQty(prod.quantity)} ${prod.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (prod.isLowStock) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = StoreConstants.formatDa(prod.sellingPriceDa),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(cartItems, key = { it.product.id }) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1.7f)) {
                                    Text(
                                        text = item.product.nameAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.product.unit,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Row(
                                    modifier = Modifier.weight(1.3f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    IconButton(
                                        onClick = {
                                            viewModel.updateCartItemQuantity(item.product.id, item.quantity - 1.0)
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (item.quantity <= 1.0) {
                                                Icons.Rounded.DeleteOutline
                                            } else {
                                                Icons.Rounded.Remove
                                            },
                                            contentDescription = "إنقاص الكمية",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = StoreConstants.formatQty(item.quantity),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    IconButton(
                                        onClick = {
                                            viewModel.updateCartItemQuantity(item.product.id, item.quantity + 1.0)
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "زيادة الكمية",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = StoreConstants.formatQty(item.product.sellingPriceDa),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.8f),
                                )

                                Text(
                                    text = StoreConstants.formatDa(item.lineTotalDa),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1.1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Invoice Total & Payment Footer
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "الإجمالي (${cartItems.size} أصناف)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (cartItems.isNotEmpty()) {
                            Text(
                                text = "مسح الفاتورة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable { viewModel.clearCart() },
                            )
                        }
                    }
                    Text(
                        text = StoreConstants.formatDa(totalDa),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { viewModel.checkoutCash() },
                        enabled = cartItems.isNotEmpty() && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("checkout_cash_button"),
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("دفع نقداً")
                    }

                    Button(
                        onClick = { showCreditCustomerDialog = true },
                        enabled = cartItems.isNotEmpty() && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("checkout_credit_button"),
                    ) {
                        Icon(Icons.Rounded.CreditScore, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("دين (كريدي)")
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectCreditCustomerDialog(
    customers: List<Customer>,
    invoiceTotalDa: Double,
    defaultLimitDa: Double,
    onDismiss: () -> Unit,
    onCreateNewCustomer: (name: String, phone: String, limit: Double) -> Unit,
    onConfirmCustomer: (Customer) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<Customer?>(customers.firstOrNull()) }
    var creatingNew by remember { mutableStateOf(customers.isEmpty()) }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newLimitText by remember { mutableStateOf(StoreConstants.formatQty(defaultLimitDa)) }

    val filtered = remember(query, customers) {
        val q = query.trim()
        if (q.isEmpty()) customers
        else customers.filter {
            it.name.contains(q, ignoreCase = true) || it.phone.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("ربط الفاتورة بالزبون (${StoreConstants.formatDa(invoiceTotalDa)})")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (creatingNew) "فتح سجل زبون جديد" else "اختر زبوناً مسجلاً",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    TextButton(onClick = { creatingNew = !creatingNew }) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (creatingNew) "اختر من القائمة" else "زبون جديد")
                    }
                }

                if (creatingNew) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("اسم الزبون *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("رقم الهاتف (اختياري)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newLimitText,
                        onValueChange = { newLimitText = it },
                        label = { Text("حد الدين المسموح (DA)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("ابحث بالاسم أو الهاتف...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filtered, key = { it.id }) { cust ->
                            val isSelected = selectedCustomer?.id == cust.id
                            val projected = cust.debtBalanceDa + invoiceTotalDa
                            val exceeds = cust.creditLimitDa > 0.0 && projected > cust.creditLimitDa
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCustomer = cust },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedCustomer = cust },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "الحالي: ${StoreConstants.formatDa(cust.debtBalanceDa)} -> الجديد: ${StoreConstants.formatDa(projected)}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        if (exceeds) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.WarningAmber,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "يتجاوز الحد (${StoreConstants.formatDa(cust.creditLimitDa)})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (creatingNew) {
                        val limit = newLimitText.toDoubleOrNull() ?: defaultLimitDa
                        if (newName.isNotBlank()) {
                            onCreateNewCustomer(newName.trim(), newPhone.trim(), limit)
                        }
                    } else {
                        selectedCustomer?.let { onConfirmCustomer(it) }
                    }
                },
                enabled = if (creatingNew) newName.isNotBlank() else selectedCustomer != null,
            ) {
                Text("تسجيل الفاتورة بالدين")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
