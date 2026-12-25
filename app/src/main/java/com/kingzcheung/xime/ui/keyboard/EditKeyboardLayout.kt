package com.kingzcheung.xime.ui.keyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.KeyboardTab
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.ui.theme.visualMaterial

private data class EditorKeyShadow(
    val enabled: Boolean = true,
    val elevation: Dp = 1.dp,
    val shapeRadius: Dp = 8.dp,
)

private val LocalEditorKeyShadow = staticCompositionLocalOf { EditorKeyShadow() }

@Composable
fun EditKeyboardLayout(
    onAction: (String) -> Unit,
    onBack: () -> Unit,
    backgroundColor: Color,
    textColor: Color,
    accentColor: Color,
    keyBgColor: Color,
    bottomPaddingDp: Int = 0,
    showBackKey: Boolean = true,
    keyCornerRadius: Dp = 8.dp,
    shadowEnabled: Boolean = true,
    shadowElevation: Dp = 1.dp,
    shadowShapeRadius: Dp = 8.dp,
    modifier: Modifier = Modifier,
    /** 回车键动作名（换行、发送、搜索等），与主键盘同一来源。 */
    enterKeyText: String = "回车",
) {
    KeyboardKeySpacingScope(modifier, columns = 5f, rows = 3f, horizontalInset = 4.dp, verticalInset = bottomPaddingDp.dp) { bodyModifier ->
    var selecting by remember { mutableStateOf(false) }
    val latestAction by rememberUpdatedState(onAction)
    // 离开面板只清本地锚点，复制等操作后仍可保留宿主中的选区。
    DisposableEffect(Unit) { onDispose { latestAction("select_reset") } }
    CompositionLocalProvider(
        LocalKeyCornerRadius provides keyCornerRadius,
        LocalEditorKeyShadow provides EditorKeyShadow(shadowEnabled, shadowElevation, shadowShapeRadius),
    ) {
        Column(bodyModifier.fillMaxSize()
            .keyboardPanelBackground(backgroundColor)
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("editor-grid"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 左侧：简洁大圆形方向盘（上下左右 + 中央圆形「选择」开关）+ 下方左右两颗圆形「|<」「>|」
                BoxWithConstraints(
                    modifier = Modifier.weight(1.05f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    val frostedGlass = LocalKeyboardInputPreferences.current.frostedGlass
                    val padColor = frostedKeyColor(keyBgColor, textColor, frostedGlass)
                    val jumpSize = (minOf(maxWidth, maxHeight) * 0.19f).coerceIn(30.dp, 38.dp)
                    val discDiameter = (minOf(maxWidth - 12.dp, (maxHeight - jumpSize - 8.dp).coerceAtLeast(88.dp)) * 0.88f)
                    val centerSize = discDiameter * 0.36f
                    val borderTint = textColor.copy(alpha = 0.16f)

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            // 方向圆盘底盘
                            Box(
                                Modifier
                                    .size(discDiameter)
                                    .testTag("editor-direction-pad")
                                    .clip(CircleShape)
                                    .background(padColor)
                                    .visualMaterial(VisualStyles.current, discDiameter / 2)
                            )
                            // 四方向扇区 + 中央圆形「选择」开关
                            Box(Modifier.size(discDiameter).testTag("editor-pad-controls")) {
                                val labelDistance = discDiameter * 0.33f
                                listOf("up", "right", "down", "left").forEach { direction ->
                                    val sector = EditorDirectionSector(direction, 0.dp)
                                    val arrowIcon = when (direction) {
                                        "up" -> Icons.Default.KeyboardArrowUp
                                        "down" -> Icons.Default.KeyboardArrowDown
                                        "left" -> Icons.Default.KeyboardArrowLeft
                                        else -> Icons.Default.KeyboardArrowRight
                                    }
                                    val arrowLabel = when (direction) {
                                        "up" -> "向上"
                                        "down" -> "向下"
                                        "left" -> "向左"
                                        else -> "向右"
                                    }
                                    EditorActionKey(
                                        icon = arrowIcon,
                                        label = arrowLabel,
                                        onAction = { onAction((if (selecting) "select_" else "") + "arrow_$direction") },
                                        background = Color.Transparent,
                                        foreground = textColor,
                                        modifier = Modifier.fillMaxSize().clip(sector),
                                        repeatable = true,
                                        plain = true,
                                        visualShape = sector,
                                        glowSize = androidx.compose.ui.unit.DpSize(discDiameter / 3, discDiameter / 3),
                                        contentOffsetX = when (direction) { "left" -> -labelDistance; "right" -> labelDistance; else -> 0.dp },
                                        contentOffsetY = when (direction) { "up" -> -labelDistance; "down" -> labelDistance; else -> 0.dp },
                                    )
                                }
                                // 中央圆形「选择」开关按钮
                                SimpleEditorTextButton(
                                    text = if (selecting) "已选" else "选择",
                                    onAction = {
                                        selecting = !selecting
                                        onAction(if (selecting) "select_begin" else "select_end")
                                    },
                                    background = if (selecting) accentColor else padColor,
                                    foreground = if (selecting) Color.White else textColor,
                                    shape = CircleShape,
                                    borderColor = borderTint,
                                    fontSize = 14.sp,
                                    modifier = Modifier.align(Alignment.Center).size(centerSize).testTag("editor-select-btn"),
                                )
                            }
                        }

                        // 圆盘下方左右两颗圆形「|<」(行首) 与「>|」(行尾)，向内收拢远离屏幕底部圆角
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SimpleEditorIconButton(
                                icon = Icons.Default.FirstPage,
                                contentDescription = "行首",
                                onAction = { onAction(if (selecting) "select_line_start" else "line_start") },
                                background = padColor,
                                foreground = textColor,
                                shape = CircleShape,
                                borderColor = borderTint,
                                iconSize = 19.dp,
                                modifier = Modifier.size(jumpSize).testTag("editor-home-btn"),
                            )
                            SimpleEditorIconButton(
                                icon = Icons.Default.LastPage,
                                contentDescription = "行尾",
                                onAction = { onAction(if (selecting) "select_line_end" else "line_end") },
                                background = padColor,
                                foreground = textColor,
                                shape = CircleShape,
                                borderColor = borderTint,
                                iconSize = 19.dp,
                                modifier = Modifier.size(jumpSize).testTag("editor-end-btn"),
                            )
                        }
                    }
                }

                // 右侧：2×3 极简按钮（适度缩小并增加呼吸间距，避开底部屏幕圆角）
                val frostedGlass = LocalKeyboardInputPreferences.current.frostedGlass
                val btnBg = frostedKeyColor(keyBgColor, textColor, frostedGlass)
                val btnShape = RoundedCornerShape(LocalKeyCornerRadius.current)
                val borderTint = textColor.copy(alpha = 0.12f)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SimpleEditorTextButton(
                            text = "全选",
                            onAction = { onAction("select_all") },
                            background = btnBg,
                            foreground = textColor,
                            shape = btnShape,
                            borderColor = borderTint,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("editor-select-all"),
                        )
                        SimpleEditorIconButton(
                            icon = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "删除",
                            onAction = { onAction("delete") },
                            repeatable = true,
                            background = btnBg,
                            foreground = textColor,
                            shape = btnShape,
                            borderColor = borderTint,
                            iconSize = 20.dp,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("editor-delete"),
                        )
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SimpleEditorTextButton(
                            text = "复制",
                            onAction = { onAction("copy") },
                            background = btnBg,
                            foreground = textColor,
                            shape = btnShape,
                            borderColor = borderTint,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("editor-copy"),
                        )
                        SimpleEditorIconButton(
                            icon = actionKeyIcon(enterKeyText),
                            contentDescription = enterKeyText,
                            onAction = { onAction("enter") },
                            repeatable = true,
                            background = btnBg,
                            foreground = textColor,
                            shape = btnShape,
                            borderColor = borderTint,
                            iconSize = 20.dp,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("editor-enter"),
                        )
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SimpleEditorTextButton(
                            text = "粘贴",
                            onAction = { onAction("paste") },
                            onLongPress = { onAction("paste_plain") },
                            background = btnBg,
                            foreground = textColor,
                            shape = btnShape,
                            borderColor = borderTint,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("editor-paste"),
                        )
                        SimpleEditorTextButton(
                            text = "剪贴板",
                            onAction = { onAction("clipboard") },
                            background = btnBg,
                            foreground = textColor,
                            shape = btnShape,
                            borderColor = borderTint,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("editor-clipboard"),
                        )
                    }
                }
            }

            Spacer(Modifier.height(bottomPaddingDp.dp))
        }
    }
    }
}

