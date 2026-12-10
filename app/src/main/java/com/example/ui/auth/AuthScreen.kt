package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val activity = context as? Activity
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In from current context.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Credential Manager.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private enum class AuthMode { SIGN_IN, SIGN_UP }

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val folioColors = LocalFolioColors.current

    var authMode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var specimenIndex by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var headerVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        headerVisible = true
    }

    val launchGoogleAuth: () -> Unit = {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top broadsheet registration banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.onBackground)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FOLIO // ARCHIVAL LEDGER",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.background
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(folioColors.accentRed)
                )
                Text(
                    text = "EDITION 2026",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.background
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val availableWidth = maxWidth
            val availableHeight = maxHeight
            val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val effectiveHeight = availableHeight / fontScale
            val isWide = availableWidth >= 740.dp
            val isVeryShort = effectiveHeight < 520.dp
            val compactPanel = effectiveHeight < 630.dp
            val showTagline = isWide || effectiveHeight >= 630.dp
            val artworkHeight = when {
                isWide -> (availableHeight * 0.34f).coerceIn(110.dp, 200.dp)
                effectiveHeight >= 540.dp -> (effectiveHeight - 470.dp).coerceIn(80.dp, 210.dp)
                else -> 0.dp
            }
            val showSpecimenBar = isWide || effectiveHeight >= 540.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight()
                            .let { if (effectiveHeight < 480.dp) it.verticalScroll(rememberScrollState()) else it },
                        contentAlignment = Alignment.Center
                    ) {
                        EditorialCoverHero(
                            visible = headerVisible,
                            artworkHeight = artworkHeight,
                            showTagline = showTagline,
                            showSpecimenBar = showSpecimenBar,
                            specimenIndex = specimenIndex,
                            onSelectSpecimen = { specimenIndex = it }
                        )
                    }

                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.5.dp,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Box(
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        AuthActionPanel(
                            authMode = authMode,
                            onSelectMode = {
                                authMode = it
                                errorMessage = null
                            },
                            compact = effectiveHeight < 480.dp,
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onDismissError = { errorMessage = null },
                            onLaunchGoogleAuth = launchGoogleAuth,
                            modifier = Modifier.widthIn(max = 460.dp)
                        )
                    }
                }
            } else {
                val baseModifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                val containerModifier = if (isVeryShort) {
                    baseModifier.verticalScroll(rememberScrollState())
                } else {
                    baseModifier
                }

                Box(
                    modifier = containerModifier,
                    contentAlignment = if (isVeryShort) Alignment.TopCenter else Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compactPanel) 10.dp else 14.dp)
                    ) {
                        EditorialCoverHero(
                            visible = headerVisible,
                            artworkHeight = artworkHeight,
                            showTagline = showTagline,
                            showSpecimenBar = showSpecimenBar,
                            specimenIndex = specimenIndex,
                            onSelectSpecimen = { specimenIndex = it }
                        )

                        AuthActionPanel(
                            authMode = authMode,
                            onSelectMode = {
                                authMode = it
                                errorMessage = null
                            },
                            compact = compactPanel,
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onDismissError = { errorMessage = null },
                            onLaunchGoogleAuth = launchGoogleAuth
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialCoverHero(
    visible: Boolean,
    artworkHeight: Dp,
    showTagline: Boolean,
    showSpecimenBar: Boolean,
    specimenIndex: Int,
    onSelectSpecimen: (Int) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val ruleColor = folioColors.hairlineRule

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)) + slideInVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { -12 }
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Folio.",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "LEDGER",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.accentRed,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Text(
                    text = "INVOICES • TAX • VAULT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (artworkHeight > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val step = 24.dp.toPx()
                            var x = 0f
                            while (x <= size.width) {
                                drawLine(
                                    color = ruleColor.copy(alpha = 0.55f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 0.8.dp.toPx()
                                )
                                x += step
                            }
                            var y = 0f
                            while (y <= size.height) {
                                drawLine(
                                    color = ruleColor.copy(alpha = 0.4f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 0.8.dp.toPx()
                                )
                                y += step
                            }
                        }
                ) {
                    Surface(
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, bottom = 8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_editorial_masthead_1796891794476),
                            contentDescription = stringResource(R.string.cd_app_masthead),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(artworkHeight)
                        )
                    }

                    Surface(
                        color = folioColors.accentRed,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = "SWISS LEDGER",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (showTagline) {
                Text(
                    text = stringResource(R.string.auth_headline),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showSpecimenBar) {
                CompactSpecimenStrip(
                    selectedIndex = specimenIndex,
                    onSelectIndex = onSelectSpecimen
                )
            }
        }
    }
}

