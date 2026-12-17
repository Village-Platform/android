package com.aghourservices.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Map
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
import java.util.concurrent.ConcurrentHashMap

/**
 * The looks a map can take, all OpenStreetMap data drawn from OpenFreeMap styles (free, no key).
 * Credit "© OpenStreetMap contributors" ([R.string.map_attribution]) wherever a map shows.
 */
enum class MapStyle(@StringRes val label: Int, val icon: ImageVector) {
    Streets(R.string.map_style_streets, Icons.Outlined.Map),
    Light(R.string.map_style_light, Icons.Outlined.LightMode),
    Dark(R.string.map_style_dark, Icons.Outlined.DarkMode),
}

/**
 * The style document's URL. [stylesUrl] is the folder of OpenFreeMap-compatible styles
 * (`AGHOUR_MAP_STYLES_URL` in gradle.properties, OpenFreeMap's public server by default), so a
 * self-hosted copy can take over without a code change.
 */
internal fun mapStyleUrl(style: MapStyle, stylesUrl: String = BuildConfig.MAP_STYLES_URL): String {
    val base = stylesUrl.trimEnd('/')
    return when (style) {
        MapStyle.Streets -> "$base/liberty"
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
