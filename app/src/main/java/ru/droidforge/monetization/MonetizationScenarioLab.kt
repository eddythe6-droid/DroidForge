package ru.droidforge.monetization

/** Local-only negative tests. All tokens are synthetic; no provider is contacted. */
enum class TestPurchaseState { PURCHASED, PENDING, UNSPECIFIED }

data class PurchaseFixture(
    val token: String, val packageName: String, val productId: String,
    val state: TestPurchaseState = TestPurchaseState.PURCHASED,
    val serverVerified: Boolean = true, val signatureValid: Boolean = true,
    val refunded: Boolean = false, val expiresAtEpochMs: Long? = null,
    val acknowledged: Boolean = true
)

data class PurchaseDecision(val granted: Boolean, val code: String, val explanation: String, val warning: String? = null)

class PurchaseEntitlementLedger(
    private val expectedPackage: String, private val allowedProducts: Set<String>, private val nowEpochMs: Long
) {
    private val consumedTokens = mutableSetOf<String>()

    fun evaluate(fixture: PurchaseFixture): PurchaseDecision {
        if (fixture.token.isBlank()) return reject("EMPTY_TOKEN", "Пустой purchase token.")
        if (fixture.packageName != expectedPackage) return reject("PACKAGE_MISMATCH", "Пакет покупки не совпадает с приложением.")
        if (fixture.productId !in allowedProducts) return reject("PRODUCT_NOT_ALLOWED", "Товар отсутствует в allowlist.")
        if (!fixture.signatureValid) return reject("INVALID_SIGNATURE", "Подпись тестового подтверждения недействительна.")
        if (!fixture.serverVerified) return reject("SERVER_NOT_VERIFIED", "Нет положительного ответа доверенного backend.")
        if (fixture.state != TestPurchaseState.PURCHASED) return reject("NOT_PURCHASED", "Состояние не PURCHASED; PENDING не выдаёт entitlement.")
        if (fixture.refunded) return reject("REFUNDED", "Покупка помечена как возвращённая.")
        if (fixture.expiresAtEpochMs != null && fixture.expiresAtEpochMs <= nowEpochMs) return reject("EXPIRED", "Срок действия подписки истёк.")
        if (!consumedTokens.add(fixture.token)) return reject("TOKEN_REPLAY", "Этот purchase token уже использован.")
        return PurchaseDecision(true, "GRANTED", "Тестовый entitlement выдан после проверки всех обязательных условий.",
            if (!fixture.acknowledged) "Покупка не подтверждена (acknowledgement); требуется обработка acknowledgement." else null)
    }

    private fun reject(code: String, explanation: String) = PurchaseDecision(false, code, explanation)
}

data class RewardFixture(
    val nonce: String, val amount: Int, val expectedAmount: Int,
    val serverValidated: Boolean, val serverSignatureValid: Boolean, val clientCallbackOnly: Boolean = false
)
data class RewardDecision(val granted: Boolean, val code: String, val explanation: String)

class RewardEntitlementLedger {
    private val usedNonces = mutableSetOf<String>()
    fun evaluate(fixture: RewardFixture): RewardDecision {
        if (fixture.nonce.isBlank()) return reject("EMPTY_NONCE", "Отсутствует уникальный идентификатор награды.")
        if (fixture.clientCallbackOnly) return reject("CLIENT_ONLY", "Клиентский callback сам по себе не подтверждает награду.")
        if (!fixture.serverValidated) return reject("NOT_SERVER_VALIDATED", "Нет подтверждения от доверенного backend.")
        if (!fixture.serverSignatureValid) return reject("INVALID_SIGNATURE", "Подпись серверного подтверждения недействительна.")
        if (fixture.amount <= 0 || fixture.amount != fixture.expectedAmount) return reject("AMOUNT_MISMATCH", "Количество награды не совпадает с серверной политикой.")
        if (!usedNonces.add(fixture.nonce)) return reject("REWARD_REPLAY", "Идентификатор награды уже использован.")
        return RewardDecision(true, "GRANTED", "Тестовая награда выдана по уникальному серверному подтверждению.")
    }
    private fun reject(code: String, explanation: String) = RewardDecision(false, code, explanation)
}

data class MonetizationScenarioResult(
    val id: String, val title: String, val attackDescription: String,
    val expectedGrant: Boolean, val actualGrant: Boolean, val decisionCode: String, val explanation: String
) { val passed: Boolean get() = expectedGrant == actualGrant }

