package com.aghourservices.ui.home

import com.aghourservices.data.remote.HomeBannerDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BannerMediaTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun readsTheVideoUrlAndStillReadsBannersFromBeforeIt() {
        val withVideo = json.decodeFromString<HomeBannerDto>("""{"id":1,"title":"t","image_url":"/i","video_url":"/v"}""")
        val older = json.decodeFromString<HomeBannerDto>("""{"id":2,"title":"t","image_url":"/i"}""")
        assertEquals("/v", withVideo.videoUrl)
        assertNull(older.videoUrl)
    }

    @Test
    fun videosPlayByThemselvesOnlyOnWifiWithoutDataSaver() {
        assertTrue(autoplayBannerVideo("/v", metered = false, dataSaver = false))
        assertFalse(autoplayBannerVideo("/v", metered = true, dataSaver = false))
        assertFalse(autoplayBannerVideo("/v", metered = false, dataSaver = true))
        assertFalse(autoplayBannerVideo(null, metered = false, dataSaver = false))
        assertFalse(autoplayBannerVideo("  ", metered = false, dataSaver = false))
    }

    @Test
    fun aBlankDescriptionIsNoDescription() {
        assertEquals("خصم ٢٠٪", bannerDescription("  خصم ٢٠٪ "))
        assertNull(bannerDescription("   "))
        assertNull(bannerDescription(null))
    }
}
