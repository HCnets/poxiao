package com.poxiao.app.zhijing.ui.classroom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.poxiao.app.ui.theme.PoxiaoThemeState

internal val ClassroomCream = Color(0xFFFBF7ED)
internal val ClassroomGold = Color(0xFFB8892F)

@Composable
internal fun ClassroomFrame(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = palette.ink,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            content()
        }
    }
}

@Composable
internal fun ClassroomHeaderButton(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    val palette = PoxiaoThemeState.palette
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun ClassroomRefreshButton(onClick: () -> Unit) {
    ClassroomHeaderButton(text = "刷新", onClick = onClick, icon = Icons.Rounded.Refresh)
}

@Composable
internal fun ClassroomSectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.softText,
                )
            }
            content()
        }
    }
}

@Composable
internal fun ClassroomPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = PoxiaoThemeState.palette
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primary,
            contentColor = palette.pillOn,
            disabledContainerColor = palette.primary.copy(alpha = 0.4f),
            disabledContentColor = palette.pillOn.copy(alpha = 0.7f),
        ),
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ClassroomSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = PoxiaoThemeState.palette
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.55f)),
    ) {
        Text(text, color = palette.primary, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun ClassroomTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    val palette = PoxiaoThemeState.palette
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = if (placeholder.isBlank()) null else {
            { Text(placeholder, style = MaterialTheme.typography.bodySmall) }
        },
        singleLine = singleLine,
        minLines = minLines,
        isError = isError,
        supportingText = if (supportingText.isNullOrBlank()) null else {
            { Text(supportingText) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.primary,
            unfocusedBorderColor = palette.cardBorder,
            focusedLabelColor = palette.primary,
            cursorColor = palette.primary,
        ),
    )
}

@Composable
internal fun ClassroomProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val palette = PoxiaoThemeState.palette
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(10.dp),
        color = palette.primary,
        trackColor = palette.primary.copy(alpha = 0.14f),
    )
}

@Composable
internal fun ClassroomTag(text: String, tone: Color = ClassroomGold) {
    val palette = PoxiaoThemeState.palette
    Box(
        modifier = Modifier
            .background(tone.copy(alpha = 0.14f), RoundedCornerShape(9.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (tone == ClassroomGold) palette.ink else tone,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun ClassroomLoadingState(text: String = "正在加载…") {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = palette.primary)
        Spacer(modifier = Modifier.height(14.dp))
        Text(text, color = palette.softText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ClassroomErrorState(message: String, onRetry: (() -> Unit)? = null) {
    val palette = PoxiaoThemeState.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.warning.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("连接提示", fontWeight = FontWeight.SemiBold, color = palette.ink)
            Text(message, style = MaterialTheme.typography.bodySmall, color = palette.softText)
            if (onRetry != null) {
                ClassroomSecondaryButton(text = "重试", onClick = onRetry)
            }
        }
    }
}

@Composable
internal fun ClassroomEmptyState(title: String, detail: String) {
    val palette = PoxiaoThemeState.palette
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = palette.softText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun ClassroomInlineError(message: String) {
    val palette = PoxiaoThemeState.palette
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = palette.warning,
    )
}
