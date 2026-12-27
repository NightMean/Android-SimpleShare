package com.foss.simpleshare

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import com.foss.simpleshare.data.FileModel
import com.foss.simpleshare.feature.browser.components.DragSelectController
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import kotlin.math.sign

class DragSelectControllerTest {

    private companion object {
        const val TOUCH_SLOP = 10f
    }

    private fun file(name: String, isDirectory: Boolean = false) = FileModel(
        file = File("/x/$name"),
        name = name,
        path = "/x/$name",
        isDirectory = isDirectory,
        size = 1L,
        extension = "",
        lastModified = 1L
    )

    private val a = file("a")
    private val b = file("b")
    private val c = file("c")
    private val d = file("d")
    private val folder = file("folder", isDirectory = true)

    private var displayed = listOf(a, b, c, d)
    private val selected = mutableStateListOf<FileModel>()
    private val controller = DragSelectController({ displayed }, selected, TOUCH_SLOP, onQuickOpen = {})

    private fun dragTo(target: FileModel) {
        controller.onDrag(Offset(0f, 500f), target)
        controller.applySelection()
    }

    @Test
    fun `drag adds the range and shrinks back without losing the earlier selection`() {
        selected.add(a)
        controller.onDragStart(b, Offset.Zero)
        dragTo(d)
        assertEquals(listOf(a, b, c, d), selected.toList())
        dragTo(c)
        assertEquals(listOf(a, b, c), selected.toList())
    }

    @Test
    fun `edge rows scroll only after the finger moved`() {
        fun scrollStep() = controller.autoScrollStep(viewportHeight = 1_000f, edgeZone = 100f)

        for ((edge, direction) in listOf(20f to -1f, 980f to 1f)) {
            // A still finger reports small movements, and the list must not run under it
            controller.onDragStart(b, Offset(0f, edge))
            controller.onDrag(Offset(0f, edge + TOUCH_SLOP), c)
            assertEquals(0f, scrollStep())
            controller.applySelection()
            assertEquals(listOf(b), selected.toList())

            controller.onDrag(Offset(TOUCH_SLOP + 1, edge), b)
            assertEquals(direction, sign(scrollStep()))
            controller.onDrag(Offset(0f, 500f), b)
            assertEquals(0f, scrollStep())
            controller.onDrag(Offset(0f, edge), b)
            assertEquals(direction, sign(scrollStep()))
            controller.onDragEnd(quickOpenEnabled = false)
            selected.clear()
        }
    }

    @Test
    fun `drag keeps its start file when the list is reordered`() {
        displayed = listOf(folder, a, b, c, d)
        controller.onDragStart(b, Offset.Zero)
        displayed = listOf(a, b, folder, c, d)
        dragTo(c)
        assertEquals(listOf(b, c), selected.toList())
    }
}
