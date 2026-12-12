package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.FolioTab
import com.example.R
import com.example.data.model.TaxSettings
import com.example.domain.Formatters
import com.example.ui.ActiveTimerState
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

/**
 * Tactile archival cotton-rag canvas backdrop with warm radial studio daylight,
 * subtle architectural margin ticks, and whisper-quiet paper fiber grain.
 */
@Composable
fun AtelierPaperBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val surface = MaterialTheme.colorScheme.surface
    val rule = LocalFolioColors.current.hairlineRule
    val ink = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = bg)
                // Soft warm studio daylight wash from top-left
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            surface.copy(alpha = 0.72f),
                            bg.copy(alpha = 0f)
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.06f),
                        radius = size.maxDimension * 0.78f
                    )
                )
                // Delicate drafting margin graduation ticks along the left edge
                val tickSpacing = 36.dp.toPx()
                val majorTickLen = 6.dp.toPx()
                val minorTickLen = 3.dp.toPx()
                var y = 24.dp.toPx()
                var idx = 0
                while (y < size.height - 24.dp.toPx()) {
                    val len = if (idx % 4 == 0) majorTickLen else minorTickLen
                    drawLine(
                        color = rule.copy(alpha = if (idx % 4 == 0) 0.65f else 0.35f),
                        start = Offset(0f, y),
                        end = Offset(len, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    y += tickSpacing
                    idx++
                }
                // Deterministic subtle rag-paper stipple specks (zero runtime allocations)
                val stepX = 48.dp.toPx()
                val stepY = 52.dp.toPx()
                var row = 0
                var py = 18.dp.toPx()
                while (py < size.height) {
                    var col = 0
                    var px = 14.dp.toPx()
                    while (px < size.width) {
                        val hash = (row * 73 + col * 137) % 19
                        val ox = ((hash - 9) * 1.9f).dp.toPx()
                        val oy = (((row * 31 + col * 59) % 13) - 6).dp.toPx()
                        drawCircle(
                            color = ink.copy(alpha = if (hash % 3 == 0) 0.025f else 0.014f),
                            radius = 0.8.dp.toPx(),
                            center = Offset(px + ox, py + oy)
                        )
                        px += stepX
                        col++
                    }
                    py += stepY
                    row++
                }
            },
        content = content
    )
}

/**
 * Classic editorial double-rule divider: crisp 1.5dp ink rule paired with a 0.75dp archival hairline.
 */
@Composable
fun AtelierDoubleRule(
    modifier: Modifier = Modifier,
    accentColor: Color = LocalFolioColors.current.ruleStrong,
    secondaryColor: Color = LocalFolioColors.current.hairlineRule
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = accentColor.copy(alpha = 0.85f), thickness = 1.5.dp)
        Spacer(modifier = Modifier.height(2.5.dp))
        HorizontalDivider(color = secondaryColor, thickness = 0.75.dp)
    }
}

/**
 * Architectural Hero Plate — replaces flat rounded-rectangle cards with a physical
 * clipped-corner botanical forest plate featuring radial spotlight lighting, fine Canvas
 * drafting gridlines, brass corner registration marks (+), and an embossed corner fold.
 */
