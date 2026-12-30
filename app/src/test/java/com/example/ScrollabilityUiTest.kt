package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.ReceiptStorageHelper
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.JobStatus
import com.example.domain.VehicleCategory
import com.example.ui.LedgerUiState
import com.example.ui.components.KanakifySplashLoadingView
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MaterialLoadFormDialog
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OwnerProfileScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SettingsBackupScreen
import com.example.ui.screens.TravelJobFormDialog
import com.example.ui.theme.KanakifyTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h520dp-xhdpi")
class ScrollabilityUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun disableAnimations() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private fun setShortScreenContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent {
            val lang = AppLanguage.ENGLISH
            KanakifyTheme(isTamil = false) {
                CompositionLocalProvider(
                    LocalStrings provides stringsFor(lang),
                    LocalAppLanguage provides lang
                ) {
                    Box(
                        modifier = Modifier
                            .width(360.dp)
                            .height(480.dp)
                    ) {
                        content()
                    }
                }
            }
        }
    }

    private fun sampleState(): LedgerUiState {
        val today = DateUtil.todayIso()
        val van = Vehicle(
            id = 1L,
            regNumber = "TN 72 AB 1234",
            category = VehicleCategory.TOURIST_VAN.name,
            nickname = "White Innova"
        )
        val trip = TravelJob(
            id = 1L,
            jobDate = today,
            endDate = today,
            vehicleCategory = VehicleCategory.TOURIST_VAN.name,
            vehicleId = 1L,
            pickupLocation = "Madurai",
            destination = "Kanyakumari",
            customerNameSnapshot = "Raja",
            agreedFarePaise = 700_000L,
            status = JobStatus.PLANNED.name
        )
        return LedgerUiState(
            isLoading = false,
            settings = AppSettings(
                businessName = "Kanakify Travels",
                ownerName = "Meena",
                onboardingCompleted = true
            ),
            vehicles = listOf(van),
            travelJobs = listOf(trip)
        )
    }

    @Test
    fun pinLockScreen_scrollsToGoogleButtonOnShortScreen() {
        setShortScreenContent {
            PinLockScreen(
                businessName = "Kanakify Travels",
                onAttemptUnlock = { _, cb -> cb(true) }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pin_lock_scroll").assertExists()
        composeRule.onNodeWithTag("lock_google_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        // Notice box appears below the Google button; scrolling must still reach it.
        composeRule.onNodeWithTag("lock_google_btn")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun splashLoadingError_scrollsToRetryButtonOnShortScreen() {
        var retried = false
        setShortScreenContent {
            KanakifySplashLoadingView(
                loadError = "Local database failed to open during initialization. Please retry.",
                onRetry = { retried = true }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("splash_retry_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assert(retried)
    }

    @Test
    fun onboardingStep0_scrollsToNextButtonOnShortScreen() {
        setShortScreenContent {
            OnboardingScreen(
                onComplete = { _, _, _, _, _, _, _, _ -> },
                onLanguagePreview = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_scroll_step_0").assertExists()
        composeRule.onNodeWithTag("onboarding_next_btn")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun homeScreen_scrollsToMonthOverviewOnShortScreen() {
        val state = sampleState()
        setShortScreenContent {
            HomeScreen(
                state = state,
                onAddEntry = {},
                onOpenCustomers = {},
                onOpenVehicles = {},
                onOpenTrips = {},
                onOpenExpenses = {},
                onOpenLedger = {},
                onOpenReports = {},
                onOpenCalendar = {},
                onOpenDocuments = {},
                onOpenProfile = {},
                onOpenAllModules = {},
                onBuildAllDataXlsx = { _, _, _, _ -> },
                onMessage = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasText("This Month Overview", substring = true))
        composeRule.onNodeWithText("This Month Overview", substring = true).assertIsDisplayed()
    }

    @Test
    fun travelJobForm_scrollsToSaveButtonOnShortScreen() {
        val state = sampleState()
        setShortScreenContent {
            TravelJobFormDialog(
                state = state,
                existing = null,
                onQuickAddCustomer = { _, _ -> },
                onSave = { _, _, _, _, _ -> },
                onDelete = null,
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("travel_form_scroll").assertExists()
        composeRule.onNodeWithTag("travel_save_btn")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun materialLoadForm_scrollsToSaveButtonOnShortScreen() {
        val state = sampleState()
        setShortScreenContent {
            MaterialLoadFormDialog(
                state = state,
                existing = null,
                onQuickAddCustomer = { _, _ -> },
                onQuickAddSupplier = { _, _ -> },
                onSave = { _, _, _, _, _ -> },
                onDelete = null,
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("load_form_scroll").assertExists()
        composeRule.onNodeWithTag("load_save_btn")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun ownerProfileScreen_scrollsToSaveButtonOnShortScreen() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val state = sampleState()
        setShortScreenContent {
            OwnerProfileScreen(
                state = state,
                receiptStorage = ReceiptStorageHelper(ctx),
                onSaveProfile = { _, _, _, _, _, _, _, _, _ -> },
                onBack = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_profile_scroll")
            .performScrollToNode(hasTestTag("profile_save_btn"))
        composeRule.onNodeWithTag("profile_save_btn").assertIsDisplayed()
    }

    @Test
    fun settingsBackupScreen_scrollsToRestoreJsonButtonOnShortScreen() {
        val state = sampleState()
        setShortScreenContent {
            SettingsBackupScreen(
                state = state,
                onOpenOwnerProfile = {},
                onUpdateWeekStart = {},
                onUpdateLanguage = {},
                onUpdateReminders = { _, _ -> },
                onChangePin = { _, _, _ -> },
                onLockApp = {},
                onBuildAllDataXlsx = { _, _, _, _ -> },
                onBuildJsonBackup = {},
                onBuildJobsCsv = {},
                onRestoreJson = { _, _ -> },
                onMessage = {},
                onBack = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_scroll_list")
            .performScrollToNode(hasTestTag("settings_restore_json_btn"))
        composeRule.onNodeWithTag("settings_restore_json_btn").assertIsDisplayed()
    }

    @Test
    fun calendarScreen_scrollsToVehicleAvailabilityCardOnShortScreen() {
        val state = sampleState()
        setShortScreenContent {
            CalendarScreen(
                state = state,
                onAddTravelForDate = {},
                onAddLoadForDate = {},
                onEditTravel = {},
                onEditLoad = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_screen")
            .performScrollToNode(hasTestTag("calendar_vehicle_availability_card"))
        composeRule.onNodeWithTag("calendar_vehicle_availability_card").assertIsDisplayed()
    }
}
