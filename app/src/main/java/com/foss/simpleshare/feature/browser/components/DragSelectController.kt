package com.foss.simpleshare.feature.browser.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.foss.simpleshare.data.FileModel

/**
 * State machine for the long-press drag-to-select gesture.
 *
 * Owns all drag-selection state so the screen only forwards raw gesture events.
 * Selection computation itself is pure (see [computeDragSelection]/[syncSelection]).
 *
 * The range is kept as file paths, not list positions: folder sizes that arrive
 * during a drag can reorder the list.
 *
 * @param displayedFilesProvider must return the list that is on screen now, because
 *   this object outlives list changes.
 */
class DragSelectController(
    private val displayedFilesProvider: () -> List<FileModel>,
    private val selectedFiles: SnapshotStateList<FileModel>,
    private val onQuickOpen: (FileModel) -> Unit
) {
    var isSelecting by mutableStateOf(false)
        private set
    var startPath by mutableStateOf<String?>(null)
        private set
    var currentPath by mutableStateOf<String?>(null)
        private set
    var lastDragPosition by mutableStateOf<Offset?>(null)
        private set

    private var initialSelection: Set<String> = emptySet()

    /** Whether the finger moved past touch slop during the active drag. */
    var hasMovedBeyondTarget: Boolean = false
        private set

    /**
     * Begin a drag on [file] unless it is a directory (not selectable).
     */
    fun onDragStart(file: FileModel, position: Offset) {
        if (file.isDirectory) return

        isSelecting = true
        hasMovedBeyondTarget = false
        initialSelection = selectedFiles.map { it.path }.toSet()
        startPath = file.path
        currentPath = file.path
        lastDragPosition = position
    }

    fun markMoved() {
        hasMovedBeyondTarget = true
    }

    fun onDrag(position: Offset, fileAtPosition: FileModel?) {
        if (!isSelecting) return
        lastDragPosition = position
        if (fileAtPosition != null) {
            currentPath = fileAtPosition.path
        }
    }

    fun onDragEnd(quickOpenEnabled: Boolean) {
        // No significant movement means this was a plain long-press release;
        // with Quick Open enabled that opens the file under the finger.
        if (quickOpenEnabled && !hasMovedBeyondTarget) {
            displayedFilesProvider().find { it.path == startPath }?.let(onQuickOpen)
        } else {
            // The last move can arrive in the same frame as the release
            applySelection()
        }
        reset()
    }

    fun onDragCancel() = reset()

    /**
     * Recompute the target selection from the current drag range and sync it
     * into [selectedFiles]. Call after any drag state change. Does nothing when
     * an end of the range is no longer in the list.
     */
    fun applySelection() {
        if (!isSelecting) return
        val files = displayedFilesProvider()
        val startIndex = files.indexOfFirst { it.path == startPath }
        val currentIndex = files.indexOfFirst { it.path == currentPath }
        if (startIndex == -1 || currentIndex == -1) return

        val targetPaths = computeDragSelection(
            displayedFiles = files,
            startIndex = startIndex,
            currentIndex = currentIndex,
            initialSelection = initialSelection
        )
        syncSelection(selectedFiles, targetPaths, files)
    }

    private fun reset() {
        isSelecting = false
        startPath = null
        currentPath = null
        initialSelection = emptySet()
        lastDragPosition = null
        hasMovedBeyondTarget = false
    }
}
