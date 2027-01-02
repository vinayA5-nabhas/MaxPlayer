package com.maxplayer.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maxplayer.app.data.ReleaseNoteBlockType
import com.maxplayer.app.data.UpdateChecker
import com.maxplayer.app.ui.theme.MaxGreen

/**
 * Signature Max Player dialog shell — crisp neutral monochrome elevation,
 * hairline border, consistent typography, and clean action footer.
 */
@Composable
fun MaxDialog(
    title: String,
    onDismissRequest: () -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    maxWidth: Dp = 420.dp,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp
    val screenHeightDp = config.screenHeightDp
    val isLandscape = screenWidthDp > screenHeightDp

    val landscapeCap = minOf(maxWidth, 360.dp)
    val targetWidth = if (isLandscape) {
        minOf((screenWidthDp * 0.50f).dp, landscapeCap).coerceAtLeast(272.dp)
    } else {
        minOf((screenWidthDp * 0.88f).dp, maxWidth).coerceAtLeast(260.dp)
    }
    val maxDialogHeight = if (isLandscape) {
        (screenHeightDp * 0.80f).coerceAtLeast(220f).dp
    } else {
        (screenHeightDp * 0.84f).coerceAtLeast(300f).dp
    }

    val hPad = if (isLandscape) 16.dp else 20.dp
    val topPad = if (isLandscape) 14.dp else 18.dp
    val headerBottomPad = if (isLandscape) 8.dp else 12.dp
    val iconBoxSize = if (isLandscape) 32.dp else 36.dp
    val iconSize = if (isLandscape) 17.dp else 19.dp
    val titleFontSize = if (isLandscape) 16.sp else 18.sp
    val cs = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.surfaceContainerHigh,
            border = BorderStroke(1.dp, cs.outlineVariant),
            shadowElevation = 16.dp,
            modifier = Modifier
                .width(targetWidth)
                .padding(vertical = if (isLandscape) 10.dp else 16.dp)
                .heightIn(max = maxDialogHeight)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = hPad, end = hPad, top = topPad, bottom = headerBottomPad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(iconBoxSize)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = cs.onSurface,
                            fontSize = titleFontSize,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                color = cs.onSurfaceVariant,
                                fontSize = if (isLandscape) 11.sp else 12.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Content Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = hPad),
                    content = content
                )

                // Footer Actions
                if (footer != null) {
                    Spacer(Modifier.height(if (isLandscape) 10.dp else 14.dp))
                    HorizontalDivider(
                        thickness = 0.7.dp,
                        color = cs.outlineVariant.copy(alpha = 0.7f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isLandscape) 12.dp else 16.dp,
                                vertical = if (isLandscape) 8.dp else 11.dp
                            ),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        content = footer
                    )
                } else {
                    Spacer(Modifier.height(if (isLandscape) 12.dp else 16.dp))
                }
            }
        }
    }
}

@Composable
fun MaxDialogPrimaryButton(
    text: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val container = if (destructive) cs.error else MaxGreen
    val content = if (destructive) cs.onError else Color.Black

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = cs.surfaceVariant,
            disabledContentColor = cs.onSurfaceVariant
        )
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun MaxDialogSecondaryButton(
    text: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Sleek filled input field replacing boxy default Material OutlinedTextFields.
 */
@Composable
fun MaxTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = cs.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = cs.onSurfaceVariant.copy(alpha = 0.65f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = singleLine,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cs.surfaceVariant.copy(alpha = 0.65f),
                unfocusedContainerColor = cs.surfaceVariant.copy(alpha = 0.50f),
                focusedBorderColor = MaxGreen,
                unfocusedBorderColor = cs.outlineVariant,
                cursorColor = MaxGreen,
                focusedTextColor = cs.onSurface,
                unfocusedTextColor = cs.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Uppercase tracked section header for Settings & grouped panels.
 */
@Composable
fun MaxSectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp)
    )
}

