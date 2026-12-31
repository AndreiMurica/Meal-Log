package com.example.mc_prototype.data.local

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

/** [PhotoStorage] that saves the copies in `filesDir/photos/`, which only this app can read. */
class FilePhotoStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) : PhotoStorage {

    override suspend fun copyToAppStorage(pickedUri: String): String = withContext(Dispatchers.IO) {
        val folder = File(context.filesDir, "photos")
        folder.mkdirs()
        val copy = File(folder, UUID.randomUUID().toString())

        try {
            val input = context.contentResolver.openInputStream(Uri.parse(pickedUri))
                ?: throw IOException("Cannot open the picked photo")
            input.use { source ->
                copy.outputStream().use { target -> source.copyTo(target) }
            }
            ensureActive() // throws if another photo was picked meanwhile, so this copy gets deleted
            Uri.fromFile(copy).toString()
        } catch (e: SecurityException) {
            copy.delete()
            throw IOException("No access to the picked photo", e)
        } catch (e: Exception) {
            copy.delete()
            throw e
        }
    }
}
