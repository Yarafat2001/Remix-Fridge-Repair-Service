package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.UserRole
import com.example.data.repository.AppPreferencesRepository
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Before
  fun setUp() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AppPreferencesRepository(context).clearAllForTesting()
  }

  @Test
  fun `MainActivity launches cleanly and transitions from WelcomeIntro to AuthScreen`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("welcome_proceed_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("welcome_proceed_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("login_submit_btn").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `MainActivity opens customer shell cleanly with active local session`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    runBlocking {
      AppPreferencesRepository(context).saveOtpSession(
        name = "Test Customer",
        contact = "01712345678",
        phone = "01712345678",
        role = UserRole.CUSTOMER,
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("welcome_proceed_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_tab_$ROUTE_HOME").assertIsDisplayed()
  }

  @Test
  fun `MainActivity opens technician shell cleanly with active provider session`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    runBlocking {
      AppPreferencesRepository(context).saveOtpSession(
        name = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        contact = ParvezServiceCatalog.PROVIDER_EMAIL,
        phone = ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY,
        role = UserRole.SERVICE_PROVIDER,
      )
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("welcome_proceed_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_tab_$ROUTE_TECH_DASHBOARD").assertIsDisplayed()
  }
}
