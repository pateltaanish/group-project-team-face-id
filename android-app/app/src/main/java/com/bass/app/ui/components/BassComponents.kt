package com.bass.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bass.app.R
import com.bass.app.ui.theme.BassColors

private val CardShape = RoundedCornerShape(24.dp)

private val GlassBrush =
    Brush.verticalGradient(listOf(Color(0x0EFFFFFF), Color(0x04FFFFFF)))

val HeroBrush =
    Brush.linearGradient(listOf(BassColors.HeroStart, BassColors.HeroMid, BassColors.Mint))

/** Glass card: dark green surface, soft top highlight, hairline lime border. */
@Composable
fun BassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides BassColors.Text) {
        Column(
            modifier =
                modifier.fillMaxWidth()
                    .clip(CardShape)
                    .background(BassColors.Surface)
                    .background(GlassBrush)
                    .border(1.dp, BassColors.Line, CardShape)
                    .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/** The one lime gradient card per screen that holds the key fact. */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides BassColors.OnLime) {
        Column(
            modifier =
                modifier.fillMaxWidth()
                    .shadow(24.dp, CardShape, ambientColor = BassColors.Lime, spotColor = BassColors.Lime)
                    .clip(CardShape)
                    .background(HeroBrush)
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    description: String? = null,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (description != null) {
                Text(
                    text = description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (action != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = action,
            )
        }
    }
}

enum class ChipTone { DEFAULT, INFO, SUCCESS, WARNING, ERROR }

@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    tone: ChipTone = ChipTone.DEFAULT,
) {
    val foreground = when (tone) {
        ChipTone.DEFAULT -> BassColors.Muted
        ChipTone.INFO -> BassColors.Mint
        ChipTone.SUCCESS -> BassColors.LimeSoft
        ChipTone.WARNING -> BassColors.Amber
        ChipTone.ERROR -> BassColors.Red
    }
    val background =
        if (tone == ChipTone.DEFAULT) Color(0x0FFFFFFF) else foreground.copy(alpha = 0.13f)
    Row(
        modifier =
            modifier.clip(RoundedCornerShape(999.dp))
                .background(background)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(foreground))
        Text(
            text = text,
            color = foreground,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** BASS face-scan logo in a glowing glass tile, optionally above the wordmark. */
@Composable
fun BassLogo(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    showWordmark: Boolean = true,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LogoTile(size)
        if (showWordmark) {
            Spacer(Modifier.height(size * 0.18f))
            Wordmark(fontSizeSp = (size.value * 0.2f).coerceAtLeast(14f))
        }
    }
}

/** Small header lockup: logo tile beside the "BASS" wordmark. */
@Composable
fun BassLogoInline(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LogoTile(34.dp)
        Wordmark(fontSizeSp = 17f)
    }
}

@Composable
private fun LogoTile(size: Dp) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier =
            Modifier.size(size)
                .shadow(size * 0.4f, shape, ambientColor = BassColors.Lime, spotColor = BassColors.Lime)
                .clip(shape)
                .background(BassColors.Surface)
                .background(
                    Brush.linearGradient(listOf(Color(0x38B8F36B), Color(0x0F5FD6A0))),
                )
                .border(1.dp, Color(0x40B8F36B), shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_bass_mark),
            contentDescription = null,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}

@Composable
private fun Wordmark(fontSizeSp: Float) {
    Text(
        text = "BASS",
        color = BassColors.Lime,
        fontSize = fontSizeSp.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (fontSizeSp * 0.28f).sp,
    )
}

/** Full-screen background with a soft lime glow at the top. */
@Composable
fun GlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier.fillMaxSize()
                .background(BassColors.Background)
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0x2E96F06E), Color.Transparent),
                            center = Offset(size.width / 2f, -size.width * 0.15f),
                            radius = size.width * 1.1f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0x145FD6A0), Color.Transparent),
                            center = Offset(size.width, size.height),
                            radius = size.width * 0.9f,
                        ),
                    )
                },
    ) {
        CompositionLocalProvider(LocalContentColor provides BassColors.Text) {
            content()
        }
    }
}

/** Line icons drawn in code (no icon library dependency). */
enum class BassGlyph { HOME, PEOPLE, ACTIVITY, SETTINGS, REFRESH, LOGOUT }