@Composable
fun AtelierHeroPlate(
    eyebrow: String,
    badgeLabel: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val folioColors = LocalFolioColors.current
    val plateShape = CutCornerShape(topEnd = 22.dp, topStart = 2.dp, bottomStart = 2.dp, bottomEnd = 2.dp)

    Box(modifier = modifier.fillMaxWidth()) {
        // Subtle architectural offset shadow block (letterpress plate depth)
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .clip(plateShape)
                .background(folioColors.terracotta.copy(alpha = 0.22f))
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(plateShape)
                .drawBehind {
                    // Deep forest base with radial studio glow
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(folioColors.heroGlow, folioColors.heroSurface),
                            center = Offset(size.width * 0.18f, size.height * 0.15f),
                            radius = size.maxDimension * 0.95f
                        )
                    )
                    // Fine architectural drafting gridlines
                    val gridAlpha = 0.07f
                    val vStep = size.width / 4f
                    for (i in 1..3) {
                        drawLine(
                            color = folioColors.heroOnSurface.copy(alpha = gridAlpha),
                            start = Offset(vStep * i, 0f),
                            end = Offset(vStep * i, size.height),
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }
                    // Brass registration crosshair at bottom-right
                    val cx = size.width - 18.dp.toPx()
                    val cy = size.height - 18.dp.toPx()
                    val arm = 5.dp.toPx()
                    drawLine(
                        color = folioColors.ochre.copy(alpha = 0.55f),
                        start = Offset(cx - arm, cy),
                        end = Offset(cx + arm, cy),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = folioColors.ochre.copy(alpha = 0.55f),
                        start = Offset(cx, cy - arm),
                        end = Offset(cx, cy + arm),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Terracotta diagonal trim along the clipped top-right corner
                    val cut = 22.dp.toPx()
                    drawLine(
                        color = folioColors.terracotta,
                        start = Offset(size.width - cut, 0f),
                        end = Offset(size.width, cut),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.dp)
                                .background(folioColors.terracotta)
                        )
                        Text(
                            text = eyebrow.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.heroMuted
                        )
                    }
                    if (badgeLabel != null) {
                        Surface(
                            color = folioColors.heroOnSurface.copy(alpha = 0.10f),
                            border = BorderStroke(0.75.dp, folioColors.heroOnSurface.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(2.dp)
                        ) {
                            Text(
                                text = badgeLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = folioColors.heroOnSurface,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                content()
            }
        }
    }
}

/**
 * Editorial Split Currency Display: renders whole currency amount in dramatic Fraunces serif
 * and fractional cents (.00) in refined lighter JetBrains Mono.
 */
@Composable
fun AtelierSplitCurrency(
    formattedAmount: String,
    color: Color,
    modifier: Modifier = Modifier,
    large: Boolean = true
) {
    val dotIdx = formattedAmount.lastIndexOf('.')
    val annotated = remember(formattedAmount, color, large) {
        buildAnnotatedString {
            if (dotIdx in 1 until formattedAmount.length) {
                withStyle(
                    SpanStyle(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = if (large) 44.sp else 30.sp,
                        letterSpacing = (-1.1).sp,
                        color = color
                    )
                ) {
                    append(formattedAmount.substring(0, dotIdx))
                }
                withStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = if (large) 18.sp else 14.sp,
                        color = color.copy(alpha = 0.72f)
                    )
                ) {
                    append(formattedAmount.substring(dotIdx))
                }
            } else {
                withStyle(
                    SpanStyle(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = if (large) 44.sp else 30.sp,
                        color = color
                    )
                ) {
                    append(formattedAmount)
                }
            }
        }
    }
    Text(
        text = annotated,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Architectural Ruled Ledger Row — replaces boxed cards in lists with an open-paper
 * editorial register row featuring a crisp left ink bar and hairline bottom rule.
 */
@Composable
fun AtelierLedgerRow(
    accentColor: Color,
    indexNumber: String? = null,
    onClick: (() -> Unit)? = null,
    showBottomRule: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val folioColors = LocalFolioColors.current
    val clickMod = if (onClick != null) modifier.clickable(onClick = onClick) else modifier

    Column(modifier = clickMod.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            if (indexNumber != null) {
                Text(
                    text = indexNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 10.dp, top = 3.dp, end = 4.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (indexNumber != null) 6.dp else 12.dp),
                content = content
            )
        }
        if (showBottomRule) {
            HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)
        }
    }
}

/**
 * Archival Perforated Voucher Container (Canvas serrated bottom tear-off edge)
 * used for Receipt Detail inspection.
 */
@Composable
fun AtelierVoucherSlip(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val folioColors = LocalFolioColors.current
    val slipBg = MaterialTheme.colorScheme.surface
    val rule = folioColors.hairlineRule

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val toothW = 12.dp.toPx()
                val toothH = 6.dp.toPx()
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height - toothH)
                    var x = size.width
                    while (x > 0f) {
                        val nextX = (x - toothW).coerceAtLeast(0f)
                        val midX = (x + nextX) / 2f
                        lineTo(midX, size.height)
                        lineTo(nextX, size.height - toothH)
                        x = nextX
                    }
                    close()
                }
                drawPath(path = path, color = slipBg)
                drawLine(
                    color = folioColors.ruleStrong,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = rule,
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height - toothH),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = rule,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height - toothH),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 24.dp),
        content = content
    )
}

/**
 * Editorial Monograph Masthead: wordmark + vertical hairline + issue number/section,
 * active chronograph chip, and sharp monogram studio button.
 */
