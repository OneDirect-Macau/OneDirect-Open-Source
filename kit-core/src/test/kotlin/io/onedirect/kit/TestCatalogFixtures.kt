package io.onedirect.kit

import java.nio.file.Files
import java.nio.file.Path
import org.json.JSONObject

object TestCatalogFixtures {
    val sampleJson: String by lazy {
        readProjectFile("samples/sample-catalog.json")
    }

    val schemaJson: String by lazy {
        readProjectFile("schemas/transit-catalog.schema.json")
    }

    fun json(): JSONObject = JSONObject(sampleJson)

    fun withUpdatedAt(updatedAt: String, sourceName: String? = null): String {
        val root = json()
        val meta = root.getJSONObject("meta")
        meta.put("updatedAt", updatedAt)
        if (sourceName != null) meta.put("sourceName", sourceName)
        return root.toString()
    }

    private fun readProjectFile(relativePath: String): String {
        val candidates = listOf(
            Path.of("../$relativePath"),
            Path.of(relativePath),
        )
        val path = candidates.firstOrNull(Files::isRegularFile)
            ?: error("$relativePath was not found from ${Path.of("").toAbsolutePath()}")
        return Files.readString(path, Charsets.UTF_8)
    }
}

