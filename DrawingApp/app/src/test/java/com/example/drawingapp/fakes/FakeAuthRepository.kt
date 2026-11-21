/**
 * File:         FakeAuthRepository.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Pretend AuthRepository for tests (no real Firebase).
 */
package com.example.drawingapp.fakes

import com.example.drawingapp.data.AuthRepository
import com.example.drawingapp.data.AuthUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeAuthRepository(signedIn: Boolean = true) : AuthRepository {

    private val _currentUser = MutableStateFlow(if (signedIn) TEST_USER else null)
    override val currentUser: StateFlow<AuthUser?> = _currentUser

    var shouldFail = false
    var failureMessage = "Wrong email or password."
    var gate: CompletableDeferred<Unit>? = null

    val calls = mutableListOf<String>()

    override suspend fun signUp(email: String, password: String): Result<Unit> =
        respond("signUp", email)

    override suspend fun signIn(email: String, password: String): Result<Unit> =
        respond("signIn", email)

    override fun signOut() {
        calls += "signOut"
        _currentUser.value = null
    }

    private suspend fun respond(action: String, email: String): Result<Unit> {
        calls += "$action:$email"
        gate?.await()
        if (shouldFail) return Result.failure(Exception(failureMessage))
        _currentUser.value = AuthUser(uid = TEST_USER.uid, email = email)
        return Result.success(Unit)
    }

    companion object {
        val TEST_USER = AuthUser(uid = "test-uid", email = "test@example.com")
    }
}
