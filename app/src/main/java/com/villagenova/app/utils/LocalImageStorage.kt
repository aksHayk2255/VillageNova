package com.villagenova.app.utils

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Copies picked gallery images into app-private storage so local file paths remain readable
 * across app restarts without requiring broad storage permissions.
 */
object LocalImageStorage {

    suspend fun persistPickedImages(context: Context, uris: List<Uri>): List<String> =
        withContext(Dispatchers.IO) {
            val dir = File(context.applicationContext.filesDir, "product_images").apply {
                if (!exists()) mkdirs()
            }
            uris.mapNotNull { uri ->
                runCatching {
                    val file = File(dir, "prod_${UUID.randomUUID()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (file.exists() && file.length() > 0L) file.absolutePath else null
                }.getOrNull()
            }
        }
}
