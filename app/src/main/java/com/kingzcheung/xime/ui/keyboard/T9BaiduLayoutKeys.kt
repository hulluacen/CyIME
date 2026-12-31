package com.kingzcheung.xime.ui.keyboard

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.twotone.Assignment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.keyboard.GestureAction
import com.kingzcheung.xime.service.CandidateState
import com.kingzcheung.xime.settings.InputModes
import com.kingzcheung.xime.settings.InputScheme
import com.kingzcheung.xime.settings.LayoutKind
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.i18n.UiToast
import com.kingzcheung.xime.ui.theme.KeyShapes
import com.kingzcheung.xime.ui.theme.LocalKeyboardPalette
import com.kingzcheung.xime.viewmodel.KeyboardUiState
import com.kingzcheung.xime.viewmodel.ShiftMode
import kotlin.math.abs

/**
 * 计算全角中文标点（如 ， 。 、 ； ： ？ ！）的字形墨迹水平居中偏移（px）。
 * 中文字体的全角标点把实际墨迹画在字符框左半侧，直接居中字符框会导致肉眼明显偏左；
 * 通过 Paint.getTextBounds 测出实际墨迹中心与字符前进宽度中心的差值，仅对单字符标点做精确水平补偿，
 * 让九键/笔画/展开候选左栏的标点与数字键盘左栏（+ - * /）在视觉中轴线上严格对齐。
 */
@Composable
internal fun rememberOpticalCenterOffsetPx(text: String, fontSizeSp: Float): Float {
    val density = LocalDensity.current
    return remember(text, fontSizeSp, density.density, density.fontScale) {
        if (text.length != 1) return@remember 0f
        val ch = text[0]
        if (ch !in "，。、；：？！…～·—‘’“”（）【】《》") return@remember 0f
        val paint = android.graphics.Paint().apply {
            textSize = fontSizeSp * density.density * density.fontScale
            isAntiAlias = true
        }
        val advance = paint.measureText(text)
        if (advance <= 0f) return@remember 0f
        val bounds = android.graphics.Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        if (bounds.width() <= 0) return@remember 0f
        val glyphCenter = bounds.left + bounds.width() / 2f
        val boxCenter = advance / 2f
        (boxCenter - glyphCenter).coerceIn(-advance * 0.45f, advance * 0.45f)
    }
}

/**
 * 九键自定义底行权重（中段 5 键，总和严格等于 [NineGridFrame.MAIN] = 3.64f）。
 * 配合左栏 `!@#`（0.68f）与右栏回车（0.68f），组成完整 7 键底行。
 */
internal object T9BaiduBottomWeights {
    const val LANGUAGE = 0.57f
    const val NUMBER = 0.57f
    const val SPACE = 1.36f
    const val COMMA = 0.53f
    const val PERIOD = 0.53f
    // Total = 3.56f == NineGridFrame.MAIN
}

/**
 * 26 键（中/英）统一 7 键底行权重（与九键 7 键底行位置一一对应，总和 = 5.0f）：
 * `!@#` | `中/abc(连打小横)` | `123` | `空格` | `,` | `.` | `回车`
 */
internal object QwertyBaiduBottomWeights {
    const val SYMBOL = 0.72f
    const val LANGUAGE = 0.57f
    const val NUMBER = 0.57f
    const val SPACE = 1.36f
    const val COMMA = 0.53f
    const val PERIOD = 0.53f
    const val ENTER = 0.72f
    // Total = 5.00f (exact match with T9 7-key bottom row!)
}

/**
 * 智能记住最近使用的「精简键盘（9 键或 14 键合并键）」与「26 键全拼」，
 * 在键盘中间左右滑时自动在「9/14 键 ↔ 26 键」之间互切：
 * - 平时用 9 键：横滑 = 9 键 ↔ 26 键；
 * - 切到 14 键后：横滑自动变成 14 键 ↔ 26 键，不再把 14 键滑丢。
 */
internal object LayoutSwipeSwitchMemory {
    @Volatile
    var lastCompactSchemaId: String = "t9_pinyin"

    @Volatile
    var lastQwertySchemaId: String = "rime_ice"

    fun observe(uiState: KeyboardUiState) {
        val id = uiState.currentSchemaId
        if (id.isBlank()) return
        if (isT9Schema(id) || (!uiState.isAsciiMode && uiState.inputProfile.layout.kind == LayoutKind.MERGED)) {
            lastCompactSchemaId = id
        } else if (!uiState.isAsciiMode &&
            uiState.inputProfile.layout.kind == LayoutKind.ALPHABETIC &&
            id != InputModes.ENGLISH &&
            id != InputModes.ENGLISH_WORDS
        ) {
            lastQwertySchemaId = id
        }
    }

