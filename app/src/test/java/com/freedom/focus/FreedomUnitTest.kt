package com.freedom.focus

import com.freedom.focus.data.FreedomDatabase
import com.freedom.focus.data.FreedomPrefs
import com.freedom.focus.service.FocusForegroundService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreedomUnitTest {

    @Test
    fun normalizeYoutubeUrl_blocksUnsafeSchemes() {
        val js = FreedomDatabase.normalizeYoutubeUrl("javascript:alert(1)")
        assertTrue(js.startsWith("https://m.youtube.com/results?search_query="))
        assertFalse(js.startsWith("javascript:"))

        val file = FreedomDatabase.normalizeYoutubeUrl("file:///etc/passwd")
        assertTrue(file.startsWith("https://m.youtube.com/results?search_query="))

        val evil = FreedomDatabase.normalizeYoutubeUrl("https://evil.com/watch?v=123")
        assertTrue(evil.startsWith("https://m.youtube.com/results?search_query="))
    }

    @Test
    fun normalizeYoutubeUrl_acceptsValidYoutubeAndHandles() {
        val watch = FreedomDatabase.normalizeYoutubeUrl("https://www.youtube.com/watch?v=abc123")
        assertEquals("https://m.youtube.com/watch?v=abc123", watch)

        val httpUpgraded = FreedomDatabase.normalizeYoutubeUrl("http://youtube.com/watch?v=xyz")
        assertEquals("https://m.youtube.com/watch?v=xyz", httpUpgraded)

        val handle = FreedomDatabase.normalizeYoutubeUrl("@3blue1brown")
        assertEquals("https://m.youtube.com/@3blue1brown/videos", handle)

        val cleanHandle = FreedomDatabase.normalizeYoutubeUrl("@foo<script>")
        assertEquals("https://m.youtube.com/@fooscript/videos", cleanHandle)
    }

    @Test
    fun formatMs_formatsCorrectlyAndClampsNegatives() {
        assertEquals("00:00", FocusForegroundService.formatMs(-5000L))
        assertEquals("00:00", FocusForegroundService.formatMs(0L))
        assertEquals("00:59", FocusForegroundService.formatMs(59_000L))
        assertEquals("25:00", FocusForegroundService.formatMs(25 * 60_000L))
        assertEquals("1:05:09", FocusForegroundService.formatMs((3600 + 309) * 1000L))
    }

    @Test
    fun bankingSafeList_containsMajorUpiAndBankApps() {
        val safe = FreedomPrefs.BANKING_UPI_SAFE_PACKAGES
        assertTrue("net.one97.paytm" in safe)
        assertTrue("com.google.android.apps.nbu.paisa.user" in safe)
        assertTrue("com.phonepe.app" in safe)
        assertTrue("in.org.npci.upiapp" in safe)
        assertTrue("com.sbi.lotusintouch" in safe)
        assertTrue("com.snapwork.hdfc" in safe)
        assertTrue("com.csam.icici.bank.imobile" in safe)
    }

    @Test
    fun systemProtectedPackages_containsFreedomAndSettings() {
        val sys = FreedomPrefs.SYSTEM_PROTECTED_PACKAGES
        assertTrue("com.freedom.focus" in sys)
        assertTrue("com.android.settings" in sys)
        assertTrue("com.android.systemui" in sys)
    }
}
