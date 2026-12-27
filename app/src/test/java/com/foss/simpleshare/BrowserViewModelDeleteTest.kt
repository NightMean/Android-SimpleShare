package com.foss.simpleshare

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.foss.simpleshare.data.DirectoryCache
import com.foss.simpleshare.data.DirectoryCacheDao
import com.foss.simpleshare.data.FileRepository
import com.foss.simpleshare.feature.browser.BrowserViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelDeleteTest {

    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val timeout: Timeout = Timeout.seconds(20)

    private val scanStarted = CompletableDeferred<Unit>()
    private val scanGate = CompletableDeferred<Unit>()
    private val repository = FileRepository(object : DirectoryCacheDao {
        override suspend fun getByPath(path: String): DirectoryCache? = null
        override suspend fun deleteByPath(path: String) = Unit

        // A running folder scan does not stop at once when it is cancelled
        override suspend fun insert(cache: DirectoryCache) {
            scanStarted.complete(Unit)
            withContext(NonCancellable) { scanGate.await() }
        }
    })

    @Before
    fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun `a file selected after the confirmation is not deleted`() = runBlocking {
        folder.newFolder("nested")
        val confirmed = folder.newFile("confirmed.txt")
        val selectedLater = folder.newFile("later.txt")
        val viewModel = BrowserViewModel(repository, SavedStateHandle())
        fun select(name: String) {
            viewModel.selectedFiles.add(viewModel.rawFiles.first { it.name == name })
        }

        viewModel.load(folder.root.path, emptySet())
        scanStarted.await()
        select(confirmed.name)
        viewModel.deleteSelection()
        select(selectedLater.name)
        val running = viewModel.viewModelScope.coroutineContext.job.children.toList()
        scanGate.complete(Unit)
        running.forEach { it.join() }

        assertEquals(1, viewModel.deletedCount)
        assertEquals(listOf(false, true), listOf(confirmed.exists(), selectedLater.exists()))

        // The list that is loaded after the deletion must not outlive the main dispatcher
        viewModel.viewModelScope.coroutineContext.job.cancelAndJoin()
    }
}