    fun targetSchemaForSwipe(
        keyboardState: KeyboardLayoutState,
        availableSchemaIds: List<String>,
        uiState: KeyboardUiState? = null,
    ): String {
        val isCompactNow = keyboardState is KeyboardLayoutState.T9Pinyin ||
            (uiState != null && !uiState.isAsciiMode && uiState.inputProfile.layout.kind == LayoutKind.MERGED)
        return if (!isCompactNow) {
            availableSchemaIds.firstOrNull { it == lastCompactSchemaId }
                ?: availableSchemaIds.firstOrNull { isT9Schema(it) }
                ?: lastCompactSchemaId
        } else {
            availableSchemaIds.firstOrNull { it == lastQwertySchemaId }
                ?: availableSchemaIds.firstOrNull {
                    !isT9Schema(it) &&
                        !isStrokeSchema(it) &&
                        !isHandwritingSchema(it) &&
                        it != InputModes.ENGLISH &&
                        it != InputModes.ENGLISH_WORDS &&
                        it != lastCompactSchemaId
                }
                ?: lastQwertySchemaId
        }
    }
}

/**
 * 键盘中间主体区左右横滑切换 9 键 ↔ 26 键（中英文均支持）：
 * - 起始落点限定在中间主键区（x ∈ [14%W, 86%W]，y ∈ [0%, 74%H]），
 *   自然避开左符号栏、右列删除/剪贴板四向键以及整个底行空格/标点/中英键。
 * - 当开启滑行输入、拂动、键上手写或整键盘滑动移光标时自动礼让，不抢手势。
 */
internal fun Modifier.swipeSwitchNineAndFull(
    enabled: Boolean,
    onToggle: () -> Unit,
): Modifier = composed {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentToggle by rememberUpdatedState(onToggle)
    val view = LocalView.current
    this.pointerInput(Unit) {
        val thresholdPx = 64.dp.toPx()
        val moveSlopPx = 16.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!currentEnabled || ActiveLongPressPopupGuard.active) return@awaitEachGesture
            val w = size.width.toFloat()
            val h = size.height.toFloat()
            if (w <= 0f || h <= 0f) return@awaitEachGesture
            // 仅在中间主键区起手，避开左右侧功能列和底行
            val inMiddleArea = down.position.x in (w * 0.14f)..(w * 0.86f) &&
                down.position.y in 0f..(h * 0.74f)
            if (!inMiddleArea) return@awaitEachGesture

            val startPos = down.position
            val downTime = down.uptimeMillis
            var startedMoving = false
            var triggered = false
            var aborted = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                // 多指并发快速连打或已弹出长按选字浮窗时，不触发布局切换
                if (event.changes.count { it.pressed } > 1 || ActiveLongPressPopupGuard.active) {
                    aborted = true
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (triggered) {
                    change.consume()
                    if (!change.pressed) break
                    continue
                }
                if (!aborted) {
                    val dx = change.position.x - startPos.x
                    val dy = change.position.y - startPos.y
                    val elapsed = change.uptimeMillis - downTime
                    if (!startedMoving) {
                        if (abs(dx) > moveSlopPx || abs(dy) > moveSlopPx) {
                            // 先原地长按超过 220ms 再左右拖动（典型场景：长按弹出字母/符号气泡后左右选字），绝不切键盘
                            if (elapsed > 220L) {
                                aborted = true
                            } else {
                                startedMoving = true
                            }
                        } else if (elapsed > 220L) {
                            aborted = true
                        }
                    }
                    if (!aborted && elapsed > 480L) {
                        aborted = true
                    }
                    if (!aborted) {
                        if (abs(dy) > thresholdPx * 0.7f && abs(dy) >= abs(dx)) {
                            aborted = true
                        } else if (abs(dx) >= thresholdPx && abs(dx) > abs(dy) * 2.2f) {
                            triggered = true
                            change.consume()
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            currentToggle()
                        }
                    }
                }
                if (!change.pressed) break
            }
        }
    }
}

