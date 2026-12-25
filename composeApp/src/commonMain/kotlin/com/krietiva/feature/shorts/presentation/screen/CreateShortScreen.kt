package com.krietiva.feature.shorts.presentation.screen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape


import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.koin.koinScreenModel
import com.krietiva.feature.shorts.presentation.viewmodel.CreateShortViewModel
import io.github.vinceglb.filekit.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.core.PickerMode
import io.github.vinceglb.filekit.core.PickerType
import kotlinx.coroutines.launch

class CreateShortScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<CreateShortViewModel>()
        val state by viewModel.state.collectAsState()
        val currencyProvider = org.koin.compose.koinInject<com.krietiva.com.core.location.UserCurrencyProvider>()
        val exchangeRate by currencyProvider.exchangeRate.collectAsState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            currencyProvider.start()
        }

        LaunchedEffect(state.success) {
            if (state.success) navigator.pop()
        }

        val launcher = rememberFilePickerLauncher(
            type = PickerType.Video
        ) { file ->
            file?.let {
                viewModel.setVideo(it)
            }
        }

        val imageLauncher = rememberFilePickerLauncher(
            type = PickerType.Image,
            mode = PickerMode.Multiple(maxItems = 10)
        ) { files ->
            if (!files.isNullOrEmpty()) {
                viewModel.addImages(files)
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Upload Short", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_close), contentDescription = "Close")
                        }
                    },
                    actions = {
                        TextButton(onClick = { viewModel.post() }, enabled = !state.isPosting) {
                            Text("Post", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedTextField(
                    value = state.caption,
                    onValueChange = { viewModel.updateCaption(it) },
                    placeholder = { Text("Write a caption...") },
                    modifier = Modifier.fillMaxWidth().height(100.dp),
                    visualTransformation = com.krietiva.com.core.ui.components.HashtagVisualTransformation(MaterialTheme.colorScheme.primary)
                )

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { launcher.launch() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Select Video")
                    }
                    OutlinedButton(
                        onClick = { imageLauncher.launch() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Select Image(s)")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Video max 500 MB (8 MB chunks) • Images: up to 10 photos (max 5 MB each)",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (state.imageFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "${state.imageFiles.size} image(s) selected",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (state.videoFile != null) {
                    val filePath = com.krietiva.com.core.util.FileStreamer.getFilePathOrUri(state.videoFile!!)
                    val fileSizeMB = com.krietiva.com.core.util.FileStreamer.getFileSize(filePath) / 1024 / 1024
                    val sizeColor = if (fileSizeMB > 500) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                    Text(
                        "Video selected ($fileSizeMB MB)",
                        fontWeight = FontWeight.Bold,
                        color = sizeColor
                    )
                    if (fileSizeMB > 500) {
                        Text(
                            "File exceeds 500 MB limit. Please choose a smaller video.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Lock content section
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lock this content", fontWeight = FontWeight.Bold)
                                Text(
                                    "Viewers must pay or subscribe to unlock",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.isLocked,
                                onCheckedChange = { viewModel.toggleLock(it) }
                            )
                        }

                        if (state.isLocked) {
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            OutlinedTextField(
                                value = state.unlockPriceLocal,
                                onValueChange = {
                                    // Pass sellRate (1 Kr -> localCurrency), NOT baseRate (1 USD -> localCurrency)
                                    viewModel.updateUnlockPrice(it, exchangeRate?.sellRate ?: currencyProvider.krToFiat(1.0))
                                },
                                label = { Text("Unlock Price (${currencyProvider.currencyCode})") },
                                placeholder = { Text("Enter amount") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                )
                            )

                            // Show Kr conversion
                            if (state.unlockPriceKr != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "≈ ${com.krietiva.com.core.util.KrCurrencyFormatter.formatKr(state.unlockPriceKr!!)}",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (state.isPosting) {
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (state.uploadStatusText.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            state.uploadStatusText,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 16.dp))
                }
            }
        }
    }
}
