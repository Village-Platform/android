package com.aghourservices.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Satellite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aghourservices.BuildConfig
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.jsonObject
import org.maplibre.android.maps.Style
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * The looks a map can take. Streets, Light and Dark are OpenStreetMap data from OpenFreeMap (no key).
 * Satellite and Hybrid (satellite + roads and names) are Esri World Imagery through the ArcGIS
 * Basemap Styles service, which needs ARCGIS_API_KEY in local.properties; without it they are hidden.
 */
enum class MapStyle(@StringRes val label: Int, val icon: ImageVector, internal val esri: Boolean) {
    Streets(R.string.map_style_streets, Icons.Outlined.Map, esri = false),
    Satellite(R.string.map_style_satellite, Icons.Outlined.Satellite, esri = true),
    Hybrid(R.string.map_style_hybrid, Icons.Outlined.Layers, esri = true),
    Light(R.string.map_style_light, Icons.Outlined.LightMode, esri = false),
    Dark(R.string.map_style_dark, Icons.Outlined.DarkMode, esri = false),
    ;

    /** Who must be credited wherever this map shows (licence terms of OSM / Esri). */
    @get:StringRes val attribution: Int get() = if (esri) R.string.map_attribution_esri else R.string.map_attribution
}

private const val OPENFREEMAP = "https://tiles.openfreemap.org/styles"
private const val ARCGIS_STYLES = "https://basemapstyles-api.arcgis.com/arcgis/rest/services/styles/v2/styles/arcgis"

/** The styles this build can show, in menu order. */
fun availableMapStyles(arcgisKey: String = BuildConfig.ARCGIS_API_KEY): List<MapStyle> =
    MapStyle.entries.filter { !it.esri || arcgisKey.isNotBlank() }

/** The style document's URL, or null for an Esri style when there is no key. */
internal fun mapStyleUrl(style: MapStyle, arcgisKey: String): String? {
    val token by lazy { URLEncoder.encode(arcgisKey.trim(), Charsets.UTF_8.name()) }
    return when (style) {
        MapStyle.Streets -> "$OPENFREEMAP/liberty"
        MapStyle.Light -> "$OPENFREEMAP/positron"
        MapStyle.Dark -> "$OPENFREEMAP/dark"
        MapStyle.Satellite -> if (arcgisKey.isBlank()) null else "$ARCGIS_STYLES/imagery/standard?token=$token"
        // Esri translates its own labels.
        MapStyle.Hybrid -> if (arcgisKey.isBlank()) null else "$ARCGIS_STYLES/imagery?token=$token&language=ar"
    }
}

/**
 * The saved choice ([MapStyle.name]) if this build can show it; otherwise the default, which
 * follows the app's theme so a dark app doesn't flash a white map.
 */
fun resolveMapStyle(saved: String?, arcgisKey: String = BuildConfig.ARCGIS_API_KEY, darkTheme: Boolean): MapStyle =
    availableMapStyles(arcgisKey).firstOrNull { it.name == saved }
        ?: if (darkTheme) MapStyle.Dark else MapStyle.Streets

private val ArabicFirst = buildJsonArray {
    add(JsonPrimitive("coalesce"))
    add(buildJsonArray { add(JsonPrimitive("get")); add(JsonPrimitive("name:ar")) })
    add(buildJsonArray { add(JsonPrimitive("get")); add(JsonPrimitive("name")) })
}

/** OpenFreeMap's dark style draws names dark grey on black: light text with a dark halo instead. */
private val BrightLabelPaint = mapOf(
    "text-color" to JsonPrimitive("#e8e8e8"),
    "text-halo-color" to JsonPrimitive("#111111"),
    "text-halo-width" to JsonPrimitive(1.2),
)

/**
 * OpenFreeMap's styles label places "Latin + local script" (e.g. "Saad Zaghloul Street شارع سعد زغلول").
 * This rewrites every label that shows a name to the Arabic name, or the local name when OSM has no
 * Arabic one (in Egypt that is usually Arabic anyway). Labels that are not names (road numbers)
 * and everything else in the style are kept. Text that isn't a style comes back unchanged.
 * [brightText] also makes those names light on a dark halo, for the dark style.
 */
internal fun withArabicLabels(styleJson: String, brightText: Boolean = false): String {
    val root = runCatching { Json.parseToJsonElement(styleJson).jsonObject }.getOrNull() ?: return styleJson
    val layers = root["layers"] as? JsonArray ?: return styleJson
    val relabelled = JsonArray(
        layers.map { element ->
            val layer = element as? JsonObject ?: return@map element
            val layout = layer["layout"] as? JsonObject
            val textField = layout?.get("text-field")
            val isSymbol = (layer["type"] as? JsonPrimitive)?.content == "symbol"
            if (!isSymbol || textField == null || "name" !in textField.toString()) return@map element
            val relabelled = layer + ("layout" to JsonObject(layout + ("text-field" to ArabicFirst)))
            if (!brightText) return@map JsonObject(relabelled)
            val paint = (layer["paint"] as? JsonObject).orEmpty()
            JsonObject(relabelled + ("paint" to JsonObject(paint + BrightLabelPaint)))
        },
    )
    return JsonObject(root + ("layers" to relabelled)).toString()
}

/**
 * Loads a style for MapLibre. OpenFreeMap styles are fetched once, relabelled in Arabic, and kept
 * in memory and on disk, so the map still opens offline (MapLibre caches the tiles themselves).
 * Esri styles load straight from their URL. If nothing is cached and the fetch fails, the plain
 * style URL is used and MapLibre retries on its own.
 */
internal object MapStyleLoader {
    private val memory = ConcurrentHashMap<MapStyle, String>()

    suspend fun builder(context: Context, style: MapStyle): Style.Builder {
        val url = mapStyleUrl(style, BuildConfig.ARCGIS_API_KEY) ?: mapStyleUrl(MapStyle.Streets, "")!!
        if (style.esri) return Style.Builder().fromUri(url)
        val json = memory[style] ?: withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "map-style-${style.name.lowercase()}.json")
            val fresh = runCatching { download(url) }.getOrNull()?.let { withArabicLabels(it, brightText = style == MapStyle.Dark) }
            if (fresh != null) runCatching { file.writeText(fresh) }
            fresh ?: runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()
        }?.also { memory[style] = it }
        return if (json != null) Style.Builder().fromJson(json) else Style.Builder().fromUri(url)
    }

    private fun download(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        return try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

/** The map style the user picked last (shared by every map in the app), and a way to change it. */
class MapStyleChoice internal constructor(val style: MapStyle, val choose: (MapStyle) -> Unit)

@Composable
fun rememberMapStyleChoice(): MapStyleChoice {
    val settings = appContainer().settings
    val saved by settings.mapStyle.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val style = resolveMapStyle(saved, darkTheme = Aghour.colors.isDark)
    return MapStyleChoice(style) { picked -> scope.launch { settings.setMapStyle(picked.name) } }
}