@Composable
internal fun T9BaiduBottomRow(
    uiState: KeyboardUiState,
    candidateState: State<CandidateState>,
    callbacks: KeyboardCallbacks,
    onKeyPress: (String) -> Unit,
    onKeyPressDown: ((String) -> Unit)?,
    commitDirect: (String) -> Unit,
    onSwipeStateChange: ((SwipeState, Rect) -> Unit)?,
    ctrlTargets: ShiftSlideTargets,
    onCtrlShortcut: ((Char) -> Unit)?,
    keyBackgroundColor: Color,
    keyTextColor: Color,
    specialKeyBackgroundColor: Color,
    specialKeyTextColor: Color,
    shadowEnabled: Boolean,
    shadowElevation: Dp,
    shadowShapeRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val foldHalf = LocalT9SplitHalf.current
    val typing by remember(candidateState) {
        androidx.compose.runtime.derivedStateOf {
            candidateState.value.let { it.isComposing || it.inputText.isNotEmpty() || it.preeditText.isNotEmpty() }
        }
    }
    val punctuationFull = LocalKeyboardPunctuation.current?.full ?: !uiState.isAsciiMode
    val commaPrimary = if (punctuationFull) "，" else ","
    val commaAlternate = if (punctuationFull) "、" else ";"
    val commaLongPress = if (punctuationFull) listOf("、", "：", "；", "！", "？", "…") else listOf(";", ":", "!", "?", "'", "\"")
    val periodPrimary = if (punctuationFull) "。" else "."
    val periodAlternate = if (punctuationFull) "？" else "?"
    val periodLongPress = if (punctuationFull) listOf("？", "！", "～", "…", "“", "”") else listOf("?", "!", "~", "-", "/", "@")
    val longPressMs = LocalKeyboardInputPreferences.current.symbolLongPressMs
    val languageLabel = if (uiState.isAsciiMode) "En/中" else "中/En"

    Row(modifier = modifier.fillMaxWidth().testTag("t9-baidu-bottom-row")) {
        // 1. 中/En 切换键（位于左下 !@# 右侧，点按切换中英，长按弹出语言列表）
        LanguageKeyButton(
            languageLabel = languageLabel,
            onClick = { onKeyPress("ime_switch") },
            backgroundColor = specialKeyBackgroundColor,
            textColor = specialKeyTextColor,
            fontSize = 13.sp,
            modifier = Modifier.weight(T9BaiduBottomWeights.LANGUAGE).testTag("t9-bottom-language"),
            onPress = { onKeyPressDown?.invoke("ime_switch") },
            shadowEnabled = shadowEnabled,
            shadowElevation = shadowElevation,
            shadowShapeRadius = shadowShapeRadius,
        )

        // 2. 123 数字键盘入口（分体九键时收起，宽度让给空格）
        if (!foldHalf) {
            KeyboardModeKey(
                slot = 2,
                onKeyPress = onKeyPress,
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier.weight(T9BaiduBottomWeights.NUMBER).testTag("t9-bottom-123"),
                onKeyPressDown = onKeyPressDown,
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
                ctrlTargets = ctrlTargets,
                onCtrlShortcut = onCtrlShortcut,
            )
        }

        // 3. 空格键（常驻角标 0，空闲态上滑直接输入 0）
        SpaceKeyButton(
            onClick = { onKeyPress("space") },
            backgroundColor = keyBackgroundColor,
            textColor = keyTextColor,
            schemaName = uiState.schemaName,
            modifier = Modifier
                .weight(T9BaiduBottomWeights.SPACE + if (foldHalf) T9BaiduBottomWeights.NUMBER else 0f)
                .testTag("t9-bottom-space"),
            onPress = { onKeyPressDown?.invoke("space") },
            voiceSticky = uiState.voiceSticky,
            isSttEnabled = uiState.isSttEnabled,
            onVoiceModeChange = callbacks.onVoiceModeChange,
            shadowEnabled = shadowEnabled,
            shadowElevation = shadowElevation,
            shadowShapeRadius = shadowShapeRadius,
            onSwipeUp = if (!typing) ({ commitDirect("0") }) else null,
            swipeUpLabel = if (!typing) "0" else null,
            cornerLabel = "0",
            swipeDownward = false,
        )

        // 4. 逗号键（位于空格右侧）
        CompositionLocalProvider(LocalKeyboardPunctuation provides null) {
            SwipeableKeyButton(
                text = commaPrimary,
                onClick = { commitDirect(commaPrimary) },
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier.weight(T9BaiduBottomWeights.COMMA).testTag("t9-bottom-comma"),
                swipeText = commaAlternate,
                symbolInputText = commaAlternate,
                onSwipe = { commitDirect(commaAlternate) },
                longPressItems = commaLongPress,
                longPressCenterItems = listOf(commaAlternate),
                longPressFixedOrder = true,
                longPressMenuFirst = true,
                longPressTimeoutMillis = longPressMs,
                onLongPressSelect = commitDirect,
                onSwipeStateChange = onSwipeStateChange,
                followSymbolSwipeDirection = false,
                keepSymbolSwipeOnLongPress = true,
                onPress = { onKeyPressDown?.invoke(commaPrimary) },
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
            )

            // 5. 句号键（位于逗号与回车之间）
            SwipeableKeyButton(
                text = periodPrimary,
                onClick = { commitDirect(periodPrimary) },
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier.weight(T9BaiduBottomWeights.PERIOD).testTag("t9-bottom-period"),
                swipeText = periodAlternate,
                symbolInputText = periodAlternate,
                onSwipe = { commitDirect(periodAlternate) },
                longPressItems = periodLongPress,
                longPressCenterItems = listOf(periodAlternate),
                longPressFixedOrder = true,
                longPressMenuFirst = true,
                longPressTimeoutMillis = longPressMs,
                onLongPressSelect = commitDirect,
                onSwipeStateChange = onSwipeStateChange,
                followSymbolSwipeDirection = false,
                keepSymbolSwipeOnLongPress = true,
                onPress = { onKeyPressDown?.invoke(periodPrimary) },
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
            )
        }
    }
}

