package com.ventrofashions.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Local-first storage boundary. UI and business logic should read from Room,
 * then enqueue changes for later network synchronisation.
 */
class OfflineStore(context: Context) {
    private val dao = VentroDatabase.getInstance(context).ventroDao()

    fun products(): Flow<List<ProductEntity>> = dao.observeProducts()
    fun orders(): Flow<List<OrderEntity>> = dao.observeOrders()

    suspend fun saveProduct(product: ProductEntity) {
        dao.saveProduct(product.copy(needsSync = true))
        dao.enqueue(
            SyncQueueEntity(
                recordType = "product",
                recordId = product.id,
                operation = "upsert"
            )
        )
    }

    suspend fun saveOrder(order: OrderEntity) {
        dao.saveOrder(order.copy(needsSync = true))
        dao.enqueue(
            SyncQueueEntity(
                recordType = "order",
                recordId = order.id,
                operation = "upsert"
            )
        )
    }

    // Server-originated records are stored without creating outbound sync work.
    suspend fun saveSyncedProduct(product: ProductEntity) {
        dao.saveProduct(product.copy(needsSync = false))
    }

    suspend fun pendingChanges(): List<SyncQueueEntity> = dao.pendingSync()
}
