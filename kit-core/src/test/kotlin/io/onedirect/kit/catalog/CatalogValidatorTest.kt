package io.onedirect.kit.catalog

import io.onedirect.kit.TestCatalogFixtures
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogValidatorTest {
    private val validator = CatalogValidator()

    @Test
    fun `JSON Schema and sample expose the same versioned bus and LRT contract`() {
        val schema = JSONObject(TestCatalogFixtures.schemaJson)
        val properties = schema.getJSONObject("properties")

        assertEquals(
            "https://json-schema.org/draft/2020-12/schema",
            schema.getString("\$schema"),
        )
        assertEquals("1.0", properties.getJSONObject("schemaVersion").getString("const"))
        assertEquals(
            1,
            properties.getJSONObject("bus").getJSONObject("properties")
                .getJSONObject("stops").getInt("minItems"),
        )
        assertEquals(
            1,
            properties.getJSONObject("lrt").getJSONObject("properties")
                .getJSONObject("stations").getInt("minItems"),
        )
        assertEquals(
            validator.validate(TestCatalogFixtures.sampleJson).catalog.schemaVersion,
            properties.getJSONObject("schemaVersion").getString("const"),
        )
    }

    @Test
    fun `fictional sample catalog passes and exposes typed models`() {
        val validated = validator.validate(TestCatalogFixtures.sampleJson)

        assertEquals("1.0", validated.catalog.schemaVersion)
        assertEquals(Instant.parse("2026-06-18T08:00:00Z"), validated.catalog.meta.updatedAtInstant)
        assertEquals(listOf("bus-route-h1", "bus-route-h2"), validated.catalog.busRoutes.map { it.id })
        assertEquals(2, validated.catalog.busStops.size)
        assertEquals(listOf("lrt-line-harbor"), validated.catalog.lrtLines.map { it.id })
        assertEquals(1, validated.catalog.lrtStations.size)
        assertEquals("海港一線", validated.catalog.busRoutes.first().names["zh-Hant"])
    }

    @Test
    fun `empty bus and LRT collections are rejected`() {
        val emptyStops = TestCatalogFixtures.json().apply {
            getJSONObject("bus").put("stops", JSONArray())
        }
        assertFailsAt("$.bus.stops", emptyStops)

        val emptyLines = TestCatalogFixtures.json().apply {
            getJSONObject("lrt").put("lines", JSONArray())
        }
        assertFailsAt("$.lrt.lines", emptyLines)
    }

    @Test
    fun `duplicate ids are rejected within every collection`() {
        val duplicateStop = TestCatalogFixtures.json().apply {
            val stops = getJSONObject("bus").getJSONArray("stops")
            stops.put(JSONObject(stops.getJSONObject(0).toString()))
        }
        assertFailsAt("$.bus.stops[2].id", duplicateStop)

        val duplicateRoute = TestCatalogFixtures.json().apply {
            val routes = getJSONObject("bus").getJSONArray("routes")
            routes.put(JSONObject(routes.getJSONObject(0).toString()))
        }
        assertFailsAt("$.bus.routes[2].id", duplicateRoute)

        val duplicateStation = TestCatalogFixtures.json().apply {
            val stations = getJSONObject("lrt").getJSONArray("stations")
            stations.put(JSONObject(stations.getJSONObject(0).toString()))
        }
        assertFailsAt("$.lrt.stations[1].id", duplicateStation)
    }

    @Test
    fun `unknown route and line references are rejected`() {
        val badRouteRef = TestCatalogFixtures.json().apply {
            val stop = getJSONObject("bus").getJSONArray("stops").getJSONObject(0)
            stop.put("routeIds", JSONArray(listOf("missing-route")))
        }
        assertFailsAt("$.bus.stops[0].routeIds", badRouteRef)

        val badLineRef = TestCatalogFixtures.json().apply {
            val station = getJSONObject("lrt").getJSONArray("stations").getJSONObject(0)
            station.put("lineIds", JSONArray(listOf("missing-line")))
        }
        assertFailsAt("$.lrt.stations[0].lineIds", badLineRef)
    }

    @Test
    fun `missing or non ISO offset timestamps are rejected`() {
        val missing = TestCatalogFixtures.json().apply {
            getJSONObject("meta").remove("updatedAt")
        }
        assertFailsAt("$.meta.updatedAt", missing, CatalogValidationException::class.java)

        val invalid = TestCatalogFixtures.json().apply {
            getJSONObject("meta").put("updatedAt", "2026-06-18 08:00:00")
        }
        assertFailsAt("$.meta.updatedAt", invalid, CatalogValidationException::class.java)
    }

    @Test
    fun `timestamps with explicit offsets resolve to the same instant`() {
        val utc = validator.validate(
            TestCatalogFixtures.withUpdatedAt("2026-06-18T08:00:00Z"),
        )
        val hongKong = validator.validate(
            TestCatalogFixtures.withUpdatedAt("2026-06-18T16:00:00+08:00"),
        )

        assertEquals(utc.catalog.meta.updatedAtInstant, hongKong.catalog.meta.updatedAtInstant)
    }

    @Test
    fun `blank JSON and unknown properties fail with structured exceptions`() {
        val blank = assertThrows(CatalogValidationException::class.java) {
            validator.validate("   ")
        }
        assertEquals("$", blank.path)

        val extra = TestCatalogFixtures.json().put("privateEndpoint", "not-allowed")
        assertFailsAt("$", extra, CatalogValidationException::class.java)
    }

    private fun assertFailsAt(
        expectedPath: String,
        value: JSONObject,
        type: Class<out CatalogValidationException> = CatalogValidationException::class.java,
    ) {
        val error = assertThrows(type) { validator.validate(value.toString()) }
        assertTrue(
            "Expected path '$expectedPath' but got '${error.path}'",
            error.path == expectedPath || error.path.startsWith("$expectedPath."),
        )
    }
}

