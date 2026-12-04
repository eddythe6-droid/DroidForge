package ru.droidforge.monetization

data class AdBuildFinding(val id:String,val severity:String,val title:String,val evidence:String,val recommendation:String)
data class AdBuildAuditReport(val findings:List<AdBuildFinding>,val detectedSdkNames:List<String>,val hasBuildConfigGate:Boolean,val hasConditionalInitialization:Boolean)

object AdBuildConfigAudit {
    private val sdkMarkers=linkedMapOf(
        "Google Mobile Ads" to listOf("com.google.android.gms:play-services-ads","com.google.android.gms.ads"),
        "Meta Audience Network" to listOf("com.facebook.android:audience-network-sdk","com.facebook.ads"),
        "AppLovin" to listOf("com.applovin:applovin-sdk","com.applovin.sdk"),
        "Unity Ads" to listOf("com.unity3d.ads","unity-ads"),
        "ironSource" to listOf("com.ironsource.sdk","ironsource")
    )
    fun analyze(gradleText:String):AdBuildAuditReport {
        val source=gradleText.take(MAX_SOURCE_CHARS)
        val detected=sdkMarkers.filterValues { markers -> markers.any { source.contains(it,true) } }.keys.toList()
        val hasGate=Regex("""buildConfigField\s*\(\s*["']boolean["']\s*,\s*["']ADS_ENABLED["']""",RegexOption.IGNORE_CASE).containsMatchIn(source)
        val conditional=Regex("""if\s*\(\s*BuildConfig\.ADS_ENABLED\s*\)""").containsMatchIn(source)
        val findings=buildList {
            if(detected.isNotEmpty()) add(AdBuildFinding("ad-sdk-present","INFO","Обнаружены рекламные SDK",detected.joinToString(),
                "Для собственной Ad-Free-сборки используйте отдельный product flavor и отключайте инициализацию рекламы в исходном коде."))
            if(!hasGate) add(AdBuildFinding("ad-gate-missing","MEDIUM","Не найден build-флаг ADS_ENABLED",
                "В предоставленном Gradle-фрагменте не обнаружен Boolean buildConfigField ADS_ENABLED.",
                "Добавьте buildConfigField для явного управления рекламой между вариантами сборки."))
            if(hasGate&&!conditional) add(AdBuildFinding("ad-init-not-gated","MEDIUM","Не найдена условная инициализация рекламы",
                "Найден ADS_ENABLED, но в предоставленном тексте не найден if (BuildConfig.ADS_ENABLED).",
                "Оберните инициализацию SDK и регистрацию рекламных слушателей в проверку BuildConfig.ADS_ENABLED."))
            if(detected.isEmpty()) add(AdBuildFinding("ad-sdk-not-seen","INFO","Сигнатуры SDK не найдены",
                "Проверен только предоставленный фрагмент Gradle; это не доказывает отсутствие рекламы.",
                "Проверьте version catalog, convention plugins, динамические зависимости и исходный код."))
        }
        return AdBuildAuditReport(findings,detected,hasGate,conditional)
    }
    fun adFreeGradleSnippet()="""
android {
    buildFeatures { buildConfig = true }
    flavorDimensions += "monetization"
    productFlavors {
        create("withAds") {
            dimension = "monetization"
            buildConfigField("boolean", "ADS_ENABLED", "true")
        }
        create("adFree") {
            dimension = "monetization"
            buildConfigField("boolean", "ADS_ENABLED", "false")
        }
    }
}
""".trimIndent()
    fun sourceGateSnippet()="""
if (BuildConfig.ADS_ENABLED) {
    // Инициализируйте рекламный SDK и регистрируйте рекламные listeners здесь.
}
""".trimIndent()
    private const val MAX_SOURCE_CHARS=512*1024
}