/** 手机上键缝约为格子短边的 15%；更大的格子按这个比例放宽。 */
private const val EDITOR_GAP_FRACTION = 0.15f

/** Keep labels centred in the usable part of a corner, clear of the circle and outer edge. */
internal fun editorCornerContentOffset(width: Float, height: Float, circleX: Float, circleY: Float,
    radius: Float, halfWidth: Float, halfHeight: Float, margin: Float): Offset {
    val start = Offset(width / 2, height / 2)
    val shiftX = (width / 2 - halfWidth - margin).coerceIn(0f, width * .2f)
    val shiftY = (height / 2 - halfHeight - margin).coerceIn(0f, height * .15f)
    val target = start + Offset(
        if (circleX > width / 2) -shiftX else shiftX,
        if (circleY > height / 2) -shiftY else shiftY)
    fun fits(point: Offset): Boolean {
        val dx = (kotlin.math.abs(point.x - circleX) - halfWidth).coerceAtLeast(0f)
        val dy = (kotlin.math.abs(point.y - circleY) - halfHeight).coerceAtLeast(0f)
        return dx * dx + dy * dy >= radius * radius
    }
    if (fits(start)) return Offset.Zero
    var low = 0f; var high = 1f
    repeat(16) {
        val mid = (low + high) / 2
        if (fits(start + (target - start) * mid)) high = mid else low = mid
    }
    return (target - start) * high
}

