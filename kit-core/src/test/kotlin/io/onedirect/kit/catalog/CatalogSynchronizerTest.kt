package io.onedirect.kit.catalog

import io.onedirect.kit.TestCatalogFixtures
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CatalogSynchronizerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val validator = CatalogValidator()

    @Test
    fun `cache is fsynced and atomically published`() = runBlocking {
        val cacheFile = temporaryFolder.newFolder("cache").toPath().resolve("catalog.json")
        val operations = RecordingOperations()
        val store = AtomicCatalogFileStore(cacheFile, operations)
        val remote = validator.validate(
            TestCatalogFixtures.withUpdatedAt("2026-06-19T08:00:00Z"),
        )
        val synchronizer = CatalogSynchronizer(
            cache = store,
            remoteLoader = { remote.json },
        )

        val result = synchronizer.synchronize()

        assertTrue(result is CatalogSyncResult.Updated)
        assertEquals(1, operations.fileFsyncCalls)
        assertEquals(1, operations.atomicMoveCalls)
        assertEquals(1, operations.directoryFsyncCalls)
        assertEquals(
            listOf("file-fsync", "atomic-move", "directory-fsync"),
            operations.events,
        )
        assertEquals(remote, requireNotNull(store.readRaw()).let(validator::validate))
        assertNoTemporaryFiles(cacheFile.parent)
    }

    @Test
    fun `newer remote replaces cache while same or older version does not`() = runBlocking {
        val cacheFile = temporaryFolder.root.toPath().resolve("catalog.json")
        val store = AtomicCatalogFileStore(cacheFile)
        val localRaw = TestCatalogFixtures.withUpdatedAt(
            updatedAt = "2026-06-18T16:00:00+08:00",
            sourceName = "Local",
        )
        val local = validator.validate(localRaw)
        store.write(local)
        val before = Files.readAllBytes(cacheFile)

        val sameInstant = TestCatalogFixtures.withUpdatedAt(
            updatedAt = "2026-06-18T08:00:00Z",
            sourceName = "Not newer",
        )
        val sameResult = CatalogSynchronizer(store, CatalogRemoteLoader { sameInstant })
            .synchronize()
        assertTrue(sameResult is CatalogSyncResult.Unchanged)
        assertArrayEquals(before, Files.readAllBytes(cacheFile))

        val older = TestCatalogFixtures.withUpdatedAt(
            updatedAt = "2026-06-18T09:00:00+08:00",
            sourceName = "Older",
        )
        val olderResult = CatalogSynchronizer(store, CatalogRemoteLoader { older }).synchronize()
        assertTrue(olderResult is CatalogSyncResult.Unchanged)
        assertArrayEquals(before, Files.readAllBytes(cacheFile))

        val newer = TestCatalogFixtures.withUpdatedAt(
            updatedAt = "2026-06-19T00:00:00Z",
            sourceName = "Newer",
        )
        val newerResult = CatalogSynchronizer(store, CatalogRemoteLoader { newer }).synchronize()
        assertTrue(newerResult is CatalogSyncResult.Updated)
        assertEquals("Newer", newerResult.catalog.catalog.meta.sourceName)
        assertEquals(
            "Newer",
            validator.validate(Files.readString(cacheFile)).catalog.meta.sourceName,
        )
    }

    @Test
    fun `offline failure leaves the persisted last known catalog untouched`() = runBlocking {
        val cacheFile = temporaryFolder.root.toPath().resolve("catalog.json")
        val store = AtomicCatalogFileStore(cacheFile)
        store.write(validator.validate(TestCatalogFixtures.sampleJson))
        val before = Files.readAllBytes(cacheFile)
        val synchronizer = CatalogSynchronizer(
            cache = store,
            remoteLoader = { throw IOException("offline") },
        )

        assertThrows(IOException::class.java) {
            runBlocking { synchronizer.synchronize() }
        }

        assertNotNull(synchronizer.readCached())
        assertArrayEquals(before, Files.readAllBytes(cacheFile))
    }

    @Test
    fun `invalid newer response never replaces the last valid cache`() = runBlocking {
        val cacheFile = temporaryFolder.root.toPath().resolve("catalog.json")
        val store = AtomicCatalogFileStore(cacheFile)
        store.write(validator.validate(TestCatalogFixtures.sampleJson))
        val before = Files.readAllBytes(cacheFile)
        val invalid = TestCatalogFixtures.json().apply {
            getJSONObject("meta").put("updatedAt", "2026-06-20T00:00:00Z")
            getJSONObject("bus").put("routes", org.json.JSONArray())
        }.toString()
        val synchronizer = CatalogSynchronizer(store, CatalogRemoteLoader { invalid })

        assertThrows(CatalogValidationException::class.java) {
            runBlocking { synchronizer.synchronize() }
        }
        assertArrayEquals(before, Files.readAllBytes(cacheFile))
    }

    @Test
    fun `unsupported atomic move fails safely and cleans temporary file`() = runBlocking {
        val directory = temporaryFolder.newFolder("atomic-failure").toPath()
        val cacheFile = directory.resolve("catalog.json")
        val operations = RecordingOperations()
        val store = AtomicCatalogFileStore(cacheFile, operations)
        store.write(validator.validate(TestCatalogFixtures.sampleJson))
        val before = Files.readAllBytes(cacheFile)
        operations.failAtomicMove = true

        val newer = TestCatalogFixtures.withUpdatedAt("2026-06-20T00:00:00Z")
        val synchronizer = CatalogSynchronizer(store, CatalogRemoteLoader { newer })
        assertThrows(AtomicCatalogWriteException::class.java) {
            runBlocking { synchronizer.synchronize() }
        }

        assertArrayEquals(before, Files.readAllBytes(cacheFile))
        assertNoTemporaryFiles(directory)
    }

    @Test
    fun `corrupt cache is ignored and replaced by a valid remote catalog`() = runBlocking {
        val cacheFile = temporaryFolder.root.toPath().resolve("catalog.json")
        Files.writeString(cacheFile, "{broken")
        val store = AtomicCatalogFileStore(cacheFile)
        val synchronizer = CatalogSynchronizer(
            store,
            CatalogRemoteLoader { TestCatalogFixtures.sampleJson },
        )

        assertNull(synchronizer.readCached())
        val result = synchronizer.synchronize()

        assertTrue(result is CatalogSyncResult.Updated)
        assertNotNull(synchronizer.readCached())
    }

    private fun assertNoTemporaryFiles(directory: Path) {
        val leftovers = Files.list(directory).use { stream ->
            stream
                .map { it.fileName.toString() }
                .filter { it.endsWith(".tmp") }
                .toList()
        }
        assertTrue("Temporary files remain: $leftovers", leftovers.isEmpty())
    }

    private class RecordingOperations(
        private val delegate: CatalogFileOperations = PlatformCatalogFileOperations,
        var failAtomicMove: Boolean = false,
    ) : CatalogFileOperations {
        var fileFsyncCalls = 0
        var atomicMoveCalls = 0
        var directoryFsyncCalls = 0
        val events = mutableListOf<String>()

        override fun createDirectories(directory: Path) {
            delegate.createDirectories(directory)
        }

        override fun writeAndForce(file: Path, bytes: ByteArray) {
            fileFsyncCalls += 1
            events += "file-fsync"
            delegate.writeAndForce(file, bytes)
        }

        override fun moveAtomically(source: Path, target: Path) {
            atomicMoveCalls += 1
            events += "atomic-move"
            if (failAtomicMove) {
                throw AtomicCatalogWriteException("Simulated unsupported ATOMIC_MOVE")
            }
            delegate.moveAtomically(source, target)
        }

        override fun forceDirectoryBestEffort(directory: Path) {
            directoryFsyncCalls += 1
            events += "directory-fsync"
            delegate.forceDirectoryBestEffort(directory)
        }
    }
}
