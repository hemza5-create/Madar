package com.example

import com.example.model.VideoPlaybackQuality
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun videoPlaybackQuality_fromId_resolvesAndFallsBackToAuto() {
    assertEquals(VideoPlaybackQuality.UHD_4K, VideoPlaybackQuality.fromId("uhd_4k"))
    assertEquals(VideoPlaybackQuality.SD_480, VideoPlaybackQuality.fromId("SD_480"))
    assertEquals(VideoPlaybackQuality.AUTO, VideoPlaybackQuality.fromId(null))
    assertEquals(VideoPlaybackQuality.AUTO, VideoPlaybackQuality.fromId("unknown"))
  }

  @Test
  fun videoPlaybackQuality_dataUsageScalesWithResolution() {
    assertTrue(VideoPlaybackQuality.LOW_360.dataUsageMbPerMin < VideoPlaybackQuality.SD_480.dataUsageMbPerMin)
    assertTrue(VideoPlaybackQuality.SD_480.dataUsageMbPerMin < VideoPlaybackQuality.HD_720.dataUsageMbPerMin)
    assertTrue(VideoPlaybackQuality.HD_720.dataUsageMbPerMin < VideoPlaybackQuality.FHD_1080.dataUsageMbPerMin)
    assertTrue(VideoPlaybackQuality.FHD_1080.dataUsageMbPerMin < VideoPlaybackQuality.UHD_4K.dataUsageMbPerMin)
    assertTrue(VideoPlaybackQuality.LOW_360.switchDelayMs < VideoPlaybackQuality.UHD_4K.switchDelayMs)
    assertTrue(VideoPlaybackQuality.AUTO.title(isArabic = true).isNotBlank())
    assertTrue(VideoPlaybackQuality.UHD_4K.dataUsageLabel(isArabic = false).contains("MB/min"))
  }
}
