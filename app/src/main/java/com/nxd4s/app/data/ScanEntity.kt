package com.nxd4s.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Metadata of one saved scan. Its stage images live as PNG files in [directory]. */
@Entity(tableName = "scans")
data class ScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** "camera" or "gallery". */
    val source: String,
    /** Folder name under files/scans/ holding this scan's stage images. */
    val directory: String,
    @ColumnInfo(name = "photo_width") val photoWidth: Int,
    @ColumnInfo(name = "photo_height") val photoHeight: Int,
    @ColumnInfo(name = "image_size") val imageSize: Int,
    @ColumnInfo(name = "lesion_pixels") val lesionPixels: Int,
    @ColumnInfo(name = "lesion_fraction") val lesionFraction: Double,
    @ColumnInfo(name = "r_diff_raw") val rDiffRaw: Double,
    @ColumnInfo(name = "r_diff") val rDiff: Double,
)
