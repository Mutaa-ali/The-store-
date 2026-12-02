package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WarehouseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google قبل الوصول إلى المخزن.")
        if (expectedUserId != null && expectedUserId.isNotBlank()) {
            check(uid == expectedUserId) { "تغيّر المستخدم المسجل؛ تم إيقاف العملية." }
        }
        return uid
    }

    fun observeProducts(userId: String): Flow<List<WarehouseProduct>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/products"
        emitAll(
            db.collection("users").document(uid).collection("products")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WarehouseProduct::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMovements(userId: String): Flow<List<StockMovement>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/movements"
        emitAll(
            db.collection("users").document(uid).collection("movements")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StockMovement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProduct(
        userId: String,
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
    ): Result<String> {
        var docPath = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val cleanBarcode = barcode.trim()
            val cleanName = name.trim()
            val cleanCategory = category.trim().ifBlank { "عام" }
            val cleanUnit = unit.trim().ifBlank { "قطعة" }
            val cleanLocation = location?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanBarcode.length in 1..80) { "الباركود يجب أن يكون بين 1 و 80 حرفاً" }
            require(cleanName.length in 1..120) { "اسم الصنف يجب أن يكون بين 1 و 120 حرفاً" }
            require(cleanCategory.length in 1..60) { "التصنيف يجب أن يكون أقل من 60 حرفاً" }
            require(cleanUnit.length in 1..30) { "الوحدة يجب أن تكون أقل من 30 حرفاً" }
            require(quantity in 0L..10_000_000L) { "الكمية غير صالحة" }
            require(minStock in 0L..10_000_000L) { "حد التنبيه غير صالح" }
            require(costPrice in 0.0..100_000_000.0) { "سعر التكلفة غير صالح" }
            require(salePrice in 0.0..100_000_000.0) { "سعر البيع غير صالح" }
            if (cleanLocation != null) require(cleanLocation.length <= 80) { "موقع الرف طويل جداً" }
            if (cleanNotes != null) require(cleanNotes.length <= 300) { "الملاحظات طويلة جداً" }

            val userDoc = db.collection("users").document(uid)
            val productRef = userDoc.collection("products").document()
            docPath = productRef.path

            val payload = mapOf(
                "userId" to uid,
                "barcode" to cleanBarcode,
                "name" to cleanName,
                "category" to cleanCategory,
                "quantity" to quantity,
                "minStock" to minStock,
                "costPrice" to costPrice,
                "salePrice" to salePrice,
                "unit" to cleanUnit,
                "location" to cleanLocation,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(productRef, payload)

            if (quantity > 0L) {
                val movementRef = userDoc.collection("movements").document()
                val movementPayload = mapOf(
                    "userId" to uid,
                    "productId" to productRef.id,
                    "productName" to cleanName,
                    "barcode" to cleanBarcode,
                    "type" to MovementType.IN.name,
                    "delta" to quantity,
                    "quantityAfter" to quantity,
                    "note" to "رصيد افتتاحي",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(movementRef, movementPayload)
            }

            batch.commit().await()
            Result.success(productRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        userId: String,
        existingProduct: WarehouseProduct,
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
    ): Result<Unit> {
        var docPath = "users/$userId/products/${existingProduct.id}"
        return try {
            val uid = requireUserId(userId)
            require(existingProduct.id.isNotBlank()) { "معرّف الصنف غير صالح" }

            val cleanBarcode = barcode.trim()
            val cleanName = name.trim()
            val cleanCategory = category.trim().ifBlank { "عام" }
            val cleanUnit = unit.trim().ifBlank { "قطعة" }
            val cleanLocation = location?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanBarcode.length in 1..80) { "الباركود يجب أن يكون بين 1 و 80 حرفاً" }
            require(cleanName.length in 1..120) { "اسم الصنف يجب أن يكون بين 1 و 120 حرفاً" }
            require(cleanCategory.length in 1..60) { "التصنيف يجب أن يكون أقل من 60 حرفاً" }
            require(cleanUnit.length in 1..30) { "الوحدة يجب أن تكون أقل من 30 حرفاً" }
            require(quantity in 0L..10_000_000L) { "الكمية غير صالحة" }
            require(minStock in 0L..10_000_000L) { "حد التنبيه غير صالح" }
            require(costPrice in 0.0..100_000_000.0) { "سعر التكلفة غير صالح" }
            require(salePrice in 0.0..100_000_000.0) { "سعر البيع غير صالح" }
            if (cleanLocation != null) require(cleanLocation.length <= 80) { "موقع الرف طويل جداً" }
            if (cleanNotes != null) require(cleanNotes.length <= 300) { "الملاحظات طويلة جداً" }

            val userDoc = db.collection("users").document(uid)
            val productRef = userDoc.collection("products").document(existingProduct.id)
            docPath = productRef.path

            val updatePayload = mutableMapOf<String, Any>(
                "barcode" to cleanBarcode,
                "name" to cleanName,
                "category" to cleanCategory,
                "quantity" to quantity,
                "minStock" to minStock,
                "costPrice" to costPrice,
                "salePrice" to salePrice,
                "unit" to cleanUnit,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updatePayload["location"] = cleanLocation ?: FieldValue.delete()
            updatePayload["notes"] = cleanNotes ?: FieldValue.delete()

            val batch = db.batch()
            batch.update(productRef, updatePayload)

            val delta = quantity - existingProduct.quantity
            if (delta != 0L) {
                val movementRef = userDoc.collection("movements").document()
                val movementPayload = mapOf(
                    "userId" to uid,
                    "productId" to existingProduct.id,
                    "productName" to cleanName,
                    "barcode" to cleanBarcode,
                    "type" to MovementType.ADJUST.name,
                    "delta" to delta,
                    "quantityAfter" to quantity,
                    "note" to "تعديل بيانات الصنف",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(movementRef, movementPayload)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(
        userId: String,
        product: WarehouseProduct,
        type: MovementType,
        amount: Long,
        note: String? = null
    ): Result<Long> {
        var docPath = "users/$userId/products/${product.id}"
        return try {
            val uid = requireUserId(userId)
            require(product.id.isNotBlank()) { "معرّف الصنف غير صالح" }

            val newQty: Long
            val delta: Long
            when (type) {
                MovementType.IN -> {
                    require(amount in 1L..10_000_000L) { "أدخل كمية واردة صحيحة" }
                    newQty = product.quantity + amount
                    require(newQty <= 10_000_000L) { "تجاوز الحد الأقصى للمخزون" }
                    delta = amount
                }
                MovementType.OUT -> {
                    require(amount in 1L..10_000_000L) { "أدخل كمية منصرفة صحيحة" }
                    require(product.quantity >= amount) {
                        "الكمية المطلوبة ($amount) أكبر من المتاح (${product.quantity})"
                    }
                    newQty = product.quantity - amount
                    delta = -amount
                }
                MovementType.ADJUST -> {
                    require(amount in 0L..10_000_000L) { "الكمية المستهدفة غير صالحة" }
                    newQty = amount
                    delta = newQty - product.quantity
                }
            }

            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanNote != null) require(cleanNote.length <= 200) { "الملاحظة طويلة جداً" }

            val userDoc = db.collection("users").document(uid)
            val productRef = userDoc.collection("products").document(product.id)
            docPath = productRef.path
            val movementRef = userDoc.collection("movements").document()

            val movementPayload = mapOf(
                "userId" to uid,
                "productId" to product.id,
                "productName" to product.name,
                "barcode" to product.barcode,
                "type" to type.name,
                "delta" to delta,
                "quantityAfter" to newQty,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.update(
                productRef,
                mapOf(
                    "quantity" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(movementRef, movementPayload)
            batch.commit().await()

            Result.success(newQty)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        var docPath = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "معرّف الصنف غير صالح" }
            val docRef = db.collection("users").document(uid)
                .collection("products").document(productId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMovement(userId: String, movementId: String): Result<Unit> {
        var docPath = "users/$userId/movements/$movementId"
        return try {
            val uid = requireUserId(userId)
            require(movementId.isNotBlank()) { "معرّف الحركة غير صالح" }
            val docRef = db.collection("users").document(uid)
                .collection("movements").document(movementId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
