package com.ventrofashions.app.auth

import android.content.Context
import com.ventrofashions.app.network.AuthRequest
import com.ventrofashions.app.network.VentroApiFactory

class AuthRepository(context: Context) {
    private val tokenStore = AuthTokenStore(context.applicationContext)
    private val api = VentroApiFactory.auth()

    suspend fun signIn(email: String, password: String): String {
        val response = api.login(AuthRequest(email = email.trim(), password = password))
        tokenStore.save(response.token)
        return response.user.role
    }

    suspend fun register(displayName: String, email: String, password: String): String {
        val response = api.register(
            AuthRequest(
                email = email.trim(),
                password = password,
                displayName = displayName.trim()
            )
        )
        tokenStore.save(response.token)
        return response.user.role
    }

    fun signOut() = tokenStore.clear()
}
