package com.foss.simpleshare

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import com.foss.simpleshare.feature.browser.components.listItemIndexAtOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrollMathTest {

    private companion object {
        const val PADDING = 20
        const val ITEM = 100
    }

    /** Item offsets start after the content padding; touch positions do not. */
    private val paddedList = object : LazyListLayoutInfo {
        override val visibleItemsInfo = List(4) { i ->
            object : LazyListItemInfo {
                override val index = i
                override val key: Any = i
                override val offset = i * ITEM
                override val size = ITEM
            }
        }
        override val viewportStartOffset = -PADDING
        override val viewportEndOffset = 1_000
        override val totalItemsCount = 4
    }

    @Test
    fun `touch in a padded list maps to the row drawn under it`() {
        assertNull(listItemIndexAtOffset(paddedList, PADDING - 1f))
        assertEquals(0, listItemIndexAtOffset(paddedList, PADDING.toFloat()))
        assertEquals(0, listItemIndexAtOffset(paddedList, PADDING + ITEM - 1f))
        assertEquals(1, listItemIndexAtOffset(paddedList, (PADDING + ITEM).toFloat()))
    }
}
