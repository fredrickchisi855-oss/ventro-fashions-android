package com.ventrofashions.app.network

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.POST

data class LoginRequest(val email: String, val password: String)
data class RegisterRequest(
    val fullName: String,
    val email: String,
    val phone: String,
    val password: String
)
data class AuthResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("token_type") val tokenType: String = "Bearer",
    val role: String,
    @SerializedName("expires_in") val expiresIn: Long
)

interface AuthApi {
    @POST("v1/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse
}
