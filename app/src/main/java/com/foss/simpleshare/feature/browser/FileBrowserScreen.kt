package com.foss.simpleshare.feature.browser

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import com.foss.simpleshare.ui.components.FastScrollbar
import com.foss.simpleshare.ui.components.TooltipIconButton
import com.foss.simpleshare.ui.components.TooltipPosition
import com.foss.simpleshare.feature.browser.components.computeDragSelection
import com.foss.simpleshare.feature.browser.components.computeGridScrollProgress
import com.foss.simpleshare.feature.browser.components.computeListScrollProgress
import com.foss.simpleshare.feature.browser.components.DragSelectController
import com.foss.simpleshare.feature.browser.components.gridItemIndexAtOffset
import com.foss.simpleshare.feature.browser.components.listItemIndexAtOffset
import com.foss.simpleshare.feature.browser.components.syncSelection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Offset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.foss.simpleshare.data.FileModel
import com.foss.simpleshare.data.FileRepository
import com.foss.simpleshare.data.SortOption
import com.foss.simpleshare.data.filterBySearch
import com.foss.simpleshare.data.keepOrder
import com.foss.simpleshare.data.sortFiles
import com.foss.simpleshare.share.FileSharer
import com.foss.simpleshare.feature.browser.components.FileGridItem
import com.foss.simpleshare.feature.browser.components.FileListItem
import com.foss.simpleshare.utils.StorageUtils
import com.foss.simpleshare.ui.components.rememberDrawablePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.foss.simpleshare.R




