package com.xos20.launcher

import com.xos20.launcher.jarvis.JarvisVoiceLoop
import com.xos20.launcher.jarvis.JarvisYouTubeController
import com.xos20.launcher.jarvis.OfflineJarvisCommandParser
import com.xos20.launcher.jarvis.YouTubeCandidate
import com.xos20.launcher.jarvis.YouTubeIntentAction
import com.xos20.launcher.jarvis.YouTubeRankingOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM JUnit4 tests for Jarvis autonomous YouTube control (URL parsing, real ytInitialData
 * HTML/JSON extraction, multi-factor ranking, ambiguity detection, offline command parsing)
 * and strict Google AI Charon vs independent Friday voice routing.
 */
class JarvisYouTubeAndVoiceUnitTest {

    @Test
    fun youtubeVideoIdExtraction_handlesAllStandardFormatsAndRejectsInvalid() {
        assertEquals("dQw4w9WgXcQ", JarvisYouTubeController.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", JarvisYouTubeController.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?t=42"))
        assertEquals("abcDEF12345", JarvisYouTubeController.extractYouTubeVideoId("https://www.youtube.com/shorts/abcDEF12345"))
        assertEquals("xyz98765432", JarvisYouTubeController.extractYouTubeVideoId("https://www.youtube.com/live/xyz98765432?feature=share"))
        assertEquals("dQw4w9WgXcQ", JarvisYouTubeController.extractYouTubeVideoId("vnd.youtube:dQw4w9WgXcQ"))

        assertNull(JarvisYouTubeController.extractYouTubeVideoId("play interstellar docking scene"))
        assertNull(JarvisYouTubeController.extractYouTubeVideoId("https://example.com/watch?v=dQw4w9WgXcQ"))
        assertNull(JarvisYouTubeController.extractYouTubeVideoId("dQw4w9WgXcQ", allowBareId = false))
        assertEquals("dQw4w9WgXcQ", JarvisYouTubeController.extractYouTubeVideoId("dQw4w9WgXcQ", allowBareId = true))
    }

    @Test
    fun parseYtInitialDataAndVideoRenderers_extractsRealCandidatesCleanly() {
        val sampleHtml = """
            <html><head><script>
            var ytInitialData = {"contents":{"twoColumnSearchResultsRenderer":{"primaryContents":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[
                {"videoRenderer":{
                    "videoId":"UDVtMYqUAyw",
                    "title":{"runs":[{"text":"Interstellar Main Theme - Hans Zimmer"}]},
                    "ownerText":{"runs":[{"text":"Hans Zimmer Official"}]},
                    "lengthText":{"simpleText":"12:51"},
                    "shortViewCountText":{"simpleText":"95M views"},
                    "navigationEndpoint":{"commandMetadata":{"webCommandMetadata":{"url":"/watch?v=UDVtMYqUAyw"}}}
                }},
                {"videoRenderer":{
                    "videoId":"shortVid123",
                    "title":{"simpleText":"Interstellar Piano Short"},
                    "ownerText":{"runs":[{"text":"QuickClips"}]},
                    "lengthText":{"simpleText":"0:58"},
                    "shortViewCountText":{"simpleText":"120K views"},
                    "navigationEndpoint":{"commandMetadata":{"webCommandMetadata":{"url":"/shorts/shortVid123"}}}
                }}
            ]}}]}}}}};
            </script></head></html>
        """.trimIndent()

        val jsonText = JarvisYouTubeController.parseYtInitialDataJson(sampleHtml)
        assertNotNull(jsonText)

        val candidates = JarvisYouTubeController.parseYouTubeCandidatesFromInitialData(jsonText!!)
        assertEquals(2, candidates.size)
        assertEquals("UDVtMYqUAyw", candidates[0].videoId)
        assertEquals("Interstellar Main Theme - Hans Zimmer", candidates[0].title)
        assertEquals("Hans Zimmer Official", candidates[0].channel)
        assertEquals("12:51", candidates[0].durationText)
        assertFalse(candidates[0].isShort)
        assertTrue(candidates[1].isShort)
    }

    @Test
    fun rankingEngine_distinguishesConfidentVsAmbiguousCandidates() {
        val clearCandidates = listOf(
            YouTubeCandidate("v1111111111", "Interstellar Docking Scene 4K", "SciFi Cinema", "4:12", "18M views", initialRank = 0),
            YouTubeCandidate("v2222222222", "Minecraft Space Station Build", "BlockMaster", "14:00", "200K views", initialRank = 1)
        )
        val confident = JarvisYouTubeController.rankYouTubeCandidates(
            query = "interstellar docking scene",
            candidates = clearCandidates
        )
        assertTrue(confident is YouTubeRankingOutcome.Confident)
        assertEquals("v1111111111", (confident as YouTubeRankingOutcome.Confident).top.candidate.videoId)

        val tightCandidates = listOf(
            YouTubeCandidate("a1111111111", "Focus Music Study Mix", "Ambient Lab", "1:00:00", "500K views", initialRank = 0),
            YouTubeCandidate("b2222222222", "Focus Music Deep Work", "Calm Studio", "1:05:00", "480K views", initialRank = 1)
        )
        val ambiguous = JarvisYouTubeController.rankYouTubeCandidates(
            query = "focus music",
            candidates = tightCandidates
        )
        assertTrue(ambiguous is YouTubeRankingOutcome.Ambiguous)
        assertTrue((ambiguous as YouTubeRankingOutcome.Ambiguous).alternatives.size == 2)
    }

    @Test
    fun offlineCommandParser_routesYouTubeCommandsAndUrlsToYoutubeControl() {
        val urlCall = OfflineJarvisCommandParser.tryParse("open https://youtu.be/dQw4w9WgXcQ")
        assertNotNull(urlCall)
        assertEquals("youtube_control", urlCall!!.tool)
        assertEquals("dQw4w9WgXcQ", urlCall.args["confirmed_video_id"])

        val playCall = OfflineJarvisCommandParser.tryParse("play interstellar docking scene on youtube")
        assertNotNull(playCall)
        assertEquals("youtube_control", playCall!!.tool)
        assertEquals("play", playCall.args["action"])

        val plan = JarvisYouTubeController.planFromArgsOrPrompt("play interstellar docking scene on youtube", "play")
        assertEquals(YouTubeIntentAction.PLAY_BEST, plan.action)
        assertEquals("interstellar docking scene", plan.cleanQuery)

        val searchCall = OfflineJarvisCommandParser.tryParse("search youtube for kotlin coroutines")
        assertNotNull(searchCall)
        assertEquals("youtube_control", searchCall!!.tool)
        assertEquals("search", searchCall.args["action"])
    }

    @Test
    fun voiceRouting_strictlyUsesCharonForJarvisAndPreservesFridayIndependently() {
        assertTrue(JarvisVoiceLoop.isCharonVoiceRoute("Charon"))
        assertEquals("Charon", JarvisVoiceLoop.resolveEffectiveGeminiVoice("Charon"))
        assertEquals("Charon", JarvisVoiceLoop.resolveEffectiveGeminiVoice("Fenrir"))
        assertEquals("Charon", JarvisVoiceLoop.resolveEffectiveGeminiVoice(""))

        assertFalse(JarvisVoiceLoop.isCharonVoiceRoute("Friday"))
        assertEquals("Friday", JarvisVoiceLoop.resolveEffectiveGeminiVoice("Friday"))

        assertFalse(JarvisVoiceLoop.isCharonVoiceRoute("System"))
        assertEquals("System", JarvisVoiceLoop.resolveEffectiveGeminiVoice("System"))
    }
}
