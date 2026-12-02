package com.example.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.MovementType
import com.example.data.UiState
import com.example.data.WarehouseProduct
import com.example.scanner.BarcodeLabelCard
import com.example.scanner.CameraBarcodeScannerDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MovementsScreen
import com.example.ui.screens.ProductDetailBottomSheet
import com.example.ui.screens.ProductEditorBottomSheet
import com.example.ui.screens.ScannerTerminalScreen

private enum class CameraTarget {
    NONE,
    TERMINAL,
    SEARCH,
    EDITOR
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseAppShell(
    viewModel: WarehouseViewModel,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val movementsState by viewModel.movementsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val onlyLowStock by viewModel.onlyLowStock.collectAsStateWithLifecycle()
    val scannerMode by viewModel.scannerMode.collectAsStateWithLifecycle()
    val scannerStep by viewModel.scannerQuantityStep.collectAsStateWithLifecycle()
    val scannerResult by viewModel.scannerResult.collectAsStateWithLifecycle()
    val movementFilter by viewModel.movementFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<WarehouseProduct?>(null) }
    var editorInitialBarcode by remember { mutableStateOf("") }
    var selectedProductForDetail by remember { mutableStateOf<WarehouseProduct?>(null) }
    var cameraTarget by remember { mutableStateOf(CameraTarget.NONE) }
    var editorScanCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    var showBrandDialog by remember { mutableStateOf(false) }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "تم تصدير ملف Excel CSV بنجاح", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "تعذر حفظ الملف: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Keep detail sheet synced with live Firestore snapshot
    val liveProducts = (productsState as? UiState.Success)?.data ?: emptyList()
    val liveDetailProduct = selectedProductForDetail?.let { sel ->
        liveProducts.firstOrNull { it.id == sel.id }
    }

    val metrics = remember(liveProducts) {
        viewModel.computeMetrics(liveProducts)
    }

    val exportInventoryCsv = {
        if (liveProducts.isNotEmpty()) {
            pendingCsvContent = viewModel.buildInventoryCsv(liveProducts)
            csvCreateLauncher.launch("warehouse_inventory.csv")
        }
    }

    val exportMovementsCsv = {
        val list = (movementsState as? UiState.Success)?.data ?: emptyList()
        if (list.isNotEmpty()) {
            pendingCsvContent = viewModel.buildMovementsCsv(list)
            csvCreateLauncher.launch("warehouse_movements.csv")
        }
    }

