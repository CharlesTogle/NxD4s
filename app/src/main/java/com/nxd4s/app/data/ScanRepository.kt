package com.nxd4s.app.data

import com.nxd4s.app.scan.ScanOutput
import com.nxd4s.app.scan.Stage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Saved scans: metadata rows in SQLite, stage images as files, kept in step. */
class ScanRepository(private val dao: ScanDao, private val files: ScanFileStore) {

    val scans = dao.observeAll()

    /** Saves images first, then the row; if the row fails, the images are removed again. */
    suspend fun save(output: ScanOutput, source: String, photoWidth: Int, photoHeight: Int): Long =
        withContext(Dispatchers.IO) {
            val directory = files.write(output.images)
            try {
                dao.insert(
                    ScanEntity(
                        createdAt = System.currentTimeMillis(),
                        source = source,
                        directory = directory,
                        photoWidth = photoWidth,
                        photoHeight = photoHeight,
                        imageSize = output.images.getValue(Stage.ORIGINAL).width,
                        lesionPixels = output.lesionPixels,
                        lesionFraction = output.lesionFraction,
                        rDiffRaw = output.rDiffRaw,
                        rDiff = output.rDiff,
                    ),
                )
            } catch (e: Exception) {
                files.delete(directory)
                throw e
            }
        }

    suspend fun load(id: Long): ScanOutput? = withContext(Dispatchers.IO) {
        val scan = dao.get(id) ?: return@withContext null
        ScanOutput(files.read(scan.directory), scan.lesionFraction, scan.lesionPixels, scan.rDiffRaw, scan.rDiff)
    }

    /** Removes the row first so the list never shows a scan whose images are gone. */
    suspend fun delete(scan: ScanEntity) = withContext(Dispatchers.IO) {
        dao.delete(scan)
        files.delete(scan.directory)
    }

    fun thumbnail(scan: ScanEntity): File = files.file(scan.directory, Stage.OVERLAY)
}
