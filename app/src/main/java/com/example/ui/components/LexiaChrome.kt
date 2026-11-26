package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors

@Composable
fun CsjBackdropContainer(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    val overlayColor by animateColorAsState(
        targetValue = extra.backdropOverlay,
        animationSpec = tween(durationMillis = 400),
        label = "csj_overlay_color"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extra.ivory)
    ) {
        Crossfade(
            targetState = isDarkTheme,
            animationSpec = tween(durationMillis = 400),
            label = "csj_backdrop_crossfade"
        ) { dark ->
            Image(
                painter = painterResource(
                    id = if (dark) R.drawable.bg_csj_night else R.drawable.bg_csj_day
                ),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayColor)
        )
        content()
    }
}

@Composable
fun LexiaMonogramBadge(
    size: Dp = 44.dp,
    cornerRadius: Dp = 10.dp,
    fontSize: TextUnit = 22.sp,
    modifier: Modifier = Modifier
) {
    val extra = MaterialTheme.lexiaColors
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(extra.bronze),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "L",
            style = TextStyle(
                fontFamily = LibreBaskervilleFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize
            ),
            color = extra.onBronze
        )
    }
}

@Composable
fun ThemeTogglePill(
    isDarkTheme: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    compactLabel: Boolean = false
) {
    val extra = MaterialTheme.lexiaColors
    val label = if (isDarkTheme) "Modo claro" else "Modo oscuro"
    val a11y = if (isDarkTheme) {
        stringResource(R.string.toggle_theme_to_light)
    } else {
        stringResource(R.string.toggle_theme_to_dark)
    }

    Surface(
        color = extra.paper,
        shape = CircleShape,
        border = BorderStroke(1.dp, extra.line),
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .semantics { contentDescription = a11y }
            .clickable(role = Role.Button, onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription = null,
                tint = extra.text,
                modifier = Modifier.size(16.dp)
            )
            if (!compactLabel) {
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = extra.text,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SectionHeaderBlock(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    compactTitle: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val extra = MaterialTheme.lexiaColors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow.uppercase(),
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 2.1.sp
                ),
                color = extra.bronze
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = LibreBaskervilleFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compactTitle) 20.sp else 28.sp,
                    lineHeight = if (compactTitle) 24.sp else 32.sp
                ),
                color = extra.text
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.muted
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun FueroPillRow(
    fueros: List<String>,
    selectedFuero: String,
    onSelectFuero: (String) -> Unit,
    modifier: Modifier = Modifier,
    showActiveIndexBadge: Boolean = false,
    testTagPrefix: String = "fuero_pill"
) {
    val extra = MaterialTheme.lexiaColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "FUERO",
            style = TextStyle(
                fontFamily = SourceSans3FontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.sp
            ),
            color = extra.muted,
            modifier = Modifier.padding(end = 2.dp)
        )

        fueros.forEach { fuero ->
            val selected = selectedFuero == fuero
            Surface(
                color = if (selected) extra.chipActiveBg else extra.paper,
                shape = CircleShape,
                border = if (selected) null else BorderStroke(1.dp, extra.line),
                shadowElevation = if (selected) 2.dp else 0.dp,
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.RadioButton) { onSelectFuero(fuero) }
                    .testTag("${testTagPrefix}_$fuero")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = fuero,
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = if (selected) extra.chipActiveText else extra.text,
                        maxLines = 1
                    )
                }
            }
        }

        if (showActiveIndexBadge) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(extra.emeraldActiveDot)
                )
                Text(
                    text = "Índice de trabajo activo",
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SearchPillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearchAction: (() -> Unit)? = null
) {
    val extra = MaterialTheme.lexiaColors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = extra.placeholder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = extra.muted,
                modifier = Modifier.size(19.dp)
            )
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchAction?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = extra.paper,
            unfocusedContainerColor = extra.paper,
            focusedBorderColor = extra.steel,
            unfocusedBorderColor = extra.line,
            focusedTextColor = extra.text,
            unfocusedTextColor = extra.text,
            cursorColor = extra.bronze
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
    )
}
