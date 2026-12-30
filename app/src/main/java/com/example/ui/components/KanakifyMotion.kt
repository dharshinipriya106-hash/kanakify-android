package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DefaultCatalog
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.KanakBrightBlue
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakOrangeDeep
import com.example.ui.theme.KanakOrangeLight
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.OnDangerContainer
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.SurfaceWhite

/**
 * Returns true when system animator duration scale is set to 0 (reduced motion / animations off).
 */
fun isReducedMotionEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale <= 0f
    } catch (_: Exception) {
        false
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isReducedMotionEnabled(context) }
}

/**
 * Original Kanakify vector motion: a friendly fleet van drives along a dashed royal-blue/orange
 * road and hands off into a crisp ledger card with a glowing Rupee (₹) emblem.
 * Respects reduced motion by rendering the crisp static end-frame when animations are disabled.
 */
@Composable
fun KanakifyVanToRupeeMotion(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onDarkBackground: Boolean = true,
    reducedMotion: Boolean = rememberReducedMotion()
) {
    val cd = stringResource(R.string.cd_splash_motion)
    val progress = if (reducedMotion) {
        0.78f
    } else {
        val inf = rememberInfiniteTransition(label = "kanak_van_to_rupee")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "van_travel"
        )
        p
    }

    val pulse = if (reducedMotion) {
        1f
    } else {
        val inf = rememberInfiniteTransition(label = "rupee_pulse")
        val s by inf.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        s
    }

    Canvas(
        modifier = modifier
            .height(if (compact) 46.dp else 96.dp)
            .semantics { contentDescription = cd }
    ) {
        val w = size.width
        val h = size.height
        val roadY = h * 0.78f
        val roadColor = if (onDarkBackground) Color.White.copy(alpha = 0.28f) else KanakRoyalBlue.copy(alpha = 0.20f)
        val dashColor = if (onDarkBackground) KanakOrangeLight else KanakOrange
        val accentText = if (onDarkBackground) Color.White else KanakNavy

        // Road surface line
        drawLine(
            color = roadColor,
            start = Offset(w * 0.04f, roadY),
            end = Offset(w * 0.96f, roadY),
            strokeWidth = (h * 0.055f).coerceAtLeast(3f),
            cap = StrokeCap.Round
        )

        // Dashed progress trail behind the van
        val vanWidth = (h * 0.85f).coerceAtMost(w * 0.26f)
        val vanStartX = w * 0.06f
        val vanEndX = w * 0.62f - vanWidth
        val vanX = vanStartX + (vanEndX - vanStartX) * progress.coerceIn(0f, 1f)

        drawLine(
            color = dashColor,
            start = Offset(w * 0.06f, roadY),
            end = Offset((vanX + vanWidth * 0.7f).coerceAtLeast(w * 0.08f), roadY),
            strokeWidth = (h * 0.032f).coerceAtLeast(2f),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), phase = if (reducedMotion) 0f else -progress * 42f)
        )

        // Friendly tourist/supply van silhouette
        val vanH = h * 0.46f
        val vanTop = roadY - vanH - h * 0.06f
        drawKanakifyVan(
            topLeft = Offset(vanX, vanTop),
            size = Size(vanWidth, vanH),
            bodyColor = if (onDarkBackground) Color.White else KanakRoyalBlue,
            stripeColor = KanakOrange,
            wheelColor = if (onDarkBackground) KanakNavy else KanakNavy,
            windowColor = if (onDarkBackground) KanakRoyalBlue.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.9f)
        )

        // Directional flow dots between van and ledger
        val arrowStart = w * 0.64f
        val arrowEnd = w * 0.72f
        val arrowY = roadY - vanH * 0.48f
        for (i in 0..2) {
            val activeDot = reducedMotion || ((progress * 3f).toInt() % 3 == i)
            drawCircle(
                color = if (activeDot) KanakOrangeLight else roadColor,
                radius = (h * 0.035f).coerceAtLeast(2.5f),
                center = Offset(arrowStart + (arrowEnd - arrowStart) * (i / 2f), arrowY)
            )
        }

        // Ledger book card + glowing Rupee coin
        val ledgerW = (h * 0.60f).coerceAtMost(w * 0.18f)
        val ledgerH = h * 0.56f
        val ledgerX = w * 0.76f
        val ledgerY = roadY - ledgerH - h * 0.02f

        drawRoundRect(
            color = if (onDarkBackground) Color.White.copy(alpha = 0.96f) else SurfaceWhite,
            topLeft = Offset(ledgerX, ledgerY),
            size = Size(ledgerW, ledgerH),
            cornerRadius = CornerRadius(ledgerW * 0.14f, ledgerW * 0.14f)
        )
        drawRoundRect(
            color = if (onDarkBackground) KanakOrange.copy(alpha = 0.35f) else KanakRoyalBlue.copy(alpha = 0.25f),
            topLeft = Offset(ledgerX, ledgerY),
            size = Size(ledgerW, ledgerH),
            cornerRadius = CornerRadius(ledgerW * 0.14f, ledgerW * 0.14f),
            style = Stroke(width = 2f)
        )
        // Ledger ruled rows
        val linePad = ledgerW * 0.18f
        for (r in 0..2) {
            val ly = ledgerY + ledgerH * (0.28f + r * 0.20f)
            drawLine(
                color = if (r == 0) KanakRoyalBlue else KanakRoyalBlue.copy(alpha = 0.30f),
                start = Offset(ledgerX + linePad, ly),
                end = Offset(ledgerX + ledgerW - linePad, ly),
                strokeWidth = (h * 0.028f).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
        }

        // Floating orange Rupee badge on ledger corner
        val coinRadius = (h * 0.22f * pulse).coerceAtMost(w * 0.09f)
        val coinCenter = Offset(ledgerX + ledgerW * 0.88f, ledgerY + ledgerH * 0.16f)
        drawCircle(
            color = KanakOrange.copy(alpha = 0.24f),
            radius = coinRadius * 1.32f,
            center = coinCenter
        )
        drawCircle(
            color = KanakOrange,
            radius = coinRadius,
            center = coinCenter
        )
        // Crisp stylized ₹ glyph inside the coin
        drawRupeeGlyph(
            center = coinCenter,
            radius = coinRadius * 0.52f,
            color = Color.White,
            stroke = (coinRadius * 0.18f).coerceAtLeast(1.8f)
        )

        // Subtle brand speed spark near the road end
        if (!compact) {
            drawCircle(
                color = accentText.copy(alpha = 0.18f),
                radius = h * 0.025f,
                center = Offset(w * 0.94f, roadY - h * 0.12f)
            )
        }
    }
}