/** A 90-degree direction sector, excluding the centre selection key's square. */
internal data class EditorDirectionSector(val direction: String, val inset: Dp = 0.dp) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density): Outline {
        val diameter = size.minDimension
        val center = Offset(size.width / 2, size.height / 2)
        val radius = (diameter / 2 - with(density) { inset.toPx() }).coerceAtLeast(0f)
        val start = when (direction) { "up" -> 225f; "right" -> 315f; "down" -> 45f; else -> 135f }
        val wedge = Path().apply {
            moveTo(center.x, center.y)
            arcTo(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius), start, 90f, false)
            close()
        }
        val halfCenter = diameter / 6
        val hole = Path().apply { addRect(Rect(center.x - halfCenter, center.y - halfCenter,
            center.x + halfCenter, center.y + halfCenter)) }
        return Outline.Generic(Path.combine(PathOperation.Difference, wedge, hole))
    }
}

private data class EditorPadCutout(val x: Dp, val y: Dp, val radius: Dp) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density): Outline = with(density) {
        val cell = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
        val pad = Path().apply { addOval(Rect(x.toPx() - radius.toPx(), y.toPx() - radius.toPx(),
            x.toPx() + radius.toPx(), y.toPx() + radius.toPx())) }
        Outline.Generic(Path.combine(PathOperation.Difference, cell, pad))
    }
}

