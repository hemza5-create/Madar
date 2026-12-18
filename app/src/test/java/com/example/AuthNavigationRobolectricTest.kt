package com.example

import android.content.Context
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class AuthNavigationRobolectricTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun initDependenciesForTest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789012:android:abcdef123456")
                    .setApiKey("AIzaSyTestDummyApiKeyForRobolectric0000")
                    .setProjectId("test-project")
                    .build()
            )
        }
        if (!WorkManager.isInitialized()) {
            val config = Configuration.Builder()
                .setMinimumLoggingLevel(Log.DEBUG)
                .build()
            WorkManager.initialize(context, config)
        }
    }

    @Test
    fun skipButton_opensNewProfileAndSessionsWorkspaceCleanly() {
        composeRule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("skip_to_home_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("skip_to_home_button").performClick()
            composeRule.mainClock.advanceTimeBy(1_500)

            scenario.onActivity { activity ->
                assertFalse("Activity should stay open after entering Profile & Session Hub", activity.isFinishing)
            }
            composeRule.onNodeWithTag("session_top_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("profile_identity_card").assertIsDisplayed()
            composeRule.onNodeWithTag("profile_user_name").assertIsDisplayed()
            composeRule.onNodeWithTag("profile_sign_in_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("profile_create_account_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("profile_account_details_card").performScrollTo().assertIsDisplayed()

            // Switch to Sessions tab and inspect Active Session Vault & Wipe control
            composeRule.onNodeWithTag("nav_bar_sessions").performClick()
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("active_session_card").assertIsDisplayed()
            composeRule.onNodeWithTag("wipe_local_sessions_button").performScrollTo().assertIsDisplayed()

            // Return to Auth via header Sign In button
            composeRule.onNodeWithTag("header_sign_in_button").performClick()
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun createAccountButton_opensSignUpAndBackReturnsToAuth() {
        composeRule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("create_account_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("create_account_button").performClick()
            composeRule.mainClock.advanceTimeBy(1_000)

            scenario.onActivity { activity ->
                assertFalse("Activity should stay open on SignUp", activity.isFinishing)
            }
            composeRule.onNodeWithTag("signup_submit_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("signup_back_button").performClick()
            composeRule.mainClock.advanceTimeBy(1_000)

            composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun signInButton_handlesUnsupportedCredentialProviderWithoutCrashing() {
        composeRule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("google_sign_in_button").performClick()
            composeRule.mainClock.advanceTimeBy(1_500)

            scenario.onActivity { activity ->
                assertFalse("Activity should stay open after Sign-In attempt", activity.isFinishing)
            }
        }
    }

    @Test
    fun profileCreateAccountButton_navigatesToSignUpAndReturnsToProfile() {
        composeRule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.onNodeWithTag("skip_to_home_button").performScrollTo().performClick()
            composeRule.mainClock.advanceTimeBy(1_500)

            composeRule.onNodeWithTag("profile_create_account_button").performScrollTo().performClick()
            composeRule.mainClock.advanceTimeBy(1_000)

            composeRule.onNodeWithTag("signup_submit_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("signup_back_button").performClick()
            composeRule.mainClock.advanceTimeBy(1_000)

            composeRule.onNodeWithTag("profile_identity_card").assertIsDisplayed()
        }
    }
}
