package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.MovementType
import com.example.scanner.BarcodeLabelCard
import com.example.ui.ScannerLookupResult
import com.example.ui.ScannerOperationMode
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StockLow
import com.example.ui.theme.StockLowContainer
import com.example.ui.theme.StockOk
import com.example.ui.theme.StockOkContainer
import com.example.ui.theme.StockOut
import com.example.ui.theme.StockOutContainer

@Composable
fun ScannerTerminalScreen(
    mode: ScannerOperationMode,
    quantityStep: Long,
    lookupResult: ScannerLookupResult,
    onModeChange: (ScannerOperationMode) -> Unit,
    onQuantityStepChange: (Long) -> Unit,
    onSubmitBarcode: (String) -> Unit,
    onOpenCameraScanner: () -> Unit,
    onCreateProductWithBarcode: (String) -> Unit,
    onOpenProductDetail: (String) -> Unit,
    onQuickAdjust: (String, MovementType, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var barcodeInput by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val submitCurrent = {
        val code = barcodeInput.trim()
        if (code.isNotEmpty()) {
            onSubmitBarcode(code)
            barcodeInput = ""
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hardware USB / Bluetooth Scanner Info Banner
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Usb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "متوافق مع قارئ الباركود الخارجي (USB / Bluetooth)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "وجّه قارئ الباركود إلى الحقل أدناه أو افتح كاميرا الجهاز للمسح التلقائي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Operation Mode Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "وضع المسح التلقائي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ScannerOperationMode.entries.forEachIndexed { index, item ->
                            SegmentedButton(
                                selected = mode == item,
                                onClick = { onModeChange(item) },
                                shape = SegmentedButtonDefaults.itemShape(index, ScannerOperationMode.entries.size)
                            ) {
                                Text(item.titleAr)
                            }
                        }
                    }

                    if (mode != ScannerOperationMode.LOOKUP) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "الكمية لكل مسحة:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            listOf(1L, 5L, 10L, 24L).forEach { step ->
                                FilterChip(
                                    selected = quantityStep == step,
                                    onClick = { onQuantityStepChange(step) },
                                    label = { Text("$step") }
                                )
                            }
                        }
                    }
                }
            }

            // Keyboard-Wedge Input + Camera Scan Button
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = { updated ->
                            if (updated.contains('\n')) {
                                barcodeInput = updated.replace("\n", "").replace("\r", "")
                                submitCurrent()
                            } else {
                                barcodeInput = updated
                            }
                        },
                        label = { Text("امسح أو اكتب الباركود واضغط Enter") },
                        leadingIcon = { Icon(Icons.Default.Keyboard, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = submitCurrent,
                                modifier = Modifier.testTag("submit_manual_barcode_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "تنفيذ البحث")
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitCurrent() }),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyUp &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter)
                                ) {
                                    submitCurrent()
                                    true
                                } else {
                                    false
                                }
                            }
                            .testTag("terminal_barcode_input")
                    )

                    Button(
                        onClick = onOpenCameraScanner,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("terminal_open_camera_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                        Spacer(Modifier.size(10.dp))
                        Text("مسح الباركود بكاميرا الجهاز", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            // Scan Result Card
            item {
                when (lookupResult) {
                    ScannerLookupResult.Idle -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "في انتظار مسح باركود",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "اختر الوضع (استعلام / وارد / صادر) ثم امسح الباركود لتنفيذ العملية فوراً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is ScannerLookupResult.NotFound -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = StockLowContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "باركود غير مسجل في المخزن: ${lookupResult.barcode}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StockLow,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Button(
                                    onClick = { onCreateProductWithBarcode(lookupResult.barcode) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("add_scanned_new_product_button")
                                ) {
                                    Icon(Icons.Default.AddBox, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("إضافة صنف جديد بهذا الباركود")
                                }
                            }
                        }
                    }

                    is ScannerLookupResult.Found -> {
                        val product = lookupResult.product
                        val (qtyBg, qtyFg) = when {
                            product.outOfStock() -> StockOutContainer to StockOut
                            product.needsRestock() -> StockLowContainer to StockLow
                            else -> StockOkContainer to StockOk
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!lookupResult.actionFeedback.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = lookupResult.actionFeedback,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }

                                BarcodeLabelCard(
                                    barcode = product.barcode,
                                    productName = product.name
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "الرصيد المتاح",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(color = qtyBg, shape = RoundedCornerShape(10.dp)) {
                                            Text(
                                                text = "${product.quantity} ${product.unit}",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = qtyFg,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onQuickAdjust(product.id, MovementType.OUT, quantityStep) },
                                            enabled = product.quantity >= quantityStep,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("$quantityStep")
                                        }
                                        Button(
                                            onClick = { onQuickAdjust(product.id, MovementType.IN, quantityStep) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("$quantityStep")
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onOpenProductDetail(product.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("فتح بطاقة الصنف الكاملة")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
