/**
 * File:         CloudGalleryViewModelTest.kt
 * Owner:        Shea
 * Phase:        4
 *
 * Tests CloudGalleryViewModel with Serena's FakeCloudRepository and
 * Caroline's FakeAuthRepository (no Firebase needed).
 */
package com.example.drawingapp.viewmodel

import com.example.drawingapp.fakes.FakeAuthRepository
import com.example.drawingapp.fakes.FakeCloudRepository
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
class CloudGalleryViewModelTest {

    private lateinit var cloud: FakeCloudRepository
    private lateinit var auth: FakeAuthRepository
    private var importedTitle: String? = null
    private var importedBytes: ByteArray? = null

    private val me = FakeAuthRepository.TEST_USER   // ASSUMPTION: has uid and email

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        cloud = FakeCloudRepository()
        auth = FakeAuthRepository()   // ASSUMPTION: starts signed in as TEST_USER; otherwise sign in here
        importedTitle = null
        importedBytes = null
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = CloudGalleryViewModel(cloud, auth) { title, png ->
        importedTitle = title
        importedBytes = png
        42L
    }

    @Test
    fun loadsMyCloudImages() {
        cloud.seedDrawing(drawingId = 1, title = "Cat")
        cloud.seedDrawing(drawingId = 2, title = "Dog")
        val items = viewModel().uiState.value.myImages
        assertEquals(listOf("Dog", "Cat"), items.map { it.title })   // newest first
        assertFalse(items.any { it.showSharedLabel })
    }

    @Test
    fun myImageShowsSharedLabelOnceShared() = runTest {
        val d = cloud.seedDrawing(title = "Cat")
        cloud.shareDrawing(d, me.email, "friend@example.com")
        val item = viewModel().uiState.value.myImages.single()
        assertTrue(item.showSharedLabel)
    }

    @Test
    fun loadsSharedByMeWithShareId() = runTest {
        val d = cloud.seedDrawing(title = "Cat")
        cloud.shareDrawing(d, me.email, "friend@example.com")
        val item = viewModel().uiState.value.sharedByMe.single()
        assertTrue(item.showSharedLabel)
        assertNotNull(item.shareId)
        assertEquals("To friend@example.com", item.subtitle)
    }

    @Test
    fun loadsSharedWithMe() = runTest {
        val theirs = cloud.seedDrawing(title = "Theirs", userId = "other-user")
        cloud.shareDrawing(theirs, "other@example.com", me.email)
        val item = viewModel().uiState.value.sharedWithMe.single()
        assertEquals("Theirs", item.title)
        assertEquals("From other@example.com", item.subtitle)
        assertNull(item.shareId)   // can't unshare something shared with you
    }

    @Test
    fun selectTabChangesCurrentItems() = runTest {
        cloud.seedDrawing(title = "Mine")
        val theirs = cloud.seedDrawing(drawingId = 9, title = "Theirs", userId = "other-user")
        cloud.shareDrawing(theirs, "other@example.com", me.email)
        val vm = viewModel()
        assertEquals("Mine", vm.uiState.value.currentItems.single().title)
        vm.selectTab(CloudTab.SHARED_WITH_ME)
        assertEquals("Theirs", vm.uiState.value.currentItems.single().title)
    }

    @Test
    fun networkErrorShowsMessageAndKeepsAppUsable() {
        cloud.shouldFail = true
        val s = viewModel().uiState.value
        assertEquals(cloud.failureMessage, s.error)
        assertFalse(s.isLoading)
        assertTrue(s.myImages.isEmpty())
    }

    @Test
    fun loadingFlagIsTrueUntilRepositoryResponds() {
        val gate = CompletableDeferred<Unit>()
        cloud.gate = gate
        val vm = viewModel()
        assertTrue(vm.uiState.value.isLoading)
        gate.complete(Unit)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun unshareRemovesShareAndRefreshes() = runTest {
        val d = cloud.seedDrawing()
        cloud.shareDrawing(d, me.email, "friend@example.com")
        val vm = viewModel()
        vm.unshare(vm.uiState.value.sharedByMe.single())
        assertTrue(cloud.shares.isEmpty())
        assertTrue(vm.uiState.value.sharedByMe.isEmpty())
        assertFalse(vm.uiState.value.myImages.single().showSharedLabel)
    }

    @Test
    fun unshareFailureShowsError() = runTest {
        val d = cloud.seedDrawing()
        cloud.shareDrawing(d, me.email, "friend@example.com")
        val vm = viewModel()
        val item = vm.uiState.value.sharedByMe.single()
        cloud.shouldFail = true
        vm.unshare(item)
        assertEquals(cloud.failureMessage, vm.uiState.value.error)
        assertFalse(vm.uiState.value.isWorking)
    }

    @Test
    fun importDownloadsSavesAndReportsNewId() {
        cloud.seedDrawing(title = "Cat", png = byteArrayOf(9, 8, 7))
        val vm = viewModel()
        var newId: Long? = null
        vm.importToCanvas(vm.uiState.value.myImages.single()) { newId = it }
        assertEquals("Cat", importedTitle)
        assertTrue(importedBytes!!.contentEquals(byteArrayOf(9, 8, 7)))
        assertEquals(42L, newId)
        assertFalse(vm.uiState.value.isWorking)
    }

    @Test
    fun importFailureDoesNotSaveAnything() {
        cloud.seedDrawing(title = "Cat")
        val vm = viewModel()
        val item = vm.uiState.value.myImages.single()
        cloud.shouldFail = true
        var called = false
        vm.importToCanvas(item) { called = true }
        assertNull(importedBytes)
        assertFalse(called)
        assertEquals(cloud.failureMessage, vm.uiState.value.error)
    }

    @Test
    fun clearFeedbackResetsMessageAndError() {
        cloud.shouldFail = true
        val vm = viewModel()
        vm.clearFeedback()
        assertNull(vm.uiState.value.error)
        assertNull(vm.uiState.value.message)
    }
}

