package com.aghourservices.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SatelliteAlt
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import org.maplibre.android.maps.Style
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * The looks a map can take. Streets, Light and Dark are OpenStreetMap data drawn from OpenFreeMap
 * styles (free, no key). Satellite is Esri World Imagery (public tile service, no key) under the
 * Streets style's Arabic place and road names. Credit [attribution] wherever a map shows.
 */
enum class MapStyle(@StringRes val label: Int, val icon: ImageVector, @StringRes val attribution: Int = R.string.map_attribution) {
    Streets(R.string.map_style_streets, Icons.Outlined.Map),
    Light(R.string.map_style_light, Icons.Outlined.LightMode),
    Dark(R.string.map_style_dark, Icons.Outlined.DarkMode),
    Satellite(R.string.map_style_satellite, Icons.Outlined.SatelliteAlt, R.string.map_attribution_satellite),
}

/**
 * The style document's URL. [stylesUrl] is the folder of OpenFreeMap-compatible styles
 * (`AGHOUR_MAP_STYLES_URL` in gradle.properties, OpenFreeMap's public server by default), so a
 * self-hosted copy can take over without a code change.
 */
internal fun mapStyleUrl(style: MapStyle, stylesUrl: String = BuildConfig.MAP_STYLES_URL): String {
    val base = stylesUrl.trimEnd('/')
    return when (style) {
        // Satellite takes its labels from the Streets style ([withSatelliteImagery]).
        MapStyle.Streets, MapStyle.Satellite -> "$base/liberty"
        MapStyle.Light -> "$base/positron"
        MapStyle.Dark -> "$base/dark"
    }
}

/**
 * The saved choice ([MapStyle.name]) if it is still a style; otherwise the default, which follows
 * the app's theme so a dark app doesn't flash a white map.
 */
fun resolveMapStyle(saved: String?, darkTheme: Boolean): MapStyle =
    MapStyle.entries.firstOrNull { it.name == saved }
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

/** Esri World Imagery: public tiles, no key; credited in [R.string.map_attribution_satellite]. */
internal const val SATELLITE_TILES =
    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"

private const val SATELLITE_SOURCE = "satellite"

private val SatelliteSource = buildJsonObject {
    put("type", JsonPrimitive("raster"))
    put("tiles", buildJsonArray { add(JsonPrimitive(SATELLITE_TILES)) })
    put("tileSize", JsonPrimitive(256))
    put("maxzoom", JsonPrimitive(19)) // deeper zooms stretch the last level
}

private val SatelliteLayer = buildJsonObject {
    put("id", JsonPrimitive(SATELLITE_SOURCE))
    put("type", JsonPrimitive("raster"))
    put("source", JsonPrimitive(SATELLITE_SOURCE))
}

/** Imagery alone, for when the labels style can't be fetched (offline with nothing cached). */
internal val SatelliteOnlyStyle: String = buildJsonObject {
    put("version", JsonPrimitive(8))
    put("sources", buildJsonObject { put(SATELLITE_SOURCE, SatelliteSource) })
    put("layers", buildJsonArray { add(SatelliteLayer) })
}.toString()

/**
 * Hybrid satellite: the imagery as the bottom layer and, of [styleJson] (an already relabelled
 * OpenFreeMap style), only its labels (symbol layers), so place and road names stay in Arabic.
 * Everything drawn as fills and lines is dropped: it would hide the imagery. Text that isn't a
 * style comes back as the imagery alone.
 */
internal fun withSatelliteImagery(styleJson: String): String {
    val root = runCatching { Json.parseToJsonElement(styleJson).jsonObject }.getOrNull() ?: return SatelliteOnlyStyle
    val layers = root["layers"] as? JsonArray ?: return SatelliteOnlyStyle
    val sources = (root["sources"] as? JsonObject).orEmpty()
    val labels = layers.filter { ((it as? JsonObject)?.get("type") as? JsonPrimitive)?.content == "symbol" }
    return JsonObject(
        root +
            ("sources" to JsonObject(sources + (SATELLITE_SOURCE to SatelliteSource))) +
            ("layers" to JsonArray(listOf(SatelliteLayer) + labels)),
    ).toString()
}

/**
 * Loads a style for MapLibre. OpenFreeMap styles are fetched once, relabelled in Arabic, and kept
 * in memory and on disk, so the map still opens offline (MapLibre caches the tiles themselves).
 * If nothing is cached and the fetch fails, the plain style URL is used and MapLibre retries on its own.
 */
internal object MapStyleLoader {
    private val memory = ConcurrentHashMap<MapStyle, String>()

    suspend fun builder(context: Context, style: MapStyle): Style.Builder {
        val url = mapStyleUrl(style)
        val json = memory[style] ?: withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "map-style-${style.name.lowercase()}.json")
            val fresh = runCatching { download(url) }.getOrNull()
                ?.let { withArabicLabels(it, brightText = style == MapStyle.Dark || style == MapStyle.Satellite) }
                ?.let { if (style == MapStyle.Satellite) withSatelliteImagery(it) else it }
            if (fresh != null) runCatching { file.writeText(fresh) }
            fresh ?: runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()
        }?.also { memory[style] = it }
        return when {
            json != null -> Style.Builder().fromJson(json)
            style == MapStyle.Satellite -> Style.Builder().fromJson(SatelliteOnlyStyle)
            else -> Style.Builder().fromUri(url)
        }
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
