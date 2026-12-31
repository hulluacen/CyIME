package com.kingzcheung.xime.ui.keyboard

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.keyboard.KeyboardPage
import com.kingzcheung.xime.keyboard.MainType
import com.kingzcheung.xime.service.CandidateState

/**
 * 英文 26 键主界面空闲/单字母输入时为 true：隐藏顶部工具栏，由全高 `1–0` 数字行原地顶替工具栏空间，
 * 让五排按键（1–0、q–p、a–l、z–m、底行）等高拉伸；中文 26 键与 14 键始终为 false（保留原顶部工具栏）。
 */
internal val LocalEnglishNumberRowInToolbarSlot = staticCompositionLocalOf { false }

/**
 * 判断当前是否由英文 26 键的顶部 `1–0` 数字行接管工具栏区域：
 * - 仅在英文 26 键主键盘页生效（中文 26 键、14 键、九键、符号/表情/数字面板绝不隐藏工具栏）；
 * - 英文连打模式出候选词、或有验证码/剪贴板/语音/滑行预览时自动让位给顶栏，上屏后原地切回 `1–0`。
 */
@Composable
internal fun rememberEnglishNumberRowReplacesToolbar(
    page: KeyboardPage,
    keyboardState: KeyboardLayoutState,
    candidatePageExpanded: Boolean,
    handwritingExpanded: Boolean,
    isVoiceMode: Boolean,
    voiceSticky: Boolean,
    arrangePreviewActive: Boolean,
    previewLetterLayout: Boolean,
    inlineSuggestionsEmpty: Boolean,
    candidateState: State<CandidateState>,
    glideEnglishPreview: State<*>,
): Boolean {
    val eligible = page == KeyboardPage.Main(MainType.FULL) &&
        keyboardState is KeyboardLayoutState.English &&
        !candidatePageExpanded &&
        !handwritingExpanded &&
        !isVoiceMode &&
        !voiceSticky &&
        !arrangePreviewActive &&
        !previewLetterLayout &&
        inlineSuggestionsEmpty
    if (!eligible) return false
    val hasActiveBarContent = remember(candidateState, glideEnglishPreview) {
        derivedStateOf {
            val cs = candidateState.value
            val hasEnglishCandidates =
                (cs.pendingEnglishText.isNotEmpty() && !cs.englishFirstCompletionPending) ||
                    cs.isComposing ||
                    cs.candidates.isNotEmpty() ||
                    cs.associationCandidates.isNotEmpty() ||
                    cs.isShowingRecentClipboard ||
                    cs.smsVerificationCode != null ||
                    cs.clipboardImage != null
            glideEnglishPreview.value != null || hasEnglishCandidates
        }
    }
    return !hasActiveBarContent.value
}

/**
 * 「数字行」（设置 → 键盘布局 → 数字键盘，默认关）：26 键、14 键字母上方加一排，键和顺序在「按键符号 → 数字行」里改。
 * 键盘总高度不变，数字行比字母行矮一点（字母行的 [NUMBER_ROW_HEIGHT_WEIGHT]），字母键少缩一些。
 */
internal const val NUMBER_ROW_HEIGHT_WEIGHT = 0.85f

/** 数字行占几排高：默认矮一点；开了「数字行和字母一样高」（#444，默认关）就是整排。 */
internal fun numberRowHeightWeight(fullHeight: Boolean): Float = if (fullHeight) 1f else NUMBER_ROW_HEIGHT_WEIGHT

/** 分体中缝按行登记位置（[SplitGapSpacer]）；字母行用 0-3，数字行用一个不会撞上的行号。 */
internal const val NUMBER_ROW_SPLIT_ROW = 9

/** 这张字母键盘要不要数字行：注音（大千）首排本身就是数字位，不再加。 */
internal fun numberRowShown(setting: Boolean, zhuyin: Boolean): Boolean = setting && !zhuyin

/** 分体时左半的键数：一半归左手，单数时多出的一个给右手；不分体或只有一个键时 -1。 */
internal fun numberRowSplitAt(count: Int, split: Boolean): Int = if (split && count >= 2) count / 2 else -1

/**
 * 每个键的份数：不分体时平分整行；分体时左右两半各占一半宽，中缝和字母行的中缝对齐，
 * 键数是单数也不会把缝挤偏。
 */
internal fun numberRowSpans(count: Int, splitAt: Int): List<Float> =
    if (splitAt !in 1 until count) List(count) { 1f }
    else List(count) { index -> if (index < splitAt) 1f / splitAt else 1f / (count - splitAt) }

/** 百度风格顶部数字行上滑符号：1~0 对应 ! @ # ¥ % …… — * ( ) */
private val NUMBER_SHIFT_SYMBOLS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    .zip(listOf("!", "@", "#", "¥", "%", "……", "—", "*", "(", ")"))
    .toMap()

