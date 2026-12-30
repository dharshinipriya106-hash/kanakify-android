package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.DefaultCatalog
import com.example.domain.Money
import com.example.ui.theme.KanakBrightBlue
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakOrangeDeep
import com.example.ui.theme.KanakOrangeLight
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.min

/**
 * Rounded vibrant orange square containing the crisp white angular K logo mark.
 */
@Composable
fun KanakifyLogoMark(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val cornerRadius = size * 0.25f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(KanakOrangeLight, KanakOrange, KanakOrangeDeep)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.58f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = w * 0.22f
            // Vertical stem
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.08f, h * 0.04f),
                size = Size(stroke, h * 0.92f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Upper diagonal arm
            val upperArm = Path().apply {
                moveTo(w * 0.24f, h * 0.56f)
                lineTo(w * 0.72f, h * 0.04f)
                lineTo(w * 0.97f, h * 0.04f)
                lineTo(w * 0.44f, h * 0.60f)
                close()
            }
            drawPath(upperArm, color = Color.White)
            // Lower angular leg (separated cut matching reference)
            val lowerLeg = Path().apply {
                moveTo(w * 0.48f, h * 0.63f)
                lineTo(w * 0.65f, h * 0.49f)
                lineTo(w * 0.97f, h * 0.96f)
                lineTo(w * 0.71f, h * 0.96f)
                close()
            }
            drawPath(lowerLeg, color = Color.White)
        }
    }
}

/**
 * Kanakify wordmark ("Kanak" navy + "ify" orange) with exact tagline "Your Money. Your Control."
 */
