package com.akshaykadam.pixelboard.patches.gboard.features.keyboard

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardPixelBoardInputPatchSourceTest {
    @Test
    fun `input patch hooks IME lifecycle and InputConnection commitText and is wired into settings`() {
        val source = read(
            "patches/src/main/kotlin/com/akshaykadam/pixelboard/patches/gboard/" +
                "features/keyboard/GboardPixelBoardInputPatch.kt",
        )
        assertTrue(source.contains("Landroid/inputmethodservice/InputMethodService;"))
        assertTrue(source.contains("Landroid/view/inputmethod/InputConnection;->commitText(Ljava/lang/CharSequence;I)Z"))
        assertTrue(source.contains("Landroid/view/inputmethod/InputConnection;->setComposingText(Ljava/lang/CharSequence;I)Z"))
        assertTrue(source.contains("GESTURES_RUNTIME_ON_START_INPUT_VIEW"))
        assertTrue(source.contains("GESTURES_RUNTIME_ON_FINISH_INPUT"))
        assertTrue(source.contains("GESTURES_RUNTIME_COMMIT_TEXT"))
        assertTrue(source.contains("GESTURES_RUNTIME_SET_COMPOSING_TEXT"))
        assertTrue(source.contains("Lcom/akshaykadam/pixelboard/"))

        val runtimeAbi = read(
            "patches/src/main/kotlin/com/akshaykadam/pixelboard/patches/gboard/" +
                "shared/runtimeabi/RuntimeAbi.kt",
        )
        assertTrue(runtimeAbi.contains("GESTURES_RUNTIME_ON_START_INPUT_VIEW"))
        assertTrue(runtimeAbi.contains("GESTURES_RUNTIME_ON_FINISH_INPUT"))
        assertTrue(runtimeAbi.contains("GESTURES_RUNTIME_COMMIT_TEXT"))
        assertTrue(runtimeAbi.contains("GESTURES_RUNTIME_SET_COMPOSING_TEXT"))

        val settings = read(
            "patches/src/main/kotlin/com/akshaykadam/pixelboard/patches/gboard/" +
                "shared/GboardPatchesSettingsPatch.kt",
        )
        assertTrue(settings.contains("gboardPixelBoardInputPatch"))
    }

    private fun read(relativePath: String): String =
        Files.readString(repositoryRoot().resolve(relativePath), StandardCharsets.UTF_8)
            .replace("\r\n", "\n")

    private fun repositoryRoot(): Path {
        val workingDirectory = Path.of("").toAbsolutePath().normalize()
        return generateSequence(workingDirectory) { it.parent }
            .firstOrNull { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
            ?: error("Could not locate repository root from $workingDirectory")
    }
}
