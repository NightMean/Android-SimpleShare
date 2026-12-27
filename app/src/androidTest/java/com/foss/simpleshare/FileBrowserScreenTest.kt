package com.foss.simpleshare

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.foss.simpleshare.data.DirectoryCache
import com.foss.simpleshare.data.DirectoryCacheDao
import com.foss.simpleshare.data.FileRepository
import com.foss.simpleshare.data.SortOption
import com.foss.simpleshare.feature.browser.BrowserViewModel
import com.foss.simpleshare.feature.browser.FileBrowserScreen
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Touch tests for the real browser screen on real folders: the file that reacts
 * must be the one drawn under the finger, also after the list changed.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FileBrowserScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val root = File(
        InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),
        "browser-test"
    )
    private var currentPath by mutableStateOf(root.absolutePath)
    private var sortAscending by mutableStateOf(true)
    private var gridView by mutableStateOf(false)
    private var sortOption = SortOption.NAME
    private var foldersFirst = true

    /** Holds back the listing of folders that contain folders until it is completed. */
    private var listingGate: CompletableDeferred<Unit>? = null

    /** Holds back calculated folder sizes until it is completed. */
    private var sizeGate: CompletableDeferred<Unit>? = null
    private val repository = FileRepository(object : DirectoryCacheDao {
        override suspend fun getByPath(path: String): DirectoryCache? {
            listingGate?.await()
            return null
        }
        override suspend fun insert(cache: DirectoryCache) {
            sizeGate?.await()
        }
        override suspend fun deleteByPath(path: String) = Unit
    })
    private val viewModel = BrowserViewModel(repository, SavedStateHandle())

    @Before
    fun createFolders() {
        root.deleteRecursively()
        File(root, "second").mkdirs()
        File(root, "first/nested").mkdirs()
        File(root, "root.txt").writeText("root")
        listOf("a.txt", "b.txt", "c.txt", "d.txt").forEach { File(root, "second/$it").writeText(it) }
    }

    @After
    fun deleteFolders() {
        root.deleteRecursively()
    }

    private fun showBrowser() {
        composeRule.setContent {
            FileBrowserScreen(
                browserViewModel = viewModel,
                repository = repository,
                currentPath = currentPath,
                onPathChange = { currentPath = it },
                targetAppPackageName = "com.example.target",
                keepSelection = true,
                showThumbnails = false,
                checkLowStorage = false,
                quickOpen = false,
                allowedExtensions = emptySet(),
                isGridView = gridView,
                onViewModeChange = {},
                onSettingsClick = {},
                sortOption = sortOption,
                isSortAscending = sortAscending,
                sortFoldersFirst = foldersFirst,
                onSortChange = { _, _, _ -> }
            )
        }
    }

    /** Touch the screen where the row is drawn, like a finger does. */
    private fun touch(name: String, gesture: androidx.compose.ui.test.TouchInjectionScope.(Offset) -> Unit) {
        composeRule.waitUntilExactlyOneExists(hasText(name), 5_000)
        val center = composeRule.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput { gesture(center) }
        composeRule.waitForIdle()
    }

    private fun tap(name: String) = touch(name) { down(it); up() }

    private fun selectedNames() = viewModel.selectedFiles.map { it.name }

    @Test
    fun tapAfterOpeningFolderSelectsFileInThatFolder() {
        showBrowser()
        tap("second")
        tap("b.txt")
        assertEquals(listOf("b.txt"), selectedNames())
    }

    @Test
    fun tapWhileFolderLoadsDoesNotActOnPreviousFolder() {
        showBrowser()
        composeRule.waitUntilExactlyOneExists(hasText("root.txt"), 5_000)
        val gate = CompletableDeferred<Unit>().also { listingGate = it }
        tap("first")
        tap("root.txt")
        gate.complete(Unit)
        composeRule.waitUntilExactlyOneExists(hasText("nested"), 5_000)
        assertEquals(emptyList<String>(), selectedNames())
    }

    @Test
    fun tapAfterReversingSortSelectsFileUnderFinger() {
        currentPath = File(root, "second").absolutePath
        showBrowser()
        tap("a.txt")
        sortAscending = false
        tap("d.txt")
        assertEquals(listOf("a.txt", "d.txt"), selectedNames())
    }

    @Test
    fun dragAfterOpeningFolderSelectsDraggedRange() {
        showBrowser()
        tap("second")
        composeRule.waitUntilExactlyOneExists(hasText("c.txt"), 5_000)
        val end = composeRule.onNodeWithText("c.txt").fetchSemanticsNode().boundsInRoot.center
        touch("b.txt") { start ->
            down(start)
            advanceEventTime(1_000)
            moveTo(end)
        }
        composeRule.onRoot().performTouchInput { up() }
        assertEquals(listOf("b.txt", "c.txt"), selectedNames())
    }

    @Test
    fun folderSizesDuringDragDoNotChangeTheSelectedFiles() {
        val folder = File(root, "sizes")
        repeat(3) { File(folder, "large$it").apply { mkdirs() }.resolve("content").writeBytes(ByteArray(1_000)) }
        (1..9).forEach { File(folder, "file$it").writeBytes(ByteArray(100 - it)) }
        val gate = CompletableDeferred<Unit>().also { sizeGate = it }
        gridView = true
        sortOption = SortOption.SIZE
        sortAscending = false
        foldersFirst = false
        currentPath = folder.absolutePath
        showBrowser()
        composeRule.waitUntilExactlyOneExists(hasText("file6"), 5_000)
        val end = composeRule.onNodeWithText("file6").fetchSemanticsNode().boundsInRoot.center
        touch("file2") { start ->
            down(start)
            advanceEventTime(1_000)
            moveTo(end)
        }
        val dragged = (2..6).map { "file$it" }
        assertEquals(dragged, selectedNames())

        gate.complete(Unit)
        composeRule.waitUntil(5_000) { viewModel.rawFiles.none { it.size == -1L } }
        composeRule.onRoot().performTouchInput { moveBy(Offset(5f, 5f)) }
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(dragged, selectedNames())

        // The new order applies now, and the list still starts at the top
        fun top(name: String) = composeRule.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.top
        assertEquals(true, top("large0") < top("file9"))
    }

    @Test
    fun touchAtTileEdgeSelectsThatTile() {
        gridView = true
        currentPath = File(root, "second").absolutePath
        showBrowser()
        composeRule.waitUntilExactlyOneExists(hasText("a.txt"), 5_000)
        val left = composeRule.onNodeWithText("a.txt").fetchSemanticsNode().boundsInRoot
        val right = composeRule.onNodeWithText("b.txt").fetchSemanticsNode().boundsInRoot
        // Halfway between two labels is the tile border; stay 4 dp left of it.
        composeRule.onRoot().performTouchInput {
            down(Offset((left.center.x + right.center.x) / 2 - 4.dp.toPx(), left.center.y))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf("a.txt"), selectedNames())
    }
}