/** 松手/移出/面板销毁都会取消重复任务，长按结束不再补一次点击。 */
@Composable
internal fun EditorActionKey(
    icon: ImageVector,
    label: String,
    onAction: () -> Unit,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    repeatable: Boolean = false,
    plain: Boolean = false,
    visualShape: Shape? = null,
    compact: Boolean = false,
    glowSize: androidx.compose.ui.unit.DpSize? = null,
    contentOffsetX: Dp = 0.dp,
    contentOffsetY: Dp = 0.dp,
    onPastePlain: (() -> Unit)? = null,
    /** 长按打的 Tab（段尾）或 Shift+Tab（段首）；null 时这个键长按不打 Tab。 */
    tab: EditorTab? = null,
    onTab: (EditorTab) -> Unit = {},
    clickLabel: String? = null,
) {
    val action by rememberUpdatedState(onAction)
    val tabAction by rememberUpdatedState(onTab)
    // 长按打 Tab 时键上放一段动画：原图标淡出，换成 →|（Shift+Tab 是 |←）和「Tab」，箭头朝打的方向冲一下再回来，
    // 键面同时亮一下，约 0.9 秒后换回原样。不小心长按到的人一眼看得出刚才打了一个 Tab（11-30 他要求不用教）。
    val tabFeedback = remember { Animatable(0f) }
    var tabTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tabTick) {
        if (tabTick == 0) return@LaunchedEffect
        tabFeedback.snapTo(0f)
        tabFeedback.animateTo(1f, tween(EditorTab.FEEDBACK_MILLIS, easing = LinearEasing))
        tabFeedback.snapTo(0f)
    }
    val longPress: (() -> Unit)? = onPastePlain ?: tab?.let { t -> { tabAction(t); tabTick += 1 } }
    val plainPaste by rememberUpdatedState(longPress)
    val hasPlainPaste = longPress != null
    val longPressLabel = if (onPastePlain != null) "粘贴纯文本" else tab?.label
    val scope = rememberCoroutineScope()
    var keyDown by remember { mutableStateOf(false) }
    val pressed = LocalKeyboardInputPreferences.current.keyHighlightEnabled && keyDown
    val shadow = LocalEditorKeyShadow.current
    val density = LocalDensity.current
    val frostedGlass = LocalKeyboardInputPreferences.current.frostedGlass
    val shadowModifier = remember(shadow, density, background, plain, frostedGlass.enabled) {
        if (shadow.enabled && !plain && !frostedGlass.enabled) {
            val offsetPx = with(density) { shadow.elevation.toPx() }
            val cornerPx = with(density) { shadow.shapeRadius.toPx() }
            val color = crispShadowColor(background)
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
    BoxWithConstraints(modifier.fillMaxSize()
        // 独立合并每个按键，避免被面板的点击屏障合并成一个无障碍节点。
        .semantics(mergeDescendants = true) {
            contentDescription = label; role = Role.Button; onClick(clickLabel) { action(); true }
            if (hasPlainPaste) onLongClick(longPressLabel) { plainPaste?.invoke(); true }
        }
        .pointerInput(repeatable, hasPlainPaste) {
            detectTapGestures(
                onLongPress = if (hasPlainPaste) ({ plainPaste?.invoke() }) else null,
                onTap = if (hasPlainPaste) ({ action() }) else null,
                onPress = {
                keyDown = true
                var repeated = false
                val timer = if (repeatable) scope.launch {
                    delay(300L)
                    repeated = true
                    while (true) { action(); delay(70L) }
                } else null
                try {
                    val released = tryAwaitRelease()
                    timer?.cancel()
                    if (released && !repeated && !hasPlainPaste) action()
                } finally {
                    timer?.cancel()
                    keyDown = false
                }
            })
        }
        .padding(if (plain) PaddingValues(0.dp) else scaledKeyVisualPadding(PaddingValues(2.dp)))
        .keyGlow(Modifier.then(if (visualShape != null) Modifier.clip(visualShape) else Modifier)
        .then(shadowModifier)
        .clip(RoundedCornerShape(LocalKeyCornerRadius.current))
        .background(frostedKeyColor(
            if (plain && pressed) foreground.copy(alpha = 0.18f) else background, foreground, frostedGlass,
            legacyStateColor = if (pressed && !LocalKeyboardInputPreferences.current.keyGlowEnabled) foreground.copy(alpha = 0.18f) else background,
            pressed = pressed,
            opacityScale = if (!plain) 1f else if (pressed) 0.18f else 0f,
            // 打了 Tab 的那一下键面亮起再退回（见 [EditorTab.glow]）。
        ).let { base -> if (tab == null) base else androidx.compose.ui.graphics.lerp(base, foreground.copy(alpha = base.alpha),
            0.22f * EditorTab.glow(tabFeedback.value)) }
        ),
            applyMaterial = !plain, // The shared disc already paints the direction sectors' material.
            particleSize = glowSize,
            particleOffset = if (plain) androidx.compose.ui.unit.DpOffset(contentOffsetX, contentOffsetY) else androidx.compose.ui.unit.DpOffset.Zero), contentAlignment = Alignment.Center) {
        val scale = (LocalKeyboardKeyContentScale.current ?: 1f).let {
            // 角键和外列键同倍率放大（平板上不再比外列小一号），只在格子矮时按高度收小。
            if (compact) minOf(it,
                ((maxHeight.value - 12f) / (20f + 14f * density.fontScale)).coerceAtLeast(.25f)) else it
        }
        val iconSize = (if (compact) 20.dp else 24.dp) * scale
        val labelHeight = with(density) { (14f * scale).sp.toDp() }
        // Direction arrows already describe the action; stacked text can cross
        // the sector's curved edge after the disc is reduced for corner spacing.
        val showLabel = !plain && maxHeight >= iconSize + labelHeight
        val fittedIconSize = iconSize.coerceAtMost(maxHeight)
        val shapeSize = androidx.compose.ui.geometry.Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val measuredShape = visualShape?.let { RenderedControlShape(it.createOutline(shapeSize,
            androidx.compose.ui.unit.LayoutDirection.Ltr, density), shapeSize) }
        val tabShown = if (tab == null) 0f else EditorTab.shown(tabFeedback.value)
        Column(Modifier.offset(contentOffsetX, contentOffsetY).testTag("editor-label-$label")
            .semantics { if (measuredShape != null) this[ControlShape] = measuredShape }
            .graphicsLayer { alpha = 1f - tabShown },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = foreground,
                modifier = Modifier.size(fittedIconSize))
            if (showLabel) Text(label, color = foreground, fontSize = (10f * scale).sp, maxLines = 1,
                lineHeight = (12f * scale).sp)
        }
        if (tab != null && tabShown > 0f) {
            val travel = with(density) { (EditorTab.TRAVEL_DP * scale).dp.toPx() } * EditorTab.travel(tabFeedback.value) *
                if (tab == EditorTab.BACKWARD) -1f else 1f
            Column(Modifier.offset(contentOffsetX, contentOffsetY).testTag("editor-tab-feedback")
                .graphicsLayer { alpha = tabShown },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                // 系统没有 |← 图标：Shift+Tab 用 →| 左右翻过来。
                Icon(Icons.AutoMirrored.Filled.KeyboardTab, contentDescription = null, tint = foreground,
                    modifier = Modifier.size(fittedIconSize).graphicsLayer {
                        translationX = travel
                        if (tab == EditorTab.BACKWARD) scaleX = -1f
                    })
                if (showLabel) Text(tab.keyText, color = foreground, fontSize = (10f * scale).sp, maxLines = 1,
                    lineHeight = (12f * scale).sp)
            }
        }
    }
}

