package com.caipin.ui.edit

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DishEditScreen(
    viewModel: DishEditViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showTagDialog by remember { mutableStateOf(false) }

    val captureFile = remember { File(context.cacheDir, "camera_capture.jpg") }
    val captureUri =
        remember {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                captureFile,
            )
        }

    val pickImage =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri: Uri? ->
            uri?.let { viewModel.onPhotoPicked(it) }
        }

    val takePicture =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { ok ->
            if (ok) viewModel.onPhotoPicked(captureUri)
        }

    val requestCamera =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                takePicture.launch(captureUri)
            } else {
                scope.launch { snackbar.showSnackbar("需要相机权限才能拍照") }
            }
        }

    LaunchedEffect(state.message) {
        val m = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(m)
        viewModel.clearMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.isNew) "新建想吃" else "编辑想吃") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = { Text("名称 *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::onNotesChange,
                label = { Text("备注") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            OutlinedTextField(
                value = state.place,
                onValueChange = viewModel::onPlaceChange,
                label = { Text("餐厅 / 地点") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.allTags.forEach { tag ->
                    FilterChip(
                        selected = tag.id in state.selectedTagIds,
                        onClick = { viewModel.toggleTag(tag.id) },
                        label = { Text(tag.name) },
                    )
                }
            }

            OutlinedButton(onClick = { showTagDialog = true }) {
                Text("添加标签")
            }

            RowOfButtons(
                onPickGallery = {
                    pickImage.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onTakePhoto = {
                    when (
                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                    ) {
                        PackageManager.PERMISSION_GRANTED -> takePicture.launch(captureUri)
                        else -> requestCamera.launch(Manifest.permission.CAMERA)
                    }
                },
            )

            val previewModel: Any? =
                state.pendingPhotoUri
                    ?: state.photoRelativePath.takeIf { it.isNotEmpty() }?.let { File(context.filesDir, it) }

            if (previewModel != null) {
                AsyncImage(
                    model =
                        ImageRequest.Builder(context)
                            .data(previewModel)
                            .crossfade(true)
                            .build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text("请从相册选择或拍照添加配图", style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = { viewModel.save() },
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存")
            }

            val canShare = !viewModel.isNew || state.savedDishId != null
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching { viewModel.buildShareTokenAndPath() }
                            .onSuccess { (token, _) ->
                                val cm =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("caipin", token))
                                snackbar.showSnackbar("口令已复制")
                            }
                            .onFailure { e ->
                                snackbar.showSnackbar(e.message ?: "无法生成口令")
                            }
                    }
                },
                enabled = canShare && !state.loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("复制口令")
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching { viewModel.buildShareTokenAndPath() }
                            .onSuccess { (token, path) ->
                                val imageFile = File(context.filesDir, path)
                                val shareUri =
                                    FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        imageFile,
                                    )
                                val send =
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "image/jpeg"
                                        putExtra(Intent.EXTRA_STREAM, shareUri)
                                        putExtra(Intent.EXTRA_TEXT, token)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                context.startActivity(Intent.createChooser(send, "分享到"))
                            }
                            .onFailure { e ->
                                snackbar.showSnackbar(e.message ?: "无法分享")
                            }
                    }
                },
                enabled = canShare && !state.loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("分享到微信等")
            }
        }
    }

    if (showTagDialog) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("新标签") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("标签名") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addNewTag(text)
                        showTagDialog = false
                    },
                ) {
                    Text("添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun RowOfButtons(
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedButton(onClick = onPickGallery, modifier = Modifier.weight(1f)) {
            Text("相册")
        }
        OutlinedButton(onClick = onTakePhoto, modifier = Modifier.weight(1f)) {
            Text("拍照")
        }
    }
}