/**
 * Grouped rounded card container for Settings screens.
 */
@Composable
fun MaxSettingGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun MaxGroupDivider() {
    HorizontalDivider(
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

/**
 * Clean grouped settings row with uniform rounded icon tile, title, value/subtitle, and optional chevron.
 */
@Composable
fun MaxSettingRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconAccent: Boolean = false,
    trailingValue: String? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (iconAccent) MaxGreen.copy(alpha = 0.14f) else cs.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (iconAccent) MaxGreen else cs.onSurface.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = cs.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!trailingValue.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingValue,
                color = MaxGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        if (showChevron && onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Clean grouped toggle row matching MaxSettingRow identically.
 */
@Composable
fun MaxSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.onSurface.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = cs.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = MaxGreen,
                uncheckedThumbColor = cs.onSurfaceVariant,
                uncheckedTrackColor = cs.surfaceVariant,
                uncheckedBorderColor = cs.outline
            )
        )
    }
}

/**
 * Clean selectable option row used across all picker dialogs (Theme, Orientation,
 * Resume, Aspect Ratio, Sleep Timer, Language, Audio/Subtitle Tracks).
 */
@Composable
fun MaxSelectableRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaxGreen.copy(alpha = 0.14f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, MaxGreen.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) MaxGreen else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = if (selected) MaxGreen else cs.onSurface,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = cs.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(CircleShape)
                .background(if (selected) MaxGreen else Color.Transparent)
                .then(
                    if (!selected) Modifier.border(1.5.dp, cs.outline, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = Color.Black,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

/**
 * Clean key-value detail row for Properties, Media Info, and Audio Info dialogs.
 */
@Composable
fun MaxInfoRow(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label.uppercase(),
            color = cs.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            color = cs.onSurface,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}


/**
 * Converts simple inline Markdown (**bold**, __bold__, `code`, *italic*, ~~strike~~)
 * into a clean Compose [AnnotatedString] with zero literal formatting characters.
 */
private fun formatInlineMarkdown(
    rawText: String,
    boldColor: Color
): AnnotatedString {
    val tokenRegex = Regex("\\*\\*([^*]+)\\*\\*|__([^_]+)__|`([^`]+)`|~~([^~]+)~~|\\*([^\\s*][^*]*?)\\*")
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(rawText)) {
            if (match.range.first > cursor) {
                val plain = rawText.substring(cursor, match.range.first)
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                append(plain)
            }
            val bold1 = match.groups[1]?.value
            val bold2 = match.groups[2]?.value
            val code = match.groups[3]?.value
            val strike = match.groups[4]?.value
            val italic = match.groups[5]?.value

            when {
                bold1 != null -> withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.SemiBold)) {
                    append(bold1.replace("`", ""))
                }
                bold2 != null -> withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.SemiBold)) {
                    append(bold2.replace("`", ""))
                }
                code != null -> withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.Medium)) {
                    append(code)
                }
                strike != null -> append(strike)
                italic != null -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) {
                    append(italic.replace("`", ""))
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < rawText.length) {
            val tail = rawText.substring(cursor)
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
            append(tail)
        }
    }
}

/**
 * Clean, rich-formatted GitHub release notes renderer for the in-app Update Available dialog.
 */
@Composable
fun MaxReleaseNotesContent(
    rawNotes: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val blocks = UpdateChecker.parseReleaseNotes(rawNotes)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block.type) {
                ReleaseNoteBlockType.HEADING -> {
                    Text(
                        text = block.text.uppercase(),
                        color = MaxGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                ReleaseNoteBlockType.BULLET -> {
                    val formatted = formatInlineMarkdown(block.text, boldColor = cs.onSurface)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MaxGreen)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = formatted,
                            color = cs.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                ReleaseNoteBlockType.PARAGRAPH -> {
                    val formatted = formatInlineMarkdown(block.text, boldColor = cs.onSurface)
                    Text(
                        text = formatted,
                        color = cs.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}