/**
 * 编辑面板长按段尾、段首打的 Tab / Shift+Tab（11-30）。[action] 交给 ImeSchemaController.handleToolbarEditingAction。
 * 动画进度 0→1 走 [FEEDBACK_MILLIS]：前 12% 原图标淡出、Tab 图标淡入，箭头在前 55% 朝打的方向冲出 [TRAVEL_DP] 再回来，
 * 停一会儿后最后 22% 换回原样；键面亮度跟着同一条曲线。
 */
internal enum class EditorTab(val action: String, val keyText: String, val label: String) {
    FORWARD("tab", "Tab", "打 Tab"),
    BACKWARD("shift_tab", "⇧Tab", "打 Shift+Tab");

    companion object {
        const val FEEDBACK_MILLIS = 900
        const val TRAVEL_DP = 6f

        /** Tab 图标显出的程度（原图标是 1 减它）。 */
        fun shown(progress: Float): Float = when {
            progress <= 0f || progress >= 1f -> 0f
            progress < 0.12f -> progress / 0.12f
            progress < 0.78f -> 1f
            else -> (1f - progress) / 0.22f
        }.coerceIn(0f, 1f)

        /** 箭头冲出去的比例：0 → 1 → 0，只在前 55%。 */
        fun travel(progress: Float): Float =
            if (progress <= 0f || progress >= 0.55f) 0f else kotlin.math.sin(progress / 0.55f * Math.PI).toFloat()

        /** 键面亮起：一开始最亮，跟着显出程度退回。 */
        fun glow(progress: Float): Float = shown(progress) * (1f - 0.6f * progress.coerceIn(0f, 1f))
    }
}

