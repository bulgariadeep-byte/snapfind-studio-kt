package com.snapfind.studio

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.snapfind.studio.data.MediaStoreScanner
import com.snapfind.studio.data.TagStore
import com.snapfind.studio.model.GalleryFilter
import com.snapfind.studio.model.GalleryUiState
import com.snapfind.studio.model.MediaAsset
import com.snapfind.studio.ui.GalleryViewModel
import com.snapfind.studio.ui.theme.SnapFindStudioTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: GalleryViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scanner = MediaStoreScanner(this)
        val tagStore = TagStore(this)
        viewModel = GalleryViewModel(scanner, tagStore, lifecycleScope)

        setContent {
            SnapFindStudioTheme {
                val context = LocalContext.current
                val permission = requiredMediaPermission()

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.setPermissionGranted(granted)
                }

                LaunchedEffect(Unit) {
                    val alreadyGranted = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                    if (alreadyGranted) {
                        viewModel.setPermissionGranted(true)
                    } else {
                        permissionLauncher.launch(permission)
                    }
                }

                val state by viewModel.uiState.collectAsState()
                var selectedAsset by remember { mutableStateOf<MediaAsset?>(null) }
                var tagTargetAsset by remember { mutableStateOf<MediaAsset?>(null) }

                SnapFindScreen(
                    state = state,
                    onQueryChange = viewModel::onQueryChanged,
                    onFilterSelect = viewModel::onFilterSelected,
                    onRefresh = {
                        if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                            viewModel.refreshGallery()
                        } else {
                            permissionLauncher.launch(permission)
                        }
                    },
                    onAssetClick = { asset -> selectedAsset = asset }
                )

                selectedAsset?.let { asset ->
                    val currentTag = state.tags[asset.id].orEmpty()
                    AssetActionDialog(
                        asset = asset,
                        currentTag = currentTag,
                        onDismiss = { selectedAsset = null },
                        onOpen = { openImageUri(context, asset.contentUri) },
                        onShare = { shareImageUri(context, asset.contentUri) },
                        onCopyPath = {
                            val label = if (asset.relativePath.isBlank()) asset.displayName
                            else "${asset.relativePath}${asset.displayName}"
                            copyToClipboard(context, label)
                        },
                        onEditTag = {
                            selectedAsset = null
                            tagTargetAsset = asset
                        }
                    )
                }

                tagTargetAsset?.let { asset ->
                    TagEditorDialog(
                        asset = asset,
                        initialTag = state.tags[asset.id].orEmpty(),
                        onDismiss = { tagTargetAsset = null },
                        onSave = { newTag ->
                            viewModel.saveTag(asset.id, newTag)
                            tagTargetAsset = null
                            Toast.makeText(context, "تم حفظ الوسم", Toast.LENGTH_SHORT).show()
                        },
                        onClear = {
                            viewModel.clearTag(asset.id)
                            tagTargetAsset = null
                            Toast.makeText(context, "تم حذف الوسم", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    private fun requiredMediaPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnapFindScreen(
    state: GalleryUiState,
    onQueryChange: (String) -> Unit,
    onFilterSelect: (GalleryFilter) -> Unit,
    onRefresh: () -> Unit,
    onAssetClick: (MediaAsset) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top Brand Header with Custom Vector Logo
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "SnapFind Studio Logo",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0B1933)),
                        contentScale = ContentScale.Crop
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SnapFind Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Kotlin + Compose • مفهرس: ${state.totalIndexed} صورة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "إعادة الفهرسة",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                placeholder = {
                    Text(
                        text = "ابحث بكلمة، مجلد، أبعاد، أو وسم...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "مسح البحث"
                            )
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(GalleryFilter.entries) { filter ->
                    val selected = filter == state.activeFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterSelect(filter) },
                        label = { Text(filter.labelAr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0E3A5E),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            if (state.isScanning) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Spacer(modifier = Modifier.height(6.dp))

            val statusLine = state.errorMessage
                ?: "النتائج: ${state.results.size} من ${state.totalIndexed} • ${state.activeFilter.labelAr}"
            Text(
                text = statusLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.errorMessage != null) Color(0xFFF87171) else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (state.results.isEmpty() && !state.isScanning) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لا توجد صور مطابقة لمعايير البحث الحالية.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.results, key = { it.id }) { asset ->
                        MediaResultCard(
                            asset = asset,
                            tag = state.tags[asset.id].orEmpty(),
                            onClick = { onAssetClick(asset) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaResultCard(
    asset: MediaAsset,
    tag: String,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = asset.id) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(asset.contentUri, Size(240, 240), null)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Thumbnails.getThumbnail(
                        context.contentResolver,
                        asset.id,
                        MediaStore.Images.Thumbnails.MINI_KIND,
                        null
                    )
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    val dateFormatted = remember(asset.dateModifiedSec) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format(Date(asset.dateModifiedSec * 1000L))
    }

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF09101F)),
                contentAlignment = Alignment.Center
            ) {
                val bm = thumb
                if (bm != null) {
                    Image(
                        bitmap = bm.asImageBitmap(),
                        contentDescription = asset.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.displayName.ifBlank { "صورة بدون اسم" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val dimsPart = if (asset.dimensionsLabel.isNotEmpty()) " • ${asset.dimensionsLabel}" else ""
                Text(
                    text = "${asset.bucketName} • ${asset.formattedSize}$dimsPart • $dateFormatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (tag.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Label,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "اضغط لفتح / مشاركة / إضافة وسم",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}

@Composable
private fun AssetActionDialog(
    asset: MediaAsset,
    currentTag: String,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onCopyPath: () -> Unit,
    onEditTag: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = asset.displayName.ifBlank { "تفاصيل الصورة" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { onOpen(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("فتح الصورة")
                }
                TextButton(onClick = { onShare(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("مشاركة الصورة")
                }
                TextButton(onClick = { onCopyPath(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("نسخ المسار أو الاسم")
                }
                TextButton(onClick = onEditTag, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Label, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (currentTag.isBlank()) "إضافة وسم ذكي" else "تعديل الوسم ($currentTag)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun TagEditorDialog(
    asset: MediaAsset,
    initialTag: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit
) {
    var draft by remember(asset.id, initialTag) { mutableStateOf(initialTag) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("وسم الصورة") },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                placeholder = { Text("مثال: فاتورة، عقد، مشروع...") }
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) { Text("حفظ") }
        },
        dismissButton = {
            Row {
                if (initialTag.isNotBlank()) {
                    TextButton(onClick = onClear) { Text("حذف") }
                }
                TextButton(onClick = onDismiss) { Text("إلغاء") }
            }
        }
    )
}

private fun openImageUri(context: Context, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "تعذر فتح الصورة", Toast.LENGTH_SHORT).show()
    }
}

private fun shareImageUri(context: Context, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الصورة عبر"))
    } catch (_: Exception) {
        Toast.makeText(context, "تعذر مشاركة الصورة", Toast.LENGTH_SHORT).show()
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (cm != null) {
        cm.setPrimaryClip(ClipData.newPlainText("SnapFindStudio", text))
        Toast.makeText(context, "تم النسخ إلى الحافظة", Toast.LENGTH_SHORT).show()
    }
}
