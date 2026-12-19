package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.SecureTokenStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SkillgrahRobolectricTest {

    @Test
    fun `app name matches exact SKILLGRAH brand spelling`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SKILLGRAH", context.getString(R.string.app_name))
        assertEquals("Skills at your home.", context.getString(R.string.tagline))
    }

    @Test
    fun `server url validation enforces https except loopback dev`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureTokenStore(context)
        assertTrue(store.isValidServerUrl(""))
        assertTrue(store.isValidServerUrl("https://api.skillgrah.in"))
        assertTrue(store.isValidServerUrl("http://10.0.2.2:5000"))
        assertTrue(store.isValidServerUrl("http://localhost:5000"))
        assertFalse(store.isValidServerUrl("http://api.skillgrah.in"))
        assertFalse(store.isValidServerUrl("ftp://skillgrah.in"))
    }
}
