package xyz.aezdek.lockin

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.LockInTheme
import xyz.aezdek.lockin.designsystem.component.LocalPageInsets
import xyz.aezdek.lockin.designsystem.component.PageInsets
import xyz.aezdek.lockin.feature.plan.PlanScreen
import xyz.aezdek.lockin.feature.today.FocusOverlay
import xyz.aezdek.lockin.feature.today.TodayScreen
import xyz.aezdek.lockin.feature.todo.TodoScreen
import xyz.aezdek.lockin.feature.topics.TopicsScreen
import xyz.aezdek.lockin.feature.topics.TrackerActions

/**
 * Renders every screen on a phone-sized canvas and writes PNGs to build/screenshots, so the port can be
 * compared with the web app by eye. Set -Pscreens.dark to render the dark theme.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val dark = System.getProperty("screens.dark") == "true"
    private val state = Fixtures.state()
    private val noTracker = TrackerActions({}, {}, { _, _ -> }, {})

    @Test fun today() = shoot("today") {
        TodayScreen(state, Fixtures.now, {}, {}, {}, {}, {}, {})
    }

    @Test fun plan() = shoot("plan") { PlanScreen(state, Fixtures.now.toLocalDate(), {}) }

    @Test fun todo() = shoot("todo") { TodoScreen(state, { _, _ -> }, {}, {}, {}) }

    @Test fun topics() = shoot("topics") { TopicsScreen(state, noTracker, {}) }

    @Test fun topicsCsExpanded() = shoot("topics-cs", before = {
        rule.onNodeWithText("Ch 2. Communication").performClick()
    }) {
        TopicsScreen(state, noTracker, {})
    }

    @Test fun focus() = shoot("focus") { FocusOverlay(Fixtures.now, {}) }

    private fun shoot(name: String, before: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.setContent {
            LockInTheme(dark = dark) {
                CompositionLocalProvider(LocalPageInsets provides PageInsets(top = 24.dp, bottom = 0.dp)) {
                    Box(Modifier.fillMaxSize().background(LockIn.colors.bg)) { content() }
                }
            }
        }
        before()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name${if (dark) "-dark" else ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val Int.dp get() = androidx.compose.ui.unit.Dp(this.toFloat())
}