@Composable
private fun SimpleEditorTextButton(
    text: String,
    onAction: () -> Unit,
    background: Color,
    foreground: Color,
    shape: Shape,
    borderColor: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 16.sp,
    onLongPress: (() -> Unit)? = null,
) {
    val currentAction by rememberUpdatedState(onAction)
    val currentLongPress by rememberUpdatedState(onLongPress)
    var keyDown by remember { mutableStateOf(false) }
    val pressed = LocalKeyboardInputPreferences.current.keyHighlightEnabled && keyDown
    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = text
                role = Role.Button
                onClick { currentAction(); true }
                if (onLongPress != null) onLongClick("粘贴纯文本") { currentLongPress?.invoke(); true }
            }
            .clip(shape)
            .background(if (pressed) foreground.copy(alpha = 0.14f) else background)
            .border(1.dp, borderColor, shape)
            .pointerInput(onLongPress != null) {
                detectTapGestures(
                    onPress = {
                        keyDown = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            keyDown = false
                        }
                    },
                    onTap = { currentAction() },
                    onLongPress = if (onLongPress != null) ({ currentLongPress?.invoke() }) else null,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = foreground,
            fontSize = fontSize,
            maxLines = 1,
            fontFamily = AppFonts.keyLabelFontFamily,
        )
    }
}

@Composable
private fun SimpleEditorIconButton(
    icon: ImageVector,
    contentDescription: String,
    onAction: () -> Unit,
    background: Color,
    foreground: Color,
    shape: Shape,
    borderColor: Color,
    modifier: Modifier = Modifier,
    repeatable: Boolean = false,
    iconSize: Dp = 20.dp,
) {
    val currentAction by rememberUpdatedState(onAction)
    val scope = rememberCoroutineScope()
    var keyDown by remember { mutableStateOf(false) }
    val pressed = LocalKeyboardInputPreferences.current.keyHighlightEnabled && keyDown
    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
                onClick { currentAction(); true }
            }
            .clip(shape)
            .background(if (pressed) foreground.copy(alpha = 0.14f) else background)
            .border(1.dp, borderColor, shape)
            .pointerInput(repeatable) {
                detectTapGestures(
                    onPress = {
                        keyDown = true
                        var repeated = false
                        val timer = if (repeatable) scope.launch {
                            delay(300L)
                            repeated = true
                            while (true) {
                                currentAction()
                                delay(70L)
                            }
                        } else null
                        try {
                            val released = tryAwaitRelease()
                            timer?.cancel()
                            if (released && !repeated) currentAction()
                        } finally {
                            timer?.cancel()
                            keyDown = false
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(iconSize),
        )
    }
}
