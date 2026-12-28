package com.missionbreak56.arcadia8

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException

/** Backup storage for TVs whose document picker is a nonfunctional system stub. */
object TvBackupFiles {
    data class Backup(val name: String, val uri: Uri)
    private const val DIRECTORY = "Download/Arcadia8/"

    fun hasDocumentPicker(context: Context, action: String): Boolean {
        val intent = Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
        val activity = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            ?: return false
        return !activity.packageName.contains("frameworkpackagestubs", ignoreCase = true) &&
            !activity.name.contains("DocumentsStub", ignoreCase = true)
    }

    fun export(context: Context, name: String): Int {
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(MediaStore.Downloads.RELATIVE_PATH, DIRECTORY)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Não foi possível criar o backup.")
            try {
                val count = SaveBackup.export(context, uri)
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                if (resolver.update(uri, values, null, null) == 0) throw IOException("Não foi possível concluir o backup.")
                return count
            } catch (error: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw error
            }
        }
        val file = File(legacyDirectory(context), name)
        if (file.exists()) throw IOException("O arquivo já existe.")
        try {
            return SaveBackup.export(context, Uri.fromFile(file))
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    fun list(context: Context): List<Backup> {
        if (Build.VERSION.SDK_INT >= 29) {
            val result = mutableListOf<Backup>()
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val columns = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
            context.contentResolver.query(collection, columns, "${MediaStore.Downloads.RELATIVE_PATH} = ?",
                arrayOf(DIRECTORY), "${MediaStore.Downloads.DATE_ADDED} DESC")?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (name.endsWith(".zip", ignoreCase = true)) {
                        result.add(Backup(name, ContentUris.withAppendedId(collection, cursor.getLong(0))))
                    }
                }
            }
            // ZIPs copied over USB may not be indexed in MediaStore. Legacy storage access
            // on Android TV lets us include those files in the same internal picker.
            @Suppress("DEPRECATION")
            val shared = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Arcadia8")
            val known = result.mapTo(mutableSetOf()) { it.name }
            shared.listFiles().orEmpty()
                .filter { it.isFile && it.canRead() && it.extension.equals("zip", ignoreCase = true) && it.name !in known }
                .sortedByDescending { it.lastModified() }
                .forEach { result.add(Backup(it.name, Uri.fromFile(it))) }
            return result
        }
        return legacyDirectory(context).listFiles().orEmpty()
            .filter { it.isFile && it.extension.equals("zip", ignoreCase = true) }
            .sortedByDescending { it.lastModified() }.map { Backup(it.name, Uri.fromFile(it)) }
    }

    private fun legacyDirectory(context: Context): File {
        val root = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: throw IOException("Armazenamento indisponível.")
        return File(root, "Arcadia8").apply {
            if (!isDirectory && !mkdirs()) throw IOException("Não foi possível criar a pasta de backups.")
        }
    }
}
