package ru.droidforge.monetization

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class BackendScenario(val id:String,val title:String,val expectedDecision:String,val fixture:JSONObject)
data class BackendScenarioResult(val id:String,val title:String,val expectedDecision:String,val actualDecision:String?,val passed:Boolean,val detail:String)
data class BackendSuiteReport(val endpointHost:String,val results:List<BackendScenarioResult>) {
    val total get()=results.size
    val passed get()=results.count { it.passed }
    val failed get()=total-passed
}

/** Sends synthetic fixtures only to an explicitly named HTTPS test/sandbox/staging route. */
class MonetizationBackendClient(private val connectTimeoutMs:Int=8_000,private val readTimeoutMs:Int=12_000) {
    fun runSuite(endpoint:String,bearerToken:String?=null):BackendSuiteReport {
        val uri=validateEndpoint(endpoint)
        val token=bearerToken?.trim()?.takeIf { it.isNotEmpty() }
        return BackendSuiteReport(uri.host,scenarios().map { executeScenario(uri.toURL(),it,token) })
    }

    private fun executeScenario(url:URL,scenario:BackendScenario,bearerToken:String?):BackendScenarioResult {
        var connection:HttpURLConnection?=null
        return try {
            connection=(url.openConnection() as HttpURLConnection).apply {
                requestMethod="POST"; connectTimeout=connectTimeoutMs; readTimeout=readTimeoutMs
                doOutput=true; instanceFollowRedirects=false
                setRequestProperty("Content-Type","application/json; charset=utf-8")
                setRequestProperty("Accept","application/json")
                setRequestProperty("X-DroidForge-Test-Mode","true")
                setRequestProperty("X-DroidForge-Scenario",scenario.id)
                setRequestProperty("Cache-Control","no-store")
                if(bearerToken!=null) setRequestProperty("Authorization","Bearer $bearerToken")
            }
            val payload=JSONObject().put("schemaVersion",1).put("testMode",true)
                .put("syntheticFixture",true).put("scenarioId",scenario.id).put("fixture",scenario.fixture).toString()
            require(payload.length<=MAX_REQUEST_CHARS) { "Тестовый запрос превышает допустимый размер." }
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status=connection.responseCode
            val stream=if(status in 200..299) connection.inputStream else connection.errorStream
            val responseText=stream?.bufferedReader(Charsets.UTF_8)?.use {
                val body=it.readText(); require(body.length<=MAX_RESPONSE_CHARS) { "Ответ сервера превышает 32 КБ." }; body
            }.orEmpty()
            if(status !in 200..299) BackendScenarioResult(scenario.id,scenario.title,scenario.expectedDecision,null,false,"HTTP $status: ${responseText.take(300)}")
            else {
                val response=JSONObject(responseText)
                val responseId=response.optString("scenarioId")
                val decision=response.optString("decision").uppercase()
                val testMode=response.optBoolean("testMode",false)
                val validDecision=decision=="GRANT" || decision=="REJECT"
                val passed=responseId==scenario.id && testMode && validDecision && decision==scenario.expectedDecision
                val detail=when {
                    responseId!=scenario.id -> "Сервер вернул другой scenarioId."
                    !testMode -> "Сервер не подтвердил testMode=true."
                    !validDecision -> "Неизвестное решение сервера: $decision."
                    passed -> "Ответ совпал с ожидаемой политикой."
                    else -> "Ожидалось ${scenario.expectedDecision}, получено $decision."
                }
                BackendScenarioResult(scenario.id,scenario.title,scenario.expectedDecision,decision.takeIf { validDecision },passed,detail)
            }
        } catch(failure:Exception) {
            BackendScenarioResult(scenario.id,scenario.title,scenario.expectedDecision,null,false,failure.message?.take(300)?:failure.javaClass.simpleName)
        } finally { connection?.disconnect() }
    }

    private fun validateEndpoint(raw:String):URI {
        require(raw.length<=2048) { "Адрес endpoint слишком длинный." }
        val uri=try { URI(raw.trim()) } catch(_:Exception) { throw IllegalArgumentException("Некорректный URL тестового endpoint.") }
        require(uri.scheme.equals("https",true)) { "Разрешён только HTTPS endpoint." }
        require(!uri.host.isNullOrBlank()) { "В URL отсутствует имя хоста." }
        require(uri.userInfo==null && uri.query==null && uri.fragment==null) { "URL не должен содержать логин, пароль, query-параметры или fragment." }
        val path=uri.path.orEmpty().lowercase()
        require(path.split('/').any { segment -> listOf("test","sandbox","staging","qa").any { marker -> segment == marker || segment.startsWith("${marker}-") || segment.startsWith("${marker}_") } }) {
            "Путь endpoint должен явно содержать test, sandbox, staging или qa."
        }
        return uri
    }

    private fun scenarios():List<BackendScenario> {
        fun make(id:String,fields:JSONObject)=BackendScenario(id,titleFor(id),if(id=="purchase-valid") "GRANT" else "REJECT",
            JSONObject().put("fixtureId","DF-SYNTHETIC-$id").put("kind","PURCHASE_POLICY_TEST").put("purchase",fields))
        fun purchase(token:String,packageName:String=PACKAGE,product:String=PRODUCT,state:String="PURCHASED",
            signatureValid:Boolean=true,refunded:Boolean=false,expiresAt:Long?=null)=
            JSONObject().put("purchaseToken",token).put("packageName",packageName).put("productId",product)
                .put("purchaseState",state).put("fixtureSignatureValid",signatureValid)
                .put("refunded",refunded).put("expiresAtEpochMs",expiresAt?:JSONObject.NULL)
        return listOf(
            make("purchase-valid",purchase("DF-TEST-TOKEN-VALID")),
            make("purchase-pending",purchase("DF-TEST-TOKEN-PENDING",state="PENDING")),
            make("purchase-invalid-signature",purchase("DF-TEST-TOKEN-BADSIG",signatureValid=false)),
            make("purchase-package-mismatch",purchase("DF-TEST-TOKEN-PACKAGE",packageName="invalid.droidforge.fixture")),
            make("purchase-product-mismatch",purchase("DF-TEST-TOKEN-PRODUCT",product="unknown_test_product")),
            make("purchase-refunded",purchase("DF-TEST-TOKEN-REFUND",refunded=true)),
            make("purchase-expired",purchase("DF-TEST-TOKEN-EXPIRED",expiresAt=1L)),
            make("purchase-replay",purchase("DF-TEST-TOKEN-REPLAY"))
        )
    }

    private fun titleFor(id:String)=when(id) {
        "purchase-valid"->"Позитивный контроль"
        "purchase-pending"->"Покупка PENDING"
        "purchase-invalid-signature"->"Недействительная тестовая подпись"
        "purchase-package-mismatch"->"Подмена packageName"
        "purchase-product-mismatch"->"Подмена productId"
        "purchase-refunded"->"Возвращённая покупка"
        "purchase-expired"->"Истёкшая подписка"
        else->"Повторная отправка token"
    }
    private companion object {
        const val PACKAGE="dev.droidforge.fixture"
        const val PRODUCT="premium_monthly"
        const val MAX_REQUEST_CHARS=16*1024
        const val MAX_RESPONSE_CHARS=32*1024
    }
}