@Composable
fun KanakifyWordmark(
    modifier: Modifier = Modifier,
    logoSize: Dp = 44.dp,
    showTagline: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KanakifyLogoMark(size = logoSize)
        Column {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = KanakNavy, fontWeight = FontWeight.ExtraBold)) {
                        append("Kanak")
                    }
                    withStyle(SpanStyle(color = KanakOrange, fontWeight = FontWeight.ExtraBold)) {
                        append("ify")
                    }
                },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 23.sp,
                    letterSpacing = (-0.5).sp
                ),
                maxLines = 1
            )
            if (showTagline) {
                Text(
                    text = DefaultCatalog.BRAND_TAGLINE,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp
                    ),
                    color = KanakNavy.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Signature Royal Blue / Navy Balance Hero Card with rising orange bars, curved wave,
 * visibility toggle, and "Every Rupee Counts." badge.
 */
@Composable
fun KanakifyBalanceHero(
    title: String,
    balancePaise: Long,
    subtitleNote: String,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(KanakRoyalBlue, KanakNavy)
                )
            )
    ) {
        // Decorative rising bars, curved orange arrow & bottom orange wave
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Subtle bright glow behind bars
            drawCircle(
                color = KanakBrightBlue.copy(alpha = 0.35f),
                radius = h * 0.72f,
                center = Offset(w * 0.78f, h * 0.48f)
            )

            // Bottom right orange wave accent
            val wave = Path().apply {
                moveTo(w * 0.46f, h)
                quadraticTo(w * 0.62f, h * 0.74f, w * 0.78f, h * 0.85f)
                quadraticTo(w * 0.90f, h * 0.92f, w, h * 0.54f)
                lineTo(w, h)
                close()
            }
            drawPath(wave, color = KanakOrange)

            // 4 ascending orange bars
            val barWidths = w * 0.048f
            val baseX = w * 0.64f
            val barGap = w * 0.068f
            val baseY = h * 0.89f
            val heights = listOf(h * 0.16f, h * 0.27f, h * 0.40f, h * 0.53f)
            heights.forEachIndexed { idx, bh ->
                val x = baseX + idx * barGap
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(KanakOrangeLight, KanakOrangeDeep)
                    ),
                    topLeft = Offset(x, baseY - bh),
                    size = Size(barWidths, bh),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            // Rising orange arrow curve above bars
            val arrowPath = Path().apply {
                moveTo(baseX - w * 0.02f, baseY - h * 0.24f)
                quadraticTo(baseX + w * 0.11f, baseY - h * 0.46f, baseX + w * 0.25f, baseY - h * 0.64f)
            }
            drawPath(
                arrowPath,
                color = KanakOrangeLight,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Arrow head
            val tip = Offset(baseX + w * 0.255f, baseY - h * 0.645f)
            val head = Path().apply {
                moveTo(tip.x - 10.dp.toPx(), tip.y + 1.dp.toPx())
                lineTo(tip.x, tip.y)
                lineTo(tip.x - 2.dp.toPx(), tip.y + 11.dp.toPx())
            }
            drawPath(
                head,
                color = KanakOrangeLight,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.88f)
                )
                IconButton(
                    onClick = onToggleHidden,
                    modifier = Modifier.testTag("hero_balance_eye_toggle")
                ) {
                    Icon(
                        imageVector = if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (hidden) "Show balance" else "Hide balance",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = if (hidden) "₹ ••••••" else Money.formatInr(balancePaise, compactZeroPaise = false),
                style = MoneyTextStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.14f)
            ) {
                Text(
                    text = DefaultCatalog.HERO_TAGLINE,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = KanakOrangeLight,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitleNote,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Pastel Quick Action tile matching the reference 4x2 grid.
 */
@Composable
fun KanakifyQuickTile(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    tileBg: Color,
    iconBg: Color = tileBg,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = tileBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
        shadowElevation = 1.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = KanakNavy
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Real-data Donut Chart for Income vs Expenses (Royal Blue & Vivid Orange).
 * Shows a clean empty slate ring when total == 0 (never hardcoded values!).
 */
@Composable
fun OverviewDonutChart(
    incomePaise: Long,
    expensePaise: Long,
    incomeLabel: String,
    expenseLabel: String,
    totalLabel: String = "Total",
    modifier: Modifier = Modifier
) {
    val safeInc = incomePaise.coerceAtLeast(0L)
    val safeExp = expensePaise.coerceAtLeast(0L)
    val total = safeInc + safeExp
    val incPct = if (total > 0L) (safeInc * 100.0 / total) else 0.0
    val expPct = if (total > 0L) (100.0 - incPct) else 0.0

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier.size(124.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 20.dp.toPx()
                val diameter = min(size.width, size.height) - strokeWidth
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                if (total == 0L) {
                    drawArc(
                        color = Color(0xFFE2E8F0),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )
                } else {
                    val incSweep = (safeInc.toFloat() / total.toFloat()) * 360f
                    val expSweep = 360f - incSweep
                    if (expSweep > 0.5f) {
                        drawArc(
                            color = KanakOrange,
                            startAngle = -90f,
                            sweepAngle = expSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                    }
                    if (incSweep > 0.5f) {
                        drawArc(
                            color = KanakRoyalBlue,
                            startAngle = -90f + expSweep,
                            sweepAngle = incSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = Money.formatInr(total),
                    style = MoneyTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = KanakNavy,
                    maxLines = 1
                )
                Text(
                    text = totalLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DonutLegendRow(
                dotColor = KanakRoyalBlue,
                label = incomeLabel,
                amount = Money.formatInr(safeInc),
                percentText = if (total > 0L) "(%.1f%%)".format(incPct) else "(0%)"
            )
            DonutLegendRow(
                dotColor = KanakOrange,
                label = expenseLabel,
                amount = Money.formatInr(safeExp),
                percentText = if (total > 0L) "(%.1f%%)".format(expPct) else "(0%)"
            )
        }
    }
}

@Composable
private fun DonutLegendRow(
    dotColor: Color,
    label: String,
    amount: String,
    percentText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = TextSecondary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amount,
                style = MoneyTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = KanakNavy
            )
            Text(
                text = percentText,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

/**
 * Custom rounded-square vector-style icon badge for category cards & empty states
 * (van, bus, tipper, fuel, ledger, reports) matching the Kanakify aesthetic.
 */
@Composable
fun KanakifyMiniVectorBadge(
    kind: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val (bg, accent, secondary) = when (kind) {
        "van" -> Triple(Color(0xFFEAF3FF), KanakRoyalBlue, KanakOrange)
        "bus" -> Triple(Color(0xFFEAF3FF), KanakNavy, Color(0xFF3B82F6))
        "tipper" -> Triple(Color(0xFFFFF1E6), KanakOrange, KanakNavy)
        "fuel" -> Triple(Color(0xFFFFF0EE), Color(0xFFEA580C), KanakOrange)
        "ledger" -> Triple(Color(0xFFF1EDFF), Color(0xFF7C3AED), KanakRoyalBlue)
        else -> Triple(Color(0xFFEAFBF0), Color(0xFF16A34A), KanakRoyalBlue)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
            val w = this.size.width
            val h = this.size.height
            when (kind) {
                "van", "bus" -> {
                    drawRoundRect(accent, Offset(0f, h * 0.24f), Size(w, h * 0.50f), CornerRadius(6f, 6f))
                    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.10f, h * 0.34f), Size(w * 0.24f, h * 0.18f), CornerRadius(3f, 3f))
                    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.40f, h * 0.34f), Size(w * 0.24f, h * 0.18f), CornerRadius(3f, 3f))
                    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.70f, h * 0.34f), Size(w * 0.20f, h * 0.18f), CornerRadius(3f, 3f))
                    drawCircle(KanakNavy, w * 0.12f, Offset(w * 0.22f, h * 0.78f))
                    drawCircle(KanakNavy, w * 0.12f, Offset(w * 0.78f, h * 0.78f))
                    drawCircle(secondary, w * 0.045f, Offset(w * 0.22f, h * 0.78f))
                    drawCircle(secondary, w * 0.045f, Offset(w * 0.78f, h * 0.78f))
                }
                "tipper" -> {
                    drawRoundRect(accent, Offset(0f, h * 0.20f), Size(w * 0.62f, h * 0.48f), CornerRadius(5f, 5f))
                    drawRoundRect(secondary, Offset(w * 0.65f, h * 0.34f), Size(w * 0.33f, h * 0.34f), CornerRadius(5f, 5f))
                    drawRoundRect(Color.White.copy(alpha = 0.88f), Offset(w * 0.72f, h * 0.40f), Size(w * 0.19f, h * 0.13f), CornerRadius(2f, 2f))
                    drawCircle(KanakNavy, w * 0.12f, Offset(w * 0.22f, h * 0.76f))
                    drawCircle(KanakNavy, w * 0.12f, Offset(w * 0.78f, h * 0.76f))
                    drawCircle(Color.White, w * 0.045f, Offset(w * 0.22f, h * 0.76f))
                    drawCircle(Color.White, w * 0.045f, Offset(w * 0.78f, h * 0.76f))
                }
                "fuel" -> {
                    drawRoundRect(accent, Offset(w * 0.16f, h * 0.12f), Size(w * 0.50f, h * 0.76f), CornerRadius(7f, 7f))
                    drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(w * 0.24f, h * 0.22f), Size(w * 0.34f, h * 0.22f), CornerRadius(3f, 3f))
                    drawLine(secondary, Offset(w * 0.66f, h * 0.32f), Offset(w * 0.86f, h * 0.48f), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(secondary, Offset(w * 0.86f, h * 0.48f), Offset(w * 0.80f, h * 0.78f), strokeWidth = 4f, cap = StrokeCap.Round)
                }
                "ledger" -> {
                    drawRoundRect(secondary, Offset(w * 0.12f, h * 0.08f), Size(w * 0.76f, h * 0.84f), CornerRadius(7f, 7f))
                    drawRoundRect(Color.White, Offset(w * 0.22f, h * 0.22f), Size(w * 0.56f, h * 0.09f), CornerRadius(3f, 3f))
                    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.22f, h * 0.40f), Size(w * 0.56f, h * 0.08f), CornerRadius(3f, 3f))
                    drawRoundRect(KanakOrange, Offset(w * 0.22f, h * 0.58f), Size(w * 0.36f, h * 0.10f), CornerRadius(3f, 3f))
                }
                else -> {
                    drawRoundRect(accent, Offset(w * 0.10f, h * 0.54f), Size(w * 0.18f, h * 0.36f), CornerRadius(4f, 4f))
                    drawRoundRect(secondary, Offset(w * 0.40f, h * 0.34f), Size(w * 0.18f, h * 0.56f), CornerRadius(4f, 4f))
                    drawRoundRect(KanakOrange, Offset(w * 0.70f, h * 0.12f), Size(w * 0.18f, h * 0.78f), CornerRadius(4f, 4f))
                }
            }
        }
    }
}
