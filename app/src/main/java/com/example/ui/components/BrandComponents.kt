package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ConnectionMode
import com.example.domain.model.GrantStatus
import com.example.ui.StatusMessage
import com.example.ui.theme.BorderLine
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandGoldSoft
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MutedInk
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.WarmPaper

/** Exact unmodified official horizontal SKILLGRAH logo. */
@Composable
fun SkillgrahHorizontalLogo(
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    onLightTile: Boolean = false
) {
    val logoImage = @Composable {
        Image(
            painter = painterResource(id = R.drawable.skillgrah_logo_horizontal),
            contentDescription = stringResource(id = R.string.logo_cd),
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(height)
        )
    }
    if (onLightTile) {
        Surface(
            color = SoftSurface,
            shape = RoundedCornerShape(4.dp),
            modifier = modifier
        ) {
            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                logoImage()
            }
        }
    } else {
        Box(modifier = modifier) { logoImage() }
    }
}

/** Exact unmodified official circular SKILLGRAH emblem. */
@Composable
fun SkillgrahEmblemBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Image(
        painter = painterResource(id = R.drawable.skillgrah_emblem),
        contentDescription = stringResource(id = R.string.emblem_cd),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    )
}

/** Transparent, honest banner showing whether data is Live Flask, Cached Offline, or Demo Preview. */
@Composable
fun ConnectionStatusBar(
    mode: ConnectionMode,
    pendingOutboxCount: Int,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon, label) = when (mode) {
        ConnectionMode.CONNECTED_LIVE -> Quad(
            StatusSuccessBg,
            StatusSuccess,
            Icons.Outlined.CloudDone,
            if (pendingOutboxCount > 0) "Connected to Flask · $pendingOutboxCount pending sync" else "Connected to live Flask backend"
        )
        ConnectionMode.OFFLINE_CACHED -> Quad(
            StatusWarningBg,
            StatusWarning,
            Icons.Outlined.CloudOff,
            if (pendingOutboxCount > 0) "Offline cached · $pendingOutboxCount queued" else "Offline — showing cached data"
        )
        ConnectionMode.DEMO_PREVIEW -> Quad(
            BrandGoldSoft,
            DeepNavy,
            Icons.Outlined.Info,
            "Demo Preview — connect Flask URL for live data"
        )
    }
    Surface(
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSettings)
            .testTag("connection_status_banner")
            .semantics { contentDescription = "$label. Tap to configure Flask server URL." }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg
                )
            }
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Server settings",
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun InlineStatusNotice(
    message: StatusMessage,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        message.isError -> StatusDangerBg
        message.isWarning -> StatusWarningBg
        else -> StatusSuccessBg
    }
    val fg = when {
        message.isError -> StatusDanger
        message.isWarning -> StatusWarning
        else -> StatusSuccess
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("status_notice")
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .background(fg, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss message",
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Minimal warm editorial card matching website's bordered flat surface style. */
@Composable
fun SkillgrahCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = SoftSurface,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, BorderLine),
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

@Composable
fun StatusPill(
    label: String,
    bgColor: Color,
    fgColor: Color,
    borderColor: Color = fgColor.copy(alpha = 0.24f),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(3.dp))
            .border(1.dp, borderColor, RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor
        )
    }
}

@Composable
fun GrantStatusPill(status: GrantStatus) {
    val (bg, fg) = when (status) {
        GrantStatus.APPROVED -> StatusSuccessBg to StatusSuccess
        GrantStatus.REJECTED, GrantStatus.SUSPENDED, GrantStatus.REVOKED -> StatusDangerBg to StatusDanger
        GrantStatus.INTERVIEW_SCHEDULED -> BrandPurpleSoft to BrandPurple
        GrantStatus.PENDING, GrantStatus.UNDER_REVIEW -> StatusWarningBg to StatusWarning
    }
    StatusPill(label = status.displayLabel, bgColor = bg, fgColor = fg)
}

@Composable
fun SkillgrahPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useGold: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (useGold) BrandGold else DeepNavy,
            contentColor = if (useGold) DeepNavy else SoftSurface
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
        modifier = modifier
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SkillgrahSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (enabled) DeepNavy else BorderLine),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = DeepNavy),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun NoteCallout(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = BrandGold
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(WarmPaper, RoundedCornerShape(4.dp))
            .border(1.dp, BorderLine, RoundedCornerShape(4.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .background(accentColor, RoundedCornerShape(2.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = MutedInk)
    }
}

@Composable
fun categoryIconFor(slug: String): ImageVector = when (slug) {
    "technology" -> Icons.Outlined.Computer
    "creative" -> Icons.Outlined.Brush
    "life-skills" -> Icons.Outlined.Schedule
    "communication" -> Icons.Outlined.ChatBubbleOutline
    "business" -> Icons.Outlined.BusinessCenter
    "science" -> Icons.Outlined.Science
    "finance" -> Icons.Outlined.AccountBalanceWallet
    else -> Icons.Outlined.Computer
}
