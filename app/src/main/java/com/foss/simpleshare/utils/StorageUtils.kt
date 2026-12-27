package com.foss.simpleshare.utils

import android.os.StatFs
import java.io.File
import java.text.DecimalFormat
import kotlin.math.log10
import kotlin.math.pow

object StorageUtils {

    /**
     * Free space on the volume containing [path].
     * Callers pass the directory they actually operate on so multi-storage
     * devices report the right volume. StatFs throws for a missing path, so a folder
     * that was removed is measured through its nearest existing parent.
     */
    fun getAvailableStorage(path: String): Long {
        val existing = generateSequence(File(path)) { it.parentFile }.first { it.exists() }
        return StatFs(existing.path).availableBytes
    }

    fun formatSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
        return DecimalFormat("#,##0.#").format(size / 1024.0.pow(digitGroups.toDouble())) + " " + units[digitGroups]
    }
}