    // Back navigation handling across tabs
    BackHandler(enabled = selectedTab != MainTab.DASHBOARD) {
        viewModel.selectTab(MainTab.DASHBOARD)
    }

    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showBrandDialog = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("topbar_brand_logo")
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_brand_logo),
                                contentDescription = "شعار مخازن برو",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = selectedTab.labelAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { cameraTarget = CameraTarget.TERMINAL },
                            modifier = Modifier.testTag("topbar_camera_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "مسح باركود سريع"
                            )
                        }
                        IconButton(
                            onClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "تسجيل الخروج"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            floatingActionButton = {
                if (selectedTab == MainTab.DASHBOARD || selectedTab == MainTab.INVENTORY) {
                    FloatingActionButton(
                        onClick = {
                            editingProduct = null
                            editorInitialBarcode = ""
                            showEditorSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_product_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة صنف")
                    }
                }
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Image(
                                painter = painterResource(id = R.drawable.img_brand_logo),
                                contentDescription = "شعار مخازن برو",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showBrandDialog = true }
                            )
                        }
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            productsState = productsState,
                            movementsState = movementsState,
                            metrics = metrics,
                            onOpenCameraScanner = { cameraTarget = CameraTarget.TERMINAL },
                            onOpenScannerTab = { viewModel.selectTab(MainTab.SCANNER) },
                            onAddNewProduct = {
                                editingProduct = null
                                editorInitialBarcode = ""
                                showEditorSheet = true
                            },
                            onExportInventoryCsv = exportInventoryCsv,
                            onOpenLowStock = { viewModel.openLowStockFilter() },
                            onProductClick = { selectedProductForDetail = it }
                        )

                        MainTab.INVENTORY -> InventoryScreen(
                            productsState = productsState,
                            searchQuery = searchQuery,
                            selectedCategory = selectedCategory,
                            onlyLowStock = onlyLowStock,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategory,
                            onToggleLowStock = viewModel::toggleLowStockFilter,
                            onScanToSearch = { cameraTarget = CameraTarget.SEARCH },
                            onAddProduct = {
                                editingProduct = null
                                editorInitialBarcode = ""
                                showEditorSheet = true
                            },
                            onProductClick = { selectedProductForDetail = it },
                            onQuickAdjust = { product, type, amount ->
                                viewModel.adjustProductStock(product, type, amount)
                            }
                        )

                        MainTab.SCANNER -> ScannerTerminalScreen(
                            mode = scannerMode,
                            quantityStep = scannerStep,
                            lookupResult = scannerResult,
                            onModeChange = viewModel::setScannerMode,
                            onQuantityStepChange = viewModel::setScannerStep,
                            onSubmitBarcode = viewModel::processScannedBarcode,
                            onOpenCameraScanner = { cameraTarget = CameraTarget.TERMINAL },
                            onCreateProductWithBarcode = { barcode ->
                                editingProduct = null
                                editorInitialBarcode = barcode
                                showEditorSheet = true
                            },
                            onOpenProductDetail = { productId ->
                                liveProducts.firstOrNull { it.id == productId }?.let {
                                    selectedProductForDetail = it
                                }
                            },
                            onQuickAdjust = { productId, type, amount ->
                                liveProducts.firstOrNull { it.id == productId }?.let {
                                    viewModel.adjustProductStock(it, type, amount)
                                }
                            }
                        )

                        MainTab.MOVEMENTS -> MovementsScreen(
                            movementsState = movementsState,
                            selectedFilter = movementFilter,
                            hasProductsToExport = liveProducts.isNotEmpty(),
                            onFilterChange = viewModel::setMovementFilter,
                            onExportInventoryCsv = exportInventoryCsv,
                            onExportMovementsCsv = exportMovementsCsv,
                            onDeleteMovement = viewModel::deleteMovement
                        )
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        ProductEditorBottomSheet(
            editingProduct = editingProduct,
            initialBarcode = editorInitialBarcode,
            isSaving = isSaving,
            onRequestCameraScan = { callback ->
                editorScanCallback = callback
                cameraTarget = CameraTarget.EDITOR
            },
            onSave = { barcode, name, category, quantity, minStock, costPrice, salePrice, unit, location, notes ->
                viewModel.saveProduct(
                    editingProduct = editingProduct,
                    barcode = barcode,
                    name = name,
                    category = category,
                    quantity = quantity,
                    minStock = minStock,
                    costPrice = costPrice,
                    salePrice = salePrice,
                    unit = unit,
                    location = location,
                    notes = notes,
                    onSaved = { showEditorSheet = false }
                )
            },
            onDismiss = { showEditorSheet = false }
        )
    }

    if (liveDetailProduct != null) {
        ProductDetailBottomSheet(
            product = liveDetailProduct,
            isSaving = isSaving,
            onAdjustStock = { type, amount, note ->
                viewModel.adjustProductStock(liveDetailProduct, type, amount, note)
            },
            onEditClick = {
                editingProduct = liveDetailProduct
                editorInitialBarcode = liveDetailProduct.barcode
                selectedProductForDetail = null
                showEditorSheet = true
            },
            onDeleteClick = {
                viewModel.deleteProduct(liveDetailProduct) {
                    selectedProductForDetail = null
                }
            },
            onDismiss = { selectedProductForDetail = null }
        )
    }

    if (cameraTarget != CameraTarget.NONE) {
        CameraBarcodeScannerDialog(
            onBarcodeDetected = { scanned ->
                when (cameraTarget) {
                    CameraTarget.TERMINAL -> {
                        viewModel.processScannedBarcode(scanned)
                        viewModel.selectTab(MainTab.SCANNER)
                    }
                    CameraTarget.SEARCH -> {
                        viewModel.updateSearchQuery(scanned)
                    }
                    CameraTarget.EDITOR -> {
                        editorScanCallback?.invoke(scanned)
                        editorScanCallback = null
                    }
                    CameraTarget.NONE -> Unit
                }
                cameraTarget = CameraTarget.NONE
            },
            onDismiss = {
                editorScanCallback = null
                cameraTarget = CameraTarget.NONE
            }
        )
    }

    if (showBrandDialog) {
        AlertDialog(
            onDismissRequest = { showBrandDialog = false },
            confirmButton = {
                TextButton(onClick = { showBrandDialog = false }) {
                    Text("إغلاق")
                }
            },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(96.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_brand_logo),
                            contentDescription = "شعار مخازن برو",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BarcodeLabelCard(
                        barcode = "MAKHAZEN-PRO",
                        productName = stringResource(R.string.app_name)
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = "الحساب المتصل: $userEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    MainTab.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
    MainTab.SCANNER -> if (selected) Icons.Filled.QrCodeScanner else Icons.Outlined.QrCodeScanner
    MainTab.MOVEMENTS -> if (selected) Icons.Filled.History else Icons.Outlined.History
}