/**
 * 英文/中文 26 键左下「中/abc」切换键：
 * - 中文态：沿用 [LanguageKeyButton]（短按切英文，长按语言列表）。
 * - 英文态：上方小字「中」、下方主字「abc」，连打模式开启时在底部显示一条清晰小横杠：
 *   - 短按：切换回中文
 *   - 长按：一键切换「英文连打模式（有小横杠）」↔「单字母独立输入模式（无小横杠）」
 */
@Composable
internal fun EnglishModeLanguageKey(
    isAsciiMode: Boolean,
    uiState: KeyboardUiState,
    onClick: () -> Unit,
    onSwitchToDirectEnglish: (() -> Unit)?,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null,
    onSwipeStateChange: ((SwipeState, Rect) -> Unit)? = null,
    shadowEnabled: Boolean = true,
    shadowElevation: Dp = 1.dp,
    shadowShapeRadius: Dp = 8.dp,
) {
    val isEnglishWordsSchema = !isAsciiMode && uiState.inputProfile.scheme == InputScheme.WORDS
    val inEnglishMode = isAsciiMode || isEnglishWordsSchema

    if (!inEnglishMode) {
        LanguageKeyButton(
            languageLabel = "中/En",
            onClick = onClick,
            backgroundColor = backgroundColor,
            textColor = textColor,
            fontSize = 13.sp,
            modifier = modifier.testTag("qwerty-bottom-language"),
            onPress = onPress,
            onRelease = onRelease,
            shadowEnabled = shadowEnabled,
            shadowElevation = shadowElevation,
            shadowShapeRadius = shadowShapeRadius,
        )
        return
    }

    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val prefs = LocalKeyboardInputPreferences.current
    val frostedGlass = prefs.frostedGlass
    val keyCornerRadius = LocalKeyCornerRadius.current
    val accent = LocalKeyboardPalette.current?.accent ?: textColor

    var continuousMode by remember(isEnglishWordsSchema) {
        mutableStateOf(isEnglishWordsSchema || SettingsPreferences.isDirectWordCompletionEnabled(context))
    }

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(keyReleaseOrShared(onRelease, onPress != null))
    val currentSwitchDirect by rememberUpdatedState(onSwitchToDirectEnglish)
    val scope = rememberCoroutineScope()

    var keyDown by remember { mutableStateOf(false) }
    val isPressed = prefs.keyHighlightEnabled && keyDown
    var buttonBounds by remember { mutableStateOf(Rect.Zero) }
    val liveBounds = remember { LiveBounds() }

    val shadowModifier = remember(shadowEnabled, shadowElevation, shadowShapeRadius, KeyShapes.current, density, backgroundColor, frostedGlass.enabled) {
        if (shadowEnabled && !frostedGlass.enabled) {
            val offsetPx = with(density) { shadowElevation.toPx() }
            val cornerPx = with(density) { KeyShapes.current.radius(shadowShapeRadius).toPx() }
            val color = crispShadowColor(backgroundColor)
            Modifier.drawBehind {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, offsetPx),
                    size = size,
                    cornerRadius = CornerRadius(cornerPx),
                )
            }
        } else Modifier
    }

    val fill = frostedKeyColor(
        backgroundColor,
        textColor,
        frostedGlass,
        legacyStateColor = if (isPressed) Color(
            red = (backgroundColor.red * 0.8f).coerceIn(0f, 1f),
            green = (backgroundColor.green * 0.8f).coerceIn(0f, 1f),
            blue = (backgroundColor.blue * 0.8f).coerceIn(0f, 1f),
            alpha = backgroundColor.alpha,
        ) else backgroundColor,
        pressed = isPressed,
        opacityScale = glassFunctionKeyScale(backgroundColor),
        functionDepth = glassFunctionKeyDepth(backgroundColor),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .testTag("qwerty-bottom-language")
            .semantics {
                contentDescription = if (continuousMode) "中英切换 英文连打模式" else "中英切换 单字母模式"
                onClick { currentOnClick(); true }
            }
            .pointerInput(isEnglishWordsSchema) {
                // 轻点（< 200ms）立刻切中英文；稍微按住 200ms 立刻切换「连打小横杠 ↔ 单字母直出」。
                val shortHoldMs = 200L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    keyDown = true
                    currentOnPress?.invoke()
                    var toggledByHold = false
                    val holdJob = scope.launch {
                        delay(shortHoldMs)
                        toggledByHold = true
                        val next = !continuousMode
                        continuousMode = next
                        SettingsPreferences.setDirectWordCompletionEnabled(context, next)
                        if (!next && isEnglishWordsSchema) {
                            currentSwitchDirect?.invoke()
                        }
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        runCatching {
                            UiToast.makeText(
                                context,
                                if (next) "英文连打模式" else "英文单字母模式",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    var inside = true
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val p = change.position
                            inside = p.x >= -12f && p.y >= -12f && p.x <= size.width + 12f && p.y <= size.height + 12f
                            if (!inside) holdJob.cancel()
                            if (!change.pressed) break
                        }
                    } finally {
                        holdJob.cancel()
                        keyDown = false
                        currentOnRelease?.invoke()
                    }
                    if (!toggledByHold && inside) {
                        currentOnClick()
                    }
                }
            }
            .onGloballyPositioned { coordinates ->
                buttonBounds = coordinates.boundsInRoot()
                liveBounds.coordinates = coordinates
            }
            .padding(scaledKeyVisualPadding())
            .keyGlow(
                Modifier
                    .then(shadowModifier)
                    .clip(RoundedCornerShape(keyCornerRadius))
                    .background(fill)
                    .keyHeldHighlight(isPressed),
                materialLevel = com.kingzcheung.xime.ui.theme.MaterialLevel.RAISED,
                gapLight = GapLightKind.SWEEP,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val contentScale = keyContentScale(maxWidth.value, maxHeight.value)
        val topSize = (9.5f * adaptiveHintScale(contentScale)).coerceIn(8f, 11.5f).sp
        val mainSize = (13.5f * contentScale).coerceIn(11f, 16f).sp
        val barWidth = (maxWidth.value * 0.42f).coerceIn(12f, 22f).dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(vertical = 2.dp),
        ) {
            Text(
                text = "中",
                color = keyHintColor(textColor, frostedGlass, 0.52f, prefs.cornerHintOpacity),
                fontSize = topSize,
                lineHeight = topSize,
                maxLines = 1,
                softWrap = false,
                fontFamily = AppFonts.keyLabelFontFamily,
            )
            Text(
                text = "abc",
                color = textColor,
                fontSize = mainSize,
                lineHeight = mainSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                fontFamily = AppFonts.keyFontFamily,
            )
            Spacer(Modifier.height(2.dp))
            if (continuousMode) {
                Box(
                    Modifier
                        .width(barWidth)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(accent.copy(alpha = 0.9f))
                        .testTag("english-continuous-indicator")
                )
            } else {
                Spacer(Modifier.height(2.5.dp))
            }
        }
    }
}