@Composable
fun AtelierMasthead(
    sectionLabel: String,
    sectionIndex: String = "01",
    timerState: ActiveTimerState,
    onTimerPillClick: () -> Unit,
    onAccountClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Folio",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = ".",
                        style = MaterialTheme.typography.headlineLarge,
                        color = folioColors.terracotta
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(folioColors.hairlineRule)
                )

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "NO. $sectionIndex",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.terracotta
                    )
                    Text(
                        text = sectionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (timerState.isActive) {
                    Surface(
                        color = if (timerState.isPaused) folioColors.ochreSoft else folioColors.heroSurface,
                        border = BorderStroke(
                            1.dp,
                            if (timerState.isPaused) folioColors.ochre else folioColors.terracotta
                        ),
                        shape = RoundedCornerShape(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .clickable(onClick = onTimerPillClick)
                            .testTag("masthead_active_timer_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = null,
                                tint = if (timerState.isPaused) folioColors.ochre else folioColors.terracotta,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = Formatters.formatDurationClock(timerState.elapsedSeconds),
                                style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle),
                                color = if (timerState.isPaused) folioColors.ochre else folioColors.heroOnSurface
                            )
                        }
                    }
                }

                // Crisp architectural square studio seal button
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, folioColors.ruleStrong.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    IconButton(
                        onClick = onAccountClick,
                        modifier = Modifier.testTag("account_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = stringResource(R.string.cd_account_menu),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
        AtelierDoubleRule()
    }
}

private fun tabIcons(tab: FolioTab): Pair<ImageVector, ImageVector> = when (tab) {
    FolioTab.LEDGER -> Icons.Filled.Dashboard to Icons.Outlined.Dashboard
    FolioTab.INVOICES -> Icons.Filled.Description to Icons.Outlined.Description
    FolioTab.EXPENSES -> Icons.AutoMirrored.Filled.ReceiptLong to Icons.AutoMirrored.Outlined.ReceiptLong
    FolioTab.TAX_VAULT -> Icons.Filled.AccountBalance to Icons.Outlined.AccountBalance
}

/**
 * Architectural Index Dock: gliding terracotta top registration rule,
 * numbered index headers (01–04), crisp hairline dividers — zero generic pill ovals.
 */
@Composable
fun AtelierBottomBar(
    selectedTab: FolioTab,
    onSelectTab: (FolioTab) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val tabs = FolioTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val slotWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_rule_offset"
                )
                HorizontalDivider(color = folioColors.hairlineRule, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(2.5.dp)
                        .background(folioColors.terracotta)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val selected = tab == selectedTab
                    val (filledIcon, outlinedIcon) = tabIcons(tab)
                    val tint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "nav_tint_${tab.name}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 6.dp)
                            .testTag("nav_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "0${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) folioColors.terracotta else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                            Icon(
                                imageVector = if (selected) filledIcon else outlinedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = tint,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Text(
                            text = stringResource(tab.labelRes).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AtelierNavigationRail(
    selectedTab: FolioTab,
    onSelectTab: (FolioTab) -> Unit
) {
    val folioColors = LocalFolioColors.current
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Spacer(modifier = Modifier.height(12.dp))
        }
    ) {
        FolioTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val (filledIcon, outlinedIcon) = tabIcons(tab)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) filledIcon else outlinedIcon,
                        contentDescription = stringResource(tab.labelRes)
                    )
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes).uppercase(),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = folioColors.terracotta,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = folioColors.terracottaSoft,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
            )
        }
    }
}

/**
 * Architectural Stationery Sheet — crisp 2.dp corners, 1.dp hairline border,
 * optional top registration rule. Replaces generic rounded cards across modals and feature panels.
 */
@Composable
fun AtelierCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalFolioColors.current.hairlineRule,
    contentPadding: Dp = 16.dp,
    topRuleColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(2.dp)
    val baseMod = if (onClick != null) {
        modifier.clip(shape).clickable(onClick = onClick)
    } else {
        modifier
    }
    Surface(
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shape = shape,
        modifier = baseMod.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (topRuleColor != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(topRuleColor)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun AtelierSectionHeader(
    eyebrow: String,
    title: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 10.dp, height = 1.5.dp)
                            .background(folioColors.terracotta)
                    )
                    Text(
                        text = eyebrow.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(
                        text = "${actionLabel.uppercase()} ->",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.terracotta
                    )
                }
            }
        }
        HorizontalDivider(color = folioColors.ruleStrong.copy(alpha = 0.22f), thickness = 1.dp)
    }
}

