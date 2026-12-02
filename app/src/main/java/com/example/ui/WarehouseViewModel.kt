package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MovementType
import com.example.data.StockMovement
import com.example.data.UiState
import com.example.data.WarehouseProduct
import com.example.data.WarehouseRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

enum class ScannerOperationMode(val titleAr: String) {
    LOOKUP("استعلام"),
    STOCK_IN("وارد (+)"),
    STOCK_OUT("صادر (-)")
}

enum class MainTab(val route: String, val labelAr: String) {
    DASHBOARD("dashboard", "الرئيسية"),
    INVENTORY("inventory", "الأصناف"),
    SCANNER("scanner", "الماسح"),
    MOVEMENTS("movements", "الحركات")
}

sealed interface ScannerLookupResult {
    data object Idle : ScannerLookupResult
    data class Found(
        val product: WarehouseProduct,
        val actionFeedback: String? = null
    ) : ScannerLookupResult

    data class NotFound(val barcode: String) : ScannerLookupResult
}

data class WarehouseMetrics(
    val totalProducts: Int = 0,
    val totalUnits: Long = 0L,
    val totalCostValue: Double = 0.0,
    val totalSaleValue: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0
)

class WarehouseViewModel(
    private val repository: WarehouseRepository,
    private val currentUserId: String
) : ViewModel() {

    val productsState: StateFlow<UiState<List<WarehouseProduct>>> =
        repository.observeProducts(currentUserId)
            .map<List<WarehouseProduct>, UiState<List<WarehouseProduct>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing warehouse products", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل بيانات الأصناف"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val movementsState: StateFlow<UiState<List<StockMovement>>> =
        repository.observeMovements(currentUserId)
            .map<List<StockMovement>, UiState<List<StockMovement>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing movements", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل سجل الحركات"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _selectedTab = MutableStateFlow(MainTab.DASHBOARD)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _onlyLowStock = MutableStateFlow(false)
    val onlyLowStock: StateFlow<Boolean> = _onlyLowStock.asStateFlow()

    private val _scannerMode = MutableStateFlow(ScannerOperationMode.LOOKUP)
    val scannerMode: StateFlow<ScannerOperationMode> = _scannerMode.asStateFlow()

    private val _scannerQuantityStep = MutableStateFlow(1L)
    val scannerQuantityStep: StateFlow<Long> = _scannerQuantityStep.asStateFlow()

    private val _scannerResult = MutableStateFlow<ScannerLookupResult>(ScannerLookupResult.Idle)
    val scannerResult: StateFlow<ScannerLookupResult> = _scannerResult.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _movementFilter = MutableStateFlow<MovementType?>(null)
    val movementFilter: StateFlow<MovementType?> = _movementFilter.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openLowStockFilter() {
        _onlyLowStock.value = true
        _selectedCategory.value = null
        _selectedTab.value = MainTab.INVENTORY
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun toggleLowStockFilter() {
        _onlyLowStock.value = !_onlyLowStock.value
    }

    fun setScannerMode(mode: ScannerOperationMode) {
        _scannerMode.value = mode
    }

    fun setScannerStep(step: Long) {
        if (step in 1L..10_000L) {
            _scannerQuantityStep.value = step
        }
    }

    fun setMovementFilter(type: MovementType?) {
        _movementFilter.value = type
    }

    fun processScannedBarcode(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return

        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val matched = products.firstOrNull { it.barcode.equals(code, ignoreCase = true) }

        if (matched == null) {
            _scannerResult.value = ScannerLookupResult.NotFound(code)
            return
        }

        when (_scannerMode.value) {
            ScannerOperationMode.LOOKUP -> {
                _scannerResult.value = ScannerLookupResult.Found(
                    product = matched,
                    actionFeedback = "تم العثور على الصنف"
                )
            }
            ScannerOperationMode.STOCK_IN -> {
                val qty = _scannerQuantityStep.value
                viewModelScope.launch {
                    val result = repository.adjustStock(
                        userId = currentUserId,
                        product = matched,
                        type = MovementType.IN,
                        amount = qty,
                        note = "إضافة بالماسح"
                    )
                    result.onSuccess { newQty ->
                        val updated = matched.copy(quantity = newQty)
                        _scannerResult.value = ScannerLookupResult.Found(
                            product = updated,
                            actionFeedback = "تمت إضافة +$qty • الرصيد الجديد: $newQty"
                        )
                        _messages.tryEmit("وارد +$qty: ${matched.name}")
                    }.onFailure { err ->
                        _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث المخزون")
                    }
                }
            }
            ScannerOperationMode.STOCK_OUT -> {
                val qty = _scannerQuantityStep.value
                viewModelScope.launch {
                    val result = repository.adjustStock(
                        userId = currentUserId,
                        product = matched,
                        type = MovementType.OUT,
                        amount = qty,
                        note = "صرف بالماسح"
                    )
                    result.onSuccess { newQty ->
                        val updated = matched.copy(quantity = newQty)
                        _scannerResult.value = ScannerLookupResult.Found(
                            product = updated,
                            actionFeedback = "تم صرف -$qty • الرصيد الجديد: $newQty"
                        )
                        _messages.tryEmit("صادر -$qty: ${matched.name}")
                    }.onFailure { err ->
                        _scannerResult.value = ScannerLookupResult.Found(
                            product = matched,
                            actionFeedback = err.localizedMessage ?: "تعذر الصرف"
                        )
                        _messages.tryEmit(err.localizedMessage ?: "تعذر الصرف")
                    }
                }
            }
        }
    }

    fun saveProduct(
        editingProduct: WarehouseProduct?,
        barcode: String,
        name: String,
        category: String,
        quantity: Long,
        minStock: Long,
        costPrice: Double,
        salePrice: Double,
        unit: String,
        location: String?,
        notes: String?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editingProduct == null) {
                repository.createProduct(
                    userId = currentUserId,
                    barcode = barcode,
                    name = name,
                    category = category,
                    quantity = quantity,
                    minStock = minStock,
                    costPrice = costPrice,
                    salePrice = salePrice,
                    unit = unit,
                    location = location,
                    notes = notes
                ).map { Unit }
            } else {
                repository.updateProduct(
                    userId = currentUserId,
                    existingProduct = editingProduct,
                    barcode = barcode,
                    name = name,
                    category = category,
                    quantity = quantity,
                    minStock = minStock,
                    costPrice = costPrice,
                    salePrice = salePrice,
                    unit = unit,
                    location = location,
                    notes = notes
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (editingProduct == null) "تمت إضافة الصنف بنجاح" else "تم تحديث بيانات الصنف")
                onSaved()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر حفظ الصنف")
            }
        }
    }

    fun adjustProductStock(
        product: WarehouseProduct,
        type: MovementType,
        amount: Long,
        note: String? = null,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.adjustStock(
                userId = currentUserId,
                product = product,
                type = type,
                amount = amount,
                note = note
            )
            _isSaving.value = false
            result.onSuccess { newQty ->
                val currentScan = _scannerResult.value
                if (currentScan is ScannerLookupResult.Found && currentScan.product.id == product.id) {
                    _scannerResult.value = currentScan.copy(product = product.copy(quantity = newQty))
                }
                _messages.tryEmit("تم تحديث الرصيد إلى $newQty ${product.unit}")
                onComplete()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "فشل تحديث الرصيد")
            }
        }
    }

    fun deleteProduct(product: WarehouseProduct, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteProduct(currentUserId, product.id)
            _isSaving.value = false
            result.onSuccess {
                val currentScan = _scannerResult.value
                if (currentScan is ScannerLookupResult.Found && currentScan.product.id == product.id) {
                    _scannerResult.value = ScannerLookupResult.Idle
                }
                _messages.tryEmit("تم حذف الصنف: ${product.name}")
                onDeleted()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر حذف الصنف")
            }
        }
    }

    fun deleteMovement(movement: StockMovement) {
        viewModelScope.launch {
            repository.deleteMovement(currentUserId, movement.id)
                .onSuccess { _messages.tryEmit("تم حذف سجل الحركة") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر حذف السجل") }
        }
    }

    fun computeMetrics(products: List<WarehouseProduct>): WarehouseMetrics {
        return WarehouseMetrics(
            totalProducts = products.size,
            totalUnits = products.sumOf { it.quantity },
            totalCostValue = products.sumOf { it.totalCostValue() },
            totalSaleValue = products.sumOf { it.totalSaleValue() },
            lowStockCount = products.count { it.needsRestock() },
            outOfStockCount = products.count { it.outOfStock() }
        )
    }

    fun buildInventoryCsv(products: List<WarehouseProduct>): String {
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel on Windows displays Arabic headers/values accurately
        sb.append('\uFEFF')
        sb.appendLine("الباركود,اسم الصنف,التصنيف,الكمية,الحد الأدنى,الوحدة,سعر التكلفة,سعر البيع,الموقع,ملاحظات")
        products.forEach { p ->
            sb.appendLine(
                listOf(
                    csvEscape(p.barcode),
                    csvEscape(p.name),
                    csvEscape(p.category),
                    p.quantity.toString(),
                    p.minStock.toString(),
                    csvEscape(p.unit),
                    String.format(Locale.US, "%.2f", p.costPrice),
                    String.format(Locale.US, "%.2f", p.salePrice),
                    csvEscape(p.location.orEmpty()),
                    csvEscape(p.notes.orEmpty())
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildMovementsCsv(movements: List<StockMovement>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("التاريخ,الباركود,اسم الصنف,نوع الحركة,التغيير,الرصيد بعد الحركة,ملاحظة")
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        movements.forEach { m ->
            val dateStr = (m.createdAt ?: Timestamp.now()).toDate().let { formatter.format(it) }
            sb.appendLine(
                listOf(
                    csvEscape(dateStr),
                    csvEscape(m.barcode),
                    csvEscape(m.productName),
                    csvEscape(m.movementType().labelAr),
                    m.delta.toString(),
                    m.quantityAfter.toString(),
                    csvEscape(m.note.orEmpty())
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private companion object {
        const val TAG = "WarehouseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
