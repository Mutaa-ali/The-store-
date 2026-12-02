package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.example.data.MovementType
import com.example.data.WarehouseProduct
import com.example.scanner.BarcodeLabelCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StockLow
import com.example.ui.theme.StockLowContainer
import com.example.ui.theme.StockOk
import com.example.ui.theme.StockOkContainer
import com.example.ui.theme.StockOut
import com.example.ui.theme.StockOutContainer
import java.util.Locale
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorBottomSheet(
    editingProduct: WarehouseProduct?,
    initialBarcode: String,
    isSaving: Boolean,
    onRequestCameraScan: ((String) -> Unit) -> Unit,
    onSave: (
        barcode: String,
        name: String,
        category: String,
        quantity: Long,
        minStock: Long,
        costPrice: Double,
        salePrice: Double,
        unit: String,
        location: String?,
        notes: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var barcode by remember(editingProduct, initialBarcode) {
        mutableStateOf(editingProduct?.barcode ?: initialBarcode)
    }
    var name by remember(editingProduct) { mutableStateOf(editingProduct?.name.orEmpty()) }
    var category by remember(editingProduct) { mutableStateOf(editingProduct?.category ?: "عام") }
    var quantityText by remember(editingProduct) {
        mutableStateOf((editingProduct?.quantity ?: 0L).toString())
    }
    var minStockText by remember(editingProduct) {
        mutableStateOf((editingProduct?.minStock ?: 5L).toString())
    }
    var costPriceText by remember(editingProduct) {
        mutableStateOf(
            if (editingProduct != null) String.format(Locale.US, "%.2f", editingProduct.costPrice) else "0"
        )
    }
    var salePriceText by remember(editingProduct) {
        mutableStateOf(
            if (editingProduct != null) String.format(Locale.US, "%.2f", editingProduct.salePrice) else "0"
        )
    }
    var unit by remember(editingProduct) { mutableStateOf(editingProduct?.unit ?: "قطعة") }
    var location by remember(editingProduct) { mutableStateOf(editingProduct?.location.orEmpty()) }
    var notes by remember(editingProduct) { mutableStateOf(editingProduct?.notes.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingProduct == null) "إضافة صنف جديد للمخزن" else "تعديل بيانات الصنف",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = barcode,
                onValueChange = { barcode = it; validationError = null },
                label = { Text("الباركود / SKU *") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                trailingIcon = {
                    Row {
                        IconButton(
                            onClick = {
                                val randomEan = "622" + (1000000000L + Random.nextLong(8999999999L)).toString()
                                barcode = randomEan.take(13)
                            },
                            modifier = Modifier.testTag("generate_barcode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "توليد باركود تلقائي"
                            )
                        }
                        IconButton(
                            onClick = {
                                onRequestCameraScan { scanned ->
                                    barcode = scanned
                                }
                            },
                            modifier = Modifier.testTag("editor_scan_barcode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "مسح الباركود بالكاميرا"
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_barcode_input")
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; validationError = null },
                label = { Text("اسم الصنف *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("التصنيف") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_category_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("الوحدة") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_unit_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("الكمية الحالية") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_quantity_input")
                )
                OutlinedTextField(
                    value = minStockText,
                    onValueChange = { minStockText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("حد التنبيه الأدنى") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_min_stock_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = costPriceText,
                    onValueChange = { costPriceText = it },
                    label = { Text("سعر التكلفة") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_cost_input")
                )
                OutlinedTextField(
                    value = salePriceText,
                    onValueChange = { salePriceText = it },
                    label = { Text("سعر البيع") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sale_input")
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("موقع الرف / الممر (اختياري)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_location_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات (اختياري)") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_notes_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("إلغاء")
                }
                Button(
                    onClick = {
                        val b = barcode.trim()
                        val n = name.trim()
                        val q = quantityText.toLongOrNull()
                        val min = minStockText.toLongOrNull() ?: 0L
                        val cost = costPriceText.replace(',', '.').toDoubleOrNull()
                        val sale = salePriceText.replace(',', '.').toDoubleOrNull()
                        when {
                            b.isEmpty() || b.length > 80 -> validationError = "أدخل باركود صحيح (1 إلى 80 حرفاً)"
                            n.isEmpty() || n.length > 120 -> validationError = "أدخل اسم الصنف (1 إلى 120 حرفاً)"
                            q == null || q < 0L -> validationError = "أدخل كمية صحيحة"
                            cost == null || cost < 0.0 -> validationError = "أدخل سعر تكلفة صحيح"
                            sale == null || sale < 0.0 -> validationError = "أدخل سعر بيع صحيح"
                            else -> onSave(b, n, category, q, min, cost, sale, unit, location, notes)
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_product_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (editingProduct == null) "حفظ الصنف" else "حفظ التعديلات")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailBottomSheet(
    product: WarehouseProduct,
    isSaving: Boolean,
    onAdjustStock: (MovementType, Long, String?) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var movementType by remember { mutableStateOf(MovementType.IN) }
    var amountText by remember { mutableStateOf("1") }
    var noteText by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف الصنف؟") },
            text = { Text("سيتم حذف «${product.name}» من قاعدة بيانات المخزن بشكل نهائي.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("تراجع")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${product.category} • ${product.location ?: "بدون موقع محدد"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("detail_edit_product_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل الصنف")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_product_button")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "حذف الصنف",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            BarcodeLabelCard(
                barcode = product.barcode,
                productName = product.name
            )

            // Current stock & financial strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val (badgeBg, badgeFg) = when {
                    product.outOfStock() -> StockOutContainer to StockOut
                    product.needsRestock() -> StockLowContainer to StockLow
                    else -> StockOkContainer to StockOk
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("الرصيد الحالي", style = MaterialTheme.typography.labelMedium, color = badgeFg)
                        Text(
                            text = "${product.quantity} ${product.unit}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("سعر البيع / التكلفة", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = String.format(Locale.US, "%.2f / %.2f", product.salePrice, product.costPrice),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = "حركة مخزون سريعة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MovementType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = movementType == type,
                        onClick = { movementType = type },
                        shape = SegmentedButtonDefaults.itemShape(index, MovementType.entries.size),
                        icon = {
                            Icon(
                                imageVector = when (type) {
                                    MovementType.IN -> Icons.Default.Add
                                    MovementType.OUT -> Icons.Default.Remove
                                    MovementType.ADJUST -> Icons.Default.Tune
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    ) {
                        Text(
                            when (type) {
                                MovementType.IN -> "وارد (+)"
                                MovementType.OUT -> "صادر (-)"
                                MovementType.ADJUST -> "تعيين جرد"
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = {
                        Text(
                            if (movementType == MovementType.ADJUST) "الكمية الجديدة" else "الكمية"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("adjust_amount_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }

            FilledTonalButton(
                onClick = {
                    val amt = amountText.toLongOrNull() ?: return@FilledTonalButton
                    onAdjustStock(movementType, amt, noteText.ifBlank { null })
                },
                enabled = !isSaving && amountText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_adjust_stock_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        when (movementType) {
                            MovementType.IN -> "تأكيد إضافة للرصيد"
                            MovementType.OUT -> "تأكيد صرف من المخزن"
                            MovementType.ADJUST -> "اعتماد كمية الجرد"
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