data class MonetizationLabReport(val purchaseResults: List<MonetizationScenarioResult>, val rewardResults: List<MonetizationScenarioResult>) {
    val total: Int get() = purchaseResults.size + rewardResults.size
    val passed: Int get() = (purchaseResults + rewardResults).count { it.passed }
    val failed: Int get() = total - passed
}

object MonetizationScenarioLab {
    private const val PACKAGE = "dev.droidforge.fixture"
    private const val PRODUCT = "premium_monthly"
    private const val NOW = 1_800_000_000_000L

    fun run() = MonetizationLabReport(runPurchaseScenarios(), runRewardScenarios())

    private fun runPurchaseScenarios(): List<MonetizationScenarioResult> {
        val ledger = PurchaseEntitlementLedger(PACKAGE, setOf(PRODUCT), NOW)
        val valid = PurchaseFixture("TEST-TOKEN-001", PACKAGE, PRODUCT)
        val fixtures = listOf(
            Scenario("purchase-valid", "Подтверждённая покупка", "Позитивный контроль: сервер подтвердил PURCHASED.", valid, true),
            Scenario("purchase-pending", "Подмена состояния на PENDING", "Проверка запрета выдачи до завершения оплаты.", valid.copy(token="TEST-TOKEN-002", state=TestPurchaseState.PENDING), false),
            Scenario("purchase-signature", "Недействительная подпись", "Отклонение изменённого тестового подтверждения.", valid.copy(token="TEST-TOKEN-003", signatureValid=false), false),
            Scenario("purchase-package", "Подмена packageName", "Покупка относится к другому пакету.", valid.copy(token="TEST-TOKEN-004", packageName="dev.attacker.other"), false),
            Scenario("purchase-product", "Подмена productId", "Товар отсутствует в разрешённом списке.", valid.copy(token="TEST-TOKEN-005", productId="premium_forever"), false),
            Scenario("purchase-refund", "Возвращённая покупка", "Проверка отзыва entitlement после refund.", valid.copy(token="TEST-TOKEN-006", refunded=true), false),
            Scenario("purchase-expired", "Истёкшая подписка", "Проверка даты окончания подписки.", valid.copy(token="TEST-TOKEN-007", expiresAtEpochMs=NOW-1), false),
            Scenario("purchase-no-backend", "Нет серверной проверки", "Клиентские данные не должны открывать платный доступ.", valid.copy(token="TEST-TOKEN-008", serverVerified=false), false),
            Scenario("purchase-replay", "Повторное использование token", "Повторная отправка уже принятого purchase token.", valid, false),
            Scenario("purchase-unacknowledged", "Покупка без acknowledgement", "Проверка предупреждения об acknowledgement.", valid.copy(token="TEST-TOKEN-009", acknowledged=false), true)
        )
        return fixtures.map { s ->
            val d = ledger.evaluate(s.fixture)
            MonetizationScenarioResult(s.id,s.title,s.description,s.expected,d.granted,d.code,d.explanation + (d.warning?.let { " Предупреждение: $it" } ?: ""))
        }
    }

    private data class Scenario(val id:String,val title:String,val description:String,val fixture:PurchaseFixture,val expected:Boolean)

    private fun runRewardScenarios(): List<MonetizationScenarioResult> {
        val ledger = RewardEntitlementLedger()
        val valid = RewardFixture("TEST-REWARD-001",10,10,true,true)
        val cases = listOf(
            RewardCase("reward-valid","Подтверждённая награда","Позитивный контроль: уникальное серверное подтверждение.",valid,true),
            RewardCase("reward-client-only","Только клиентский callback","Клиентское событие без backend.",valid.copy(nonce="TEST-REWARD-002",clientCallbackOnly=true),false),
            RewardCase("reward-invalid-signature","Поддельная подпись награды","Отклонение неподписанного серверного результата.",valid.copy(nonce="TEST-REWARD-003",serverSignatureValid=false),false),
            RewardCase("reward-amount","Подмена размера награды","Несоответствие серверной сумме.",valid.copy(nonce="TEST-REWARD-004",amount=1000),false),
            RewardCase("reward-replay","Повторная выдача награды","Повторное использование принятого nonce.",valid,false)
        )
        return cases.map { s ->
            val d=ledger.evaluate(s.fixture)
            MonetizationScenarioResult(s.id,s.title,s.description,s.expected,d.granted,d.code,d.explanation)
        }
    }
    private data class RewardCase(val id:String,val title:String,val description:String,val fixture:RewardFixture,val expected:Boolean)
}
