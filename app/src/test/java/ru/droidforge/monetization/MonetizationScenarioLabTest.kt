package ru.droidforge.monetization

import org.junit.Assert.*
import org.junit.Test

class MonetizationScenarioLabTest {
    @Test fun allBuiltInAttackScenariosMatchSecureExpectedOutcomes() {
        val report = MonetizationScenarioLab.run()
        assertEquals(15, report.total)
        assertEquals(15, report.passed)
        assertEquals(0, report.failed)
        assertTrue(report.purchaseResults.first { it.id == "purchase-valid" }.actualGrant)
        assertFalse(report.purchaseResults.first { it.id == "purchase-pending" }.actualGrant)
        assertEquals("TOKEN_REPLAY", report.purchaseResults.first { it.id == "purchase-replay" }.decisionCode)
        assertFalse(report.rewardResults.first { it.id == "reward-client-only" }.actualGrant)
        assertEquals("REWARD_REPLAY", report.rewardResults.first { it.id == "reward-replay" }.decisionCode)
    }

    @Test fun invalidAttemptsDoNotConsumeAValidToken() {
        val ledger = PurchaseEntitlementLedger("app.test", setOf("premium"), 100L)
        val invalid = PurchaseFixture("token-1", "app.test", "premium", serverVerified = false)
        assertFalse(ledger.evaluate(invalid).granted)
        val valid = invalid.copy(serverVerified = true)
        assertTrue(ledger.evaluate(valid).granted)
        assertFalse(ledger.evaluate(valid).granted)
    }

    @Test fun rewardNonceIsConsumedOnlyAfterAllChecksPass() {
        val ledger = RewardEntitlementLedger()
        val invalid = RewardFixture("nonce-1", 10, 10, serverValidated = false, serverSignatureValid = true)
        assertFalse(ledger.evaluate(invalid).granted)
        val valid = invalid.copy(serverValidated = true)
        assertTrue(ledger.evaluate(valid).granted)
        assertFalse(ledger.evaluate(valid).granted)
    }
}
