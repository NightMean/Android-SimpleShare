package com.foss.simpleshare.feature.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.foss.simpleshare.data.AppModel
import com.foss.simpleshare.data.AppRepository
import androidx.compose.ui.res.stringResource
import com.foss.simpleshare.R
import com.foss.simpleshare.settings.FilterMode
import com.foss.simpleshare.ui.components.AppList

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    currentScreen: com.foss.simpleshare.ui.Screen, 
    permissionGranted: Boolean,
    selectedTargetApp: String?,
    onRequestPermission: () -> Unit,
    onAppSelected: (String) -> Unit,
    onFinish: () -> Unit,
    onNavigateToAppSelection: () -> Unit,
    onBackFromAppSelection: () -> Unit,
    currentFilterMode: FilterMode,
    currentCustomExtensions: String,
    onFilterModeChange: (FilterMode) -> Unit,
    onCustomExtensionsChange: (String) -> Unit
) {
    if (currentScreen == com.foss.simpleshare.ui.Screen.SETUP_APP_SELECTION) {
        // App Selection View
        val context = LocalContext.current
        val appRepository = remember { AppRepository(context) }
        var apps by remember { mutableStateOf(emptyList<AppModel>()) }
        
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var isSearchActive by rememberSaveable { mutableStateOf(false) }
        val focusRequester = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            apps = appRepository.getShareableApps()
        }
        
        Scaffold(
            topBar = {
                 androidx.compose.material3.TopAppBar(
                     title = { 
                         if (isSearchActive) {
                             // Here, because the field must exist first when a rotated screen restores the search
                             LaunchedEffect(Unit) { focusRequester.requestFocus() }
                             TextField(
                                 value = searchQuery,
                                 onValueChange = { searchQuery = it },
                                 placeholder = { Text("Search apps...") },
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
                             Text("Select Target App")
                         }
                     },
                     navigationIcon = {
                         androidx.compose.material3.IconButton(onClick = {
                             if (isSearchActive) {
                                 isSearchActive = false
                                 searchQuery = ""
                             } else {
                                 onBackFromAppSelection()
                             }
                         }) {
                             Icon(if (isSearchActive) Icons.Default.ArrowBack else Icons.Default.ArrowBack, contentDescription = "Back")
                         }
                     },
                     actions = {
                         if (!isSearchActive) {
                             androidx.compose.material3.IconButton(onClick = { isSearchActive = true }) {
                                 Icon(Icons.Default.Search, contentDescription = "Search")
                             }
                         } else {
                             androidx.compose.material3.IconButton(onClick = { searchQuery = "" }) {
                                 Icon(Icons.Default.Close, contentDescription = "Clear")
                             }
                         }
                     }
                 )
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                AppList(
                    apps = apps,
                    searchQuery = searchQuery,
                    selectedPackage = selectedTargetApp,
                    onAppSelected = { 
                        onAppSelected(it)
                        onBackFromAppSelection()
                    }
                )
            }
        }
    } else {
        // Main Setup View
        Scaffold { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(24.dp)) // Modern rounded corners
                        .background(Color(0xFF00897B)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.foss.simpleshare.R.drawable.ic_startup_logo),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.setup_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))
                
                // Step 1: Permission
                SetupItem(
                    title = stringResource(R.string.setup_step_permissions_title),
                    description = stringResource(R.string.setup_step_permissions_desc),
                    action = {
                        if (permissionGranted) {
                             Button(
                                 onClick = {}, 
                                 enabled = false,
                                 colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = androidx.compose.ui.graphics.Color(0xFF4CAF50),
                                    disabledContentColor = androidx.compose.ui.graphics.Color.White
                                 )
                             ) {
                                 Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                 Spacer(modifier = Modifier.width(8.dp))
                                 Text(stringResource(R.string.action_granted))
                             }
                        } else {
                            Button(onClick = onRequestPermission) {
                                Text(stringResource(R.string.action_grant_access))
                            }
                        }
                    }
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Keep track of current app Model to display icon
                val context = LocalContext.current
                val appRepository = remember { AppRepository(context) }
                var apps by remember { mutableStateOf(emptyList<AppModel>()) }
                LaunchedEffect(Unit) { apps = appRepository.getShareableApps() }
                
                val currentAppModel = remember(selectedTargetApp, apps) {
                    if (selectedTargetApp == null) null
                    else apps.find { "${it.packageName}/${it.activityName}" == selectedTargetApp || it.packageName == selectedTargetApp }
                }

                // Step 2: Target App
                SetupItem(
                    title = stringResource(R.string.setup_step_target_app_title),
                    description = stringResource(R.string.setup_step_target_app_desc),
                    action = {
                         if (selectedTargetApp != null) {
                             Button(onClick = onNavigateToAppSelection) {
                                 Text(stringResource(R.string.action_change_app))
                             }
                         } else {
                             Button(onClick = onNavigateToAppSelection) {
                                 Text(stringResource(R.string.action_select_app))
                             }
                         }
                    }
                )
                
                if (currentAppModel != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), 
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.current_target_label), style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.width(8.dp))
                            Image(
                                painter = com.foss.simpleshare.ui.components.rememberDrawablePainter(drawable = currentAppModel.icon),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(currentAppModel.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = currentAppModel.packageName, 
                            style = MaterialTheme.typography.labelSmall, 
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                


                Spacer(modifier = Modifier.height(24.dp))

                // Step 3: File Visibility
                Text(
                    text = stringResource(R.string.setup_step_visibility_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.setup_step_visibility_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )

                com.foss.simpleshare.ui.components.FilterModeSelector(
                    selectedMode = currentFilterMode.name,
                    customExtensions = currentCustomExtensions,
                    onModeSelected = { onFilterModeChange(FilterMode.valueOf(it)) },
                    onCustomExtensionsChanged = onCustomExtensionsChange
                )
                
                Spacer(modifier = Modifier.height(48.dp))
                
                
                Button(
                    onClick = {
                        // Validation
                        if (currentFilterMode == FilterMode.CUSTOM) {
                            val hasValidChar = currentCustomExtensions.any { it.isLetterOrDigit() }
                            if (!hasValidChar) {
                                android.widget.Toast.makeText(context, context.getString(R.string.toast_need_extension), android.widget.Toast.LENGTH_LONG).show()
                                return@Button
                            }
                        }
                        onFinish() 
                    },
                    enabled = permissionGranted && selectedTargetApp != null,
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text(stringResource(R.string.action_get_started))
                }
            }
        }
    }
}

@Composable
fun SetupItem(
    title: String,
    description: String,
    action: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description, 
                style = MaterialTheme.typography.bodyMedium, 
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        action()
    }
}
