package com.foss.simpleshare.feature.browser

import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.foss.simpleshare.data.FileModel
import com.foss.simpleshare.data.FileRepository
import com.foss.simpleshare.data.fileModelFromPath
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Owns the browser's file-listing state: the current directory contents,
 * loading flag, asynchronous folder detail resolution (sizes + child counts),
 * the selection and deletion. Screen composables render this state and forward events;
 * they no longer perform I/O themselves.
 */
class BrowserViewModel(
    private val repository: FileRepository,
    savedState: SavedStateHandle
) : ViewModel() {

    /** Shared across folders and screens; may contain files outside the current folder. */
    val selectedFiles: SnapshotStateList<FileModel> = mutableStateListOf()

    var rawFiles by mutableStateOf<List<FileModel>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set

    /** The folder and extension filter that [rawFiles] belongs to; differs from the requested ones during a load. */
    var loadedRequest by mutableStateOf<Pair<String, Set<String>>?>(null)
        private set

    var isDeleting by mutableStateOf(false)
        private set

    /** Result of the last deletion until the screen has shown it, see [onDeletionReported]. */
    var deletedCount by mutableStateOf<Int?>(null)
        private set

    private var loadJob: Job? = null
    private var lastRequest: Pair<String, Set<String>>? = null

    init {
        // Rotation keeps this object; the saved state only matters after process death.
        savedState.get<Bundle>(KEY_SELECTION)?.getStringArrayList(KEY_SELECTION)
            ?.mapNotNullTo(selectedFiles, ::fileModelFromPath)
        savedState.setSavedStateProvider(KEY_SELECTION) {
            Bundle().apply { putStringArrayList(KEY_SELECTION, selectionToSave()) }
        }
    }

    private fun selectionToSave(): ArrayList<String> {
        val paths = selectedFiles.mapTo(ArrayList()) { it.path }
        if (paths.sumOf { it.length } > MAX_SAVED_PATH_CHARS) {
            Log.w(TAG, "Selection of ${paths.size} files is too large to survive process death")
            return ArrayList()
        }
        return paths
    }

    /**
     * Load the directory listing for [path], applying cached folder sizes,
     * then resolve missing folder details asynchronously.
     * Also used for manual refresh (same semantics).
     */
    fun load(path: String, allowedExtensions: Set<String>) {
        lastRequest = path to allowedExtensions
        // The end of the deletion loads the last requested folder. Loading earlier could
        // cache the size of a folder that is only partly deleted.
        if (isDeleting) return

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            isLoading = true
            // Directory listing does disk I/O; keep it off the main thread
            rawFiles = repository.listFilesWithCachedSizes(path, allowedExtensions)
            loadedRequest = path to allowedExtensions
            isLoading = false
            resolveFolderDetails()
        }
    }

    /** Deselect files that no longer exist on disk. Returns how many were removed. */
    suspend fun removeMissingFromSelection(): Int {
        // A running deletion clears the selection itself.
        if (isDeleting) return 0
        val missingPaths = repository.findMissing(selectedFiles.toList())
        if (isDeleting || missingPaths.isEmpty()) return 0

        val previousSize = selectedFiles.size
        selectedFiles.removeAll { it.path in missingPaths }
        return previousSize - selectedFiles.size
    }

    /** Delete the selected files, clear the selection and reload the current folder. */
    fun deleteSelection() {
        if (isDeleting) return
        isDeleting = true
        // Copied before anything can suspend: a tap that arrives later must not add a file
        // that the user did not confirm.
        val confirmedFiles = selectedFiles.toList()
        viewModelScope.launch {
            loadJob?.cancelAndJoin()
            deletedCount = repository.deleteFiles(confirmedFiles)
            selectedFiles.clear()
            isDeleting = false
            lastRequest?.let { (path, allowedExtensions) -> load(path, allowedExtensions) }
        }
    }

    fun onDeletionReported() {
        deletedCount = null
    }

    /**
     * Resolve placeholder sizes (-1L) and child counts (-1) for directories,
     * updating the list in place as results arrive. Runs inside [loadJob], so
     * opening another folder stops the size calculations of this one.
     */
    private suspend fun resolveFolderDetails() = coroutineScope {
        val pendingFolders = rawFiles.filter { it.isDirectory && (it.size == -1L || it.itemCount == -1) }

        pendingFolders.forEach { folder ->
            launch {
                // First, because the size can wait for the scans of large folders
                if (folder.itemCount == -1) {
                    val itemCount = repository.countChildren(folder.path)
                    updateFolder(folder.path) { it.copy(itemCount = itemCount) }
                }
                if (folder.size == -1L) {
                    val size = repository.getCachedSize(folder.path)
                        ?: repository.calculateAndCacheSize(folder.path)
                    updateFolder(folder.path) { it.copy(size = size) }
                }
            }
        }
    }

    private fun updateFolder(path: String, change: (FileModel) -> FileModel) {
        rawFiles = rawFiles.map { if (it.path == path) change(it) else it }
    }

    class Factory(private val repository: FileRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
            BrowserViewModel(repository, extras.createSavedStateHandle()) as T
    }

    private companion object {
        const val TAG = "BrowserViewModel"
        const val KEY_SELECTION = "selection"

        /**
         * The system kills the app (TransactionTooLargeException) when its saved state does
         * not fit in the 1 MB binder buffer that all transactions of the app share. Paths take
         * 2 bytes per character, so this stays near 200 KB, about 2000 files.
         */
        const val MAX_SAVED_PATH_CHARS = 100_000
    }
}
