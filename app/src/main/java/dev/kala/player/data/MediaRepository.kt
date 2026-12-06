package dev.kala.player.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import dev.kala.player.model.VideoItem
import dev.kala.player.util.MediaSniff
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class FileOpResult {
    data object Success : FileOpResult()
    data class NeedsConsent(val sender: IntentSender) : FileOpResult()
    data class Failure(val message: String) : FileOpResult()
}

class MediaRepository(private val context: Context) {

    private val resolver: ContentResolver get() = context.contentResolver

    /** MediaStore videos plus their reconstructed absolute paths (for dedupe against the filesystem scan). */
    @Suppress("Deprecation")
    private fun queryStoreInternal(): Pair<List<VideoItem>, Set<String>> {
        val useBuckets = Build.VERSION.SDK_INT >= 29
        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_MODIFIED
        ).apply {
            if (useBuckets) {
                add(MediaStore.Video.Media.BUCKET_ID)
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION") add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val collection = if (Build.VERSION.SDK_INT >= 29)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val out = ArrayList<VideoItem>(256)
        val paths = HashSet<String>(256)
        @Suppress("DEPRECATION") val rootPath = Environment.getExternalStorageDirectory()?.absolutePath ?: ""
        resolver.query(collection, projection, null, null, "${MediaStore.Video.Media.DATE_MODIFIED} DESC")?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val bucketIdCol = if (useBuckets) c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID) else -1
            val bucketNameCol = if (useBuckets) c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME) else -1
            @Suppress("DEPRECATION") val dataCol = if (!useBuckets) c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA) else -1
            val relCol = if (useBuckets) c.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH) else -1
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val name = c.getString(nameCol) ?: "video-$id"
                if (useBuckets) {
                    val rel = c.getString(relCol) ?: ""
                    paths.add((rootPath + "/" + rel + name).lowercase())
                } else if (dataCol >= 0) {
                    runCatching { c.getString(dataCol) }.getOrNull()?.let { paths.add(it.lowercase()) }
                }
                val (bucketId, bucketName) = if (useBuckets) {
                    c.getLong(bucketIdCol) to (c.getString(bucketNameCol) ?: "Other")
                } else {
                    val path = runCatching { c.getString(dataCol) }.getOrNull()
                    val parent = path?.let { File(it).parentFile }
                    ((parent?.absolutePath ?: "").hashCode().toLong()) to (parent?.name ?: "Other")
                }
                out.add(
                    VideoItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id).toString(),
                        name = name,
                        durationMs = c.getLong(durCol),
                        sizeBytes = c.getLong(sizeCol),
                        width = c.getInt(wCol),
                        height = c.getInt(hCol),
                        dateModifiedSec = c.getLong(dateCol),
                        bucketId = bucketId,
                        bucketName = bucketName
                    )
                )
            }
        }
        return out to paths
    }

    fun queryVideos(): List<VideoItem> {
        val (items, paths) = queryStoreInternal()
        val extras = scanFileSystemVideos()
            .filter { it.absolutePath.lowercase() !in paths }
            .map { fileToVideoItem(it) }
        return items + extras
    }

    private fun fileToVideoItem(f: File): VideoItem {
        val parent = f.parentFile
        return VideoItem(
            id = -((f.absolutePath.hashCode().toLong() and 0x7FFFFFFF) + 1),
            uri = Uri.fromFile(f).toString(),
            name = f.name,
            durationMs = 0,
            sizeBytes = f.length(),
            width = 0,
            height = 0,
            dateModifiedSec = f.lastModified() / 1000,
            bucketId = ((parent?.absolutePath ?: "").hashCode().toLong()),
            bucketName = parent?.name ?: "Other"
        )
    }

    /**
     * Filesystem fallback for files MediaStore never indexed (e.g. written directly by another app).
     * Finds video files by extension, and extensionless files by container magic bytes.
     * Subject to Android 11+ filtered file access: only media files are visible to us here.
     */
    fun scanFileSystemVideos(maxResults: Int = 4000): List<File> {
        @Suppress("DEPRECATION") val root = Environment.getExternalStorageDirectory() ?: return emptyList()
        val out = ArrayList<File>()
        val skipDirs = setOf("android", ".thumbnails", ".trash", "lost+found")
        fun walk(dir: File, depth: Int) {
            if (depth > 5 || out.size >= maxResults) return
            val files = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (f in files) {
                if (out.size >= maxResults) return
                if (f.isDirectory) {
                    val n = f.name.lowercase()
                    if (!n.startsWith(".") && n !in skipDirs) walk(f, depth + 1)
                } else if (f.length() > 64 * 1024) {
                    if (MediaSniff.hasVideoExtension(f.name)) {
                        out.add(f)
                    } else {
                        // No video extension (Lite-style names like "www.1TamilMV - Film (2025)"): sniff magic bytes
                        val head = ByteArray(400)
                        val read = runCatching { f.inputStream().use { it.read(head) } }.getOrDefault(-1)
                        if (read > 0 && MediaSniff.looksLikeVideoHeader(head)) out.add(f)
                    }
                }
            }
        }
        walk(root, 0)
        return out
    }

    fun loadThumbnail(item: VideoItem): Bitmap? = runCatching {
        if (item.uri.startsWith("file://")) {
            val r = MediaMetadataRetriever()
            r.setDataSource(Uri.parse(item.uri).path)
            val frame = r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            r.release()
            frame?.let { Bitmap.createScaledBitmap(it, 384, 216, true) }
        } else if (Build.VERSION.SDK_INT >= 29) {
            resolver.loadThumbnail(Uri.parse(item.uri), Size(384, 216), null)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Video.Thumbnails.getThumbnail(resolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
        }
    }.getOrNull()

    suspend fun rename(item: VideoItem, newName: String): FileOpResult = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, newName) }
            val rows = resolver.update(Uri.parse(item.uri), values, null, null)
            if (rows > 0) FileOpResult.Success else FileOpResult.Failure("Rename failed")
        }.getOrElse { e -> consentOrFailure(e, listOf(Uri.parse(item.uri)), write = true) }
    }

    suspend fun delete(item: VideoItem): FileOpResult = withContext(Dispatchers.IO) {
        runCatching {
            val rows = resolver.delete(Uri.parse(item.uri), null, null)
            if (rows > 0) FileOpResult.Success else FileOpResult.Failure("Delete failed")
        }.getOrElse { e -> consentOrFailure(e, listOf(Uri.parse(item.uri)), write = false) }
    }

    private fun consentOrFailure(e: Throwable, uris: List<Uri>, write: Boolean): FileOpResult {
        if (Build.VERSION.SDK_INT >= 30) {
            val pi = if (write) MediaStore.createWriteRequest(resolver, uris) else MediaStore.createDeleteRequest(resolver, uris)
            return FileOpResult.NeedsConsent(pi.intentSender)
        }
        if (Build.VERSION.SDK_INT == 29 && e is android.app.RecoverableSecurityException) {
            return FileOpResult.NeedsConsent(e.userAction.actionIntent.intentSender)
        }
        return FileOpResult.Failure(e.message ?: "Operation not permitted")
    }

    /** Capture the frame at [positionMs] and save it under Pictures/Kala Player. */
    suspend fun saveFrame(item: VideoItem, positionMs: Long): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, Uri.parse(item.uri))
            val frame = retriever.getFrameAtTime(positionMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext false
            retriever.release()
            val fileName = item.name.substringBeforeLast('.') + "_" + positionMs / 1000 + "s.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Kala Player")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val images = if (Build.VERSION.SDK_INT >= 29)
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val uri = resolver.insert(images, values) ?: return@withContext false
            resolver.openOutputStream(uri)?.use { out ->
                frame.compress(Bitmap.CompressFormat.JPEG, 92, out)
            } ?: return@withContext false
            if (Build.VERSION.SDK_INT >= 29) {
                values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    /** Ask MediaScanner to index storage, plus every video file the filesystem fallback found. */
    fun rescan() {
        runCatching {
            @Suppress("DEPRECATION")
            val root = Environment.getExternalStorageDirectory()?.absolutePath ?: return
            val found = scanFileSystemVideos().map { it.absolutePath }.toMutableList()
            found.add(root)
            MediaScannerConnection.scanFile(context, found.toTypedArray(), null, null)
        }
    }
}
