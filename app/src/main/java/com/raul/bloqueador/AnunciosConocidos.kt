package com.raul.bloqueador

/**
 * Reconoce las pantallas de anuncio por el nombre interno de su clase.
 * Cada red de anuncios abre sus anuncios a pantalla completa con sus propias
 * pantallas (Activity), que viven dentro de su paquete.
 */
object AnunciosConocidos {

    /** Prefijo del nombre de clase -> nombre de la red. */
    private val redes = listOf(
        "com.google.android.gms.ads." to "AdMob",
        "com.unity3d.services.ads." to "Unity Ads",
        "com.unity3d.ads." to "Unity Ads",
        "com.applovin.adview." to "AppLovin",
        "com.applovin.mediation." to "AppLovin",
        "com.applovin.impl.adview." to "AppLovin",
        "com.ironsource.sdk." to "ironSource",
        "com.ironsource.mediationsdk." to "ironSource",
        "com.unity3d.mediation." to "LevelPlay",
        "com.vungle." to "Vungle / Liftoff",
        "com.facebook.ads." to "Meta Audience Network",
        "com.mbridge.msdk." to "Mintegral",
        "com.mintegral." to "Mintegral",
        "com.bytedance.sdk.openadsdk." to "Pangle",
        "com.pangle." to "Pangle",
        "com.inmobi.ads." to "InMobi",
        "com.chartboost.sdk." to "Chartboost",
        "com.adcolony.sdk." to "AdColony",
        "com.fyber.inneractive." to "DT Exchange",
        "com.digitalturbine." to "DT Exchange",
        "com.yandex.mobile.ads." to "Yandex",
        "com.smaato.sdk." to "Smaato",
        "com.moloco.sdk." to "Moloco",
        "sg.bigo.ads." to "Bigo Ads",
        "com.tapjoy." to "Tapjoy",
        "com.my.target." to "myTarget",
        "com.amazon.device.ads." to "Amazon",
        "net.pubnative." to "Verve",
        "com.verve." to "Verve",
        "com.ogury." to "Ogury",
        "io.bidmachine." to "BidMachine",
        "com.startapp." to "Start.io",
        "com.hyprmx." to "HyprMX",
        "com.kidoz." to "Kidoz",
        "com.five_corp.ad." to "Five",
        "com.maticoo." to "Maticoo",
        "com.yso." to "Yso",
    )

    /** Pantallas de esas redes que no son anuncios. */
    private val excluir = listOf("Debugger", "Privacy", "Consent", "Settings", "OpenUrl", "Browser")

    /** Devuelve el nombre de la red si la clase es la pantalla de un anuncio, o null. */
    fun red(clase: String): String? {
        if (clase.isEmpty()) return null
        if (excluir.any { clase.contains(it, ignoreCase = true) }) return null
        return redes.firstOrNull { clase.startsWith(it.first) }?.second
    }

    fun esAnuncio(clase: String): Boolean = red(clase) != null

    /** Pista por el nombre: algunas redes usan pantallas distintas para recompensa e intersticial. */
    fun tipoPorNombre(clase: String): Tipo {
        val c = clase.lowercase()
        return when {
            c.contains("reward") -> Tipo.RECOMPENSA
            c.contains("interstitial") || c.contains("fullscreenvideo") || c.contains("appopen") -> Tipo.INTRUSIVO
            else -> Tipo.DESCONOCIDO
        }
    }

    fun nombreCorto(clase: String): String = clase.substringAfterLast('.')

    enum class Tipo(val texto: String) {
        RECOMPENSA("parece de recompensa"),
        INTRUSIVO("parece intrusivo"),
        DESCONOCIDO("tipo desconocido"),
    }
}
