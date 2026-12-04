package ru.droidforge.dex

/** Read-only inventory of advertising SDK references in DEX tables. */
data class AdvertisingSdkMatch(
    val sdkName: String,
    val evidence: List<String>,
    val confidence: Confidence
) {
    enum class Confidence { HIGH, MEDIUM }
}

object AdvertisingSdkAudit {
    private data class Signature(val name: String, val tokens: List<String>)

    private val signatures = listOf(
        Signature("Google Mobile Ads", listOf("com.google.android.gms.ads", "com.google.ads")),
        Signature("Meta Audience Network", listOf("com.facebook.ads")),
        Signature("AppLovin", listOf("com.applovin")),
        Signature("Unity Ads", listOf("com.unity3d.services.ads", "com.unity3d.ads")),
        Signature("ironSource", listOf("com.ironsource")),
        Signature("Vungle", listOf("com.vungle")),
        Signature("Chartboost", listOf("com.chartboost")),
        Signature("Pangle", listOf("com.bytedance.sdk.openadsdk")),
        Signature("Mintegral", listOf("com.mbridge.msdk")),
        Signature("AdColony", listOf("com.adcolony"))
    )

    fun analyze(summary: DexSummary): List<AdvertisingSdkMatch> {
        val corpus = (summary.strings + summary.classes + summary.methods + summary.fields)
            .asSequence()
            .filter { it.length <= 2048 && !it.startsWith("<повреждённая") }
            .distinct()
            .toList()
        return signatures.mapNotNull { signature ->
            val evidence = corpus.filter { value ->
                val normalized = value.replace('/', '.')
                signature.tokens.any { token -> normalized.contains(token, ignoreCase = true) }
            }.distinct().take(8)
            if (evidence.isEmpty()) null else AdvertisingSdkMatch(
                sdkName = signature.name,
                evidence = evidence,
                confidence = if (evidence.any { it.startsWith("L") || it.contains("/") }) {
                    AdvertisingSdkMatch.Confidence.HIGH
                } else AdvertisingSdkMatch.Confidence.MEDIUM
            )
        }
    }

    fun toDisplayRows(summary: DexSummary): List<String> {
        val matches = analyze(summary)
        if (matches.isEmpty()) return listOf(
            "Рекламные SDK: известные сигнатуры в доступных DEX-таблицах не найдены. Это не доказывает отсутствие рекламы."
        )
        return matches.map { match ->
            "Рекламный SDK: ${match.sdkName} (${match.confidence}) — ${match.evidence.joinToString()}. " +
                "Для собственного приложения отключайте SDK и ad unit в исходном коде/сборочном варианте, затем проверяйте release APK."
        }
    }
}
