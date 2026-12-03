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

    fun read(directory: String): Map<Stage, Bitmap> = Stage.entries.associateWith { stage ->
        BitmapFactory.decodeFile(file(directory, stage).path) ?: throw IOException("Missing ${stage.fileName}")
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