/**
 * 中/英文 26 键统一 7 键底行（与九键 7 键底行严格对齐）：
 * `!@#` | `中/abc(英文长按切连打小横)` | `123` | `空格` | `,` | `.` | `回车`
 */
@Composable
internal fun QwertyBaiduBottomRow(
    isAsciiMode: Boolean,
    uiState: KeyboardUiState,
    callbacks: KeyboardCallbacks,
    schemaName: String,
    isSttEnabled: Boolean,
    isVoiceMode: Boolean,
    isVoiceSticky: Boolean,
    enterKeyText: String,
    shiftMode: ShiftMode,
    shiftSlideTargets: ShiftSlideTargets,
    onKeyPress: (String) -> Unit,
    onKeyPressDown: ((String) -> Unit)?,
    onKeyRelease: ((String) -> Unit)?,
    onVoiceModeChange: ((Boolean) -> Unit)?,
    onGestureAction: (GestureAction, String) -> Unit,
    onCommitPunctuation: (String) -> Unit,
    onSwipeStateChange: (SwipeState, Rect) -> Unit,
    keyBackgroundColor: Color,
    keyTextColor: Color,
    specialKeyBackgroundColor: Color,
    specialKeyTextColor: Color,
    shadowEnabled: Boolean,
    shadowElevation: Dp,
    shadowShapeRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val dragSpace = LocalKeyDragSpace.current
    val longPressMs = LocalKeyboardInputPreferences.current.symbolLongPressMs
    val punctuationFull = LocalKeyboardPunctuation.current?.full ?: !isAsciiMode
    val directEnglish = isAsciiMode || uiState.inputProfile.language.typesLettersDirectly
    val useFull = punctuationFull && !directEnglish
    val commaPrimary = if (useFull) "，" else ","
    val commaAlternate = if (useFull) "、" else ";"
    val commaLongPress = if (useFull) listOf("、", "：", "；", "！", "？", "…") else listOf(";", ":", "!", "?", "'", "\"")
    val periodPrimary = if (useFull) "。" else "."
    val periodAlternate = if (useFull) "？" else "?"
    val periodLongPress = if (useFull) listOf("？", "！", "～", "…", "“", "”") else listOf("?", "!", "~", "-", "/", "@")

    Row(modifier = modifier.fillMaxWidth().testTag("qwerty-baidu-bottom-row")) {
        if (isVoiceMode && !isVoiceSticky) {
            Box(Modifier.weight(QwertyBaiduBottomWeights.SYMBOL + QwertyBaiduBottomWeights.LANGUAGE + QwertyBaiduBottomWeights.NUMBER).fillMaxHeight())
        } else {
            // 1. !@# 符号键（保留按住当 Ctrl 的快捷键能力）
            KeyboardModeKey(
                slot = 1,
                onKeyPress = onKeyPress,
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier.weight(QwertyBaiduBottomWeights.SYMBOL),
                onKeyPressDown = onKeyPressDown,
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
                ctrlTargets = shiftSlideTargets,
                onCtrlShortcut = { letter ->
                    onGestureAction(GestureAction.COMMAND, com.kingzcheung.xime.keyboard.CtrlShortcuts.command(letter))
                },
            )

            // 2. 中/abc 切换键（英文态长按切换「连打小横杠」vs「单字母独立输入」）
            EnglishModeLanguageKey(
                isAsciiMode = isAsciiMode,
                uiState = uiState,
                onClick = { onKeyPress("ime_switch") },
                onSwitchToDirectEnglish = {
                    callbacks.onSwitchSchema?.invoke(InputModes.ENGLISH)
                },
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier.weight(QwertyBaiduBottomWeights.LANGUAGE),
                onPress = { onKeyPressDown?.invoke("ime_switch") },
                onRelease = { onKeyRelease?.invoke("ime_switch") },
                onSwipeStateChange = onSwipeStateChange,
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
            )

            // 3. 123 数字键盘键
            KeyboardModeKey(
                slot = 2,
                onKeyPress = onKeyPress,
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier.weight(QwertyBaiduBottomWeights.NUMBER).testTag("qwerty-bottom-123"),
                onKeyPressDown = onKeyPressDown,
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
                ctrlTargets = shiftSlideTargets,
                onCtrlShortcut = { letter ->
                    onGestureAction(GestureAction.COMMAND, com.kingzcheung.xime.keyboard.CtrlShortcuts.command(letter))
                },
            )
        }

        // 4. 空格键
        SpaceKeyButton(
            onClick = { onKeyPress("space") },
            backgroundColor = keyBackgroundColor,
            textColor = keyTextColor,
            schemaName = if (isAsciiMode) "English" else schemaName,
            isSttEnabled = isSttEnabled,
            voiceSticky = isVoiceSticky,
            onVoiceModeChange = onVoiceModeChange,
            modifier = Modifier.weight(QwertyBaiduBottomWeights.SPACE).testTag("qwerty-bottom-space"),
            onPress = { onKeyPressDown?.invoke("space") },
            onRelease = { onKeyRelease?.invoke("space") },
            shadowEnabled = shadowEnabled,
            shadowElevation = shadowElevation,
            shadowShapeRadius = shadowShapeRadius,
        )

        if (isVoiceMode && !isVoiceSticky) {
            Box(Modifier.weight(QwertyBaiduBottomWeights.COMMA + QwertyBaiduBottomWeights.PERIOD + QwertyBaiduBottomWeights.ENTER).fillMaxHeight())
        } else {
            // 5. 逗号键（空格右侧）
            CompositionLocalProvider(LocalKeyboardPunctuation provides null) {
                SwipeableKeyButton(
                    text = commaPrimary,
                    onClick = { onCommitPunctuation(commaPrimary) },
                    backgroundColor = specialKeyBackgroundColor,
                    textColor = specialKeyTextColor,
                    modifier = Modifier.weight(QwertyBaiduBottomWeights.COMMA).testTag("qwerty-bottom-comma"),
                    swipeText = commaAlternate,
                    symbolInputText = commaAlternate,
                    onSwipe = { onCommitPunctuation(commaAlternate) },
                    longPressItems = commaLongPress,
                    longPressCenterItems = listOf(commaAlternate),
                    longPressFixedOrder = true,
                    longPressMenuFirst = true,
                    longPressTimeoutMillis = longPressMs,
                    onLongPressSelect = onCommitPunctuation,
                    onSwipeStateChange = onSwipeStateChange,
                    followSymbolSwipeDirection = false,
                    keepSymbolSwipeOnLongPress = true,
                    onPress = { onKeyPressDown?.invoke(commaPrimary) },
                    onRelease = { onKeyRelease?.invoke(commaPrimary) },
                    shadowEnabled = shadowEnabled,
                    shadowElevation = shadowElevation,
                    shadowShapeRadius = shadowShapeRadius,
                )

                // 6. 句号键
                SwipeableKeyButton(
                    text = periodPrimary,
                    onClick = { onCommitPunctuation(periodPrimary) },
                    backgroundColor = specialKeyBackgroundColor,
                    textColor = specialKeyTextColor,
                    modifier = Modifier.weight(QwertyBaiduBottomWeights.PERIOD).testTag("qwerty-bottom-period"),
                    swipeText = periodAlternate,
                    symbolInputText = periodAlternate,
                    onSwipe = { onCommitPunctuation(periodAlternate) },
                    longPressItems = periodLongPress,
                    longPressCenterItems = listOf(periodAlternate),
                    longPressFixedOrder = true,
                    longPressMenuFirst = true,
                    longPressTimeoutMillis = longPressMs,
                    onLongPressSelect = onCommitPunctuation,
                    onSwipeStateChange = onSwipeStateChange,
                    followSymbolSwipeDirection = false,
                    keepSymbolSwipeOnLongPress = true,
                    onPress = { onKeyPressDown?.invoke(periodPrimary) },
                    onRelease = { onKeyRelease?.invoke(periodPrimary) },
                    shadowEnabled = shadowEnabled,
                    shadowElevation = shadowElevation,
                    shadowShapeRadius = shadowShapeRadius,
                )
            }

            // 7. 回车键（保留 Ctrl+Enter 发送与 Shift+Enter 换行）
            val enterTargetId = remember { Any() }
            var enterBounds by remember { mutableStateOf(Rect.Zero) }
            val shiftEnter: () -> Unit = {
                onGestureAction(GestureAction.COMMAND, com.kingzcheung.xime.keyboard.CtrlShortcuts.SHIFT_ENTER_COMMAND)
            }
            DisposableEffect(shiftSlideTargets) { onDispose { shiftSlideTargets.remove(enterTargetId) } }
            SideEffect {
                if (enterBounds != Rect.Zero) shiftSlideTargets.putEnter(enterTargetId, enterBounds, shiftEnter)
            }
            ActionKeyButton(
                text = heldEnterText(enterKeyText, shiftSlideTargets.ctrlFaces, shiftMode == ShiftMode.HELD),
                onClick = {
                    if (!shiftSlideTargets.ctrlEnter()) {
                        if (shiftMode == ShiftMode.HELD) shiftEnter()
                        else onKeyPress("enter")
                    }
                },
                onLongClick = enterLongPressNewline(enterKeyText) {
                    if (!shiftSlideTargets.ctrlEnter()) shiftEnter()
                },
                backgroundColor = specialKeyBackgroundColor,
                textColor = specialKeyTextColor,
                modifier = Modifier
                    .weight(QwertyBaiduBottomWeights.ENTER)
                    .testTag("qwerty-enter-key")
                    .onGloballyPositioned {
                        enterBounds = dragSpace.bounds(it)
                        shiftSlideTargets.putEnter(enterTargetId, enterBounds, shiftEnter)
                    },
                onPress = { onKeyPressDown?.invoke("enter") },
                onRelease = { onKeyRelease?.invoke("enter") },
                shadowEnabled = shadowEnabled,
                shadowElevation = shadowElevation,
                shadowShapeRadius = shadowShapeRadius,
            )
        }
    }
}