private fun DrawScope.drawKanakifyVan(
    topLeft: Offset,
    size: Size,
    bodyColor: Color,
    stripeColor: Color,
    wheelColor: Color,
    windowColor: Color
) {
    val x = topLeft.x
    val y = topLeft.y
    val w = size.width
    val h = size.height

    // Main rounded van body
    val bodyPath = Path().apply {
        moveTo(x + w * 0.06f, y + h * 0.85f)
        lineTo(x + w * 0.06f, y + h * 0.18f)
        quadraticTo(x + w * 0.06f, y, x + w * 0.20f, y)
        lineTo(x + w * 0.72f, y)
        quadraticTo(x + w * 0.82f, y, x + w * 0.86f, y + h * 0.16f)
        lineTo(x + w * 0.95f, y + h * 0.44f)
        quadraticTo(x + w, y + h * 0.50f, x + w, y + h * 0.64f)
        lineTo(x + w, y + h * 0.85f)
        close()
    }
    drawPath(bodyPath, color = bodyColor)

    // Orange brand stripe
    drawRoundRect(
        color = stripeColor,
        topLeft = Offset(x + w * 0.06f, y + h * 0.56f),
        size = Size(w * 0.94f, h * 0.13f),
        cornerRadius = CornerRadius(2f, 2f)
    )

    // Side & front windows
    drawRoundRect(
        color = windowColor,
        topLeft = Offset(x + w * 0.15f, y + h * 0.14f),
        size = Size(w * 0.26f, h * 0.30f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = windowColor,
        topLeft = Offset(x + w * 0.46f, y + h * 0.14f),
        size = Size(w * 0.20f, h * 0.30f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    val windshield = Path().apply {
        moveTo(x + w * 0.70f, y + h * 0.14f)
        lineTo(x + w * 0.80f, y + h * 0.14f)
        lineTo(x + w * 0.90f, y + h * 0.44f)
        lineTo(x + w * 0.70f, y + h * 0.44f)
        close()
    }
    drawPath(windshield, color = windowColor)

    // Wheels with subtle hubcaps
    val wheelR = h * 0.20f
    val leftWheel = Offset(x + w * 0.28f, y + h * 0.90f)
    val rightWheel = Offset(x + w * 0.78f, y + h * 0.90f)
    listOf(leftWheel, rightWheel).forEach { c ->
        drawCircle(color = wheelColor, radius = wheelR, center = c)
        drawCircle(color = Color.White, radius = wheelR * 0.42f, center = c)
    }
}

private fun DrawScope.drawRupeeGlyph(
    center: Offset,
    radius: Float,
    color: Color,
    stroke: Float
) {
    val left = center.x - radius * 0.65f
    val right = center.x + radius * 0.65f
    val top = center.y - radius * 0.85f
    val mid = center.y - radius * 0.22f
    val bottom = center.y + radius * 0.90f

    // Top two horizontal bars
    drawLine(color, Offset(left, top), Offset(right, top), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(left, mid), Offset(right, mid), strokeWidth = stroke, cap = StrokeCap.Round)
    // Curved bowl & diagonal tail
    val curve = Path().apply {
        moveTo(center.x - radius * 0.10f, top)
        quadraticTo(right - radius * 0.10f, top + radius * 0.35f, center.x - radius * 0.10f, mid + radius * 0.32f)
        lineTo(left, mid + radius * 0.32f)
        lineTo(right - radius * 0.10f, bottom)
    }
    drawPath(
        path = curve,
        color = color,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Full-screen branded loading / error state shown strictly while Room is loading initial data
 * (zero artificial delay) or when database initialization reports an error.
 */
@Composable
fun KanakifySplashLoadingView(
    loadError: String? = null,
    onRetry: () -> Unit = {}
) {
    val reducedMotion = rememberReducedMotion()
    val loadingLabel = stringResource(R.string.loading_ledger)
    val errorTitle = stringResource(R.string.load_error_title)
    val retryLabel = stringResource(R.string.retry)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(KanakRoyalBlue, KanakNavy)
                )
            )
            .safeDrawingPadding()
            .testTag("kanakify_splash_loading")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            // Crisp white K on orange logo + Kanakify wordmark on royal blue
            KanakifyLogoMark(size = 84.dp)

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                        append("Kanak")
                    }
                    withStyle(SpanStyle(color = KanakOrangeLight, fontWeight = FontWeight.ExtraBold)) {
                        append("ify")
                    }
                },
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 36.sp,
                    letterSpacing = (-0.8).sp
                )
            )

            Text(
                text = DefaultCatalog.BRAND_TAGLINE,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = KanakOrange.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, KanakOrangeLight.copy(alpha = 0.5f))
            ) {
                Text(
                    text = DefaultCatalog.HERO_TAGLINE,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = KanakOrangeLight,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                )
            }

            Spacer(Modifier.height(6.dp))

            KanakifyVanToRupeeMotion(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(92.dp),
                compact = false,
                onDarkBackground = true,
                reducedMotion = reducedMotion
            )

            if (loadError != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DangerContainer,
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("splash_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = errorTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = OnDangerContainer,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = loadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnDangerContainer.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KanakOrange,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("splash_retry_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(retryLabel)
                        }
                    }
                }
            } else {
                // Lightweight contextual skeleton / progress while real Room query finishes
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = loadingLabel
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = KanakOrangeLight,
                        trackColor = Color.White.copy(alpha = 0.18f)
                    )
                    Text(
                        text = loadingLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Subtle shimmer skeleton placeholder for real async list/card loads.
 * Renders a calm static block when reduced motion is enabled.
 */
@Composable
fun KanakifyShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    reducedMotion: Boolean = rememberReducedMotion()
) {
    val alpha = if (reducedMotion) {
        0.7f
    } else {
        val transition = rememberInfiniteTransition(label = "kanak_skeleton")
        val a by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeleton_alpha"
        )
        a
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(SurfaceSubtle.copy(alpha = alpha))
    )
}

@Composable
fun KanakifySkeletonCard(
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotion()
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, SurfaceSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                KanakifyShimmerBox(Modifier.size(36.dp), cornerRadius = 10.dp, reducedMotion = reducedMotion)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    KanakifyShimmerBox(Modifier.fillMaxWidth(0.55f).height(14.dp), reducedMotion = reducedMotion)
                    KanakifyShimmerBox(Modifier.fillMaxWidth(0.35f).height(10.dp), reducedMotion = reducedMotion)
                }
            }
            KanakifyShimmerBox(Modifier.fillMaxWidth().height(12.dp), reducedMotion = reducedMotion)
        }
    }
}

/**
 * Compact contextual fleet/ledger busy banner used ONLY during real async actions (e.g., XLSX export).
 */
@Composable
fun KanakifyLoadingBanner(
    label: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = KanakRoyalBlue,
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = label
            }
            .testTag("kanakify_loading_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KanakifyVanToRupeeMotion(
                modifier = Modifier.width(88.dp),
                compact = true,
                onDarkBackground = true,
                reducedMotion = reducedMotion
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = KanakOrangeLight,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            }
        }
    }
}
