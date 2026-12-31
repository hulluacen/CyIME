package com.kingzcheung.xime.ui.render

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingzcheung.xime.association.AssociationCandidate
import com.kingzcheung.xime.association.AssociationManager
import com.kingzcheung.xime.association.AssociationService
import com.kingzcheung.xime.keyboard.GestureAction
import com.kingzcheung.xime.keyboard.KeyboardPage
import com.kingzcheung.xime.keyboard.MainType
import com.kingzcheung.xime.keyboard.OverlayRoute
import com.kingzcheung.xime.rime.T9InputController
import com.kingzcheung.xime.service.CandidateState
import com.kingzcheung.xime.service.commitEnglishLetter
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.keyboard.AppFonts
import com.kingzcheung.xime.ui.keyboard.CandidateEntry
import com.kingzcheung.xime.ui.keyboard.CandidatePage
import com.kingzcheung.xime.ui.keyboard.CandidatePageCallbacks
import com.kingzcheung.xime.ui.keyboard.CandidatePageState
import com.kingzcheung.xime.ui.keyboard.EditKeyboardLayout
import com.kingzcheung.xime.ui.keyboard.KeySlide
import com.kingzcheung.xime.ui.keyboard.KeySlides
import com.kingzcheung.xime.ui.keyboard.KeyboardCallbacks
import com.kingzcheung.xime.ui.keyboard.KeyboardInputPreferences
import com.kingzcheung.xime.ui.keyboard.KeyboardLayout
import com.kingzcheung.xime.ui.keyboard.KeyboardLayoutState
import com.kingzcheung.xime.ui.keyboard.LayoutSwipeSwitchMemory
import com.kingzcheung.xime.ui.keyboard.LocalEnglishNumberRowInToolbarSlot
import com.kingzcheung.xime.ui.keyboard.LocalKeyboardInputPreferences
import com.kingzcheung.xime.ui.keyboard.LocalTargetCandidateBarHeightDp
import com.kingzcheung.xime.ui.keyboard.NumberKeyboardLayout
import com.kingzcheung.xime.ui.keyboard.SlideKeyboard
import com.kingzcheung.xime.ui.keyboard.SymbolKeyboardLayout
import com.kingzcheung.xime.ui.keyboard.T9KeyboardLayout
import com.kingzcheung.xime.ui.keyboard.forSlideKeyboard
import com.kingzcheung.xime.ui.keyboard.freezeExpandedRailOrder
import com.kingzcheung.xime.ui.keyboard.letterLongPressMenuAllowed
import com.kingzcheung.xime.ui.keyboard.rememberEnglishNumberRowReplacesToolbar
import com.kingzcheung.xime.ui.keyboard.swipeSwitchNineAndFull
import com.kingzcheung.xime.ui.keyboard.unifiedCandidateBarHeightDp
import com.kingzcheung.xime.ui.keyboard.withKeySlide
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.ui.theme.LocalKeyboardPalette
import com.kingzcheung.xime.ui.theme.XimeTheme
import com.kingzcheung.xime.ui.theme.resolveKeyboardPalette
import com.kingzcheung.xime.viewmodel.KeyboardShiftState
import com.kingzcheung.xime.viewmodel.KeyboardUiState
import com.kingzcheung.xime.viewmodel.KeyboardViewModel
import com.kingzcheung.xime.viewmodel.ShiftMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class T9BaiduLayoutKeysTest {
    @get:Rule
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun captureNode(tag: String, path: String) {
        val bounds = rule.onNodeWithTag(tag, true).fetchSemanticsNode().boundsInRoot
        val root = rule.activity.window.decorView
        val full = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        rule.runOnIdle { root.draw(android.graphics.Canvas(full)) }
        val bmp = Bitmap.createBitmap(
            full,
            bounds.left.toInt().coerceAtLeast(0),
            bounds.top.toInt().coerceAtLeast(0),
            bounds.width.toInt().coerceAtMost(full.width),
            bounds.height.toInt().coerceAtMost(full.height),
        )
        val outFile = File(path)
        outFile.parentFile?.mkdirs()
        outFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun verifyT9V2LayoutSizingIconOnlyRightRailAndSwipeSwitch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        val pressedKeys = mutableListOf<String>()
        val committedTexts = mutableListOf<String>()
        val gestureEvents = mutableListOf<Pair<GestureAction, String>>()
        var swipeSwitchedCount = 0
        val candidateState = mutableStateOf(CandidateState())
        val controller = mock<T9InputController> {
            on { leftPanelState } doReturn T9InputController.LeftPanelState.IDLE
            on { firstOptions } doReturn emptyList()
        }

        rule.setContent {
            val palette = resolveKeyboardPalette("lavender_purple", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 240.dp)
                            .background(palette.background)
                            .testTag("t9-root")
                    ) {
                        T9KeyboardLayout(
                            onKeyPress = { pressedKeys += it },
                            callbacks = KeyboardCallbacks(
                                onKeyPress = { key, _ -> pressedKeys += key },
                                onCandidateSelect = {},
                                onCommitText = { committedTexts += it },
                            ),
                            uiState = KeyboardUiState(
                                isDarkTheme = false,
                                themeId = "lavender_purple",
                                schemaName = "拼音",
                                enterKeyText = "发送",
                            ),
                            t9Controller = controller,
                            candidateState = candidateState,
                            keyBackgroundColor = palette.key,
                            keyTextColor = palette.text,
                            specialKeyBackgroundColor = palette.function,
                            specialKeyTextColor = palette.functionText,
                            onGestureAction = { action, value -> gestureEvents += action to value },
                            modifier = Modifier.swipeSwitchNineAndFull(true) { swipeSwitchedCount++ },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        System.getenv("CYIME_T9_V2_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("t9-root", path)
        }

        // 1. Verify 7-key bottom row order
        val xSymbol = rule.onNodeWithTag("mode-slot-1").getUnclippedBoundsInRoot().left.value
        val xLang = rule.onNodeWithTag("t9-bottom-language").getUnclippedBoundsInRoot().left.value
        val x123 = rule.onNodeWithTag("t9-bottom-123").getUnclippedBoundsInRoot().left.value
        val xSpace = rule.onNodeWithTag("t9-bottom-space").getUnclippedBoundsInRoot().left.value
        val xComma = rule.onNodeWithTag("t9-bottom-comma").getUnclippedBoundsInRoot().left.value
        val xPeriod = rule.onNodeWithTag("t9-bottom-period").getUnclippedBoundsInRoot().left.value
        val xEnter = rule.onNodeWithTag("t9-enter-key").getUnclippedBoundsInRoot().left.value
        assertTrue(xSymbol < xLang && xLang < x123 && x123 < xSpace && xSpace < xComma && xComma < xPeriod && xPeriod < xEnter)

        // 2. Verify enlarged middle grid & narrower side rails (with restored outer gutter)
        val leftRailW = rule.onNodeWithTag("t9-left-rail").getUnclippedBoundsInRoot().let { it.right.value - it.left.value }
        val rightRailW = rule.onNodeWithTag("t9-right-rail").getUnclippedBoundsInRoot().let { it.right.value - it.left.value }
        assertTrue("Expected narrower side rails (< 16% of 392dp), got left=$leftRailW right=$rightRailW",
            leftRailW < 62f && rightRailW < 62f)

        // 3. Verify space corner '0' and swipe-up commits '0'
        rule.onNodeWithTag("space-corner-label", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("t9-bottom-space").performTouchInput { swipeUp(startY = bottom - 4f, endY = top - 40f) }
        rule.waitForIdle()
        assertTrue("Expected swipe up on space to commit 0, got $committedTexts", "0" in committedTexts)

        // 4. Verify right-column paste/clipboard 4-way key (tap = direct PASTE, right/long-press = clipboard)
        rule.onNodeWithTag("t9-clipboard-key").performClick()
        rule.waitForIdle()
        assertEquals(GestureAction.PASTE to "", gestureEvents.firstOrNull())
        rule.onNodeWithTag("t9-clipboard-key").performTouchInput { swipeUp() }
        rule.onNodeWithTag("t9-clipboard-key").performTouchInput { swipeDown() }
        rule.onNodeWithTag("t9-clipboard-key").performTouchInput { swipeLeft() }
        rule.onNodeWithTag("t9-clipboard-key").performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertTrue((GestureAction.SWITCH_ROUTE to "clipboard") in gestureEvents)
        assertTrue((GestureAction.COPY to "") in gestureEvents)
        assertTrue((GestureAction.CUT to "") in gestureEvents)
        assertTrue((GestureAction.SELECT_ALL to "") in gestureEvents)
        assertTrue((GestureAction.PASTE to "") in gestureEvents)

        // 5. Verify fast middle-area horizontal swipe triggers 9-key <-> 26-key switch
        rule.onNodeWithTag("t9-root").performTouchInput {
            swipeRight(startX = width * 0.30f, endX = width * 0.78f)
        }
        rule.onNodeWithTag("t9-root").performTouchInput {
            swipeLeft(startX = width * 0.75f, endX = width * 0.25f)
        }
        rule.waitForIdle()
        assertEquals("Expected both right and left middle swipes to toggle layout", 2, swipeSwitchedCount)

        // 6. Regression guard: holding still (long-press popup) then sliding horizontally must NOT switch layout
        rule.onNodeWithTag("t9-root").performTouchInput {
            val y = height * 0.40f
            down(androidx.compose.ui.geometry.Offset(width * 0.30f, y))
            advanceEventTime(300L)
            moveTo(androidx.compose.ui.geometry.Offset(width * 0.78f, y))
            up()
        }
        rule.waitForIdle()
        assertEquals("Long-press followed by horizontal slide must not trigger layout switch", 2, swipeSwitchedCount)

        // 7. Verify curated third-party themes are registered AND exposed in ThemeUiState (not filtered by OFFERED_THEMES)
        val thirdParty = KeyboardThemes.themes.filter { it.isThirdParty }
        assertEquals(12, thirdParty.size)
        assertEquals(12, com.kingzcheung.xime.viewmodel.ThemeUiState().colorThemes.count { it.isThirdParty })
        assertEquals("微信主题", KeyboardThemes.getThemeById("tp_wechat").name)
        assertEquals("Gboard 极简", KeyboardThemes.getThemeById("tp_gboard").name)
    }

    @Test
    fun verifyEnglish26KeyBottomRowAndContinuousToggleBar() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)
        SettingsPreferences.setDirectWordCompletionEnabled(app, true)

        val vm = KeyboardViewModel(app)
        val pressedKeys = mutableListOf<String>()
        var swipeSwitchedCount = 0

        rule.setContent {
            val palette = resolveKeyboardPalette("lavender_purple", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
                LocalEnglishNumberRowInToolbarSlot provides true,
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 284.dp)
                            .background(palette.background)
                            .testTag("en-root")
                    ) {
                        KeyboardLayout(
                            onKeyPress = { pressedKeys += it },
                            viewModel = vm,
                            callbacks = KeyboardCallbacks(
                                onKeyPress = { key, _ -> pressedKeys += key },
                                onCandidateSelect = {},
                            ),
                            uiState = KeyboardUiState(
                                isDarkTheme = false,
                                isAsciiMode = true,
                                themeId = "lavender_purple",
                                schemaName = "English",
                                enterKeyText = "发送",
                            ),
                            isAsciiMode = true,
                            modifier = Modifier.swipeSwitchNineAndFull(true) { swipeSwitchedCount++ },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // Capture English 26-key screenshot with Baidu number row & top-only symbols
        System.getenv("CYIME_EN_V2_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("en-root", path)
        }

        // Verify Baidu-style top number row and aligned 26-key English swipe-up symbols/actions
        rule.onNodeWithTag("number-row").assertExists()
        assertEquals("<", KeysConfigHelper.getSwipeUpLabel("q", true))
        assertEquals("=", KeysConfigHelper.getSwipeUpLabel("p", true))
        assertEquals(":", KeysConfigHelper.getSwipeUpLabel("a", true))
        assertEquals("~", KeysConfigHelper.getSwipeUpLabel("l", true))
        assertEquals("全选", KeysConfigHelper.getSwipeUpLabel("z", true))
        assertEquals(GestureAction.SELECT_ALL, KeysConfigHelper.getSwipeUpAction("z", true))
        assertEquals(GestureAction.CUT, KeysConfigHelper.getSwipeUpAction("x", true))
        assertEquals(GestureAction.COPY, KeysConfigHelper.getSwipeUpAction("c", true))
        assertEquals(GestureAction.PASTE, KeysConfigHelper.getSwipeUpAction("v", true))
        assertEquals(GestureAction.LINE_START, KeysConfigHelper.getSwipeUpAction("b", true))
        assertEquals(GestureAction.LINE_END, KeysConfigHelper.getSwipeUpAction("n", true))
        assertEquals(GestureAction.UNDO, KeysConfigHelper.getSwipeUpAction("m", true))

        // Verify 7-key bottom row order in English 26-key
        val xSymbol = rule.onNodeWithTag("mode-slot-1").getUnclippedBoundsInRoot().left.value
        val xLang = rule.onNodeWithTag("qwerty-bottom-language").getUnclippedBoundsInRoot().left.value
        val x123 = rule.onNodeWithTag("qwerty-bottom-123").getUnclippedBoundsInRoot().left.value
        val xSpace = rule.onNodeWithTag("qwerty-bottom-space").getUnclippedBoundsInRoot().left.value
        val xComma = rule.onNodeWithTag("qwerty-bottom-comma").getUnclippedBoundsInRoot().left.value
        val xPeriod = rule.onNodeWithTag("qwerty-bottom-period").getUnclippedBoundsInRoot().left.value
        val xEnter = rule.onNodeWithTag("qwerty-enter-key").getUnclippedBoundsInRoot().left.value
        assertTrue(xSymbol < xLang && xLang < x123 && x123 < xSpace && xSpace < xComma && xComma < xPeriod && xPeriod < xEnter)

        // Indicator bar exists when continuous mode is ON
        rule.onNodeWithTag("english-continuous-indicator", useUnmergedTree = true).assertExists()

        // Short hold (~260ms, no longer requires slow 500ms+ press) toggles continuous mode OFF
        rule.onNodeWithTag("qwerty-bottom-language").performTouchInput {
            down(Offset(width / 2f, height / 2f))
            advanceEventTime(260L)
            up()
        }
        rule.waitForIdle()
        assertFalse(SettingsPreferences.isDirectWordCompletionEnabled(app))
        rule.onNodeWithTag("english-continuous-indicator", useUnmergedTree = true).assertDoesNotExist()

        // Quick tap triggers ime_switch immediately
        pressedKeys.clear()
        rule.onNodeWithTag("qwerty-bottom-language").performClick()
        rule.waitForIdle()
        assertTrue("Quick tap should trigger ime_switch, got $pressedKeys", "ime_switch" in pressedKeys)

        // Single-letter mode (completionOn = false) never chains pendingEnglishText
        val s1 = commitEnglishLetter(CandidateState(), "a", shifted = false, replaceSupported = { true }, completionOn = false) { true }!!
        val s2 = commitEnglishLetter(s1, "b", shifted = false, replaceSupported = { true }, completionOn = false) { true }!!
        assertEquals("", s1.pendingEnglishText)
        assertEquals("", s2.pendingEnglishText)

        // Continuous mode (completionOn = true) chains pendingEnglishText as a word
        val w1 = commitEnglishLetter(CandidateState(), "a", shifted = false, replaceSupported = { true }, completionOn = true) { true }!!
        val w2 = commitEnglishLetter(w1, "b", shifted = false, replaceSupported = { true }, completionOn = true) { true }!!
        assertEquals("ab", w2.pendingEnglishText)

        // Swipe right in middle area of English 26-key toggles layout
        rule.onNodeWithTag("en-root").performTouchInput {
            swipeRight(startX = width * 0.30f, endX = width * 0.78f)
        }
        rule.waitForIdle()
        assertEquals(1, swipeSwitchedCount)
    }

    @Test
    fun verifySymbolPageRemovesLeftModeKeysAndReplacesEnterWithReturn() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        var backCount = 0
        rule.setContent {
            val palette = resolveKeyboardPalette("soft_blue", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 240.dp)
                            .background(palette.background)
                            .testTag("symbol-root")
                    ) {
                        SymbolKeyboardLayout(
                            onSelect = {},
                            onBack = { backCount++ },
                            onNumber = {},
                            backgroundColor = palette.background,
                            textColor = palette.text,
                            accentColor = palette.accent,
                            keyBgColor = palette.key,
                            specialKeyBackgroundColor = palette.function,
                            specialKeyTextColor = palette.functionText,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        System.getenv("CYIME_SYM_V3_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("symbol-root", path)
        }

        // Left 中文/ABC & 123 and bottom-right enter are removed; Return button exists and calls onBack
        rule.onNodeWithTag("mode-slot-1").assertDoesNotExist()
        rule.onNodeWithTag("mode-slot-2").assertDoesNotExist()
        rule.onNodeWithTag("symbol-enter").assertDoesNotExist()
        rule.onNodeWithTag("symbol-return").assertExists()
        rule.onNodeWithTag("symbol-return").performClick()
        rule.waitForIdle()
        assertEquals(1, backCount)
    }

    @Test
    fun verifyNumberPadReturnKeyAndSimpleEditPanel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        val numberKeys = mutableListOf<String>()
        val editActions = mutableListOf<String>()
        val showEdit = mutableStateOf(false)

        rule.setContent {
            val palette = resolveKeyboardPalette("soft_blue", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 240.dp)
                            .background(palette.background)
                            .testTag("v4-root")
                    ) {
                        if (!showEdit.value) {
                            NumberKeyboardLayout(
                                onKeyPress = { numberKeys += it },
                                keyBackgroundColor = palette.key,
                                keyTextColor = palette.text,
                                specialKeyBackgroundColor = palette.function,
                                specialKeyTextColor = palette.functionText,
                                keyboardBackgroundColor = palette.background,
                            )
                        } else {
                            EditKeyboardLayout(
                                onAction = { editActions += it },
                                onBack = {},
                                backgroundColor = palette.background,
                                textColor = palette.text,
                                accentColor = palette.accent,
                                keyBgColor = palette.key,
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        System.getenv("CYIME_NUM_V4_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("v4-root", path)
        }
        rule.onNodeWithTag("number-return-key").assertExists()
        rule.onNodeWithTag("number-return-key").performClick()
        rule.waitForIdle()
        assertEquals(listOf("abc"), numberKeys)

        showEdit.value = true
        rule.waitForIdle()
        System.getenv("CYIME_EDIT_V4_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("v4-root", path)
        }
        rule.onNodeWithTag("editor-select-all").performClick()
        rule.onNodeWithTag("editor-copy").performClick()
        rule.onNodeWithTag("editor-cut").performClick()
        rule.onNodeWithTag("editor-enter").assertDoesNotExist()
        rule.onNodeWithTag("editor-paste").performClick()
        rule.onNodeWithTag("editor-clipboard").performClick()
        rule.onNodeWithTag("editor-home-btn").performClick()
        rule.onNodeWithTag("editor-end-btn").performClick()
        rule.waitForIdle()
        assertTrue("select_all" in editActions)
        assertTrue("copy" in editActions)
        assertTrue("cut" in editActions)
        assertTrue("paste" in editActions)
        assertTrue("clipboard" in editActions)
        assertTrue("line_start" in editActions)
        assertTrue("line_end" in editActions)
    }

    @Test
    fun verifyExpandedCandidatePageReturnRailAndCompactGrid() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        var returnClicks = 0
        var filterClicks = 0
        rule.setContent {
            val palette = resolveKeyboardPalette("soft_blue", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 240.dp)
                            .background(palette.background)
                            .testTag("cand-page-root")
                    ) {
                        CandidatePage(
                            state = CandidatePageState(
                                candidates = listOf(
                                    CandidateEntry("打字", globalIndex = 0),
                                    CandidateEntry("大姨", globalIndex = 1),
                                    CandidateEntry("大一", globalIndex = 2),
                                    CandidateEntry("搭子", globalIndex = 3),
                                    CandidateEntry("大衣", globalIndex = 4),
                                    CandidateEntry("大意", globalIndex = 5),
                                    CandidateEntry("答疑", globalIndex = 6),
                                    CandidateEntry("大专", globalIndex = 7),
                                    CandidateEntry("大致", globalIndex = 8),
                                    CandidateEntry("大战", globalIndex = 9),
                                    CandidateEntry("打着", globalIndex = 10),
                                    CandidateEntry("打针", globalIndex = 11),
                                    CandidateEntry("法医", globalIndex = 12),
                                    CandidateEntry("法子", globalIndex = 13),
                                    CandidateEntry("大戏", globalIndex = 14),
                                    CandidateEntry("法治", globalIndex = 15),
                                ),
                                railPinyinOptions = listOf("da", "fa", "d", "e", "f"),
                                railSelectedPinyinIndex = 0,
                                railAccentColor = palette.accent,
                                backgroundColor = palette.background,
                                textColor = palette.text,
                                keyBackgroundColor = palette.key,
                                matchT9Geometry = true,
                            ),
                            callbacks = CandidatePageCallbacks(
                                onCandidateSelect = {},
                                onToggleSingleCharFilter = { filterClicks++ },
                                onReturn = { returnClicks++ },
                            ),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        System.getenv("CYIME_CAND_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("cand-page-root", path)
        }

        rule.onNodeWithTag("candidate-bottom-bar").assertExists()
        rule.onNodeWithTag("candidate-right-rail").assertDoesNotExist()
        rule.onNodeWithTag("expanded-filter-key").assertExists()
        rule.onNodeWithTag("expanded-page-previous").assertExists()
        rule.onNodeWithTag("expanded-page-next").assertExists()
        rule.onNodeWithTag("expanded-delete-key").assertExists()
        rule.onNodeWithTag("expanded-return-key").assertExists()
        rule.onNodeWithTag("expanded-enter-key").assertDoesNotExist()

        rule.onNodeWithTag("expanded-return-key").performClick()
        rule.onNodeWithTag("expanded-filter-key").performClick()
        rule.waitForIdle()
        assertEquals(1, returnClicks)
        assertEquals(1, filterClicks)
    }

    @Test
    fun verifyEnglishToolbarReplacedByNumberRowWhileChineseKeepsToolbar() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        val candidateState = mutableStateOf(CandidateState())
        val glideState = mutableStateOf<Any?>(null)
        val layoutState = mutableStateOf<KeyboardLayoutState>(KeyboardLayoutState.English)
        val pageState = mutableStateOf<KeyboardPage>(KeyboardPage.Main(MainType.FULL))
        val vm = KeyboardViewModel(app)
        var replaced = false

        rule.setContent {
            replaced = rememberEnglishNumberRowReplacesToolbar(
                page = pageState.value,
                keyboardState = layoutState.value,
                candidatePageExpanded = false,
                handwritingExpanded = false,
                isVoiceMode = false,
                voiceSticky = false,
                arrangePreviewActive = false,
                previewLetterLayout = false,
                inlineSuggestionsEmpty = true,
                candidateState = candidateState,
                glideEnglishPreview = glideState,
            )
            // Also verify Chinese 26-key keeps classic 4 rows (no forced number row under toolbar)
            val palette = resolveKeyboardPalette("soft_blue", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
                LocalEnglishNumberRowInToolbarSlot provides false,
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 240.dp)
                            .background(palette.background)
                            .testTag("zh26-root")
                    ) {
                        KeyboardLayout(
                            onKeyPress = {},
                            viewModel = vm,
                            callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {}),
                            uiState = KeyboardUiState(
                                isDarkTheme = false,
                                isAsciiMode = false,
                                themeId = "soft_blue",
                                schemaName = "拼音",
                                enterKeyText = "发送",
                            ),
                            isAsciiMode = false,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        // 1) English idle/single-letter mode: toolbar hidden and replaced by 1-0 number row
        assertTrue("English idle should replace toolbar with 1-0 row", replaced)
        // 2) Chinese 26-key renders WITHOUT extra number row under toolbar by default
        rule.onNodeWithTag("number-row").assertDoesNotExist()
        System.getenv("CYIME_ZH26_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
            captureNode("zh26-root", path)
        }

        // 3) English continuous mode typing with pending word: candidate bar takes top slot
        candidateState.value = CandidateState(pendingEnglishText = "hello", associationCandidates = listOf("hello", "help"))
        rule.waitForIdle()
        assertFalse("English typing with candidates should show candidate bar", replaced)

        // 4) Return to English idle -> back to 1-0 row replacing toolbar
        candidateState.value = CandidateState()
        rule.waitForIdle()
        assertTrue("English back to idle should restore 1-0 row", replaced)

        // 5) Chinese 26-key / 14-key -> ALWAYS keeps toolbar
        layoutState.value = KeyboardLayoutState.Chinese
        rule.waitForIdle()
        assertFalse("Chinese 26-key/14-key must keep toolbar", replaced)

        // 6) Overlay page (Symbol/Emoji/etc.) -> ALWAYS keeps toolbar
        layoutState.value = KeyboardLayoutState.English
        pageState.value = KeyboardPage.Overlay(OverlayRoute.Symbol, emptyList(), KeyboardPage.Main(MainType.FULL))
        rule.waitForIdle()
        assertFalse("Overlay page must keep toolbar", replaced)
    }

    @Test
    fun verifyFourteenKeyAndCjimeInspiredImprovementsV023() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        // Item 2 & 4: 14-key paired keys allow long-press bubble by default, 26-key single letters stay off,
        // and 14-key horizontal letter swipe defaults to off so swipe switches layout cleanly.
        assertTrue(letterLongPressMenuAllowed("qw", enabled = false))
        assertFalse(letterLongPressMenuAllowed("q", enabled = false))
        assertTrue(letterLongPressMenuAllowed("q", enabled = true))
        assertFalse(KeyboardInputPreferences().fourteenLetterSwipe)

        // Item 3: LayoutSwipeSwitchMemory smartly switches 9/14 <-> 26
        val schemas = listOf("t9_pinyin", "pinyin_14jian", "rime_ice")
        val ui14 = KeyboardUiState(currentSchemaId = "pinyin_14jian", isAsciiMode = false)
        val ui26 = KeyboardUiState(currentSchemaId = "rime_ice", isAsciiMode = false)
        val ui9 = KeyboardUiState(currentSchemaId = "t9_pinyin", isAsciiMode = false)
        LayoutSwipeSwitchMemory.observe(ui26)
        LayoutSwipeSwitchMemory.observe(ui14)
        assertEquals("rime_ice", LayoutSwipeSwitchMemory.targetSchemaForSwipe(KeyboardLayoutState.Chinese, schemas, ui14))
        assertEquals("pinyin_14jian", LayoutSwipeSwitchMemory.targetSchemaForSwipe(KeyboardLayoutState.Chinese, schemas, ui26))
        LayoutSwipeSwitchMemory.observe(ui9)
        assertEquals("rime_ice", LayoutSwipeSwitchMemory.targetSchemaForSwipe(KeyboardLayoutState.T9Pinyin, schemas, ui9))
        assertEquals("t9_pinyin", LayoutSwipeSwitchMemory.targetSchemaForSwipe(KeyboardLayoutState.Chinese, schemas, ui26))

        // Item 5: Question mark suggestion after 吗 / 呢
        val baseAssoc = listOf(AssociationCandidate("不", 10f), AssociationCandidate("好", 9f))
        val afterMa = AssociationManager.withQuestionMarkSuggestion("你吃了吗", baseAssoc, 5)
        assertEquals("？", afterMa[0].text)
        val afterNe = AssociationManager.withQuestionMarkSuggestion("你在干嘛呢", baseAssoc, 5)
        assertEquals("不", afterNe[0].text)
        assertEquals("？", afterNe[1].text)
        val afterNormal = AssociationManager.withQuestionMarkSuggestion("你好", baseAssoc, 5)
        assertFalse(afterNormal.any { it.text == "？" })

        // Item 6: Expanded left rail freezes syllable order on re-ranking within same slot
        val frozen = freezeExpandedRailOrder(
            previousOrder = listOf("ji", "li", "j", "k"),
            liveItems = listOf("li", "ji", "j", "k"),
            isPinyin = true,
        )
        assertEquals(listOf("ji", "li", "j", "k"), frozen)
        val nextSlot = freezeExpandedRailOrder(
            previousOrder = listOf("ji", "li", "j", "k"),
            liveItems = listOf("wo", "w", "o"),
            isPinyin = true,
        )
        assertEquals(listOf("wo", "w", "o"), nextSlot)

        // Item 8: English common-word completion filter
        val filtered = AssociationService.filterCommonEnglishCompletions(
            prefix = "clo",
            candidates = listOf("clo", "close", "cloud", "Closed-Circuit Television", "cloture", "MyCloCustom"),
            rankOf = { w ->
                when (w) {
                    "close" -> 200
                    "cloud" -> 1200
                    "cloture" -> 42000
                    else -> null
                }
            },
            memoryLower = setOf("myclocustom"),
        )
        assertEquals(listOf("clo", "close", "cloud", "MyCloCustom"), filtered)

        // Item 1: Render 14-key preview to verify bottom swipe-down hints are visible while 26-key stays clean
        val vm = KeyboardViewModel(app)
        KeysConfigHelper.setActiveKeyboardSchema("pinyin_14jian")
        try {
            rule.setContent {
                val palette = resolveKeyboardPalette("soft_blue", dark = false)
                CompositionLocalProvider(
                    LocalKeyboardPalette provides palette,
                    LocalKeyboardInputPreferences provides KeyboardInputPreferences(),
                    LocalEnglishNumberRowInToolbarSlot provides false,
                ) {
                    MaterialTheme {
                        Box(
                            Modifier
                                .requiredSize(392.dp, 240.dp)
                                .background(palette.background)
                                .testTag("k14-root")
                        ) {
                            KeyboardLayout(
                                onKeyPress = {},
                                viewModel = vm,
                                callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {}),
                                uiState = ui14.copy(isDarkTheme = false, themeId = "soft_blue", schemaName = "14键", enterKeyText = "发送"),
                                isAsciiMode = false,
                            )
                        }
                    }
                }
            }
            rule.waitForIdle()
            System.getenv("CYIME_K14_SHOT")?.takeIf { it.isNotBlank() }?.let { path ->
                captureNode("k14-root", path)
            }
        } finally {
            KeysConfigHelper.setActiveKeyboardSchema("rime_ice")
        }
    }

    @Test
    fun verifyMergedSwipeMigrationAndEnglishNoSwipeDownV024() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        // 1) Simulate upgrade from pre-v0.2.3 where key_slide_merged = CORNER+KEY_LETTERS was persisted
        val prefs = SettingsPreferences.getPrefsPublic(app)
        prefs.edit()
            .remove(KeyboardInputPreferences.HUIME_MERGED_LETTER_SWIPE_MIGRATED_KEY)
            .putBoolean(KeySlides.SETS_KEY, true)
            .putString(SlideKeyboard.MERGED.prefKey, "CORNER+KEY_LETTERS")
            .putBoolean("fourteen_letter_swipe", true)
            .apply()

        val migrated = KeyboardInputPreferences.read(app)
        assertFalse("Upgrade migration must clear legacy 14-key KEY_LETTERS", KeySlide.KEY_LETTERS in migrated.keySlides[SlideKeyboard.MERGED])
        assertFalse(migrated.forSlideKeyboard(SlideKeyboard.MERGED).fourteenLetterSwipeActive)
        assertTrue(prefs.getBoolean(KeyboardInputPreferences.HUIME_MERGED_LETTER_SWIPE_MIGRATED_KEY, false))

        // If the user explicitly re-enables 14-key horizontal letter swipe later, keep it!
        migrated.withKeySlide(SlideKeyboard.MERGED, KeySlide.KEY_LETTERS).save(app)
        val afterManualEnable = KeyboardInputPreferences.read(app)
        assertTrue("Manual re-enable after migration must persist", KeySlide.KEY_LETTERS in afterManualEnable.keySlides[SlideKeyboard.MERGED])

        // 2) Verify English 26-key completely disables swipe-down on letter keys & 1-0 number row while keeping swipe-up
        val commits = mutableListOf<String>()
        val keyPresses = mutableListOf<String>()
        val vm = KeyboardViewModel(app)
        val enPrefs = KeyboardInputPreferences(reverseSymbolSwipe = true)
            .forSlideKeyboard(SlideKeyboard.OTHER_LETTERS)
        rule.setContent {
            val palette = resolveKeyboardPalette("soft_blue", dark = false)
            CompositionLocalProvider(
                LocalKeyboardPalette provides palette,
                LocalKeyboardInputPreferences provides enPrefs,
                LocalEnglishNumberRowInToolbarSlot provides true,
            ) {
                MaterialTheme {
                    Box(
                        Modifier
                            .requiredSize(392.dp, 260.dp)
                            .background(palette.background)
                    ) {
                        KeyboardLayout(
                            onKeyPress = { keyPresses += it },
                            viewModel = vm,
                            callbacks = KeyboardCallbacks(
                                onKeyPress = { k, _ -> keyPresses += k },
                                onCandidateSelect = {},
                                onCommitText = { commits += it },
                                onNumberRowText = { commits += it },
                            ),
                            uiState = KeyboardUiState(
                                isDarkTheme = false,
                                isAsciiMode = true,
                                themeId = "soft_blue",
                                schemaName = "英文",
                                enterKeyText = "发送",
                            ),
                            isAsciiMode = true,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // Swipe DOWN on English letter 'q' and 'a' and number row '1' -> must NOT commit any symbol!
        rule.onNodeWithTag("qwerty-key:q").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 180f, durationMillis = 120L)
        }
        rule.onNodeWithTag("qwerty-key:a").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 180f, durationMillis = 120L)
        }
        rule.onNodeWithTag("number-row-key:0").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 180f, durationMillis = 120L)
        }
        rule.waitForIdle()
        assertTrue("English 26-key swipe-down must not commit hidden symbols, got=$commits", commits.isEmpty())

        // Swipe UP on English letter 'q' and number row '1' -> must STILL commit '<' and '!'!
        rule.onNodeWithTag("qwerty-key:q").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 180f, durationMillis = 120L)
        }
        rule.onNodeWithTag("number-row-key:0").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 180f, durationMillis = 120L)
        }
        rule.waitForIdle()
        assertEquals(listOf("<", "!"), commits)
    }

    @Test
    fun verifyUnifiedGeometryShiftAndThemesV025() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
        AppFonts.initialize(app)

        // 1) 1:4 five-equal-row height math: 300dp total -> bar = 58.4dp, each of 4 rows = 58.4dp, 5-row English = 58.4dp
        val bar300 = unifiedCandidateBarHeightDp(panelHeightDp = 300f, scale = 1f)
        assertEquals(58.4f, bar300, 0.01f)
        val fourRowEach = (300f - bar300 - 8f) / 4f
        val fiveRowEach = (300f - 8f) / 5f
        assertEquals(fiveRowEach, fourRowEach, 0.01f)

        // 2) Shift 3-state cycle without 300ms timeout: OFF -> SINGLE -> CAPS -> OFF
        val shift = KeyboardShiftState()
        assertEquals(ShiftMode.OFF, shift.mode.value)
        shift.singleTap()
        assertEquals(ShiftMode.SINGLE, shift.mode.value)
        shift.singleTap()
        assertEquals(ShiftMode.CAPS, shift.mode.value)
        shift.singleTap()
        assertEquals(ShiftMode.OFF, shift.mode.value)

        // 3) Theme contrast guard on 复古撞色 (tp_versa) in both Light & Dark modes
        var versaLightBg = Color.Unspecified
        var versaLightOnBg = Color.Unspecified
        var versaLightCard = Color.Unspecified
        var versaLightOnSurf = Color.Unspecified
        var versaDarkBg = Color.Unspecified
        var versaDarkOnBg = Color.Unspecified
        var versaDarkCard = Color.Unspecified
        var versaDarkOnSurf = Color.Unspecified

        val modeState = mutableStateOf("t9_dark")
        val zhCommits = mutableListOf<String>()
        val vm = KeyboardViewModel(app)
        val t9Controller = mock<T9InputController> {
            on { leftPanelState } doReturn T9InputController.LeftPanelState.IDLE
            on { firstOptions } doReturn emptyList()
        }
        val t9CandidateState = mutableStateOf(CandidateState())
        val basePrefs = KeyboardInputPreferences(reverseSymbolSwipe = true)

        rule.setContent {
            val mode = modeState.value
            val isDark = mode.contains("dark")
            val themeId = if (mode.startsWith("versa")) "tp_versa" else "soft_blue"
            val palette = resolveKeyboardPalette(themeId, dark = isDark)
            val totalH = 300f
            val barH = unifiedCandidateBarHeightDp(totalH, 1f)

            XimeTheme(darkTheme = isDark, themeId = themeId) {
                if (mode == "versa_light") {
                    versaLightBg = MaterialTheme.colorScheme.background
                    versaLightOnBg = MaterialTheme.colorScheme.onBackground
                    versaLightCard = MaterialTheme.colorScheme.surfaceContainerLow
                    versaLightOnSurf = MaterialTheme.colorScheme.onSurface
                } else if (mode == "versa_dark") {
                    versaDarkBg = MaterialTheme.colorScheme.background
                    versaDarkOnBg = MaterialTheme.colorScheme.onBackground
                    versaDarkCard = MaterialTheme.colorScheme.surfaceContainerLow
                    versaDarkOnSurf = MaterialTheme.colorScheme.onSurface
                }
                CompositionLocalProvider(
                    LocalKeyboardPalette provides palette,
                    LocalKeyboardInputPreferences provides basePrefs,
                    LocalTargetCandidateBarHeightDp provides barH,
                    LocalEnglishNumberRowInToolbarSlot provides (mode == "en26_dark" || mode == "en26_light_caps"),
                ) {
                    Box(
                        Modifier
                            .requiredSize(392.dp, totalH.dp)
                            .background(palette.background)
                            .testTag("v025-root")
                    ) {
                        when (mode) {
                            "t9_dark", "t9_light" -> Column(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxWidth().height(barH.dp).background(palette.background), contentAlignment = Alignment.Center) {
                                    Text("工具栏（1/5 等高）", color = palette.candidateText)
                                }
                                T9KeyboardLayout(
                                    onKeyPress = {},
                                    callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {}),
                                    uiState = KeyboardUiState(
                                        currentSchemaId = "t9_pinyin",
                                        isDarkTheme = isDark,
                                        isAsciiMode = false,
                                        themeId = themeId,
                                        schemaName = "九键",
                                        enterKeyText = "发送",
                                    ),
                                    t9Controller = t9Controller,
                                    candidateState = t9CandidateState,
                                    keyBackgroundColor = palette.key,
                                    keyTextColor = palette.text,
                                    specialKeyBackgroundColor = palette.function,
                                    specialKeyTextColor = palette.functionText,
                                    bubbleBackgroundColor = palette.function,
                                    keyboardBackgroundColor = palette.background,
                                    accentColor = palette.accent,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            "k14_dark" -> Column(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxWidth().height(barH.dp).background(palette.background), contentAlignment = Alignment.Center) {
                                    Text("工具栏（1/5 等高）", color = palette.candidateText)
                                }
                                KeyboardLayout(
                                    onKeyPress = {},
                                    viewModel = vm,
                                    callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {}),
                                    uiState = KeyboardUiState(
                                        currentSchemaId = "pinyin_14jian",
                                        isDarkTheme = true,
                                        isAsciiMode = false,
                                        themeId = themeId,
                                        schemaName = "14键",
                                        enterKeyText = "发送",
                                    ),
                                    isAsciiMode = false,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            "zh26_dark" -> Column(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxWidth().height(barH.dp).background(palette.background), contentAlignment = Alignment.Center) {
                                    Text("工具栏（1/5 等高）", color = palette.candidateText)
                                }
                                KeyboardLayout(
                                    onKeyPress = {},
                                    viewModel = vm,
                                    callbacks = KeyboardCallbacks(
                                        onKeyPress = { _, _ -> },
                                        onCandidateSelect = {},
                                        onCommitText = { zhCommits += it },
                                    ),
                                    uiState = KeyboardUiState(
                                        currentSchemaId = "rime_ice",
                                        isDarkTheme = true,
                                        isAsciiMode = false,
                                        themeId = themeId,
                                        schemaName = "26键",
                                        enterKeyText = "发送",
                                    ),
                                    isAsciiMode = false,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            "en26_dark", "en26_light_caps" -> KeyboardLayout(
                                onKeyPress = {},
                                viewModel = vm,
                                callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {}),
                                uiState = KeyboardUiState(
                                    currentSchemaId = "rime_ice",
                                    isDarkTheme = isDark,
                                    isAsciiMode = true,
                                    themeId = themeId,
                                    schemaName = "英文",
                                    enterKeyText = "发送",
                                ),
                                isAsciiMode = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                            "en26_cand_dark" -> Column(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxWidth().height(barH.dp).background(palette.background), contentAlignment = Alignment.Center) {
                                    Text("s  |  so  |  she  |  still  |  see  |  some", color = palette.candidateText)
                                }
                                KeyboardLayout(
                                    onKeyPress = {},
                                    viewModel = vm,
                                    callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {}),
                                    uiState = KeyboardUiState(
                                        currentSchemaId = "rime_ice",
                                        isDarkTheme = true,
                                        isAsciiMode = true,
                                        themeId = themeId,
                                        schemaName = "英文",
                                        enterKeyText = "发送",
                                    ),
                                    isAsciiMode = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            "num_dark" -> Column(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxWidth().height(barH.dp).background(palette.background), contentAlignment = Alignment.Center) {
                                    Text("工具栏（1/5 等高）", color = palette.candidateText)
                                }
                                NumberKeyboardLayout(
                                    onKeyPress = {},
                                    keyBackgroundColor = palette.key,
                                    keyTextColor = palette.text,
                                    specialKeyBackgroundColor = palette.function,
                                    specialKeyTextColor = palette.functionText,
                                    bubbleBackgroundColor = palette.function,
                                    keyboardBackgroundColor = palette.background,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            "edit_dark" -> Column(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxWidth().height(barH.dp).background(palette.background), contentAlignment = Alignment.Center) {
                                    Text("工具栏（1/5 等高）", color = palette.candidateText)
                                }
                                EditKeyboardLayout(
                                    onAction = {},
                                    onBack = {},
                                    backgroundColor = palette.background,
                                    textColor = palette.text,
                                    accentColor = palette.accent,
                                    keyBgColor = palette.key,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        val outDir = System.getenv("CYIME_V025_DIR")?.takeIf { it.isNotBlank() }?.let { java.io.File(it).apply { mkdirs() } }
        fun shot(name: String) {
            outDir?.let { captureNode("v025-root", java.io.File(it, "$name.png").absolutePath) }
        }

        // Measure & capture T9 Dark
        KeysConfigHelper.setActiveKeyboardSchema("t9_pinyin")
        modeState.value = "t9_dark"
        rule.waitForIdle()
        val t9Lang = rule.onNodeWithTag("t9-bottom-language").getUnclippedBoundsInRoot()
        val t9Space = rule.onNodeWithTag("t9-bottom-space").getUnclippedBoundsInRoot()
        val t9Period = rule.onNodeWithTag("t9-bottom-period").getUnclippedBoundsInRoot()
        shot("dark_t9")

        // Measure & capture 14-key Dark
        KeysConfigHelper.setActiveKeyboardSchema("pinyin_14jian")
        modeState.value = "k14_dark"
        rule.waitForIdle()
        val k14Lang = rule.onNodeWithTag("qwerty-bottom-language").getUnclippedBoundsInRoot()
        val k14Space = rule.onNodeWithTag("qwerty-bottom-space").getUnclippedBoundsInRoot()
        val k14Period = rule.onNodeWithTag("qwerty-bottom-period").getUnclippedBoundsInRoot()
        shot("dark_k14")

        // Measure & capture Chinese 26-key Dark + verify Chinese 26-key swipe-down is DISABLED!
        KeysConfigHelper.setActiveKeyboardSchema("rime_ice")
        modeState.value = "zh26_dark"
        rule.waitForIdle()
        val zh26Lang = rule.onNodeWithTag("qwerty-bottom-language").getUnclippedBoundsInRoot()
        val zh26Space = rule.onNodeWithTag("qwerty-bottom-space").getUnclippedBoundsInRoot()
        val zh26Period = rule.onNodeWithTag("qwerty-bottom-period").getUnclippedBoundsInRoot()
        rule.onNodeWithTag("qwerty-key:q").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 180f, durationMillis = 120L)
        }
        rule.onNodeWithTag("qwerty-key:a").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 180f, durationMillis = 120L)
        }
        rule.waitForIdle()
        assertTrue("Chinese 26-key swipe-down must be disabled, got=$zhCommits", zhCommits.isEmpty())
        shot("dark_zh26")

        // Measure & capture English 26-key (1-0 row) Dark
        modeState.value = "en26_dark"
        rule.waitForIdle()
        val en26Lang = rule.onNodeWithTag("qwerty-bottom-language").getUnclippedBoundsInRoot()
        val en26Space = rule.onNodeWithTag("qwerty-bottom-space").getUnclippedBoundsInRoot()
        val en26Period = rule.onNodeWithTag("qwerty-bottom-period").getUnclippedBoundsInRoot()
        shot("dark_en26")

        // Measure & capture English 26-key (candidates bar) Dark
        modeState.value = "en26_cand_dark"
        rule.waitForIdle()
        val enCandSpace = rule.onNodeWithTag("qwerty-bottom-space").getUnclippedBoundsInRoot()
        shot("dark_en26_cand")

        // Capture Number Dark & Edit Dark
        modeState.value = "num_dark"
        rule.waitForIdle()
        shot("dark_num")
        modeState.value = "edit_dark"
        rule.waitForIdle()
        shot("dark_edit")

        // Capture Light English 26-key in CAPS mode (verify top-left dot renders!)
        vm.singleTapShift()
        vm.singleTapShift()
        assertEquals(ShiftMode.CAPS, vm.shiftMode.value)
        modeState.value = "en26_light_caps"
        rule.waitForIdle()
        rule.onNodeWithTag("shift-caps-dot").assertExists()
        shot("light_en26_caps")

        // Verify 复古撞色 (tp_versa) contrast in Light & Dark Settings theme
        modeState.value = "versa_light"
        rule.waitForIdle()
        assertTrue("tp_versa light onBackground contrast >= 4.5",
            ColorUtils.calculateContrast(versaLightOnBg.toArgb(), versaLightBg.toArgb()) >= 4.5)
        assertTrue("tp_versa light onSurface on card contrast >= 4.5",
            ColorUtils.calculateContrast(versaLightOnSurf.toArgb(), versaLightCard.toArgb()) >= 4.5)
        modeState.value = "versa_dark"
        rule.waitForIdle()
        assertTrue("tp_versa dark onBackground contrast >= 4.5",
            ColorUtils.calculateContrast(versaDarkOnBg.toArgb(), versaDarkBg.toArgb()) >= 4.5)
        assertTrue("tp_versa dark onSurface on card contrast >= 4.5",
            ColorUtils.calculateContrast(versaDarkOnSurf.toArgb(), versaDarkCard.toArgb()) >= 4.5)

        // HARD PIXEL ALIGNMENT ASSERTIONS across T9, 14-key, zh-26, en-26 (idle & candidates)!
        assertEquals("T9 vs zh26 bottom language left", zh26Lang.left.value, t9Lang.left.value, 1.0f)
        assertEquals("T9 vs zh26 bottom language right", zh26Lang.right.value, t9Lang.right.value, 1.0f)
        assertEquals("T9 vs zh26 bottom space left", zh26Space.left.value, t9Space.left.value, 1.0f)
        assertEquals("T9 vs zh26 bottom space right", zh26Space.right.value, t9Space.right.value, 1.0f)
        assertEquals("T9 vs zh26 bottom period left", zh26Period.left.value, t9Period.left.value, 1.0f)
        assertEquals("T9 vs zh26 bottom period right", zh26Period.right.value, t9Period.right.value, 1.0f)
        assertEquals("14-key vs zh26 bottom space left", zh26Space.left.value, k14Space.left.value, 1.0f)
        assertEquals("14-key vs zh26 bottom space right", zh26Space.right.value, k14Space.right.value, 1.0f)
        assertEquals("14-key vs zh26 bottom lang left", zh26Lang.left.value, k14Lang.left.value, 1.0f)
        assertEquals("14-key vs zh26 bottom period right", zh26Period.right.value, k14Period.right.value, 1.0f)
        assertEquals("en26 vs zh26 bottom space top", zh26Space.top.value, en26Space.top.value, 1.0f)
        assertEquals("en26 vs zh26 bottom space bottom", zh26Space.bottom.value, en26Space.bottom.value, 1.0f)
        assertEquals("en26 vs zh26 bottom lang left", zh26Lang.left.value, en26Lang.left.value, 1.0f)
        assertEquals("en26 vs zh26 bottom period right", zh26Period.right.value, en26Period.right.value, 1.0f)
        assertEquals("en26 candidates vs en26 idle bottom space top", en26Space.top.value, enCandSpace.top.value, 1.0f)
        assertEquals("en26 candidates vs en26 idle bottom space bottom", en26Space.bottom.value, enCandSpace.bottom.value, 1.0f)
    }
}
