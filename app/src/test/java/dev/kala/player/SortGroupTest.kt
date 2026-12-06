package dev.kala.player

import dev.kala.player.model.SortOrder
import dev.kala.player.model.VideoItem
import dev.kala.player.model.countUnwatched
import dev.kala.player.model.groupFolders
import dev.kala.player.model.sortVideos
import org.junit.Assert.assertEquals
import org.junit.Test

class SortGroupTest {
    private fun v(id: Long, name: String, dur: Long, size: Long, date: Long, bucket: Long = 1, bucketName: String = "Movies") =
        VideoItem(id, "content://media/$id", name, dur, size, 1920, 1080, date, bucket, bucketName)

    private val sample = listOf(
        v(1, "beta.mkv", 1000, 300, 100),
        v(2, "Alpha.mp4", 2000, 100, 300),
        v(3, "gamma.webm", 500, 200, 200, bucket = 2, bucketName = "Camera")
    )

    @Test fun sortByName() = assertEquals(listOf(2L, 1L, 3L), sortVideos(sample, SortOrder.NAME).map { it.id })
    @Test fun sortByDate() = assertEquals(listOf(2L, 3L, 1L), sortVideos(sample, SortOrder.DATE).map { it.id })
    @Test fun sortByDuration() = assertEquals(listOf(2L, 1L, 3L), sortVideos(sample, SortOrder.DURATION).map { it.id })
    @Test fun sortBySize() = assertEquals(listOf(1L, 3L, 2L), sortVideos(sample, SortOrder.SIZE).map { it.id })

    @Test fun grouping() {
        val folders = groupFolders(sample)
        assertEquals(2, folders.size)
        assertEquals("Camera", folders[0].name)
        assertEquals(1, folders[0].videoCount)
        assertEquals("Movies", folders[1].name)
        assertEquals(2, folders[1].videoCount)
    }

    @Test fun unwatched() {
        val movies = groupFolders(sample).first { it.name == "Movies" }
        assertEquals(2, countUnwatched(movies.videos, emptySet()))
        assertEquals(1, countUnwatched(movies.videos, setOf("content://media/1")))
        assertEquals(0, countUnwatched(movies.videos, setOf("content://media/1", "content://media/2")))
    }
}
