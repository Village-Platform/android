package com.aghourservices.ui.components

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapStylesTest {

    @Test
    fun everyStyleNeedsNoKey() {
        assertEquals(listOf(MapStyle.Streets, MapStyle.Light, MapStyle.Dark, MapStyle.Satellite), MapStyle.entries)
    }

    @Test
    fun stylesComeFromOpenFreeMapByDefault() {
        assertEquals("https://tiles.openfreemap.org/styles/liberty", mapStyleUrl(MapStyle.Streets))
        assertEquals("https://tiles.openfreemap.org/styles/positron", mapStyleUrl(MapStyle.Light))
        assertEquals("https://tiles.openfreemap.org/styles/dark", mapStyleUrl(MapStyle.Dark))
        // Satellite borrows the Streets style's labels.
        assertEquals("https://tiles.openfreemap.org/styles/liberty", mapStyleUrl(MapStyle.Satellite))
    }

    @Test
    fun theStylesServerCanBeReplaced() {
        assertEquals("https://maps.example.org/styles/liberty", mapStyleUrl(MapStyle.Streets, "https://maps.example.org/styles"))
        assertEquals("https://maps.example.org/styles/dark", mapStyleUrl(MapStyle.Dark, "https://maps.example.org/styles/"))
    }

    @Test
    fun savedChoiceFallsBackWhenItIsNotAStyle() {
        assertEquals(MapStyle.Light, resolveMapStyle("Light", darkTheme = true))
        assertEquals(MapStyle.Dark, resolveMapStyle(null, darkTheme = true))
        assertEquals(MapStyle.Streets, resolveMapStyle(null, darkTheme = false))
        // Satellite / Hybrid were ArcGIS modes and are gone.
        assertEquals(MapStyle.Satellite, resolveMapStyle("Satellite", darkTheme = false))
        assertEquals(MapStyle.Dark, resolveMapStyle("Hybrid", darkTheme = true))
        assertEquals(MapStyle.Streets, resolveMapStyle("NoSuchStyle", darkTheme = false))
    }

    private val style = """
        {"version":8,"name":"liberty","sources":{"openmaptiles":{"type":"vector"}},"layers":[
          {"id":"water","type":"fill","paint":{"fill-color":"#aad"}},
          {"id":"label_city","type":"symbol","layout":{"text-field":["case",["has","name:nonlatin"],["concat",["get","name:latin"],"\n",["get","name:nonlatin"]],["coalesce",["get","name_en"],["get","name"]]],"text-size":14}},
          {"id":"water_name","type":"symbol","layout":{"text-field":"{name:latin}\n{name:nonlatin}"}},
          {"id":"highway-shield","type":"symbol","layout":{"text-field":"{ref}"}},
          {"id":"poi","type":"symbol","layout":{"icon-image":"dot"}}
        ]}
    """.trimIndent()

    private fun layer(json: String, id: String): JsonObject =
        Json.parseToJsonElement(json).jsonObject["layers"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == id }

    @Test
    fun placeAndStreetNamesPreferArabic() {
        val out = withArabicLabels(style)
        val arabicFirst = Json.parseToJsonElement("""["coalesce",["get","name:ar"],["get","name"]]""")
        assertEquals(arabicFirst, layer(out, "label_city")["layout"]!!.jsonObject["text-field"])
        assertEquals(arabicFirst, layer(out, "water_name")["layout"]!!.jsonObject["text-field"])
    }

    @Test
    fun everythingElseIsLeftAlone() {
        val out = withArabicLabels(style)
        assertEquals("{ref}", layer(out, "highway-shield")["layout"]!!.jsonObject["text-field"]!!.jsonPrimitive.content)
        assertEquals(layer(style, "water"), layer(out, "water"))
        assertEquals(layer(style, "poi"), layer(out, "poi"))
        assertEquals("14", layer(out, "label_city")["layout"]!!.jsonObject["text-size"]!!.jsonPrimitive.content)
        assertEquals(5, (Json.parseToJsonElement(out).jsonObject["layers"] as JsonArray).size)
    }

    @Test
    fun darkStyleNamesAreBrightEnoughToRead() {
        val out = withArabicLabels(style, brightText = true)
        val paint = layer(out, "label_city")["paint"]!!.jsonObject
        assertEquals("#e8e8e8", paint["text-color"]!!.jsonPrimitive.content)
        assertEquals("#111111", paint["text-halo-color"]!!.jsonPrimitive.content)
        // Without the flag the style's own colours stay.
        assertNull(layer(withArabicLabels(style), "label_city")["paint"])
        // Non-name labels keep their colours either way.
        assertNull(layer(out, "highway-shield")["paint"])
    }

    @Test
    fun aStyleThatIsNotJsonIsReturnedUnchanged() {
        assertEquals("not json", withArabicLabels("not json"))
    }

    @Test
    fun satelliteKeepsOnlyTheLabelsOverTheImagery() {
        val out = Json.parseToJsonElement(withSatelliteImagery(withArabicLabels(style, brightText = true))).jsonObject
        val layers = out["layers"]!!.jsonArray.map { it.jsonObject }
        assertEquals("satellite", layers.first()["id"]!!.jsonPrimitive.content)
        assertEquals("raster", layers.first()["type"]!!.jsonPrimitive.content)
        // Fills and lines would hide the imagery; every label stays, in Arabic.
        assertEquals(listOf("raster", "symbol"), layers.map { it["type"]!!.jsonPrimitive.content }.distinct())
        assertEquals(SATELLITE_TILES, out["sources"]!!.jsonObject["satellite"]!!.jsonObject["tiles"]!!.jsonArray.first().jsonPrimitive.content)
        assertEquals("#e8e8e8", layer(out.toString(), "label_city")["paint"]!!.jsonObject["text-color"]!!.jsonPrimitive.content)
    }

    @Test
    fun satelliteWithoutALabelsStyleIsTheImageryAlone() {
        assertEquals(SatelliteOnlyStyle, withSatelliteImagery("not json"))
    }
}
