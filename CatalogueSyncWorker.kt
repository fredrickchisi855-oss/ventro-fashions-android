package com.ventrofashions.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ventrofashions.app.data.OfflineStore
import com.ventrofashions.app.data.ProductEntity
import com.ventrofashions.app.network.VentroApiFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pulls the published catalogue into the local Room database.
 * WorkManager should schedule this worker with a connected-network constraint.
 */
class CatalogueSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val response = VentroApiFactory.create().getProducts()
            val store = OfflineStore(applicationContext)
            response.products.forEach { dto ->
                // Catalogue refresh writes the server snapshot locally.
                // This starter does not yet resolve concurrent local/admin edits.
                store.saveSyncedProduct(
                    ProductEntity(
                        id = dto.id,
                        name = dto.name,
                        productCode = dto.productCode,
                        category = dto.category,
                        description = dto.description,
                        priceUsdCents = dto.priceUsdMinor,
                        priceZiGMinor = dto.priceZigMinor,
                        priceZarMinor = dto.priceZarMinor,
                        priceBwpMinor = dto.priceBwpMinor,
                        priceZmwMinor = dto.priceZmwMinor,
                        priceGbpMinor = dto.priceGbpMinor,
                        stockQuantity = dto.stockQuantity,
                        updatedAt = dto.updatedAt,
                        needsSync = false
                    )
                )
            }
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
