package com.github.gezimos.inkos.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.util.Locale

/**
 * Crisp ink-framed dialog replacing Material elevation cards with high-contrast borders.
 */
@Composable
fun InkDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.container(roundedRadius = 12.dp, pillRadius = 20.dp)

    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.paper, shape)
                .border(InkTheme.spacing.strokeStrong, colors.borderStrong, shape)
                .padding(20.dp)
        ) {
            Text(
                text = title.uppercase(Locale.getDefault()),
                style = InkTheme.typography.pageTitle,
                color = colors.ink
            )
            Spacer(modifier = Modifier.height(10.dp))
            InkDashedDivider()
            Spacer(modifier = Modifier.height(14.dp))

            content()

            if (!dismissText.isNullOrBlank() || (!confirmText.isNullOrBlank() && onConfirm != null)) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!dismissText.isNullOrBlank()) {
                        InkOutlinedButton(
                            text = dismissText,
                            onClick = onDismissRequest
                        )
                    }
                    if (!confirmText.isNullOrBlank() && onConfirm != null) {
                        if (!dismissText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        InkPrimaryButton(
                            text = confirmText,
                            onClick = onConfirm
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet surface styled with InkOS top border, minimal handle, and safe bottom insets.
 */
@Composable
fun InkBottomSheetFrame(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = InkTheme.colors
    val topShape = RoundedCornerShape(
        topStart = if (InkTheme.shapes.style == InkShapeStyle.SQUARE) 0.dp else 18.dp,
        topEnd = if (InkTheme.shapes.style == InkShapeStyle.SQUARE) 0.dp else 18.dp
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(topShape)
            .background(colors.paper, topShape)
            .border(InkTheme.spacing.strokeStrong, colors.borderStrong, topShape)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(3.dp)
                .background(colors.inkMuted, CircleShape)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title.uppercase(Locale.getDefault()),
            style = InkTheme.typography.pageTitle,
            color = colors.ink
        )
        Spacer(modifier = Modifier.height(10.dp))
        InkDashedDivider()
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

/**
 * Minimalist ink page indicator dots (solid dot for active page, outlined ring for inactive).
 */
@Composable
fun InkPageDots(
    currentPage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    if (pageCount <= 1) return
    val colors = InkTheme.colors
    val scale = InkTheme.screenScale

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp.inkScaled(scale)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until pageCount) {
            val active = i == currentPage
            val size = (if (active) 10.dp else 8.dp).inkScaled(scale)
            Box(
                modifier = Modifier
                    .size(size)
                    .then(
                        if (active) {
                            Modifier.background(colors.ink, CircleShape)
                        } else {
                            Modifier.border(1.5.dp, colors.ink, CircleShape)
                        }
                    )
            )
        }
    }
}
