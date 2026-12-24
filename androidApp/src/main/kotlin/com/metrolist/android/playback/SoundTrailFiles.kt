package com.metrolist.android.playback

import android.content.Context
import com.metrolist.shared.playback.SoundTrail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException

/** Keeps each song's sound trail in a small private file. */
internal class SoundTrailFiles(
    context: Context,
) : SoundTrail.Store {
    private val folder = File(context.filesDir, "sound-trails")

    override suspend fun load(songId: String): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                file(songId).takeIf(File::exists)?.readBytes()
            } catch (error: IOException) {
                Timber.w(error, "Could not read a sound trail")
                null
            }
        }

    override suspend fun save(
        songId: String,
        levels: ByteArray,
    ) = withContext(Dispatchers.IO) {
        try {
            folder.mkdirs()
            file(songId).writeBytes(levels)
        } catch (error: IOException) {
            Timber.w(error, "Could not save a sound trail")
        }
    }

    // Local song IDs can contain path separators.
    private fun file(songId: String) = File(folder, songId.replace(Regex("[^A-Za-z0-9_-]"), "_"))
}
