package com.ventrofashions.app.network

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Body
import retrofit2.http.Header

data class ProductDto(
    val id: String,
    val name: String,
    @SerializedName("product_code") val productCode: String,
    val category: String,
    val description: String = "",
    @SerializedName("price_usd_minor") val priceUsdMinor: Long?,
    @SerializedName("price_zig_minor") val priceZigMinor: Long?,
    @SerializedName("price_zar_minor") val priceZarMinor: Long?,
    @SerializedName("price_bwp_minor") val priceBwpMinor: Long?,
    @SerializedName("price_zmw_minor") val priceZmwMinor: Long?,
    @SerializedName("price_gbp_minor") val priceGbpMinor: Long?,
    @SerializedName("stock_quantity") val stockQuantity: Int,
    @SerializedName("updated_at") val updatedAt: Long
)

data class ProductsResponse(val products: List<ProductDto>)

interface VentroApi {
    @GET("v1/products")
    suspend fun getProducts(): ProductsResponse
}

object VentroApiFactory {
    // Connected to the VENTRO FASHIONS Cloudflare Worker.
    private const val BASE_URL = "https://ventro-fashions-api.ventrofashions.workers.dev/"

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun create(): VentroApi = retrofit.create(VentroApi::class.java)
    fun auth(): VentroAuthApi = retrofit.create(VentroAuthApi::class.java)
}


data class AuthRequest(
    val email: String,
    val password: String,
    val displayName: String? = null
)

data class AuthUser(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String
)

data class AuthResponse(val token: String, val user: AuthUser)

interface VentroAuthApi {
    @POST("v1/auth/login")
    suspend fun login(@Body request: AuthRequest): AuthResponse

    @POST("v1/auth/register")
    suspend fun register(@Body request: AuthRequest): AuthResponse

    @GET("v1/me")
    suspend fun currentUser(@Header("Authorization") bearerToken: String): Map<String, Any>
}
