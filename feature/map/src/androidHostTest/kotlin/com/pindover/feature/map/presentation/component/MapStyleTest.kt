package com.pindover.feature.map.presentation.component

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class MapStyleTest {

    @Test
    fun `the app's own style has the colours of the style in Google Cloud`() {
        for ((name, colors) in listOf("light" to LightMapStyleColors, "dark" to DarkMapStyleColors)) {
            val styles = Json.parseToJsonElement(File("../../docs/map-style/pindover-$name.json").readText()).jsonObject["styles"]!!
                .jsonArray.associate { it.jsonObject["id"]!!.jsonPrimitive.content to it.jsonObject }
            fun color(id: String, part: String, key: String) = styles.getValue(id)[part]!!.jsonObject[key]!!.jsonPrimitive.content
            fun fill(id: String) = color(id, "geometry", "fillColor")
            fun edge(id: String) = color(id, "geometry", "strokeColor")
            fun label(id: String) = color(id, "label", "textFillColor")

            val road = "infrastructure.roadNetwork.road"
            assertEquals(
                listOf(
                    fill("natural.land"), label("political"), fill("pointOfInterest"), fill("pointOfInterest.recreation.park"),
                    fill(road), edge(road), label(road), fill("$road.arterial"), fill("$road.highway"), edge("$road.highway"),
                    label("$road.highway"), fill("infrastructure.railwayTrack"), fill("natural.water"), label("natural.water"),
                ),
                with(colors) {
                    listOf(
                        land, label, poi, park,
                        this.road, roadEdge, label, arterial, highway, highwayEdge,
                        highwayLabel, railway, water, waterLabel,
                    )
                },
                name,
            )
        }
    }

    @Test
    fun `both themes are a JSON list that hides buildings and Google's places`() {
        for (isDark in listOf(false, true)) {
            val hidden = Json.parseToJsonElement(mapStyle(isDark)).jsonArray.map { it.jsonObject }
                .filter { "visibility" in it["stylers"]!!.jsonArray.first().jsonObject }
                .map { it["featureType"]?.jsonPrimitive?.content }
            assertEquals(listOf(null, "administrative.land_parcel", "landscape.man_made", "poi", "transit"), hidden)
        }
    }
}
