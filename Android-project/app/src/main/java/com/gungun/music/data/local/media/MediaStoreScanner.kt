package com.gungun.music.data.local.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.gungun.music.domain.model.SourceType
import com.gungun.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(private val context: Context) {

    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanLocalAudio(minDurationMs: Long = 10_000L): List<Track> =
        withContext(Dispatchers.IO) {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.SIZE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
            val selectionArgs = arrayOf(minDurationMs.toString())
            val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

            val discovered = ArrayList<Track>()
            val seenIds = HashSet<String>()

            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else -1

                    while (cursor.moveToNext()) {
                        val mediaId = cursor.getLong(idCol)
                        val trackId = "local_$mediaId"
                        if (!seenIds.add(trackId)) continue

                        val contentUri = ContentUris.withAppendedId(collection, mediaId)
                        val albumId = cursor.getLong(albumIdCol)
                        val artworkUri = if (albumId > 0L) {
                            ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                        } else null

                        val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Title"
                        val artist = cursor.getString(artistCol)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                        val album = cursor.getString(albumCol)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                        val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                        val mimeType = cursor.getString(mimeCol)?.takeIf { it.isNotBlank() } ?: "audio/mpeg"
                        val dateAddedSec = cursor.getLong(dateAddedCol).coerceAtLeast(0L)
                        val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val folderName = if (relPathCol >= 0) {
                            cursor.getString(relPathCol)
                                ?.trimEnd('/')
                                ?.substringAfterLast('/')
                                ?.takeIf { it.isNotBlank() }
                                ?: "Music"
                        } else {
                            "Music"
                        }

                        discovered.add(
                            Track(
                                id = trackId,
                                sourceType = SourceType.LOCAL,
                                title = title,
                                artist = artist,
                                album = album,
                                artworkUri = artworkUri,
                                durationMs = durationMs,
                                mediaUri = contentUri.toString(),
                                folderName = folderName,
                                genre = "Local",
                                mimeType = mimeType,
                                dateAddedSec = dateAddedSec,
                                sizeBytes = sizeBytes,
                                isAvailable = true
                            )
                        )
                    }
                }
            }

            discovered
        }
}
