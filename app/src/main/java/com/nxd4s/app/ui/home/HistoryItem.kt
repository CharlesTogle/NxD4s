package com.nxd4s.app.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxd4s.app.R
import com.nxd4s.app.data.ScanEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** One saved scan: outline thumbnail, date, coverage; tap to open, delete after confirming. */
@Composable
fun HistoryItem(scan: ScanEntity, thumbnail: File, onOpen: () -> Unit, onDelete: () -> Unit) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val date = remember(scan.createdAt) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(scan.createdAt))
    }
    ListItem(
        modifier = Modifier.clickable(onClick = onOpen),
        leadingContent = { Thumbnail(thumbnail) },
        headlineContent = { Text(date) },
        supportingContent = {
            Text(stringResource(R.string.history_item_summary, scan.lesionFraction * 100, sourceLabel(scan.source)))
        },
        trailingContent = {
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete_scan, date))
            }
        },
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body, date)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun sourceLabel(source: String): String = stringResource(
    if (source == SOURCE_CAMERA) R.string.source_camera else R.string.source_gallery,
)

@Composable
private fun Thumbnail(file: File) {
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    val modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.small)
    image?.let {
        // Decorative: the row's text already describes the scan.
        Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } ?: Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}

const val SOURCE_CAMERA = "camera"
const val SOURCE_GALLERY = "gallery"