/**
 * 九键右侧第 3 行（原「0」位）：一键粘贴 / 剪贴板四向复合键（纯图标风格，视觉干净统一）。
 * - 点按：直接粘贴上一次复制的文本（省一步）
 * - 长按 / 右滑：打开剪贴板历史面板
 * - 上滑：复制
 * - 下滑：剪切
 * - 左滑：全选
 */
@Composable
internal fun T9ClipboardActionKey(
    onOpenClipboard: () -> Unit,
    onGestureAction: ((GestureAction, String) -> Unit)?,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null,
    onSwipeStateChange: ((SwipeState, Rect) -> Unit)? = null,
    shadowEnabled: Boolean = true,
    shadowElevation: Dp = 1.dp,
    shadowShapeRadius: Dp = 8.dp,
    compactMode: Boolean = false,
) {
    val currentOpenClipboard by rememberUpdatedState(onOpenClipboard)
    val currentGestureAction by rememberUpdatedState(onGestureAction)
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(keyReleaseOrShared(null, onPress != null))
    val currentOnSwipeStateChange by rememberUpdatedState(onSwipeStateChange)

    val view = LocalView.current
    val density = LocalDensity.current
    val prefs = LocalKeyboardInputPreferences.current
    val frostedGlass = prefs.frostedGlass
    val keyCornerRadius = LocalKeyCornerRadius.current

    var keyDown by remember { mutableStateOf(false) }
    val isPressed = prefs.keyHighlightEnabled && keyDown
    var buttonBounds by remember { mutableStateOf(Rect(0f, 0f, 0f, 0f)) }
    val liveBounds = remember { LiveBounds() }

    val shadowModifier = remember(shadowEnabled, shadowElevation, shadowShapeRadius, KeyShapes.current, density, backgroundColor, frostedGlass.enabled) {
        if (shadowEnabled && !frostedGlass.enabled) {
            val offsetPx = with(density) { shadowElevation.toPx() }
            val cornerPx = with(density) { KeyShapes.current.radius(shadowShapeRadius).toPx() }
            val color = crispShadowColor(backgroundColor)
            Modifier.drawBehind {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, offsetPx),
                    size = size,
                    cornerRadius = CornerRadius(cornerPx),
                )
            }
        } else Modifier
    }

    val fill = frostedKeyColor(
        backgroundColor,
        textColor,
        frostedGlass,
        legacyStateColor = if (isPressed) Color(
            red = (backgroundColor.red * 0.8f).coerceIn(0f, 1f),
            green = (backgroundColor.green * 0.8f).coerceIn(0f, 1f),
            blue = (backgroundColor.blue * 0.8f).coerceIn(0f, 1f),
            alpha = backgroundColor.alpha,
        ) else backgroundColor,
        pressed = isPressed,
        opacityScale = glassFunctionKeyScale(backgroundColor),
        functionDepth = glassFunctionKeyDepth(backgroundColor),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .testTag("t9-clipboard-key")
            .semantics {
                contentDescription = "粘贴"
                onClick { currentGestureAction?.invoke(GestureAction.PASTE, ""); true }
            }
            .pointerInput(Unit) {
                detectExclusiveKeyGestures {
                    KeyGestureActions(
                        text = "粘贴",
                        onTap = { currentGestureAction?.invoke(GestureAction.PASTE, "") },
                        onPress = { keyDown = true; currentOnPress?.invoke() },
                        onRelease = { keyDown = false; currentOnRelease?.invoke() },
                        onPreview = { state ->
                            currentOnSwipeStateChange?.invoke(state, liveBounds.current(buttonBounds, "t9 clipboard key"))
                        },
                        upText = "复制",
                        onUp = { currentGestureAction?.invoke(GestureAction.COPY, "") },
                        downText = "剪切",
                        onDown = { currentGestureAction?.invoke(GestureAction.CUT, "") },
                        leftText = "全选",
                        onLeft = { currentGestureAction?.invoke(GestureAction.SELECT_ALL, "") },
                        rightText = "剪贴板",
                        onRight = { currentOpenClipboard() },
                        horizontalThresholdDp = 24f,
                        verticalThresholdDp = 24f,
                        reserveHorizontalSwipe = true,
                        freeDirection = true,
                        onLongPress = { currentOpenClipboard() },
                        onLongPressFeedback = {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        },
                        longPressTimeoutMillis = prefs.symbolLongPressMs,
                        longPressBubbleText = "剪贴板",
                    )
                }
            }
            .onGloballyPositioned { coordinates ->
                buttonBounds = coordinates.boundsInRoot()
                liveBounds.coordinates = coordinates
            }
            .padding(scaledKeyVisualPadding())
            .keyGlow(
                Modifier
                    .then(shadowModifier)
                    .clip(RoundedCornerShape(keyCornerRadius))
                    .background(fill)
                    .keyHeldHighlight(isPressed),
                materialLevel = com.kingzcheung.xime.ui.theme.MaterialLevel.RAISED,
                gapLight = GapLightKind.SWEEP,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = keyIconSizeDp(maxWidth.value, maxHeight.value).dp
        Icon(
            imageVector = Icons.AutoMirrored.TwoTone.Assignment,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(iconSize),
        )
    }
}
