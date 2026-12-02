package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MovementType(val labelAr: String) {
    IN("وارد"),
    OUT("صادر"),
    ADJUST("جرد");

    companion object {
        fun fromRaw(raw: String?): MovementType {
            return entries.firstOrNull { it.name == raw } ?: ADJUST
        }
    }
}

@Keep
@IgnoreExtraProperties
data class WarehouseProduct(
    @DocumentId val id: String = "",
    val userId: String = "",
    val barcode: String = "",
    val name: String = "",
    val category: String = "",
    val quantity: Long = 0L,
    val minStock: Long = 0L,
    val costPrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val unit: String = "قطعة",
    val location: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun needsRestock(): Boolean = quantity <= minStock
    fun outOfStock(): Boolean = quantity <= 0L
    fun totalCostValue(): Double = quantity * costPrice
    fun totalSaleValue(): Double = quantity * salePrice
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val barcode: String = "",
    val type: String = MovementType.IN.name,
    val delta: Long = 0L,
    val quantityAfter: Long = 0L,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun movementType(): MovementType = MovementType.fromRaw(type)
}
