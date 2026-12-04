package ru.droidforge.monetization

import org.junit.Assert.assertThrows
import org.junit.Test

class MonetizationBackendClientTest {
    private val client=MonetizationBackendClient()
    @Test fun rejectsHttpEndpoint() {
        assertThrows(IllegalArgumentException::class.java) { client.runSuite("http://example.test/test/monetization") }
    }
    @Test fun rejectsProductionLookingPath() {
        assertThrows(IllegalArgumentException::class.java) { client.runSuite("https://api.example.com/v1/monetization") }
    }
    @Test fun rejectsCredentialsAndQueryParameters() {
        assertThrows(IllegalArgumentException::class.java) { client.runSuite("https://user:pass@example.com/test/monetization") }
        assertThrows(IllegalArgumentException::class.java) { client.runSuite("https://example.com/test/monetization?mode=prod") }
    }
}