@Composable
private fun CompactSpecimenStrip(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val tabs = listOf("01 PDF", "02 TAX", "03 VAULT")

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == selectedIndex
                    val barColor by animateColorAsState(
                        targetValue = if (selected) folioColors.accentRed else Color.Transparent,
                        animationSpec = tween(160),
                        label = "specimen_tab_$idx"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectIndex(idx) }
                            .testTag("auth_specimen_tab_$idx"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(barColor)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (idx < tabs.lastIndex) {
                        VerticalDivider(
                            modifier = Modifier.height(32.dp),
                            color = folioColors.hairlineRule
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground)

            Crossfade(
                targetState = selectedIndex,
                animationSpec = tween(160),
                label = "specimen_content"
            ) { idx ->
                when (idx) {
                    0 -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FOL-104 • KINO STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = folioColors.positiveGreen
                            )
                            Text(
                                text = "Swiss vector PDF export & status stamps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$3,400",
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    1 -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE SAFE TO SPEND",
                                style = MaterialTheme.typography.labelSmall,
                                color = folioColors.positiveGreen
                            )
                            Text(
                                text = "Auto SE 15.3% + income tax & Q1–Q4 filings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$4,520",
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = folioColors.accentRed
                        )
                    }

                    else -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DEDUCTIBLE RECEIPT VAULT",
                                style = MaterialTheme.typography.labelSmall,
                                color = folioColors.accentRed
                            )
                            Text(
                                text = "Private receipt photos & year-scoped CSV",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "CSV",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthActionPanel(
    authMode: AuthMode,
    onSelectMode: (AuthMode) -> Unit,
    compact: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onLaunchGoogleAuth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sign In / Sign Up segmented switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                AuthModeSwitchCell(
                    index = "01",
                    label = stringResource(R.string.auth_tab_sign_in).uppercase(),
                    selected = authMode == AuthMode.SIGN_IN,
                    onClick = { onSelectMode(AuthMode.SIGN_IN) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auth_mode_sign_in")
                )
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                AuthModeSwitchCell(
                    index = "02",
                    label = stringResource(R.string.auth_tab_sign_up).uppercase(),
                    selected = authMode == AuthMode.SIGN_UP,
                    onClick = { onSelectMode(AuthMode.SIGN_UP) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auth_mode_sign_up")
                )
            }

            HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (compact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)
            ) {
                Crossfade(
                    targetState = authMode,
                    animationSpec = tween(160),
                    label = "auth_mode_copy"
                ) { mode ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (mode == AuthMode.SIGN_IN) {
                                stringResource(R.string.auth_signin_headline)
                            } else {
                                stringResource(R.string.auth_signup_headline)
                            },
                            style = if (compact) MaterialTheme.typography.titleLarge
                            else MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (mode == AuthMode.SIGN_IN) {
                                "Sync invoices, receipts, quarterly tax settlements, and Pro status."
                            } else {
                                "Create your private studio ledger via Google—no extra password required."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (mode == AuthMode.SIGN_UP) {
                                AuthBullet("Free starter tier: 3 invoices & 10 vaulted receipts")
                                AuthBullet("Swiss PDF exports & live quarterly tax reserve")
                            } else {
                                AuthBullet("Restores client records & invoice sequence")
                                AuthBullet("Re-syncs Google Play Pro entitlements")
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = folioColors.accentRedSoft,
                        border = BorderStroke(1.dp, folioColors.accentRed),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_error_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = folioColors.accentRed,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissError) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss error",
                                    tint = folioColors.accentRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onLaunchGoogleAuth,
                    enabled = !isLoading,
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "AUTHENTICATING...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        GoogleGMark(
                            modifier = Modifier.size(18.dp),
                            strokeColor = MaterialTheme.colorScheme.onPrimary,
                            accentColor = folioColors.accentRed
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (authMode == AuthMode.SIGN_IN) {
                                stringResource(R.string.sign_in_google).uppercase()
                            } else {
                                stringResource(R.string.sign_up_google).uppercase()
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "USER-ISOLATED FIRESTORE VAULT • ZERO AD TRACKERS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModeSwitchCell(
    index: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(160),
        label = "auth_mode_bg_$index"
    )
    val barColor by animateColorAsState(
        targetValue = if (selected) folioColors.accentRed else Color.Transparent,
        animationSpec = tween(160),
        label = "auth_mode_bar_$index"
    )
    Column(
        modifier = modifier
            .background(bgColor)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(barColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = index,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) folioColors.accentRed else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onBackground
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuthBullet(text: String) {
    val folioColors = LocalFolioColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            tint = folioColors.positiveGreen,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GoogleGMark(
    modifier: Modifier = Modifier,
    strokeColor: Color,
    accentColor: Color
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.18f
        val pad = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        drawArc(
            color = strokeColor,
            startAngle = 0f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = accentColor,
            startAngle = 270f,
            sweepAngle = 45f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        val midY = size.height / 2f
        drawLine(
            color = strokeColor,
            start = Offset(size.width * 0.50f, midY),
            end = Offset(size.width - pad * 0.25f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
