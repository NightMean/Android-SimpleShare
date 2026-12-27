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

    /** The folder that [rawFiles] belongs to; differs from the requested one while it loads. */
    var loadedPath by mutableStateOf<String?>(null)
        private set

    private var loadJob: Job? = null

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
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            isLoading = true
            // Directory listing does disk I/O; keep it off the main thread
            rawFiles = repository.listFilesWithCachedSizes(path, allowedExtensions)
            loadedPath = path
            isLoading = false
            resolveFolderDetails()
        }
    }

    /**
     * Delete [files] and report the number successfully removed via [onDeleted]
     * (invoked on the main thread).
     */
    fun delete(files: List<FileModel>, onDeleted: (Int) -> Unit) {
        viewModelScope.launch {
            // deleteFiles() hops to Dispatchers.IO internally; the continuation
            // resumes on the main dispatcher.
            onDeleted(repository.deleteFiles(files))
        }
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
                val size = if (folder.size == -1L) {
                    repository.getCachedSize(folder.path)
                        ?: repository.calculateAndCacheSize(folder.path)
                } else folder.size

                val itemCount = if (folder.itemCount == -1) {
                    repository.countChildren(folder.path)
                } else folder.itemCount

                rawFiles = rawFiles.map { file ->
                    if (file.path == folder.path) file.copy(size = size, itemCount = itemCount) else file
                }
            }
        }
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
