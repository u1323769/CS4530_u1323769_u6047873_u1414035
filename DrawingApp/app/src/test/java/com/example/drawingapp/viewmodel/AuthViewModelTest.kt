/**
 * File:         AuthViewModelTest.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Tests:
 *   - Sign in / sign up success signs the user in and clears the password
 *   - Wrong password or network error shows errorMessage
 *   - Blank email, bad email, or short password is rejected without calling the repository
 *   - Loading state while waiting, and double taps are ignored
 *   - Sign out clears the user
 *
 * How to run:
 *   ./gradlew testDebugUnitTest, or right-click > Run
 */
package com.example.drawingapp.viewmodel

import com.example.drawingapp.fakes.FakeAuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private lateinit var repo: FakeAuthRepository
    private lateinit var vm: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repo = FakeAuthRepository(signedIn = false)
        vm = AuthViewModel(repo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun typeIn(email: String, password: String) {
        vm.onEmailChange(email)
        vm.onPasswordChange(password)
    }

    // ---------- Success ----------

    @Test
    fun signIn_success_signsInAndClearsPassword() = runTest {
        typeIn("me@example.com", "secret123")

        vm.signIn()

        assertEquals("me@example.com", vm.currentUser.value?.email)
        assertEquals("", vm.uiState.value.password)
        assertNull(vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun signUp_success_signsIn() = runTest {
        typeIn("new@example.com", "secret123")

        vm.signUp()

        assertEquals(listOf("signUp:new@example.com"), repo.calls)
        assertNotNull(vm.currentUser.value)
    }

    @Test
    fun emailIsTrimmedBeforeSending() = runTest {
        typeIn("  me@example.com ", "secret123")

        vm.signIn()

        assertEquals(listOf("signIn:me@example.com"), repo.calls)
    }

    // ---------- Failures from Firebase ----------

    @Test
    fun wrongPassword_showsErrorAndStaysSignedOut() = runTest {
        repo.shouldFail = true
        typeIn("me@example.com", "wrongpass")

        vm.signIn()

        assertEquals("Wrong email or password.", vm.uiState.value.errorMessage)
        assertNull(vm.currentUser.value)
        assertEquals("wrongpass", vm.uiState.value.password)   // kept so they can fix it
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun networkError_showsMessage() = runTest {
        repo.shouldFail = true
        repo.failureMessage = "No internet connection. Try again."
        typeIn("me@example.com", "secret123")

        vm.signIn()

        assertEquals("No internet connection. Try again.", vm.uiState.value.errorMessage)
    }

    @Test
    fun typingAfterAnError_clearsTheError() = runTest {
        repo.shouldFail = true
        typeIn("me@example.com", "wrongpass")
        vm.signIn()

        vm.onPasswordChange("wrongpass2")

        assertNull(vm.uiState.value.errorMessage)
    }

    // ---------- Checked before calling Firebase ----------

    @Test
    fun blankEmail_isRejectedWithoutCallingRepository() = runTest {
        typeIn("   ", "secret123")

        vm.signIn()

        assertEquals("Enter your email.", vm.uiState.value.errorMessage)
        assertTrue(repo.calls.isEmpty())
    }

    @Test
    fun invalidEmail_isRejected() = runTest {
        typeIn("not-an-email", "secret123")

        vm.signIn()

        assertEquals("Enter a valid email address.", vm.uiState.value.errorMessage)
        assertTrue(repo.calls.isEmpty())
    }

    @Test
    fun blankPassword_isRejected() = runTest {
        typeIn("me@example.com", "")

        vm.signIn()

        assertEquals("Enter your password.", vm.uiState.value.errorMessage)
        assertTrue(repo.calls.isEmpty())
    }

    @Test
    fun shortPassword_isRejectedForSignUp() = runTest {
        typeIn("me@example.com", "12345")

        vm.signUp()

        assertEquals("Password must be at least 6 characters.", vm.uiState.value.errorMessage)
        assertTrue(repo.calls.isEmpty())
    }

    // ---------- Loading ----------

    @Test
    fun whileWaiting_isLoadingAndDoubleTapIsIgnored() = runTest {
        val gate = CompletableDeferred<Unit>()
        repo.gate = gate
        typeIn("me@example.com", "secret123")

        vm.signIn()
        assertTrue(vm.uiState.value.isLoading)
        vm.signIn()   // second tap while waiting

        gate.complete(Unit)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(1, repo.calls.size)
    }

    // ---------- Sign out ----------

    @Test
    fun signOut_clearsUserAndForm() = runTest {
        typeIn("me@example.com", "secret123")
        vm.signIn()

        vm.signOut()

        assertNull(vm.currentUser.value)
        assertEquals(AuthUiState(), vm.uiState.value)
    }
}
