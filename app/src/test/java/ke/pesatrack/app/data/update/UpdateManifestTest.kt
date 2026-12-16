package ke.pesatrack.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManifestTest {
    private val digest = "a".repeat(64)

    @Test
    fun parsesReleaseManifest() {
        val info = UpdateManifest.parse(
            """
            {
              "versionCode": 4,
              "versionName": "1.3",
              "apkUrl": "https://github.com/dakan29/PesaTraq/releases/download/v1.3/PesaTraq-1.3-arm64.apk",
              "sha256": "${digest.uppercase()}",
              "notes": ["Freedom tab", "Update checker"],
              "notesSw": ["Kichupo cha uhuru", "Kikagua sasisho"],
              "publishedAt": "2026-12-16"
            }
            """.trimIndent()
        )
        assertEquals(4, info.versionCode)
        assertEquals("1.3", info.versionName)
        assertEquals(digest, info.sha256)
        assertEquals(listOf("Freedom tab", "Update checker"), info.notes)
        assertEquals(listOf("Kichupo cha uhuru", "Kikagua sasisho"), info.notesSw)
        assertEquals("2026-12-16", info.publishedAt)
    }

    @Test
    fun fallsBackToEnglishNotesWhenSwahiliMissing() {
        val info = UpdateManifest.parse(
            """
            {
              "versionCode": 5,
              "versionName": "1.4",
              "apkUrl": "https://example.com/PesaTraQ.apk",
              "sha256": "$digest",
              "notes": ["Faster import"]
            }
            """.trimIndent()
        )
        assertEquals(listOf("Faster import"), info.notesSw)
        assertTrue(info.publishedAt == null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInsecureDownloadUrl() {
        UpdateManifest.parse(
            """
            {
              "versionCode": 4,
              "versionName": "1.3",
              "apkUrl": "http://example.com/PesaTraQ.apk",
              "sha256": "$digest"
            }
            """.trimIndent()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidDigest() {
        UpdateManifest.parse(
            """
            {
              "versionCode": 4,
              "versionName": "1.3",
              "apkUrl": "https://example.com/PesaTraQ.apk",
              "sha256": "not-a-digest"
            }
            """.trimIndent()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingVersionCode() {
        UpdateManifest.parse(
            """
            {
              "versionName": "1.3",
              "apkUrl": "https://example.com/PesaTraQ.apk",
              "sha256": "$digest"
            }
            """.trimIndent()
        )
    }
}
