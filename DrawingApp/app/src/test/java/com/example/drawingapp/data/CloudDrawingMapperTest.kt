/**
 * File:         CloudDrawingMapperTest.kt
 * Owner:        Serena
 * Phase:        4
 *
 */
package com.example.drawingapp.data

import com.example.drawingapp.data.CloudDrawingMapper.FIELD_DRAWING_ID
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_IMAGE_URL
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_IS_SHARED
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_RECEIVER_EMAIL
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_SENDER_EMAIL
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_SENDER_ID
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_TIMESTAMP
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_TITLE
import com.example.drawingapp.data.CloudDrawingMapper.FIELD_USER_ID
import com.example.drawingapp.model.CloudDrawing
import com.example.drawingapp.model.SharedDrawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudDrawingMapperTest {

    private val drawing = CloudDrawing(
        id = "uid1_5",
        userId = "uid1",
        title = "Sunset",
        imageUrl = "https://example.com/sunset.png",
        timestamp = 1_700_000_000_000L,
        isShared = true
    )

    private val share = SharedDrawing(
        id = "share1",
        drawingId = "uid1_5",
        title = "Sunset",
        imageUrl = "https://example.com/sunset.png",
        senderId = "uid1",
        senderEmail = "serena@example.com",
        receiverEmail = "shea@example.com",
        timestamp = 1_700_000_100_000L
    )

    @Test
    fun cloudDrawing_toMapAndBack_isUnchanged() {
        val map = CloudDrawingMapper.toMap(drawing)
        assertEquals(drawing, CloudDrawingMapper.toCloudDrawing(drawing.id, map))
    }

    @Test
    fun cloudDrawing_map_usesExpectedFieldNames() {
        // Caroline's firestore.rules depend on these names
        val map = CloudDrawingMapper.toMap(drawing)
        assertEquals(
            setOf(FIELD_USER_ID, FIELD_TITLE, FIELD_IMAGE_URL, FIELD_TIMESTAMP, FIELD_IS_SHARED),
            map.keys
        )
    }

    @Test
    fun cloudDrawing_missingUserId_returnsNull() {
        val map = CloudDrawingMapper.toMap(drawing) - FIELD_USER_ID
        assertNull(CloudDrawingMapper.toCloudDrawing(drawing.id, map))
    }

    @Test
    fun cloudDrawing_missingImageUrl_returnsNull() {
        val map = CloudDrawingMapper.toMap(drawing) - FIELD_IMAGE_URL
        assertNull(CloudDrawingMapper.toCloudDrawing(drawing.id, map))
    }

    @Test
    fun cloudDrawing_wrongTypeField_returnsNull() {
        val map = CloudDrawingMapper.toMap(drawing) + (FIELD_USER_ID to 12345)
        assertNull(CloudDrawingMapper.toCloudDrawing(drawing.id, map))
    }

    @Test
    fun cloudDrawing_blankId_returnsNull() {
        assertNull(CloudDrawingMapper.toCloudDrawing("  ", CloudDrawingMapper.toMap(drawing)))
    }

    @Test
    fun cloudDrawing_emptyDocument_returnsNull() {
        assertNull(CloudDrawingMapper.toCloudDrawing("abc", emptyMap()))
    }

    @Test
    fun cloudDrawing_missingOptionalFields_useDefaults() {
        val map = mapOf(FIELD_USER_ID to "uid1", FIELD_IMAGE_URL to "https://example.com/a.png")
        val result = CloudDrawingMapper.toCloudDrawing("doc1", map)!!

        assertEquals(CloudDrawingMapper.DEFAULT_TITLE, result.title)
        assertEquals(0L, result.timestamp)
        assertFalse(result.isShared)
    }

    @Test
    fun cloudDrawing_blankTitle_usesDefault() {
        val map = CloudDrawingMapper.toMap(drawing) + (FIELD_TITLE to "   ")
        assertEquals(
            CloudDrawingMapper.DEFAULT_TITLE,
            CloudDrawingMapper.toCloudDrawing(drawing.id, map)!!.title
        )
    }

    @Test
    fun cloudDrawing_timestampAsOtherNumberType_isAccepted() {
        // Firestore can hand numbers back as Int or Double
        val map = CloudDrawingMapper.toMap(drawing) + (FIELD_TIMESTAMP to 42.0)
        assertEquals(42L, CloudDrawingMapper.toCloudDrawing(drawing.id, map)!!.timestamp)
    }

    @Test
    fun cloudDrawing_isSharedWrongType_defaultsToFalse() {
        val map = CloudDrawingMapper.toMap(drawing) + (FIELD_IS_SHARED to "yes")
        assertFalse(CloudDrawingMapper.toCloudDrawing(drawing.id, map)!!.isShared)
    }

    @Test
    fun sharedDrawing_toMapAndBack_isUnchanged() {
        val map = CloudDrawingMapper.toMap(share)
        assertEquals(share, CloudDrawingMapper.toSharedDrawing(share.id, map))
    }

    @Test
    fun sharedDrawing_missingRequiredField_returnsNull() {
        val required = listOf(FIELD_DRAWING_ID, FIELD_IMAGE_URL, FIELD_SENDER_ID, FIELD_RECEIVER_EMAIL)
        for (field in required) {
            val map = CloudDrawingMapper.toMap(share) - field
            assertNull("Missing $field should give null", CloudDrawingMapper.toSharedDrawing(share.id, map))
        }
    }

    @Test
    fun sharedDrawing_missingSenderEmail_stillLoads() {
        val map = CloudDrawingMapper.toMap(share) - FIELD_SENDER_EMAIL
        val result = CloudDrawingMapper.toSharedDrawing(share.id, map)
        assertNotNull(result)
        assertEquals("", result!!.senderEmail)
    }

    @Test
    fun sharedDrawing_emailsAreNormalizedWhenSaving() {
        val messy = share.copy(senderEmail = "  Serena@Example.COM ", receiverEmail = "SHEA@example.com  ")
        val map = CloudDrawingMapper.toMap(messy)

        assertEquals("serena@example.com", map[FIELD_SENDER_EMAIL])
        assertEquals("shea@example.com", map[FIELD_RECEIVER_EMAIL])
    }

    @Test
    fun sharedDrawing_emailsAreNormalizedWhenLoading() {
        val map = CloudDrawingMapper.toMap(share) + (FIELD_RECEIVER_EMAIL to " Shea@Example.com ")
        assertEquals("shea@example.com", CloudDrawingMapper.toSharedDrawing(share.id, map)!!.receiverEmail)
    }

    @Test
    fun normalizeEmail_trimsAndLowercases() {
        assertEquals("caroline@example.com", CloudDrawingMapper.normalizeEmail("  Caroline@EXAMPLE.com "))
    }

    @Test
    fun isValidEmail_acceptsNormalAddresses() {
        listOf("a@b.co", "serena.h@utah.edu", "  Shea@Example.com ").forEach {
            assertTrue("$it should be valid", CloudDrawingMapper.isValidEmail(it))
        }
    }

    @Test
    fun isValidEmail_rejectsBadAddresses() {
        listOf("", "plainaddress", "@example.com", "a@", "a@b", "a@.com", "a@b.com.", "a b@c.com", "a@@b.com")
            .forEach { assertFalse("'$it' should be invalid", CloudDrawingMapper.isValidEmail(it)) }
    }
}