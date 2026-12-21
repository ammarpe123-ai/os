package com.path.player.os4

import com.path.player.BuildConfig
import java.io.File
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the machine-readable capability matrix (`app/src/test/resources/os4-capability-matrix.json`)
 * in lock-step with [OsFeatureCatalog]. Regenerate the snapshot with:
 *
 * ```
 * OS_MATRIX_WRITE=1 ./gradlew :app:testDebugUnitTest --tests '*CapabilityMatrixSnapshotTest'
 * ```
 */
class CapabilityMatrixSnapshotTest {

    private val snapshotName = "os4-capability-matrix.json"
    private val snapshotFile = File("src/test/resources/$snapshotName")

    @Test
    fun `committed matrix matches the catalog exactly`() {
        val generated = buildMatrix()
        if (System.getenv("OS_MATRIX_WRITE") == "1") {
            snapshotFile.parentFile?.mkdirs()
            snapshotFile.writeText(generated)
        }
        assertTrue("missing snapshot $snapshotFile", snapshotFile.isFile)
        assertEquals(snapshotFile.readText().trim(), generated.trim())
    }

    @Test
    fun `matrix is parseable and every claim is consistent`() {
        assertTrue("missing snapshot $snapshotFile", snapshotFile.isFile)
        val root = org.json.JSONObject(snapshotFile.readText())
        assertEquals(1, root.getInt("schemaVersion"))
        assertEquals(BuildConfig.VERSION_NAME, root.getString("appVersion"))

        val array = root.getJSONArray("features")
        val ids = mutableSetOf<String>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val id = item.getString("id")
            val status = OsFeatureStatus.valueOf(item.getString("status"))
            val feature = OsFeatureCatalog.find(id)
            assertNotNull("catalog is missing $id", feature)
            assertEquals("status drift for $id", feature!!.status, status)
            assertEquals("runnable drift for $id", feature.status.isRunnable, item.getBoolean("runnable"))
            assertTrue("non-blank evidence required for $id", item.getString("evidence").isNotBlank())
            if (!status.isRunnable) {
                assertFalse("blocker required for $id", item.isNull("blocker") || item.getString("blocker").isBlank())
            }
            assertTrue("duplicate id $id", ids.add(id))
        }
        assertEquals("snapshot must cover the whole catalog", OsFeatureCatalog.features.map { it.id }.toSet(), ids)
    }

    private fun buildMatrix(): String {
        val builder = StringBuilder()
        builder.append("{\n")
        builder.append("  \"schemaVersion\": 1,\n")
        builder.append("  \"appVersion\": ").append(quote(BuildConfig.VERSION_NAME)).append(",\n")
        builder.append("  \"generatedFrom\": ").append(quote("app/src/main/java/com/path/player/os4/OsFeatureCatalog.kt")).append(",\n")
        builder.append("  \"features\": [\n")
        OsFeatureCatalog.features.forEachIndexed { index, feature ->
            builder.append("    {\n")
            builder.append("      \"id\": ").append(quote(feature.id)).append(",\n")
            builder.append("      \"title\": ").append(quote(feature.title)).append(",\n")
            builder.append("      \"pillar\": ").append(quote(feature.pillar.name)).append(",\n")
            builder.append("      \"status\": ").append(quote(feature.status.name)).append(",\n")
            builder.append("      \"runnable\": ").append(feature.status.isRunnable).append(",\n")
            builder.append("      \"summary\": ").append(quote(feature.summary)).append(",\n")
            builder.append("      \"evidence\": ").append(quote(feature.evidence)).append(",\n")
            builder.append("      \"blocker\": ").append(feature.blocker?.let(::quote) ?: "null").append(",\n")
            val deps = JSONArray(feature.dependencies).toString()
            builder.append("      \"dependencies\": ").append(deps).append("\n")
            builder.append("    }")
            if (index != OsFeatureCatalog.features.lastIndex) builder.append(",")
            builder.append("\n")
        }
        builder.append("  ]\n")
        builder.append("}\n")
        return builder.toString()
    }

    private fun quote(value: String): String = org.json.JSONObject.quote(value)
}
