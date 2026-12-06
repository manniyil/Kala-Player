package dev.kala.player.model

data class VideoItem(
    val id: Long,
    val uri: String,
    val name: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateModifiedSec: Long,
    val bucketId: Long,
    val bucketName: String
)

data class FolderItem(
    val bucketId: Long,
    val name: String,
    val videoCount: Int,
    val videos: List<VideoItem>
)

enum class SortOrder(val label: String) { NAME("Name"), DATE("Date"), DURATION("Duration"), SIZE("Size") }
enum class LayoutMode { LIST, GRID }

fun sortVideos(list: List<VideoItem>, order: SortOrder): List<VideoItem> = when (order) {
    SortOrder.NAME -> list.sortedBy { it.name.lowercase() }
    SortOrder.DATE -> list.sortedByDescending { it.dateModifiedSec }
    SortOrder.DURATION -> list.sortedByDescending { it.durationMs }
    SortOrder.SIZE -> list.sortedByDescending { it.sizeBytes }
}

fun groupFolders(videos: List<VideoItem>): List<FolderItem> =
    videos.groupBy { it.bucketId to it.bucketName }
        .map { (key, vids) -> FolderItem(key.first, key.second, vids.size, sortVideos(vids, SortOrder.NAME)) }
        .sortedBy { it.name.lowercase() }

/** Red badge count: videos in the folder with no playback history entry. */
fun countUnwatched(videos: List<VideoItem>, historyUris: Set<String>): Int =
    videos.count { it.uri !in historyUris }

fun metaLine(v: VideoItem): String {
    val res = if (v.width > 0 && v.height > 0) "${v.width}×${v.height}" else "—"
    return listOf(res, dev.kala.player.util.formatSize(v.sizeBytes), dev.kala.player.util.formatDate(v.dateModifiedSec))
        .filter { it.isNotBlank() }.joinToString("  •  ")
}
