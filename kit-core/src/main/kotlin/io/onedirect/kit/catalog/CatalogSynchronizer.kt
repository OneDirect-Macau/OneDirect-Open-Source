package io.onedirect.kit.catalog

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

fun interface CatalogRemoteLoader {
    suspend fun load(): String
}

interface CatalogCacheStore {
    fun readRaw(): String?
    fun write(catalog: ValidatedCatalog)
}

sealed interface CatalogSyncResult {
    val catalog: ValidatedCatalog

    data class Updated(override val catalog: ValidatedCatalog) : CatalogSyncResult
    data class Unchanged(override val catalog: ValidatedCatalog) : CatalogSyncResult
}

/**
 * Local-first catalog synchronizer.
 *
 * A remote catalog is fully validated first. It replaces the cache only when
 * its `meta.updatedAt` instant is strictly newer than the cached instant.
 * Network or validation failures leave the last valid cache byte-for-byte intact.
 */
class CatalogSynchronizer(
    private val cache: CatalogCacheStore,
    private val remoteLoader: CatalogRemoteLoader,
    private val validator: CatalogValidator = CatalogValidator(),
) {
    fun readCached(): ValidatedCatalog? {
        val raw = cache.readRaw() ?: return null
        return runCatching { validator.validate(raw) }.getOrNull()
    }

    suspend fun synchronize(): CatalogSyncResult {
        val local = readCached()
        val remote = validator.validate(remoteLoader.load())
        if (
            local != null &&
            !remote.catalog.meta.updatedAtInstant.isAfter(local.catalog.meta.updatedAtInstant)
        ) {
            return CatalogSyncResult.Unchanged(local)
        }

        cache.write(remote)
        return CatalogSyncResult.Updated(remote)
    }
}

/**
 * Durable atomic cache writer.
 *
 * The payload is written into a temporary file in the destination directory,
 * forced to storage with `fsync`, and published with `ATOMIC_MOVE` +
 * `REPLACE_EXISTING`. If atomic replacement is unavailable, the operation fails
 * instead of silently downgrading to a non-atomic overwrite.
 */
class AtomicCatalogFileStore(
    private val file: Path,
) : CatalogCacheStore {
    private var operations: CatalogFileOperations = PlatformCatalogFileOperations

    internal constructor(
        file: Path,
        operations: CatalogFileOperations,
    ) : this(file) {
        this.operations = operations
    }

    override fun readRaw(): String? {
        val target = file.toAbsolutePath().normalize()
        if (!Files.isRegularFile(target)) return null
        return Files.readString(target, Charsets.UTF_8)
    }

    override fun write(catalog: ValidatedCatalog) {
        val target = file.toAbsolutePath().normalize()
        val directory = target.parent
            ?: throw IOException("Catalog cache path has no parent directory: $target")
        operations.createDirectories(directory)

        val bytes = catalog.json.toByteArray(Charsets.UTF_8)
        val temp = Files.createTempFile(directory, ".${target.fileName}.", ".tmp")
        try {
            operations.writeAndForce(temp, bytes)
            operations.moveAtomically(temp, target)
            operations.forceDirectoryBestEffort(directory)
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}

internal interface CatalogFileOperations {
    fun createDirectories(directory: Path)
    fun writeAndForce(file: Path, bytes: ByteArray)
    fun moveAtomically(source: Path, target: Path)
    fun forceDirectoryBestEffort(directory: Path)
}

internal object PlatformCatalogFileOperations : CatalogFileOperations {
    override fun createDirectories(directory: Path) {
        Files.createDirectories(directory)
    }

    override fun writeAndForce(file: Path, bytes: ByteArray) {
        FileChannel.open(
            file,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING,
        ).use { channel ->
            var buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) {
                channel.write(buffer)
            }
            channel.force(true)
        }
    }

    override fun moveAtomically(source: Path, target: Path) {
        try {
            Files.move(
                source,
                target,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (error: AtomicMoveNotSupportedException) {
            throw AtomicCatalogWriteException(
                "Filesystem does not support atomic catalog replacement",
                error,
            )
        }
    }

    override fun forceDirectoryBestEffort(directory: Path) {
        try {
            FileChannel.open(directory, StandardOpenOption.READ).use { it.force(true) }
        } catch (_: IOException) {
            // Not every platform permits opening a directory as a channel. The
            // file payload itself has already been fsynced before ATOMIC_MOVE.
        } catch (_: UnsupportedOperationException) {
            // Keep portable JVM behaviour; atomic replacement remains mandatory.
        }
    }
}