@Composable
fun BassIcon(
    glyph: BassGlyph,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), tint, style = stroke)
        when (glyph) {
            BassGlyph.HOME -> path {
                moveTo(4f * s, 11f * s); lineTo(12f * s, 4f * s); lineTo(20f * s, 11f * s)
                moveTo(6f * s, 9.5f * s); lineTo(6f * s, 20f * s); lineTo(18f * s, 20f * s)
                lineTo(18f * s, 9.5f * s)
                moveTo(10f * s, 20f * s); lineTo(10f * s, 14f * s); lineTo(14f * s, 14f * s)
                lineTo(14f * s, 20f * s)
            }
            BassGlyph.PEOPLE -> {
                drawCircle(tint, 3.6f * s, Offset(9f * s, 8f * s), style = stroke)
                path {
                    moveTo(2.5f * s, 20f * s)
                    cubicTo(3f * s, 15f * s, 15f * s, 15f * s, 15.5f * s, 20f * s)
                    moveTo(15f * s, 4.6f * s)
                    cubicTo(19f * s, 5f * s, 19f * s, 11f * s, 15f * s, 11.4f * s)
                    moveTo(17.5f * s, 14.5f * s)
                    cubicTo(20f * s, 15.5f * s, 21f * s, 17.5f * s, 21.5f * s, 20f * s)
                }
            }
            BassGlyph.ACTIVITY -> path {
                moveTo(3f * s, 12f * s); lineTo(7f * s, 12f * s); lineTo(10f * s, 5f * s)
                lineTo(14f * s, 19f * s); lineTo(17f * s, 12f * s); lineTo(21f * s, 12f * s)
            }
            BassGlyph.SETTINGS -> {
                drawCircle(tint, 3f * s, center, style = stroke)
                drawCircle(tint, 7f * s, center, style = stroke)
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0)
                    val dx = kotlin.math.cos(angle).toFloat()
                    val dy = kotlin.math.sin(angle).toFloat()
                    drawLine(
                        tint,
                        Offset(center.x + dx * 7f * s, center.y + dy * 7f * s),
                        Offset(center.x + dx * 9.5f * s, center.y + dy * 9.5f * s),
                        strokeWidth = 2.2f * s,
                        cap = StrokeCap.Round,
                    )
                }
            }
            BassGlyph.REFRESH -> {
                drawArc(
                    tint, startAngle = -60f, sweepAngle = 300f, useCenter = false,
                    topLeft = Offset(4.5f * s, 4.5f * s), size = Size(15f * s, 15f * s),
                    style = stroke,
                )
                path {
                    moveTo(15.8f * s, 3.2f * s); lineTo(16.2f * s, 6.4f * s)
                    lineTo(13f * s, 7f * s)
                }
            }
            BassGlyph.LOGOUT -> path {
                moveTo(10f * s, 4f * s); lineTo(5.5f * s, 4f * s)
                quadraticTo(4f * s, 4f * s, 4f * s, 5.5f * s); lineTo(4f * s, 18.5f * s)
                quadraticTo(4f * s, 20f * s, 5.5f * s, 20f * s); lineTo(10f * s, 20f * s)
                moveTo(10f * s, 12f * s); lineTo(20f * s, 12f * s)
                moveTo(16f * s, 8f * s); lineTo(20f * s, 12f * s); lineTo(16f * s, 16f * s)
            }
        }
    }
}

/** Square glass icon button used in the header (refresh, log out). */
@Composable
fun GlassIconButton(
    glyph: BassGlyph,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier =
            modifier.size(42.dp)
                .clip(shape)
                .background(Color(0x0DFFFFFF))
                .border(1.dp, BassColors.Line, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        BassIcon(
            glyph = glyph,
            tint = if (enabled) BassColors.Text else BassColors.Dim,
            size = 20.dp,
        )
    }
}

/** Thin lime progress track (battery). [fraction] is 0..1. */
@Composable
fun GlowBar(fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(8.dp)) {
        drawTrack(Color(0x14FFFFFF), size.width)
        drawTrack(BassColors.Lime, size.width * fraction.coerceIn(0f, 1f))
    }
}

private fun DrawScope.drawTrack(color: Color, width: Float) {
    if (width <= 0f) return
    drawRoundRect(
        color = color,
        size = Size(width, size.height),
        cornerRadius = CornerRadius(size.height / 2f),
    )
}
