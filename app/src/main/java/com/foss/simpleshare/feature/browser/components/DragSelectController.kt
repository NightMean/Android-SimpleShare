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
 * Until the finger has moved more than [touchSlop], the gesture is a still long press:
 * it selects only the file under the finger, and nothing scrolls.
 *
 * @param displayedFilesProvider must return the list that is on screen now, because
 *   this object outlives list changes.
 */
class DragSelectController(
    private val displayedFilesProvider: () -> List<FileModel>,
    private val selectedFiles: SnapshotStateList<FileModel>,
    private val touchSlop: Float,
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
    private var startPosition = Offset.Zero
    private var hasMoved = false

    /**
     * Begin a drag on [file] unless it is a directory (not selectable).
     */
    fun onDragStart(file: FileModel, position: Offset) {
        if (file.isDirectory) return

        isSelecting = true
        hasMoved = false
        startPosition = position
        initialSelection = selectedFiles.map { it.path }.toSet()
        startPath = file.path
        currentPath = file.path
        lastDragPosition = position
    }

    fun onDrag(position: Offset, fileAtPosition: FileModel?) {
        if (!isSelecting) return
        if (!hasMoved && (position - startPosition).getDistance() <= touchSlop) return
        hasMoved = true
        lastDragPosition = position
        if (fileAtPosition != null) {
            currentPath = fileAtPosition.path
        }
    }

    /**
     * Pixels to scroll now because the finger is closer than [edgeZone] to the top
     * (negative) or bottom (positive) of the list; 0 when the list must stay.
     */
    fun autoScrollStep(viewportHeight: Float, edgeZone: Float): Float {
        val y = lastDragPosition?.y
        // A long press on an edge row would otherwise scroll and select its neighbors
        if (y == null || !hasMoved) return 0f
        val bottomZoneStart = viewportHeight - edgeZone
        return when {
            y < edgeZone -> (y - edgeZone) * AUTO_SCROLL_SPEED
            y > bottomZoneStart -> (y - bottomZoneStart) * AUTO_SCROLL_SPEED
            else -> 0f
        }
    }

    fun onDragEnd(quickOpenEnabled: Boolean) {
        // No significant movement means this was a plain long-press release;
        // with Quick Open enabled that opens the file under the finger.
        if (quickOpenEnabled && !hasMoved) {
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
        hasMoved = false
    }

    private companion object {
        /** Scrolled part of the distance into the edge zone per step. */
        const val AUTO_SCROLL_SPEED = 0.5f
    }
}
