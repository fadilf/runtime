package com.fadileledath.runtimeinsights

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.fadileledath.runtimeinsights.data.UsageDatabase
import com.fadileledath.runtimeinsights.data.UsageSession
import com.fadileledath.runtimeinsights.ui.RuntimeInsightsApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var viewModel: MainViewModel

    @Before fun prepareHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("insight_display", Context.MODE_PRIVATE).edit().clear().commit()
        val database = UsageDatabase.get(context)
        val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runBlocking(Dispatchers.IO) {
            database.clearAllTables()
            database.usageSessionDao().insertAll(listOf(
                UsageSession(packageName = "example.focus", startTime = today, endTime = today + 600_000,
                    durationMs = 600_000, hourOfDay = 0, dayOfWeek = 1),
                UsageSession(packageName = "example.reader", startTime = today + 600_000, endTime = today + 900_000,
                    durationMs = 300_000, hourOfDay = 0, dayOfWeek = 1),
            ))
        }
        viewModel = MainViewModel(context)
        compose.setContent { RuntimeInsightsApp(viewModel, {}, {}, {}) }
        compose.runOnIdle { viewModel.refresh() }
        compose.waitUntil(20_000) { !viewModel.state.value.loading }
        assertNull(viewModel.state.value.error)
    }

    @Test fun `overview opens app details directly and returns to overview`() {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("focus"))
        compose.onNodeWithText("focus").performClick()
        compose.waitUntil(20_000) { !viewModel.detailState.value.loading }
        compose.onNodeWithText("A typical visit").assertIsDisplayed()
        val details = compose.onNode(hasScrollToNodeAction())
        details.performScrollToNode(hasText("Session patterns"))
        compose.onNodeWithContentDescription("Show advanced session patterns").assertDoesNotExist()
        for (title in listOf("Still in the app", "Time you might have left", "Chance of finishing soon", "Why long sessions matter")) {
            details.performScrollToNode(hasText(title))
            compose.onNodeWithText(title).assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("focus").assertIsDisplayed()
        compose.onNodeWithText("A typical visit").assertDoesNotExist()
        compose.onNodeWithText("Export history").assertDoesNotExist()
    }

    @Test fun `apps can be searched and search can be cleared`() {
        compose.onNodeWithText("Apps", useUnmergedTree = true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("read")
        compose.onNodeWithText("reader").assertIsDisplayed()
        compose.onNodeWithText("focus").assertDoesNotExist()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("focus").assertIsDisplayed()
    }

    @Test fun `insight break hides both overview and app details while settings remain available`() {
        compose.runOnIdle { viewModel.setInsightDisplayDelay(5) }
        compose.onNodeWithText("A little breathing room").assertIsDisplayed()
        compose.onNodeWithText("Time in apps today").assertDoesNotExist()
        compose.onNodeWithText("Apps", useUnmergedTree = true).performClick()
        compose.onNodeWithText("focus").assertDoesNotExist()
        compose.onNodeWithText("Search apps").assertDoesNotExist()
        compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Export history").assertExists()
        compose.onNodeWithText("End break now").performScrollTo().performClick()
        compose.onNodeWithText("Overview", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Time in apps today").assertIsDisplayed()
    }
}
