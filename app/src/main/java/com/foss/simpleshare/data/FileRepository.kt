package com.foss.simpleshare.data

import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Repository for file operations.
 * Supports cached folder size calculations via Room database.
 */
class FileRepository(private val directoryCacheDao: DirectoryCacheDao? = null) {

    /**
     * List files in the given path, filtered by allowed extensions.
     * Folder sizes are initially set to -1L (calculating placeholder).
     */
    fun listFiles(path: String, allowedExtensions: Set<String>): List<FileModel> {
        val root = File(path)
        if (!root.exists() || !root.isDirectory) return emptyList()

        return root.listFiles()?.mapNotNull { file ->
            val isDirectory = file.isDirectory
            // Locale-independent: the Turkish locale lowercases "GIF" to "gıf",
            // which would then match neither the filter nor the MIME table.
            val extension = file.extension.lowercase()
            
            // Allow directories OR if allowedExtensions is EMPTY (All Files) OR if extension is allowed
            if (isDirectory || allowedExtensions.isEmpty() || allowedExtensions.contains(extension)) {
                FileModel(
                    file = file,
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = isDirectory,
                    // -1L = placeholder ("calculating..."), actual size loaded async
                    size = if (isDirectory) -1L else file.length(),
                    extension = extension,
                    lastModified = file.lastModified(),
                    // -1 = placeholder, child count loaded async to avoid an extra
                    // recursive directory scan per folder during listing
                    itemCount = if (isDirectory) -1 else 0
                )
            } else {
                null
            }
        }?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.getDefault()) })) 
        ?: emptyList()
    }

    /**
     * List files with cached sizes applied for folders.
     * Folders with valid cache get their cached size immediately.
     * Folders without cache get -1L (placeholder for async calculation).
     */
    suspend fun listFilesWithCachedSizes(path: String, allowedExtensions: Set<String>): List<FileModel> =
        withContext(Dispatchers.IO) {
            listFiles(path, allowedExtensions).map { file ->
                if (file.isDirectory && file.size == -1L) {
                    val cachedSize = getCachedSize(file.path)
                    if (cachedSize != null) file.copy(size = cachedSize) else file
                } else {
                    file
                }
            }
        }

    /** Paths of those [files] that no longer exist on disk. */
    suspend fun findMissing(files: List<FileModel>): Set<String> = withContext(Dispatchers.IO) {
        files.filterNot { it.file.exists() }.mapTo(HashSet()) { it.path }
    }

    /** Number of entries in a folder. */
    suspend fun countChildren(folderPath: String): Int = withContext(Dispatchers.IO) {
        // list() reads names only — cheaper than listFiles()
        File(folderPath).list()?.size ?: 0
    }

    fun getDefaultPath(): String {
        return "/storage/emulated/0/"
    }

    /**
     * Get cached size for a folder. Returns null if not cached.
     */
    suspend fun getCachedSize(folderPath: String): Long? = withContext(Dispatchers.IO) {
        val dao = directoryCacheDao ?: return@withContext null
        val folder = File(folderPath)
        if (!folder.exists()) return@withContext null
        
        val cached = dao.getByPath(folderPath)
        // Validate cache by checking lastModified.
        // Known tradeoff: content changes that preserve the folder's mtime are not
        // detected; mtime is updated by the OS whenever direct children change,
        // which covers the realistic cases for this cache.
        if (cached != null && cached.lastModified == folder.lastModified()) {
            cached.size
        } else {
            null
        }
    }

    /**
     * Calculate folder size recursively and cache the result.
     */
    suspend fun calculateAndCacheSize(folderPath: String): Long = withContext(Dispatchers.IO) {
        val folder = File(folderPath)
        if (!folder.exists() || !folder.isDirectory) return@withContext 0L
        
        // Read before the walk: a change during the walk then makes the entry stale
        // instead of storing an incomplete size as valid.
        val lastModified = folder.lastModified()
        val size = getFolderSizeRecursive(folder)
        
        // Cache the result
        directoryCacheDao?.insert(
            DirectoryCache(
                path = folderPath,
                size = size,
                lastModified = lastModified
            )
        )
        
        size
    }

    /**
     * Invalidate cache for a specific path (when folder contents change).
     */
    suspend fun invalidateCache(folderPath: String) {
        directoryCacheDao?.deleteByPath(folderPath)
    }

    /**
     * Recursively calculate folder size. Stops between folders when cancelled.
     */
    private suspend fun getFolderSizeRecursive(directory: File): Long {
        currentCoroutineContext().ensureActive()
        var length: Long = 0
        directory.listFiles()?.forEach { file ->
            length += if (file.isFile) file.length() else getFolderSizeRecursive(file)
        }
        return length
    }

    /**
     * Drop the cached sizes that [deleted] was part of. A folder's own modification
     * time does not change when something deeper inside it is deleted.
     */
    private suspend fun invalidateCacheAfterDelete(deleted: List<FileModel>) {
        val dao = directoryCacheDao ?: return
        val parents = deleted.flatMapTo(HashSet()) { model ->
            generateSequence(model.file.parentFile) { it.parentFile }.map { it.absolutePath }
        }
        parents.forEach { dao.deleteByPath(it) }
        deleted.filter { it.isDirectory }.forEach { folder ->
            // Drop the folder's own entry and every descendant's, so
            // recreated subtrees don't resurrect stale cached sizes.
            dao.deleteByPath(folder.path)
            dao.deleteByPathPrefix(folder.path + "/")
        }
    }

    /**
     * Delete a list of files. Returns the number of successfully deleted files.
     */
    suspend fun deleteFiles(files: List<FileModel>): Int = withContext(Dispatchers.IO) {
        var deletedCount = 0
        files.forEach { fileModel ->
            val file = fileModel.file
            if (file.exists()) {
                val success = if (file.isDirectory) {
                    file.deleteRecursively()
                } else {
                    file.delete()
                }
                
                if (success) deletedCount++
            }
        }
        // Also after a failure or when the app closes: files may already be gone.
        withContext(NonCancellable) { invalidateCacheAfterDelete(files) }
        deletedCount
    }
}

