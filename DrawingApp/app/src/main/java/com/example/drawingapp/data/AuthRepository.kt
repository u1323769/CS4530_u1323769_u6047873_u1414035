/**
 * File:         AuthRepository.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * The only place the app talks to Firebase Authentication: sign up, sign in,
 * and sign out with email and password, and who is signed in right now.
 */
package com.example.drawingapp.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class AuthUser(val uid: String, val email: String)

interface AuthRepository {

    val currentUser: StateFlow<AuthUser?>

    suspend fun signUp(email: String, password: String): Result<Unit>

    suspend fun signIn(email: String, password: String): Result<Unit>

    fun signOut()
}

class FirebaseAuthRepository(private val auth: FirebaseAuth) : AuthRepository {

    private val _currentUser = MutableStateFlow(auth.currentUser?.toAuthUser())
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    init {
        auth.addAuthStateListener { _currentUser.value = it.currentUser?.toAuthUser() }
    }

    override suspend fun signUp(email: String, password: String): Result<Unit> = runAuth {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun signIn(email: String, password: String): Result<Unit> = runAuth {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    override fun signOut() = auth.signOut()

    private suspend fun runAuth(call: suspend () -> Unit): Result<Unit> =
        try {
            call()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(friendlyAuthMessage(e), e))
        }

    companion object {
        @Volatile
        private var INSTANCE: FirebaseAuthRepository? = null

        fun getInstance(): FirebaseAuthRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: FirebaseAuthRepository(FirebaseAuth.getInstance()).also { INSTANCE = it }
            }
    }
}

private fun FirebaseUser.toAuthUser() = AuthUser(uid = uid, email = email.orEmpty())

internal fun friendlyAuthMessage(e: Exception): String = when (e) {
    is FirebaseAuthWeakPasswordException -> "Password must be at least 6 characters."
    is FirebaseAuthUserCollisionException -> "An account with that email already exists."
    is FirebaseAuthInvalidUserException -> "No account found for that email."
    is FirebaseAuthInvalidCredentialsException -> "Wrong email or password."
    is FirebaseNetworkException -> "No internet connection. Try again."
    else -> e.message ?: "Something went wrong. Try again."
}
