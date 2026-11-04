package io.github.daanishsuhood.morphplayertv.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

/** A drive to browse: a USB stick or disk, or the box's own storage. */
data class Drive(val name: String, val root: File, val removable: Boolean)

/** How much of the drives MorphPlayerTV can see. */
enum class StorageAccess {
    /** Every file, so subtitle files beside videos are found too. */
    Full,

    /** Videos and music only. Android hides other files, subtitles among them. */
    MediaOnly,

    /** Nothing yet: the permission hasn't been given. */
    None,
}

object Storage {
    /** The runtime permissions that show videos and music. */
    val mediaPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun access(context: Context): StorageAccess {
        if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()) return StorageAccess.Full
        val media = mediaPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        return when {
            !media -> StorageAccess.None
            // Before Android 11 the storage permission covers every file.
            Build.VERSION.SDK_INT < 30 -> StorageAccess.Full
            else -> StorageAccess.MediaOnly
        }
    }

    /**
     * The settings screen for "All files access", or null when the box doesn't have one: many Android TV builds
     * leave it out, and then it can only be given over adb ([adbGrantCommand]).
     */
    fun allFilesAccessIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < 30) return null
        val candidates = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        )
        return candidates.firstOrNull { it.resolveActivity(context.packageManager) != null }
    }

    fun adbGrantCommand(context: Context) =
        "adb shell appops set --uid ${context.packageName} MANAGE_EXTERNAL_STORAGE allow"

    /** Mounted drives, USB ones first. */
    fun drives(context: Context): List<Drive> {
        val drives = mutableListOf<Drive>()
        val manager = context.getSystemService(StorageManager::class.java)
        for (volume in manager?.storageVolumes.orEmpty()) {
            val state = volume.state
            if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) continue
            val root = directoryOf(volume) ?: continue
            val name = volume.getDescription(context)?.takeIf { it.isNotBlank() }
                ?: if (volume.isRemovable) "USB drive" else "Internal storage"
            drives += Drive(name, root, volume.isRemovable)
        }
        // Some boxes mount USB drives without listing them as volumes: anything else under /storage counts too.
        File("/storage").listFiles()?.forEach { dir ->
            if (dir.isDirectory && dir.name !in setOf("emulated", "self") && drives.none { it.root == dir } && dir.canRead()) {
                drives += Drive("USB drive (${dir.name})", dir, removable = true)
            }
        }
        return drives.sortedByDescending { it.removable }
    }

    private fun directoryOf(volume: StorageVolume): File? {
        if (Build.VERSION.SDK_INT >= 30) return volume.directory
        // Before Android 11 the path is only reachable through a hidden method.
        return try {
            val path = StorageVolume::class.java.getMethod("getPath").invoke(volume) as? String
            path?.let(::File)
        } catch (_: ReflectiveOperationException) {
            null
        }
    }
}
