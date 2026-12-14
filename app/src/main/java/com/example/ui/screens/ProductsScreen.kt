package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.PriceHistory
import com.example.model.Product
import com.example.model.StoreConstants
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.OwnerConfirmDeleteDialog
import com.example.ui.components.ProductEditorDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SuperetteViewModel

private enum class ProductFilter(val label: String) {
    ALL("الكل"),
    LOW_STOCK("قريبة من النفاد"),
    INTERNAL("باركود داخلي 200-299"),
}

@Composable
fun ProductsScreen(
    viewModel: SuperetteViewModel,
    products: List<Product>,
    priceHistory: List<PriceHistory>,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProductFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showPriceHistory by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }

    val filteredProducts = remember(search, filter, products) {
        val q = search.trim()
        products.filter { p ->
            val matchesQuery = q.isEmpty() ||
                p.barcode.contains(q, ignoreCase = true) ||
                p.nameAr.contains(q, ignoreCase = true) ||
                p.nameFr.contains(q, ignoreCase = true) ||
                p.category.contains(q, ignoreCase = true)
            val matchesFilter = when (filter) {
                ProductFilter.ALL -> true
                ProductFilter.LOW_STOCK -> p.isLowStock
                ProductFilter.INTERNAL -> p.weighedOrInternal || StoreConstants.isInternalBarcode(p.barcode)
            }
            matchesQuery && matchesFilter
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { code ->
                search = code
                showScanner = false
            },
            onDismiss = { showScanner = false },
        )
    }

    if (showAddDialog) {
        ProductEditorDialog(
            findDuplicate = { code, ignoreId -> viewModel.findDuplicateBarcodeProduct(code, ignoreId) },
            onDismiss = { showAddDialog = false },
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
                    onSuccess = { showAddDialog = false },
                )
            },
        )
    }

    if (editingProduct != null) {
        val current = editingProduct!!
        ProductEditorDialog(
            initialProduct = current,
            findDuplicate = { code, ignoreId -> viewModel.findDuplicateBarcodeProduct(code, ignoreId) },
            onDismiss = { editingProduct = null },
            onSave = { barcode, nameAr, nameFr, category, pPrice, sPrice, qty, low, unit ->
                viewModel.updateProduct(
                    existing = current,
                    barcode = barcode,
                    nameAr = nameAr,
                    nameFr = nameFr,
                    category = category,
                    purchasePriceDa = pPrice,
                    sellingPriceDa = sPrice,
                    quantity = qty,
                    lowStockThreshold = low,
                    unit = unit,
                    onSuccess = { editingProduct = null },
                )
            },
        )
    }

    if (deletingProduct != null) {
        val target = deletingProduct!!
        OwnerConfirmDeleteDialog(
            title = "تأكيد حذف المنتج",
            description = "سيتم حذف \"${target.displayTitle}\" وحفظ العملية في سجل الحذف. يتطلب هذا تأكيد صاحب المحل.",
            pinError = pinError,
            onDismiss = {
                deletingProduct = null
                pinError = null
            },
            onConfirm = { pin, reason ->
                viewModel.deleteProductWithOwnerPin(
                    product = target,
                    enteredPin = pin,
                    reason = reason,
                    onSuccess = {
                        deletingProduct = null
                        pinError = null
                    },
                    onInvalidPin = {
                        pinError = "رمز صاحب المحل غير صحيح."
                    },
                )
            },
        )
    }

    if (showPriceHistory) {
        AlertDialog(
            onDismissRequest = { showPriceHistory = false },
            title = { Text("سجل تعديلات الأسعار") },
            text = {
                if (priceHistory.isEmpty()) {
                    Text("لا توجد تعديلات مسجلة للأسعار حتى الآن.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(priceHistory, key = { it.id }) { ph ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(ph.productName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            StoreConstants.formatShortDate(ph.changedAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "البيع: ${StoreConstants.formatDa(ph.oldSellingPriceDa)} ← ${StoreConstants.formatDa(ph.newSellingPriceDa)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "الشراء: ${StoreConstants.formatDa(ph.oldPurchasePriceDa)} ← ${StoreConstants.formatDa(ph.newPurchasePriceDa)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPriceHistory = false }) { Text("إغلاق") }
            },
        )
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_product_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة منتج جديد")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث بالاسم أو الباركود أو الفئة...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showScanner = true }) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "مسح الباركود")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { showPriceHistory = true }) {
                    Icon(Icons.Rounded.History, contentDescription = "سجل تعديلات الأسعار")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProductFilter.entries.forEach { f ->
                    val count = when (f) {
                        ProductFilter.ALL -> products.size
                        ProductFilter.LOW_STOCK -> products.count { it.isLowStock }
                        ProductFilter.INTERNAL -> products.count {
                            it.weighedOrInternal || StoreConstants.isInternalBarcode(it.barcode)
                        }
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} ($count)") },
                    )
                }
            }

            if (filteredProducts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "لا توجد منتجات مطابقة",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "اضغط على زر (+) لإضافة منتج جديد بباركود EAN أو باركود داخلي 200-299.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = { showAddDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة منتج")
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                ) {
                    items(filteredProducts, key = { it.id }) { prod ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.displayTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = prod.barcode,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = prod.category,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = StoreConstants.formatDa(prod.sellingPriceDa),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            color = if (prod.isLowStock) {
                                                MaterialTheme.colorScheme.errorContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                if (prod.isLowStock) {
                                                    Icon(
                                                        Icons.Rounded.WarningAmber,
                                                        contentDescription = "مخزون منخفض",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = "المتوفر: ${StoreConstants.formatQty(prod.quantity)} ${prod.unit}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (prod.isLowStock) {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            }
                                        }
                                        Text(
                                            text = "الشراء: ${StoreConstants.formatDa(prod.purchasePriceDa)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Row {
                                        IconButton(onClick = { editingProduct = prod }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل المنتج")
                                        }
                                        IconButton(onClick = { deletingProduct = prod }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "حذف المنتج",
                                                tint = MaterialTheme.colorScheme.error,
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
    }
}
