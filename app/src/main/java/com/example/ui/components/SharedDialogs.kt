package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.Product
import com.example.model.StoreConstants

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorDialog(
    initialProduct: Product? = null,
    prefillBarcode: String = "",
    findDuplicate: (barcode: String, ignoreId: String?) -> Product?,
    onDismiss: () -> Unit,
    onSave: (
        barcode: String,
        nameAr: String,
        nameFr: String,
        category: String,
        purchasePriceDa: Double,
        sellingPriceDa: Double,
        quantity: Double,
        lowStockThreshold: Double,
        unit: String,
    ) -> Unit,
) {
    var barcode by remember { mutableStateOf(initialProduct?.barcode ?: prefillBarcode) }
    var nameAr by remember { mutableStateOf(initialProduct?.nameAr ?: "") }
    var nameFr by remember { mutableStateOf(initialProduct?.nameFr ?: "") }
    var category by remember { mutableStateOf(initialProduct?.category ?: StoreConstants.PRODUCT_CATEGORIES.first()) }
    var unit by remember { mutableStateOf(initialProduct?.unit ?: StoreConstants.PRODUCT_UNITS.first()) }
    var purchasePriceText by remember {
        mutableStateOf(
            if (initialProduct != null) StoreConstants.formatQty(initialProduct.purchasePriceDa) else ""
        )
    }
    var sellingPriceText by remember {
        mutableStateOf(
            if (initialProduct != null) StoreConstants.formatQty(initialProduct.sellingPriceDa) else ""
        )
    }
    var quantityText by remember {
        mutableStateOf(
            if (initialProduct != null) StoreConstants.formatQty(initialProduct.quantity) else "1"
        )
    }
    var lowStockText by remember {
        mutableStateOf(
            if (initialProduct != null) StoreConstants.formatQty(initialProduct.lowStockThreshold) else "5"
        )
    }

    var categoryExpanded by remember { mutableStateOf(false) }
    var unitExpanded by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var confirmLossSave by remember { mutableStateOf(false) }

    val duplicateProduct = remember(barcode, initialProduct) {
        if (barcode.trim().length >= 3) findDuplicate(barcode.trim(), initialProduct?.id) else null
    }

    val purchaseVal = purchasePriceText.toDoubleOrNull()
    val sellingVal = sellingPriceText.toDoubleOrNull()
    val isSellingBelowPurchase = purchaseVal != null && sellingVal != null && sellingVal < purchaseVal

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { scanned ->
                barcode = scanned
                showScanner = false
            },
            onDismiss = { showScanner = false },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialProduct == null) "إضافة منتج جديد" else "تعديل بيانات المنتج",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = {
                            barcode = it
                            validationError = null
                        },
                        label = { Text("الباركود (EAN أو 200-299)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_barcode_input"),
                    )
                    IconButton(onClick = { showScanner = true }) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "مسح بالكاميرا")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (StoreConstants.isInternalBarcode(barcode)) {
                            "باركود داخلي (موزون/معبأ في المحل)"
                        } else {
                            "تبدأ الباركودات الداخلية بـ 200 إلى 299"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val prefix = (200..299).random()
                            val suffix = (100000..999999).random()
                            barcode = "$prefix$suffix"
                        }
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("توليد 200+")
                    }
                }

                if (duplicateProduct != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "تنبيه: هذا الباركود مسجل مسبقاً!",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "${duplicateProduct.displayTitle} | السعر: ${StoreConstants.formatDa(duplicateProduct.sellingPriceDa)} | المتوفر: ${StoreConstants.formatQty(duplicateProduct.quantity)} ${duplicateProduct.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameAr,
                    onValueChange = {
                        nameAr = it
                        validationError = null
                    },
                    label = { Text("اسم المنتج بالعربية *") },
                    placeholder = { Text("مثال: حليب كونديا 1 لتر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_ar_input"),
                )

                OutlinedTextField(
                    value = nameFr,
                    onValueChange = { nameFr = it },
                    label = { Text("الاسم بالفرنسية (اختياري)") },
                    placeholder = { Text("مثال: Candia Lait 1L") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = it },
                        modifier = Modifier.weight(1.3f),
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الفئة") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false },
                        ) {
                            StoreConstants.PRODUCT_CATEGORIES.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        category = cat
                                        categoryExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = unitExpanded,
                        onExpandedChange = { unitExpanded = it },
                        modifier = Modifier.weight(0.9f),
                    ) {
                        OutlinedTextField(
                            value = unit,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الوحدة") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = unitExpanded,
                            onDismissRequest = { unitExpanded = false },
                        ) {
                            StoreConstants.PRODUCT_UNITS.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u) },
                                    onClick = {
                                        unit = u
                                        unitExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = purchasePriceText,
                        onValueChange = {
                            purchasePriceText = it
                            confirmLossSave = false
                            validationError = null
                        },
                        label = { Text("سعر الشراء (DA)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_purchase_price_input"),
                    )
                    OutlinedTextField(
                        value = sellingPriceText,
                        onValueChange = {
                            sellingPriceText = it
                            confirmLossSave = false
                            validationError = null
                        },
                        label = { Text("سعر البيع (DA)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_selling_price_input"),
                    )
                }

                if (isSellingBelowPurchase) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تنبيه: سعر البيع أقل من سعر الشراء! اضغط حفظ مرة أخرى للتأكيد إذا كان مقصوداً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = {
                            quantityText = it
                            validationError = null
                        },
                        label = { Text("الكمية المتوفرة") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lowStockText,
                        onValueChange = {
                            lowStockText = it
                            validationError = null
                        },
                        label = { Text("حد التنبيه") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanBarcode = barcode.trim()
                    val cleanNameAr = nameAr.trim()
                    val pPrice = purchasePriceText.toDoubleOrNull()
                    val sPrice = sellingPriceText.toDoubleOrNull()
                    val qty = quantityText.toDoubleOrNull()
                    val low = lowStockText.toDoubleOrNull() ?: 5.0

                    when {
                        duplicateProduct != null ->
                            validationError = "لا يمكن الحفظ لأن الباركود مكرر."
                        cleanBarcode.length < 3 ->
                            validationError = "أدخل باركود صحيحاً (3 أرقام على الأقل)."
                        cleanNameAr.isEmpty() ->
                            validationError = "يرجى إدخال اسم المنتج بالعربية."
                        pPrice == null || pPrice < 0.0 ->
                            validationError = "أدخل سعر شراء صحيحاً."
                        sPrice == null || sPrice < 0.0 ->
                            validationError = "أدخل سعر بيع صحيحاً."
                        qty == null || qty < 0.0 ->
                            validationError = "أدخل كمية متوفرة صحيحة."
                        sPrice < pPrice && !confirmLossSave -> {
                            confirmLossSave = true
                        }
                        else -> {
                            onSave(
                                cleanBarcode,
                                cleanNameAr,
                                nameFr.trim(),
                                category,
                                pPrice,
                                sPrice,
                                qty,
                                low.coerceAtLeast(0.0),
                                unit,
                            )
                        }
                    }
                },
                enabled = duplicateProduct == null,
                modifier = Modifier.testTag("save_product_button"),
            ) {
                Text(if (isSellingBelowPurchase && confirmLossSave) "تأكيد الحفظ بالخسارة" else "حفظ")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
fun OwnerConfirmDeleteDialog(
    title: String,
    description: String,
    pinError: String?,
    onDismiss: () -> Unit,
    onConfirm: (pin: String, reason: String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it },
                    label = { Text("رمز تأكيد صاحب المحل (الافتراضي 1234)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_pin_input"),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الحذف (يُحفظ في سجل الحذف)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinError != null) {
                    Text(
                        text = pinError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin, reason) },
                enabled = pin.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("تأكيد الحذف", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