/**
 * 数字行键上滑、下滑输入的符号：和电脑键帽一样，1 上是 !，……，0 上是 )（11-15 起不画在键上，见 [NumberKeyRow]）。跟着数字走，「按键符号 → 数字行」里改了顺序也不变；
 * 不是数字的格子（自己加的符号、短语）没有角标。开了数字行，这些符号从 26 键第一排挪到这里（用户 11-01 定）。
 */
internal fun numberRowShiftSymbol(key: String): String? = NUMBER_SHIFT_SYMBOLS[key]

/**
 * 数字键长按菜单（与 `123` 数字键盘、`!@#` 常用符号页首排共用 [KeyLongPressCatalog.digitMenu]）：
 * 原地松手输出上标（`¹`～`⁹`、`⁰`），左右横滑选同分子预组分数；自己加进数字行的符号或短语返回 null。
 */
internal fun numberRowLongPressItems(
    key: String,
    colIndex: Int = key.toIntOrNull()?.let { if (it == 0) 9 else it - 1 } ?: 0,
    colCount: Int = 10,
): List<String>? = KeyLongPressCatalog.digitMenu(key, colIndex, colCount)?.items

/**
 * 数字行的一排键：点按把键上写的原样上屏（[onInput]，不按序号选候选）；
 * 打着中文时先上屏高亮的候选再接数字（11-21，见 ImeTextCommit.literalSubmission）。字母键角标的数字不一样，
 * 接在打的字母后面（12-19），所以 [onInput] 单走 KeyboardCallbacks.onNumberRowText。
 * 键上不画角标（用户 11-15）；数字键长按弹出 [KeyLongPressCatalog.digitMenu]，默认居中选中上标，挪到哪格松手输入哪格，
 * 按多久和「长按输入」设的一样。上滑、下滑照旧输入 [numberRowShiftSymbol]，只是不画出来。
 */
@Composable
internal fun NumberKeyRow(
    keys: List<String>,
    splitAt: Int,
    splitGap: Dp,
    keyBackgroundColor: Color,
    keyTextColor: Color,
    shadowEnabled: Boolean,
    shadowElevation: Dp,
    shadowShapeRadius: Dp,
    onInput: (String) -> Unit,
    onKeyPressDown: ((String) -> Unit)?,
    onKeyRelease: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    /** 长按菜单和按键气泡画在键盘上（[KeyboardLayout] 的 processSwipeState）；null 时不画。 */
    onSwipeStateChange: ((SwipeState, Rect) -> Unit)? = null,
    /** 是否允许数字行下滑输入角标符号；英文 26 键禁用下滑，仅保留上滑与长按。 */
    allowSwipeDown: Boolean = true,
) {
    val longPressMs = LocalKeyboardInputPreferences.current.symbolLongPressMs
    val spans = numberRowSpans(keys.size, splitAt)
    Row(modifier.fillMaxWidth().testTag("number-row")) {
        keys.forEachIndexed { index, key ->
            if (index == splitAt) SplitGapSpacer(NUMBER_ROW_SPLIT_ROW, splitGap)
            val shift = numberRowShiftSymbol(key)
            val commitShift: ((String) -> Unit)? = shift?.let { symbol -> { _: String -> onInput(symbol) } }
            val menu = KeyLongPressCatalog.digitMenu(key, index, keys.size)
            val extraAscii = when (key) {
                "4" -> "$"
                "6" -> "^"
                "7" -> "&"
                else -> null
            }
            val longPressItems = menu?.items?.let { items ->
                if (extraAscii != null && extraAscii !in items) listOf(extraAscii) + items else items
            }
            SwipeableKeyButton(
                text = key,
                isTypingKey = key.singleOrNull()?.isDigit() == true,
                onClick = { onInput(key) },
                onSwipe = commitShift,
                onSwipeDown = if (allowSwipeDown) commitShift else null,
                // 对齐百度英文键盘数字行：顶部直接显示上滑符号（! @ # ¥ % …… — * ( )），不再显示上标数字。
                swipeText = shift,
                swipeUpKeyLabel = shift,
                symbolInputText = shift,
                badgeText = null,
                longPressItems = longPressItems,
                longPressCenterItems = menu?.centerItems.orEmpty(),
                longPressFixedOrder = true,
                longPressMenuFirst = menu != null,
                onLongPressSelect = onInput,
                longPressTimeoutMillis = longPressMs,
                onSwipeStateChange = onSwipeStateChange,
                backgroundColor = keyBackgroundColor,
                textColor = keyTextColor,
                modifier = Modifier.weight(spans[index]).testTag("number-row-key:$index"),
                onPress = { onKeyPressDown?.invoke(key) },
                onRelease = { onKeyRelease?.invoke(key) },
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
            )
        }
    }
}
