package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Displays a rounded product thumbnail from local internal storage when available,
 * or a clean apparel icon placeholder otherwise.
 */
@Composable
fun ProductThumbnail(
    imagePath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    cornerRadius: Dp = 8.dp,
) {
    val file = remember(imagePath) {
        if (imagePath.isNotBlank()) File(imagePath).takeIf { it.exists() && it.isFile } else null
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Checkroom,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

/**
 * Copies a Photo Picker URI into app-private internal storage so the product photo
 * remains accessible across app restarts without storage permissions.
 */
suspend fun copyProductImageToInternalStorage(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val imagesDir = File(context.filesDir, "product_images").apply { mkdirs() }
            val ext = context.contentResolver.getType(uri)
                ?.substringAfter('/', "")
                ?.takeIf { it in setOf("jpeg", "jpg", "png", "webp") }
                ?.replace("jpeg", "jpg")
                ?: "jpg"
            val destFile = File(imagesDir, "${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            destFile.absolutePath
        }.getOrNull()
    }