/**
 * Letterpress Ink Stamp — sharp 2.dp editorial registration stamp with crisp 1.dp border
 * replacing generic bubbly pastel pills.
 */
@Composable
fun AtelierStatusBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor.copy(alpha = 0.55f),
        border = BorderStroke(0.75.dp, contentColor.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(2.dp),
        modifier = modifier
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun AtelierEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    ctaLabel: String,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AtelierDoubleRule()
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, folioColors.hairlineRule),
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = folioColors.forest,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "EMPTY REGISTER",
                    style = MaterialTheme.typography.labelSmall,
                    color = folioColors.terracotta
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = onCtaClick,
            shape = RoundedCornerShape(2.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Text(ctaLabel.uppercase(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun StudioProfileDialog(
    userEmail: String,
    settings: TaxSettings,
    onSaveStudio: (
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        invoicePrefix: String,
        defaultHourlyRateCents: Long
    ) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var businessName by remember(settings) { mutableStateOf(settings.businessName) }
    var businessEmail by remember(settings) { mutableStateOf(settings.businessEmail.ifBlank { userEmail }) }
    var businessAddress by remember(settings) { mutableStateOf(settings.businessAddress) }
    var currencyCode by remember(settings) { mutableStateOf(settings.currencyCode.ifBlank { "USD" }) }
    var invoicePrefix by remember(settings) { mutableStateOf(settings.invoicePrefix.ifBlank { "FOL" }) }
    var defaultRateInput by remember(settings) {
        mutableStateOf(Formatters.centsToEditableDollars(settings.defaultHourlyRateCents.coerceAtLeast(100L)))
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(2.dp),
            border = BorderStroke(1.dp, folioColors.ruleStrong.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "STUDIO & ACCOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.terracotta
                        )
                        Text(
                            text = "Atelier Identity",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                AtelierDoubleRule()

                AtelierCard(
                    containerColor = folioColors.forestSoft,
                    borderColor = folioColors.forest.copy(alpha = 0.35f),
                    topRuleColor = folioColors.forest,
                    contentPadding = 14.dp
                ) {
                    Text(
                        text = "SIGNED IN WITH GOOGLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.forest
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = userEmail.ifBlank { "Studio Account" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "All studio features unlocked • Cloud Firestore synced",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it.take(100) },
                    label = { Text("Studio / Business Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = businessEmail,
                    onValueChange = { businessEmail = it.take(120) },
                    label = { Text("Billing Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = businessAddress,
                    onValueChange = { businessAddress = it.take(240) },
                    label = { Text("Studio Address (shown on PDF invoices)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = currencyCode,
                        onValueChange = {
                            currencyCode = it.filter { ch -> ch.isLetter() }.uppercase().take(3)
                            validationError = null
                        },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = invoicePrefix,
                        onValueChange = { invoicePrefix = it.uppercase().take(10) },
                        label = { Text("Prefix") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = defaultRateInput,
                        onValueChange = {
                            defaultRateInput = it.take(8)
                            validationError = null
                        },
                        label = { Text("Rate / hr") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.2f)
                    )
                }

                validationError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.terracotta
                    )
                }

                Button(
                    onClick = {
                        val cleanCurr = currencyCode.trim().uppercase().ifEmpty { "USD" }
                        val parsedRate = if (defaultRateInput.isBlank()) {
                            settings.defaultHourlyRateCents
                        } else {
                            Formatters.parseDollarsToCents(defaultRateInput)
                        }
                        when {
                            cleanCurr.length != 3 || !cleanCurr.all { it.isLetter() } -> {
                                validationError = "Currency code must be 3 letters (e.g. USD, EUR, GBP)."
                            }
                            parsedRate == null -> {
                                validationError = "Enter a valid hourly rate."
                            }
                            else -> {
                                validationError = null
                                onSaveStudio(
                                    businessName.trim(),
                                    businessEmail.trim(),
                                    businessAddress.trim(),
                                    cleanCurr,
                                    invoicePrefix.trim().ifBlank { "FOL" },
                                    parsedRate
                                )
                                onDismiss()
                            }
                        }
                    },
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.forest,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_studio_profile_button")
                ) {
                    Text("SAVE STUDIO PROFILE", style = MaterialTheme.typography.labelLarge)
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(2.dp),
                    border = BorderStroke(1.dp, folioColors.terracotta),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = folioColors.terracotta),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sign_out).uppercase(),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
