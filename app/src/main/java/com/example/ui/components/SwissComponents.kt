package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.FolioTab
import com.example.R
import com.example.billing.BillingUiState
import com.example.billing.SubscriptionPlanOffer
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxSettings
import com.example.ui.theme.LocalFolioColors
import java.util.Calendar

@Composable
fun EditorialMasthead(
    sectionLabel: String,
    isPro: Boolean,
    isTestAccount: Boolean = false,
    onTierBadgeClick: () -> Unit,
    onAccountClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val currentQuarter = remember { (Calendar.getInstance().get(Calendar.MONTH) / 3) + 1 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.onBackground)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isTestAccount) "FOLIO // TEST PREVIEW • Q$currentQuarter $currentYear"
                else "FOLIO // Q$currentQuarter $currentYear",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.background
            )
            Text(
                text = sectionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = folioColors.accentRed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Folio",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "LEDGER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (isPro) folioColors.positiveGreenSoft else folioColors.accentRedSoft,
                    border = BorderStroke(
                        1.dp,
                        if (isPro) folioColors.positiveGreen else folioColors.accentRed
                    ),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onTierBadgeClick)
                        .testTag("masthead_tier_badge")
                ) {
                    Text(
                        text = if (isPro) "PRO EDITION" else "GET PRO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isPro) folioColors.positiveGreen else folioColors.accentRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = onAccountClick,
                    modifier = Modifier.testTag("account_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = stringResource(R.string.cd_account_menu),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun SwissBottomIndexBar(
    selectedTab: FolioTab,
    onSelectTab: (FolioTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            FolioTab.entries.forEachIndexed { index, tab ->
                val selected = selectedTab == tab
                val barColor by animateColorAsState(
                    targetValue = if (selected) folioColors.accentRed else MaterialTheme.colorScheme.surface,
                    animationSpec = tween(180),
                    label = "tab_bar_${tab.name}"
                )
                val numberColor by animateColorAsState(
                    targetValue = if (selected) folioColors.accentRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "tab_num_${tab.name}"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(barColor)
                    )
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "0${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = numberColor
                        )
                        Text(
                            text = stringResource(tab.labelRes).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant,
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
fun SwissNavigationRail(
    selectedTab: FolioTab,
    onSelectTab: (FolioTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(
            modifier = Modifier
                .width(96.dp)
                .fillMaxHeight()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FolioTab.entries.forEachIndexed { index, tab ->
                val selected = selectedTab == tab
                val barColor by animateColorAsState(
                    targetValue = if (selected) folioColors.accentRed else Color.Transparent,
                    animationSpec = tween(180),
                    label = "rail_bar_${tab.name}"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp)
                        .testTag("rail_${tab.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .background(barColor)
                    )
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "0${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) folioColors.accentRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(tab.labelRes).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        VerticalDivider(
            modifier = Modifier.fillMaxHeight(),
            thickness = 1.5.dp,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun SwissSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, folioColors.hairlineRule),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { onQueryChange(it.take(80)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(folioColors.accentRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SwissEditorialTabStrip(
    items: List<Pair<String, Boolean>>,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            items.forEachIndexed { index, (label, isSelected) ->
                val underlineColor by animateColorAsState(
                    targetValue = if (isSelected) folioColors.accentRed else Color.Transparent,
                    animationSpec = tween(180),
                    label = "strip_$index"
                )
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectIndex(index) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .height(2.dp)
                            .widthIn(min = 28.dp)
                            .fillMaxWidth()
                            .background(underlineColor)
                    )
                }
            }
        }
        HorizontalDivider(color = folioColors.hairlineRule)
    }
}

@Composable
fun SwissSectionHeader(
    indexLabel: String,
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$indexLabel /",
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.accentRed
                )
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (actionLabel != null && onActionClick != null) {
                TextButton(onClick = onActionClick) {
                    Text(
                        text = actionLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.accentRed
                    )
                }
            } else if (actionLabel != null) {
                Text(
                    text = actionLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun StatusStampBadge(status: InvoiceStatus, modifier: Modifier = Modifier) {
    val folioColors = LocalFolioColors.current
    val (bg, fg) = when (status) {
        InvoiceStatus.PAID -> folioColors.positiveGreenSoft to folioColors.positiveGreen
        InvoiceStatus.OVERDUE -> folioColors.accentRedSoft to folioColors.accentRed
        InvoiceStatus.SENT -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurface
        InvoiceStatus.DRAFT -> folioColors.warningAmberSoft to folioColors.warningAmber
    }
    Surface(
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.75f)),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Text(
            text = status.name,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun FolioPaywallDialog(
    billing: BillingUiState,
    onSelectPlan: (SubscriptionPlanOffer) -> Unit,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var selectedIsAnnual by remember { mutableStateOf(true) }
    val activeOffer = if (selectedIsAnnual) billing.annualOffer else billing.monthlyOffer

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EDITION PRO // SUBSCRIPTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.accentRed
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                Image(
                    painter = painterResource(id = R.drawable.img_editorial_masthead_1796891794476),
                    contentDescription = stringResource(R.string.cd_app_masthead),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                )

                Text(
                    text = "Folio Pro",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Built for independent operators who bill every month and want unbranded studio PDFs plus instant tax exports.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = folioColors.hairlineRule)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProBenefitRow("Unlimited monthly invoices & client records")
                    ProBenefitRow("Unlimited receipt photo vaulting & categories")
                    ProBenefitRow("Unbranded studio PDF invoices")
                    ProBenefitRow("One-tap accountant CSV tax ledger export")
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlanSelectorCard(
                        title = "Annual",
                        price = billing.annualOffer.formattedPrice,
                        subtitle = billing.annualOffer.billingPeriodLabel,
                        selected = selectedIsAnnual,
                        onClick = { selectedIsAnnual = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("plan_annual_card")
                    )
                    PlanSelectorCard(
                        title = "Monthly",
                        price = billing.monthlyOffer.formattedPrice,
                        subtitle = billing.monthlyOffer.billingPeriodLabel,
                        selected = !selectedIsAnnual,
                        onClick = { selectedIsAnnual = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("plan_monthly_card")
                    )
                }

                if (billing.statusNote != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, folioColors.hairlineRule),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = billing.statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = { onSelectPlan(activeOffer) },
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.accentRed,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("subscribe_pro_button")
                ) {
                    Text(
                        text = if (billing.isProActive) "FOLIO PRO ACTIVE"
                        else "SUBSCRIBE — ${activeOffer.formattedPrice}".uppercase(),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onRestorePurchases) {
                        Text(
                            text = "RESTORE PURCHASES",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "CONTINUE FREE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProBenefitRow(text: String) {
    val folioColors = LocalFolioColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            tint = folioColors.positiveGreen,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun PlanSelectorCard(
    title: String,
    price: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Surface(
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) folioColors.accentRed else folioColors.hairlineRule
        ),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) folioColors.accentRed else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = price,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AccountAndStudioDialog(
    userEmail: String,
    isPro: Boolean,
    isTestAccount: Boolean = false,
    settings: TaxSettings,
    onSaveStudio: (
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        invoicePrefix: String
    ) -> Unit,
    onOpenUpgrade: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var businessName by remember(settings) { mutableStateOf(settings.businessName) }
    var businessEmail by remember(settings) { mutableStateOf(settings.businessEmail) }
    var businessAddress by remember(settings) { mutableStateOf(settings.businessAddress) }
    var currencyCode by remember(settings) { mutableStateOf(settings.currencyCode.ifBlank { "USD" }) }
    var invoicePrefix by remember(settings) { mutableStateOf(settings.invoicePrefix.ifBlank { "FOL" }) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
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
                            text = if (isTestAccount) "TEST ACCOUNT // LOCAL PREVIEW" else "STUDIO & ACCOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.accentRed
                        )
                        Text(
                            text = userEmail.ifBlank { "Signed in with Google" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it.take(100) },
                    label = { Text("Studio / Legal Name") },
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
                    label = { Text("Studio Address") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = currencyCode,
                        onValueChange = { currencyCode = it.uppercase().take(3) },
                        label = { Text("Currency (USD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = invoicePrefix,
                        onValueChange = { invoicePrefix = it.uppercase().take(10) },
                        label = { Text("Prefix (FOL)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        onSaveStudio(
                            businessName,
                            businessEmail,
                            businessAddress,
                            currencyCode,
                            invoicePrefix
                        )
                        onDismiss()
                    },
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_studio_button")
                ) {
                    Text("SAVE STUDIO PROFILE", style = MaterialTheme.typography.labelLarge)
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                if (!isPro) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenUpgrade()
                        },
                        shape = MaterialTheme.shapes.extraSmall,
                        border = BorderStroke(1.dp, folioColors.accentRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = "UPGRADE TO FOLIO PRO",
                            style = MaterialTheme.typography.labelLarge,
                            color = folioColors.accentRed
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Text(
                        text = if (isTestAccount) "SIGN IN WITH GOOGLE (CLOUD SYNC)"
                        else stringResource(R.string.sign_out).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
}