@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun FileBrowserScreen(
    browserViewModel: BrowserViewModel,
    repository: FileRepository,
    currentPath: String,
    onPathChange: (String) -> Unit,
    targetAppPackageName: String?,
    keepSelection: Boolean,
    showThumbnails: Boolean,
    checkLowStorage: Boolean,
    quickOpen: Boolean,
    allowedExtensions: Set<String>, // New filter parameter
    isGridView: Boolean,
    onViewModeChange: (Boolean) -> Unit,
    onSettingsClick: () -> Unit,
    sortOption: SortOption,
    isSortAscending: Boolean,
    sortFoldersFirst: Boolean,
    onSortChange: (SortOption, Boolean, Boolean) -> Unit
) {
    val rawFiles = browserViewModel.rawFiles
    val isLoading = browserViewModel.isLoading
    val selectedFiles = browserViewModel.selectedFiles

    var showLowSpaceDialog by remember { mutableStateOf(false) }

    // Deletion State
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    val deletedCount = browserViewModel.deletedCount

    // Logic States
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current

    // Load badge icon
    var targetAppIcon by remember { mutableStateOf<android.graphics.drawable.Drawable?>(null) }

    LaunchedEffect(targetAppPackageName) {
        if (targetAppPackageName != null) {
            withContext(Dispatchers.IO) {
                try {
                    if (targetAppPackageName.contains("/")) {
                        val split = targetAppPackageName.split("/")
                        val componentName = android.content.ComponentName(split[0], split[1])
                        targetAppIcon = context.packageManager.getActivityIcon(componentName)
                    } else {
                         targetAppIcon = context.packageManager.getApplicationIcon(targetAppPackageName)
                    }
                } catch (e: Exception) {
                    try {
                        val packageName = targetAppPackageName.substringBefore("/")
                        targetAppIcon = context.packageManager.getApplicationIcon(packageName)
                    } catch (e2: Exception) {
                         targetAppIcon = null
                    }
                }
            }
        } else {
            targetAppIcon = null
        }
    }

    val coroutineScope = rememberCoroutineScope()

    suspend fun removeMissingFromSelection() {
        val removedCount = browserViewModel.removeMissingFromSelection()
        if (removedCount > 0) {
            Toast.makeText(context, context.getString(R.string.toast_selection_updated, removedCount), Toast.LENGTH_SHORT).show()
        }
    }

    fun refreshFiles() {
        browserViewModel.load(currentPath, allowedExtensions)
        coroutineScope.launch { removeMissingFromSelection() }
    }

    // Other apps can add or remove files while this one is in the background.
    // The first start is skipped because the folder is loaded below anyway.
    var wasStopped by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { wasStopped = true }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (wasStopped) {
            wasStopped = false
            refreshFiles()
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(deletedCount) {
        if (deletedCount != null) {
            // Android drops a toast from the background, so the result waits for the user.
            // It can do so before onStop, when the lifecycle is still STARTED.
            lifecycle.withResumed {
                Toast.makeText(context, context.getString(R.string.toast_deleted, deletedCount), Toast.LENGTH_SHORT).show()
                browserViewModel.onDeletionReported()
            }
        }
    }

    fun onDeleteConfirmed() {
        showDeleteConfirmDialog = false
        browserViewModel.deleteSelection()
    }

    // Dialogs (Moved from derivedStateOf)
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = { Text(stringResource(R.string.delete_dialog_message, selectedFiles.size)) },
            confirmButton = {
                TextButton(onClick = { onDeleteConfirmed() }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
        
    if (browserViewModel.isDeleting) {
            AlertDialog(
            onDismissRequest = { }, // Prevent dismiss
            title = { Text(stringResource(R.string.deleting_title)) },
            text = { 
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.deleting_message))
                }
            },
            confirmButton = {}
        )
    }

    // Load files (with cached sizes applied for folders); the ViewModel also
    // resolves missing folder details (sizes, child counts) asynchronously.
    LaunchedEffect(currentPath, allowedExtensions) {
        browserViewModel.load(currentPath, allowedExtensions)
    }


    // Filter and Sort Logic (pure functions, see data/FileListOps.kt)
    val sortedFiles = remember(rawFiles, searchQuery, sortOption, isSortAscending, sortFoldersFirst) {
        sortFiles(
            files = filterBySearch(rawFiles, searchQuery),
            option = sortOption,
            ascending = isSortAscending,
            foldersFirst = sortFoldersFirst
        )
    }

    // Folder sizes that arrive during a drag selection must not move the files: the range
    // would then include files that the finger did not touch. The new order waits for the
    // end of the drag.
    var activeDragController by remember { mutableStateOf<DragSelectController?>(null) }
    val isDragging = activeDragController?.isSelecting == true
    val lastDisplayed = remember { arrayOf(emptyList<FileModel>()) }
    val displayedFiles = remember(sortedFiles, isDragging) {
        if (isDragging) keepOrder(sortedFiles, shown = lastDisplayed[0]) else sortedFiles
    }
    SideEffect { lastDisplayed[0] = displayedFiles }

    // The files that react to touch. Gesture handlers live longer than one list, so
    // they must read the current list through this state. It is empty while another
    // folder or filter loads: the old rows stay on screen until then, but must not react.
    val interactiveFiles by rememberUpdatedState(
        if (browserViewModel.loadedRequest == (currentPath to allowedExtensions)) displayedFiles else emptyList()
    )

    // Handle Back Press
    val isAtRoot = File(currentPath).absolutePath == File(repository.getDefaultPath()).absolutePath
    BackHandler(enabled = !isAtRoot || isSearchActive) {
        if (isSearchActive) {
            isSearchActive = false
            searchQuery = ""
        } else {
            val parent = File(currentPath).parent
            if (parent != null) {
                if (!keepSelection) selectedFiles.clear()
                onPathChange(parent)
            }
        }
    }

    fun handleFileClick(file: FileModel) {
        if (file.isDirectory) {
            if (!keepSelection) selectedFiles.clear()
            // Clear search on navigation
            isSearchActive = false
            searchQuery = ""
            onPathChange(file.path)
        } else {
            val index = selectedFiles.indexOfFirst { it.path == file.path }
            if (index != -1) {
                selectedFiles.removeAt(index)
                // Safety: Ensure no other copies exist
                selectedFiles.removeAll { it.path == file.path }
            } else {
                // Ensure not already added (redundant but safe)
                if (selectedFiles.none { it.path == file.path }) {
                    selectedFiles.add(file)
                }
            }
        }
    }

    var shareJob by remember { mutableStateOf<Job?>(null) }

    fun shareSelection(checkSpace: Boolean) {
        if (shareJob?.isActive == true) return
        shareJob = coroutineScope.launch {
            // The target app could not open files that are gone
            removeMissingFromSelection()
            if (selectedFiles.isEmpty()) return@launch

            // Check the volume currently being browsed, not a hardcoded one
            if (checkSpace && StorageUtils.getAvailableStorage(currentPath) < selectedFiles.sumOf { it.size }) {
                showLowSpaceDialog = true
            } else {
                FileSharer.shareFiles(context, selectedFiles, targetAppPackageName)
            }
        }
    }

    fun openFile(fileModel: FileModel) {
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                fileModel.file
            )
            
            val mimeType = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileModel.extension.lowercase()) ?: "*/*"

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.error_cannot_open_file, e.message), Toast.LENGTH_SHORT).show()
        }
    }

    val selectedPaths by remember { derivedStateOf { selectedFiles.map { it.path }.toSet() } }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    // Auto-scroll to top when sort options change
    LaunchedEffect(sortOption, isSortAscending, sortFoldersFirst) {
        if (isGridView) {
            gridState.scrollToItem(0)
        } else {
            listState.scrollToItem(0)
        }
    }

    // Reset scroll to the top when entering a different folder. The lazy list
    // states survive folder changes within this composition; without this reset,
    // a large folder can open scrolled to the previous position (e.g. 10-15th
    // item) because the old first-visible key no longer exists.
    LaunchedEffect(currentPath) {
        listState.scrollToItem(0)
        gridState.scrollToItem(0)
    }

    // Folder sizes that arrive later can reorder the list. A lazy list follows its first
    // visible item then, which hides the new first items above the screen. A list that the
    // user has scrolled keeps that behavior. This must run before the new order is measured,
    // so it cannot be a LaunchedEffect.
    // A drag keeps the order, and a request would stop its automatic scrolling.
    DisposableEffect(rawFiles, isDragging) {
        if (isDragging) return@DisposableEffect onDispose { }
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            listState.requestScrollToItem(0)
        }
        if (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) {
            gridState.requestScrollToItem(0)
        }
        onDispose { }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background, // Match app background
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    if (isSearchActive) {
                        val focusRequester = remember { FocusRequester() }
                        val keyboardController = LocalSoftwareKeyboardController.current

                        LaunchedEffect(Unit) {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }
                        
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_placeholder)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                        )
                    } else {
                        val file = File(currentPath)
                        val titleText = if (file.absolutePath == File(repository.getDefaultPath()).absolutePath || file.name == "0") stringResource(R.string.title_internal_storage) else file.name
                        Text(
                            text = titleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (isSearchActive) {
                        IconButton(onClick = { 
                            isSearchActive = false 
                            searchQuery = ""
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.cd_close_search))
                        }
                    } else if (File(currentPath).absolutePath != File(repository.getDefaultPath()).absolutePath) {
                        TooltipIconButton(onClick = {
                            val parent = File(currentPath).parent
                            if (parent != null) {
                                if (!keepSelection) selectedFiles.clear()
                                onPathChange(parent)
                            }
                        }, tooltip = stringResource(R.string.tooltip_go_back)) {
                            Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                        }
                    }
                },
                actions = {
                    if (isSearchActive && searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_clear))
                        }
                    } else {
                        // Delete Button (Only when selection active)
                        if (selectedFiles.isNotEmpty()) {
                            TooltipIconButton(
                                onClick = { showDeleteConfirmDialog = true }, 
                                tooltip = stringResource(R.string.tooltip_delete)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.delete_24),
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = Color.Red
                                )
                            }
                        }
                        
                        TooltipIconButton(onClick = onSettingsClick, tooltip = "Settings") {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.cd_settings))
                        }
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // View Toggle
                    TooltipIconButton(onClick = { onViewModeChange(!isGridView) }, tooltip = stringResource(if (isGridView) R.string.tooltip_list_view else R.string.tooltip_grid_view), position = TooltipPosition.Above) {
                        Icon(if (isGridView) Icons.Default.List else Icons.Default.GridView, contentDescription = stringResource(R.string.cd_toggle_view))
                    }

                    // Refresh
                    TooltipIconButton(onClick = { refreshFiles() }, tooltip = stringResource(R.string.tooltip_refresh), position = TooltipPosition.Above) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                    }

                    // Select All
                    TooltipIconButton(onClick = { 
                        if (interactiveFiles.isNotEmpty()) {
                             val filesToConsider = interactiveFiles.filter { !it.isDirectory }
                             
                             // Optimization: Use a Set for fast lookup of selected paths
                             val selectedPathsSet = selectedFiles.map { it.path }.toHashSet()
                             
                             // Check if all displayed files are already selected
                             val allSelected = filesToConsider.all { it.path in selectedPathsSet }
                             
                             if (allSelected) {
                                  // Deselect All: efficient remove
                                  val pathsToRemove = filesToConsider.map { it.path }.toHashSet()
                                  selectedFiles.removeAll { it.path in pathsToRemove }
                             } else {
                                  // Select All: efficient add
                                  // Find files that are NOT yet selected
                                  val filesToAdd = filesToConsider.filter { it.path !in selectedPathsSet }
                                  selectedFiles.addAll(filesToAdd)
                             }
                        }
                    }, tooltip = stringResource(R.string.tooltip_select_all), position = TooltipPosition.Above) {
                        Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.cd_select_all))
                    }

                    // Sort
                    Box {
                        TooltipIconButton(onClick = { showSortMenu = true }, tooltip = stringResource(R.string.tooltip_sort), position = TooltipPosition.Above) {
                            Icon(Icons.Default.Sort, contentDescription = stringResource(R.string.cd_sort))
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sort_folders_first)) },
                                onClick = {
                                    onSortChange(sortOption, isSortAscending, !sortFoldersFirst)
                                    showSortMenu = false
                                },
                                trailingIcon = {
                                    if (sortFoldersFirst) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                    }
                                }
                            )
                            androidx.compose.material3.Divider()
                            
                            SortOption.values().forEach { option ->
                                DropdownMenuItem(
                                    text = { 
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(option.name.lowercase().replaceFirstChar { it.uppercase() })
                                            if (sortOption == option) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(
                                                    // In many apps: Arrow UP = Ascending (A->Z, 0->9). Arrow DOWN = Descending.
                                                    // Let's use ArrowUpward for Ascending.
                                                    imageVector = if (isSortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    },
                                    onClick = { 
                                        if (sortOption == option) {
                                            onSortChange(sortOption, !isSortAscending, sortFoldersFirst)
                                        } else {
                                            onSortChange(option, true, sortFoldersFirst)
                                        }
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Search
                    TooltipIconButton(onClick = { isSearchActive = true }, tooltip = stringResource(R.string.tooltip_search), position = TooltipPosition.Above) {
                        Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_search))
                    }
                }
            }
        },
        floatingActionButton = {
            if (selectedFiles.isNotEmpty()) {
                androidx.compose.material3.ExtendedFloatingActionButton(
                    onClick = { shareSelection(checkSpace = checkLowStorage) },
                    icon = { Icon(Icons.Default.Share, contentDescription = stringResource(R.string.cd_share)) },
                    text = { 
                         Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.fab_share_count, selectedFiles.size))
                            if (targetAppIcon != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Image(
                                    painter = rememberDrawablePainter(drawable = targetAppIcon),
                                    contentDescription = stringResource(R.string.cd_target_app),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier
            .padding(paddingValues)
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)) { // Enforce background
            
            if (displayedFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            isSearchActive -> stringResource(R.string.empty_no_results)
                            isLoading -> stringResource(R.string.empty_loading)
                            else -> stringResource(R.string.empty_no_files)
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                // Drag Selection Logic — state machine lives in DragSelectController
                val hapticFeedback = LocalHapticFeedback.current
                val density = LocalDensity.current
                val gridPadding = 8.dp
                val touchSlop = androidx.compose.ui.platform.LocalViewConfiguration.current.touchSlop

                val dragSelectController = remember {
                    DragSelectController(
                        displayedFilesProvider = { interactiveFiles },
                        selectedFiles = selectedFiles,
                        touchSlop = touchSlop,
                        onQuickOpen = { file -> openFile(file) }
                    )
                }
                DisposableEffect(dragSelectController) {
                    activeDragController = dragSelectController
                    onDispose { activeDragController = null }
                }

                fun fileAtOffset(offset: Offset): FileModel? {
                    val index = if (isGridView) {
                        gridItemIndexAtOffset(
                            gridState.layoutInfo, offset.x, offset.y,
                            leftPadding = with(density) { gridPadding.toPx() }
                        )
                    } else {
                        listItemIndexAtOffset(listState.layoutInfo, offset.y)
                    }
                    return index?.let { interactiveFiles.getOrNull(it) }
                }

                // Auto Scroll Logic
                LaunchedEffect(dragSelectController.isSelecting, dragSelectController.lastDragPosition) {
                    while (true) {
                        val viewportHeight = if (isGridView) gridState.layoutInfo.viewportSize.height else listState.layoutInfo.viewportSize.height
                        val step = dragSelectController.autoScrollStep(
                            viewportHeight = viewportHeight.toFloat(),
                            edgeZone = with(density) { 60.dp.toPx() }
                        )
                        if (step == 0f) break
                        if (isGridView) gridState.scrollBy(step) else listState.scrollBy(step)
                        // Update selection during scroll
                        dragSelectController.lastDragPosition?.let { dragSelectController.onDrag(it, fileAtOffset(it)) }
                        kotlinx.coroutines.delay(16)
                    }
                }

                // Update Selection Effect
                LaunchedEffect(dragSelectController.startPath, dragSelectController.currentPath) {
                    dragSelectController.applySelection()
                }

                var lastDragEndTime by remember { androidx.compose.runtime.mutableLongStateOf(0L) } // Debounce for click after drag
                var pressedPath by remember { mutableStateOf<String?>(null) }
                // The file under the finger when it touched the screen. The list can change
                // while it is down, and then the gesture must not act on another file.
                var touchedPath by remember { mutableStateOf<String?>(null) }

                fun handleFileClickWithDebounce(file: FileModel) {
                     // If a drag/long-press is active OR just finished, ignore this click
                     // Lowered debounce to 50ms to ensure manual taps are registered
                     if (interactiveFiles.isNotEmpty() && !dragSelectController.isSelecting && System.currentTimeMillis() - lastDragEndTime > 50) {
                         handleFileClick(file)
                     }
                }

                Box(
                    modifier = Modifier.fillMaxSize()
                        .pointerInput(isGridView) {
                            awaitEachGesture {
                                touchedPath = fileAtOffset(awaitFirstDown(requireUnconsumed = false).position)?.path
                            }
                        }
                        .pointerInput(isGridView) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val file = fileAtOffset(offset)
                                    if (file != null) {
                                        pressedPath = file.path
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            pressedPath = null
                                        }
                                    }
                                },
                                onTap = { offset ->
                                    val file = fileAtOffset(offset)
                                    if (file != null && file.path == touchedPath) {
                                        handleFileClickWithDebounce(file)
                                    }
                                }
                            )
                        }
                        .pointerInput(isGridView, quickOpen) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { offset ->
                                    val file = fileAtOffset(offset)
                                    if (file != null && file.path == touchedPath) {
                                        if (!file.isDirectory) {
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        dragSelectController.onDragStart(file, offset)
                                    }
                                },
                                onDragEnd = {
                                    lastDragEndTime = System.currentTimeMillis()
                                    dragSelectController.onDragEnd(quickOpenEnabled = quickOpen)
                                },
                                onDragCancel = {
                                    lastDragEndTime = System.currentTimeMillis()
                                    dragSelectController.onDragCancel()
                                },
                                onDrag = { change, _ ->
                                    dragSelectController.onDrag(change.position, fileAtOffset(change.position))
                                }
                            )
                        }
                ) {
                    if (isGridView) {
                        LazyVerticalGrid(
                            state = gridState,
                            userScrollEnabled = !dragSelectController.isSelecting, // Prevent scroll interference during drag
                            columns = GridCells.Adaptive(minSize = 100.dp),
                            contentPadding = PaddingValues(gridPadding),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                count = displayedFiles.size,
                                key = { index -> displayedFiles[index].path }
                            ) { index ->
                                val file = displayedFiles[index]
                                val isSelected = file.path in selectedPaths
                                FileGridItem(
                                    file = file.copy(isSelected = isSelected),
                                    showThumbnail = showThumbnails,
                                    isPressed = (file.path == pressedPath),
                                    onClick = { handleFileClickWithDebounce(file) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            userScrollEnabled = !dragSelectController.isSelecting, // Prevent scroll interference during drag
                            contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp, start = 8.dp, end = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                             items(
                                count = displayedFiles.size,
                                key = { index -> displayedFiles[index].path }
                             ) { index ->
                                val file = displayedFiles[index]
                                val isSelected = file.path in selectedPaths
                                FileListItem(
                                    file = file.copy(isSelected = isSelected),
                                    showThumbnail = showThumbnails,
                                    isPressed = (file.path == pressedPath),
                                    onClick = { handleFileClickWithDebounce(file) }
                                )
                            }
                        }
                    }
                }

                // Fast Scroll Implementation (pure math in ui/components/ScrollMath.kt)
                val scrollStateValues = remember(isGridView, listState, gridState, displayedFiles) {
                    derivedStateOf {
                        if (isGridView) computeGridScrollProgress(gridState.layoutInfo)
                        else computeListScrollProgress(listState.layoutInfo)
                    }
                }

                FastScrollbar(
                    listSize = displayedFiles.size,
                    scrollState = scrollStateValues,
                    modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
                    getLabelForIndex = { index -> 
                        displayedFiles.getOrNull(index)?.name?.firstOrNull()?.uppercaseChar() ?: '#' 
                    },
                    onScrollTo = { progress ->
                         coroutineScope.launch {
                            val totalItems = if (isGridView) {
                                gridState.layoutInfo.totalItemsCount
                            } else {
                                listState.layoutInfo.totalItemsCount
                            }

                            val itemSize = if (isGridView) {
                                gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
                            } else {
                                listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
                            }
                            
                            if (itemSize > 0) {
                                val totalPixels = totalItems * itemSize.toFloat()
                                val targetPixels = progress * totalPixels
                                val targetIndex = (targetPixels / itemSize).toInt().coerceIn(0, totalItems - 1)
                                val offset = (targetPixels % itemSize).toInt()
                                
                                if (isGridView) {
                                    gridState.scrollToItem(targetIndex, -offset)
                                } else {
                                    listState.scrollToItem(targetIndex, -offset)
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    if (showLowSpaceDialog) {
        AlertDialog(
            onDismissRequest = { showLowSpaceDialog = false },
            title = { Text(stringResource(R.string.low_space_title)) },
            text = { Text(stringResource(R.string.low_space_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLowSpaceDialog = false
                        shareSelection(checkSpace = false)
                    }
                ) {
                    Text(stringResource(R.string.action_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLowSpaceDialog = false }) {
                    Text(stringResource(R.string.action_no))
                }
            }
        )
    }

    if (targetAppPackageName == null) {
        AlertDialog(
            onDismissRequest = { }, 
            title = { Text(stringResource(R.string.setup_required_title)) },
            text = { Text(stringResource(R.string.setup_required_message)) },
            confirmButton = {
                TextButton(
                    onClick = { onSettingsClick() }
                ) {
                    Text(stringResource(R.string.action_select_app))
                }
            },
            properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        )
    }
}
