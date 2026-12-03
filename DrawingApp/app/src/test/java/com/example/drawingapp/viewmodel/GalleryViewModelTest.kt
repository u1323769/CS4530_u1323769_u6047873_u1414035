/**
 * File:         GalleryViewModelTest.kt
 * Owner:        Shea
 * Phase:        2, updated in 4
 *
 * Tests gallery list shows saved drawings, delete removes one
 */
package com.example.drawingapp.viewmodel

import com.example.drawingapp.data.DrawingRepository
import com.example.drawingapp.data.ImageStorage
import com.example.drawingapp.fakes.FakeAuthRepository
import com.example.drawingapp.fakes.FakeCloudRepository
import com.example.drawingapp.model.NEW_DRAWING_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private var now = 1_000L
    private lateinit var repo: DrawingRepository
    private lateinit var cloud: FakeCloudRepository
    private lateinit var auth: FakeAuthRepository
    private lateinit var vm: GalleryViewModel

    /** Stands in for turning a drawing into a PNG (the real one needs Android graphics). */
    private val fakePng = byteArrayOf(1, 2, 3)
    private var renderFails = false

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = DrawingRepository(
            dao = FakeDrawingDao(),
            imageStorage = ImageStorage(tempFolder.newFolder()),
            ioDispatcher = dispatcher,
            clock = { now }
        )
        cloud = FakeCloudRepository()
        auth = FakeAuthRepository()   // signed in as test@example.com
        vm = makeViewModel()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun makeViewModel() = GalleryViewModel(
        repository = repo,
        cloudRepository = cloud,
        authRepository = auth,
        renderPng = { if (renderFails) throw IllegalStateException("render failed") else fakePng }
    )

    /** The list is a WhileSubscribed StateFlow, so something must be collecting it. */
    private fun TestScope.collectDrawings() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.drawings.collect {} }
    }

    /** Saves a new drawing through the repository, the way DrawingViewModel would. */
    private suspend fun saveDrawing(title: String, at: Long): Long {
        now = at
        return repo.saveDrawing(NEW_DRAWING_ID, title, emptyList(), null, null)
    }

    // ---------- Gallery list shows saved drawings ----------

    @Test
    fun list_isEmptyWhenNothingSaved() = runTest {
        collectDrawings()

        assertTrue(vm.drawings.value.isEmpty())
    }

    @Test
    fun list_showsEverySavedDrawing() = runTest {
        collectDrawings()
        saveDrawing("Sunset", at = 100)
        saveDrawing("Portrait", at = 200)
        saveDrawing("Doodle", at = 300)

        assertEquals(3, vm.drawings.value.size)
        assertEquals(
            setOf("Sunset", "Portrait", "Doodle"),
            vm.drawings.value.map { it.title }.toSet()
        )
    }

    @Test
    fun list_showsMostRecentlyEditedFirst() = runTest {
        collectDrawings()
        saveDrawing("old", at = 100)
        saveDrawing("newest", at = 300)
        saveDrawing("middle", at = 200)

        assertEquals(listOf("newest", "middle", "old"), vm.drawings.value.map { it.title })
    }

    @Test
    fun list_updatesWhenADrawingIsSavedLater() = runTest {
        collectDrawings()
        assertTrue(vm.drawings.value.isEmpty())

        saveDrawing("Fresh", at = 1)

        assertEquals(listOf("Fresh"), vm.drawings.value.map { it.title })
    }

    // ---------- Delete removes one ----------

    @Test
    fun delete_removesThatDrawing() = runTest {
        collectDrawings()
        val id = saveDrawing("Doomed", at = 1)

        vm.deleteDrawing(id)

        assertTrue(vm.drawings.value.isEmpty())
    }

    @Test
    fun delete_keepsTheOtherDrawings() = runTest {
        collectDrawings()
        saveDrawing("Keep A", at = 100)
        val doomed = saveDrawing("Delete me", at = 200)
        saveDrawing("Keep B", at = 300)

        vm.deleteDrawing(doomed)

        assertEquals(listOf("Keep B", "Keep A"), vm.drawings.value.map { it.title })
    }

    @Test
    fun delete_unknownId_changesNothing() = runTest {
        collectDrawings()
        saveDrawing("Safe", at = 1)

        vm.deleteDrawing(9_999)

        assertEquals(listOf("Safe"), vm.drawings.value.map { it.title })
    }

    @Test
    fun saveToCloud_uploadsDrawingAndReportsSuccess() = runTest {
        val id = saveDrawing("Cat", at = 1)

        vm.saveToCloud(id)

        assertTrue(cloud.calls.contains("uploadDrawing:$id"))
        assertEquals(listOf(0f, 0.5f, 1f), cloud.progressReported)
        assertEquals("Cat", cloud.drawings.single().title)
        assertEquals("Saved to cloud", vm.cloudState.value.message)
        assertNull(vm.cloudState.value.progress)
    }

    @Test
    fun saveToCloud_networkErrorShowsMessage() = runTest {
        val id = saveDrawing("Cat", at = 1)
        cloud.shouldFail = true

        vm.saveToCloud(id)

        assertEquals(cloud.failureMessage, vm.cloudState.value.message)
        assertNull(vm.cloudState.value.progress)
    }

    @Test
    fun saveToCloud_missingDrawingShowsMessage() = runTest {
        vm.saveToCloud(9_999)

        assertEquals("That drawing no longer exists.", vm.cloudState.value.message)
        assertTrue(cloud.calls.isEmpty())
    }

    @Test
    fun saveToCloud_signedOutShowsMessage() = runTest {
        auth = FakeAuthRepository(signedIn = false)
        vm = makeViewModel()
        val id = saveDrawing("Cat", at = 1)

        vm.saveToCloud(id)

        assertEquals("Please sign in first.", vm.cloudState.value.message)
        assertTrue(cloud.calls.isEmpty())
    }

    @Test
    fun saveToCloud_renderFailureShowsMessage() = runTest {
        val id = saveDrawing("Cat", at = 1)
        renderFails = true

        vm.saveToCloud(id)

        assertEquals("Couldn't prepare the image for upload.", vm.cloudState.value.message)
        assertTrue(cloud.calls.isEmpty())
    }

    @Test
    fun clearCloudMessage_removesTheMessage() = runTest {
        val id = saveDrawing("Cat", at = 1)
        vm.saveToCloud(id)

        vm.clearCloudMessage()

        assertNull(vm.cloudState.value.message)
    }

    @Test
    fun share_uploadsThenSharesWithReceiver() = runTest {
        val id = saveDrawing("Cat", at = 1)

        vm.share(id, "friend@example.com")

        assertTrue(cloud.calls.contains("uploadDrawing:$id"))
        assertEquals(1, cloud.shares.size)
        assertEquals("friend@example.com", cloud.shares.single().receiverEmail)
        assertEquals("Shared with friend@example.com", vm.cloudState.value.message)
    }

    @Test
    fun share_invalidEmailShowsError() = runTest {
        val id = saveDrawing("Cat", at = 1)

        vm.share(id, "not-an-email")

        assertTrue(cloud.shares.isEmpty())
        assertEquals("Enter a valid email address.", vm.cloudState.value.message)
    }

    @Test
    fun share_withYourselfIsRejected() = runTest {
        val id = saveDrawing("Cat", at = 1)

        vm.share(id, FakeAuthRepository.TEST_USER.email)

        assertTrue(cloud.shares.isEmpty())
        assertEquals("You can't share a drawing with yourself.", vm.cloudState.value.message)
    }

    @Test
    fun share_networkErrorShowsMessage() = runTest {
        val id = saveDrawing("Cat", at = 1)
        cloud.shouldFail = true

        vm.share(id, "friend@example.com")

        assertTrue(cloud.shares.isEmpty())
        assertEquals(cloud.failureMessage, vm.cloudState.value.message)
    }
}
