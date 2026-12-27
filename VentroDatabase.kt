package com.ventrofashions.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val productCode: String,
    val category: String,
    val description: String = "",
    val priceUsdCents: Long? = null,
    val priceZiGMinor: Long? = null,
    val priceZarMinor: Long? = null,
    val priceBwpMinor: Long? = null,
    val priceZmwMinor: Long? = null,
    val priceGbpMinor: Long? = null,
    val stockQuantity: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val needsSync: Boolean = true
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val orderNumber: String,
    val status: String,
    val paymentStatus: String,
    val currencyCode: String,
    val totalMinorUnits: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val needsSync: Boolean = true
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val queueId: Long = 0,
    val recordType: String,
    val recordId: String,
    val operation: String,
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0
)

@Dao
interface VentroDao {
    @Query("SELECT * FROM products ORDER BY name")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProduct(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProducts(products: List<ProductEntity>)

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveOrder(order: OrderEntity)

    @Query("SELECT * FROM sync_queue ORDER BY queueId")
    suspend fun pendingSync(): List<SyncQueueEntity>

    @Insert
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE queueId = :queueId")
    suspend fun removeQueueItem(queueId: Long)

    @Query("UPDATE sync_queue SET attempts = attempts + 1 WHERE queueId = :queueId")
    suspend fun incrementAttempts(queueId: Long)
}

@Database(
    entities = [ProductEntity::class, OrderEntity::class, SyncQueueEntity::class],
    version = 2,
    exportSchema = true
)
abstract class VentroDatabase : RoomDatabase() {
    abstract fun ventroDao(): VentroDao

    companion object {
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN priceZarMinor INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceBwpMinor INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceZmwMinor INTEGER")
                db.execSQL("ALTER TABLE products ADD COLUMN priceGbpMinor INTEGER")
            }
        }
        @Volatile private var INSTANCE: VentroDatabase? = null

        fun getInstance(context: Context): VentroDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VentroDatabase::class.java,
                    "ventro_fashions.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
