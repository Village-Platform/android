package com.aghourservices.data.emergency

import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.EmergencyCategoryDto
import com.aghourservices.data.remote.EmergencyDirectoryDto
import com.aghourservices.data.remote.EmergencyDirectoryNumberDto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class EmergencyContactsRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }
    private val bundled = BundledEmergencyDirectory.directory
    private val server = EmergencyDirectoryDto(
        categories = listOf(
            EmergencyCategoryDto("critical", "الطوارئ", listOf(EmergencyDirectoryNumberDto(1, "الإسعاف", "123", showOnHome = true))),
        ),
    )

    private fun cacheFile(): File = File(Files.createTempDirectory("emergency").toFile(), "emergency_numbers.json")

    @Test
    fun showsTheBundledDirectoryUntilTheServerAnswers() = runBlocking {
        val repository = EmergencyContactsRepository({ ApiResult.Failure("offline") }, json, cacheFile(), this)

        assertSame(bundled, repository.directory.value)
        assertFalse(repository.refresh())
        assertSame(bundled, repository.directory.value)
    }

    @Test
    fun keepsTheServersAnswerOnTheDeviceForTheNextStart() = runBlocking {
        val file = cacheFile()
        val online = EmergencyContactsRepository({ ApiResult.Success(server) }, json, file, this)

        assertTrue(online.refresh())
        assertEquals(listOf("123"), online.directory.value.homeShortcuts.map { it.phoneNumber })
        assertTrue(file.exists())

        val offline = EmergencyContactsRepository({ ApiResult.Failure("offline") }, json, file, this)
        val restored = withTimeout(2_000) { offline.directory.first { it !== bundled } }
        assertEquals(online.directory.value, restored)
    }

    @Test
    fun anEmptyAnswerKeepsWhatIsShown() = runBlocking {
        val repository = EmergencyContactsRepository({ ApiResult.Success(EmergencyDirectoryDto()) }, json, cacheFile(), this)

        assertTrue(repository.refresh())
        assertSame(bundled, repository.directory.value)
    }

    @Test
    fun asksTheServerAtMostEveryFiveMinutesUnlessForced() = runBlocking {
        var calls = 0
        var clock = 0L
        val repository = EmergencyContactsRepository({ calls++; ApiResult.Success(server) }, json, cacheFile(), this, now = { clock })

        repository.refresh()
        clock += EmergencyContactsRepository.MIN_INTERVAL_MS - 1
        repository.refresh()
        assertEquals(1, calls)

        repository.refresh(force = true)
        clock += EmergencyContactsRepository.MIN_INTERVAL_MS
        repository.refresh()
        assertEquals(3, calls)
    }
}
