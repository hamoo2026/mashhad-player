package app.mashhad.player

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mashhad.player.playback.PlaybackProbe
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end proof that the shipped app works on a real Android runtime:
 * it seeds two real videos into MediaStore, launches the app, finds them in the
 * library, opens one, plays it, pauses and resumes, and re-opens it to prove the
 * resume position was stored.
 */
@RunWith(AndroidJUnit4::class)
class LibraryPlayerFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun libraryListsDeviceVideosAndPlaysOne() {
        awaitTrue("library lists the seeded video") {
            compose.onAllNodesWithText(CLIP_TITLE).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "The category row for the seeded folder should be on screen",
            compose.onAllNodesWithText(FOLDER_PRIMARY).fetchSemanticsNodes().isNotEmpty(),
        )
        Thread.sleep(3_000L)
        capture("library.png")

        compose.onAllNodesWithText(CLIP_TITLE)[0].performClick()

        awaitTrue("player screen opened the clip") { PlaybackProbe.title == CLIP_TITLE }
        awaitTrue("playback started") { PlaybackProbe.isPlaying }
        awaitTrue("playback position advanced past 1s") { PlaybackProbe.positionMs > 1_000L }

        compose.onNodeWithTag("player_play_pause").assertExists()
        compose.onNodeWithTag("player_seek").assertExists()
        compose.onNodeWithTag("player_speed").assertExists()
        capture("player.png")

        compose.onNodeWithTag("player_play_pause").performClick()
        awaitTrue("pause took effect") { !PlaybackProbe.isPlaying }
        val pausedAt = PlaybackProbe.positionMs
        compose.onNodeWithTag("player_play_pause").performClick()
        awaitTrue("play resumed") { PlaybackProbe.isPlaying }
        awaitTrue("position advanced after resume") { PlaybackProbe.positionMs > pausedAt + 400L }

        awaitTrue("watched past 6s") { PlaybackProbe.positionMs > 6_000L }

        showControls()
        compose.onNodeWithTag("player_back").performClick()

        awaitTrue("continue-watching row shows the stored position") {
            compose.onAllNodesWithTag("resume_card").fetchSemanticsNodes().isNotEmpty()
        }
        capture("library_resume.png")

        compose.onAllNodesWithTag("resume_card")[0].performClick()
        awaitTrue("reopened clip plays") { PlaybackProbe.isPlaying }
        awaitTrue("reopened clip resumed near the stored position") { PlaybackProbe.positionMs > 3_500L }
    }

    private fun awaitTrue(label: String, timeout: Long = TIMEOUT, condition: () -> Boolean) {
        Log.i("MashhadTest", "waiting for: $label")
        try {
            compose.waitUntil(timeout, condition)
        } catch (timeoutFailure: ComposeTimeoutException) {
            throw AssertionError("Timed out after ${timeout}ms waiting for: $label", timeoutFailure)
        }
        Log.i("MashhadTest", "ok: $label")
    }

    private fun showControls() {
        if (compose.onAllNodesWithTag("player_back").fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("player_screen").performClick()
            awaitTrue("controls visible again") {
                compose.onAllNodesWithTag("player_back").fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        val dir = instrumentation.targetContext.filesDir
            ?: error("No files directory on this device")
        val file = File(dir, name)
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        assertTrue("Screenshot $name was not written", file.length() > 5_000L)
    }

    companion object {
        private const val TIMEOUT = 45_000L
        private const val CLIP_TITLE = "Mashhad Test Clip"
        private const val FOLDER_PRIMARY = "MashhadTest"

        @JvmStatic
        @BeforeClass
        fun prepareDevice() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            shell("pm grant app.mashhad.player android.permission.READ_MEDIA_VIDEO")
            shell("pm grant app.mashhad.player android.permission.READ_EXTERNAL_STORAGE")
            seed(instrumentation, "sample_plain.mp4", "Mashhad Test Clip.mp4", FOLDER_PRIMARY)
            seed(instrumentation, "sample_subs.mkv", "Mashhad Subtitled Clip.mkv", "MashhadExtras")
            // A long Arabic name and folder, to see that rows truncate instead of overflowing.
            seed(
                instrumentation,
                "sample_subs.mkv",
                "فيديو باسم عربي طويل جدا لاختبار القص في المكتبة.mkv",
                "مجلد باسم عربي طويل جدا للاختبار",
            )
        }

        private fun shell(command: String) {
            val pfd: ParcelFileDescriptor =
                InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
        }

        private fun seed(
            instrumentation: android.app.Instrumentation,
            assetName: String,
            fileName: String,
            folder: String,
        ) {
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(
                    MediaStore.Video.Media.MIME_TYPE,
                    if (fileName.endsWith(".mkv")) "video/x-matroska" else "video/mp4",
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$folder")
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        folder,
                    ).apply { mkdirs() }
                    put(MediaStore.Video.Media.DATA, File(dir, fileName).absolutePath)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not seed $fileName into MediaStore")
            resolver.openOutputStream(uri)?.use { output ->
                instrumentation.context.assets.open(assetName).use { input -> input.copyTo(output) }
            } ?: error("Could not open an output stream for $fileName")
        }
    }
}
