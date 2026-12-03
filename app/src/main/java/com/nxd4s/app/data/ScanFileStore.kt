package com.nxd4s.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.nxd4s.app.scan.Stage
import java.io.File
import java.io.IOException
import java.util.UUID

/** Stage images as PNG files, one folder per scan, in the app's private storage. */
class ScanFileStore(filesDir: File) {
    private val root = root(filesDir)

    /** Writes every stage image to a new folder and returns its name. */
    fun write(images: Map<Stage, Bitmap>): String {
        val name = UUID.randomUUID().toString()
        val folder = File(root, name)
        if (!folder.mkdirs()) throw IOException("Could not create scan folder")
        try {
            for ((stage, bitmap) in images) {
                File(folder, stage.fileName).outputStream().use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw IOException("PNG encode failed")
                }
            }
        } catch (e: IOException) {
            folder.deleteRecursively()
            throw e
        }
        return name
    }

    /**
     * Reads a scan's stage images. A scan saved before a stage existed has no file for it and
     * is shown without that stage; the final overlay must be there.
     */
    fun read(directory: String): Map<Stage, Bitmap> {
        val images = Stage.entries.mapNotNull { stage ->
            val file = file(directory, stage)
            if (!file.isFile) return@mapNotNull null
            stage to (BitmapFactory.decodeFile(file.path) ?: throw IOException("Unreadable ${stage.fileName}"))
        }.toMap()
        if (Stage.OVERLAY !in images) throw IOException("Missing ${Stage.OVERLAY.fileName}")
        return images
    }

    fun file(directory: String, stage: Stage): File = File(folder(directory), stage.fileName)

    fun delete(directory: String) {
        folder(directory).deleteRecursively()
    }

    /** Resolves a folder name; only the UUID names [write] creates are accepted, never "..". */
    private fun folder(directory: String): File {
        require(UUID_PATTERN.matches(directory)) { "Invalid scan folder" }
        return File(root, directory)
    }

    companion object {
        /** The folder holding every scan's folder. */
        fun root(filesDir: File) = File(filesDir, "scans")

        private val UUID_PATTERN = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    }
}
