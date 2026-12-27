package com.foss.simpleshare

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import com.foss.simpleshare.data.FileModel
import com.foss.simpleshare.feature.browser.components.DragSelectController
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DragSelectControllerTest {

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
    private val controller = DragSelectController({ displayed }, selected, onQuickOpen = {})

    private fun dragTo(target: FileModel) {
        controller.onDrag(Offset.Zero, target)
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
    fun `drag keeps its start file when the list is reordered`() {
        displayed = listOf(folder, a, b, c, d)
        controller.onDragStart(b, Offset.Zero)
        displayed = listOf(a, b, folder, c, d)
        dragTo(c)
        assertEquals(listOf(b, c), selected.toList())
    }
}
