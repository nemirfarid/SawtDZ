package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.GeminiDirectClient
import com.example.data.ai.NatiqClient
import com.example.data.voice.CloudVoiceKeysStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudVoiceEnginesTest {

    @Test
    fun `cout Natiq suit la formule publiee`() {
        assertEquals(4, NatiqClient.estimateTokens("a".repeat(40)))
        assertEquals(7, NatiqClient.estimateTokens("a".repeat(200)))
        assertEquals(15, NatiqClient.estimateTokens("a".repeat(600)))
        assertEquals(27, NatiqClient.estimateTokens("  " + "a".repeat(1200) + "  "))
    }

    @Test
    fun `erreurs Natiq traduites en francais`() {
        val noTokens = NatiqClient.errorFrom(
            402,
            """{"error":{"type":"billing_error","code":"insufficient_tokens","message":"x"}}"""
        )
        assertEquals("insufficient_tokens", noTokens.code)
        assertTrue(noTokens.message!!.contains("jetons"))
        val badKey = NatiqClient.errorFrom(401, """{"error":{"code":"invalid_api_key"}}""")
        assertTrue(badKey.message!!.contains("Clé Natiq"))
        val weird = NatiqClient.errorFrom(500, "pas du json")
        assertTrue(weird.message!!.contains("500"))
    }

    @Test
    fun `erreurs Gemini traduites en francais`() {
        val quota = GeminiDirectClient.errorFrom(
            429,
            """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED","message":"Quota exceeded"}}"""
        )
        assertTrue(quota.message!!.contains("Quota gratuit"))
        assertFalse(quota.isKeyProblem)
        val badKey = GeminiDirectClient.errorFrom(
            400,
            """{"error":{"code":400,"status":"INVALID_ARGUMENT","message":"API key not valid. Please pass a valid API key."}}"""
        )
        assertTrue(badKey.isKeyProblem)
    }

    @Test
    fun `cles gardees sur le telephone avec voix par defaut`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = CloudVoiceKeysStore(context)
        assertFalse(store.hasNatiq)
        assertEquals(CloudVoiceKeysStore.DEFAULT_FEMALE, store.natiqFemaleVoice)
        store.natiqKey = "  natiq_live_test  "
        store.geminiKey = "AIzaTest"
        assertEquals("natiq_live_test", store.natiqKey)
        assertTrue(store.hasNatiq && store.hasGemini)
        store.natiqKey = ""
        assertFalse(store.hasNatiq)
    }
}
