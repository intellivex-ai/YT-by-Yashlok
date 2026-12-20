package io.github.aedev.flow.ui.utils

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import org.intellij.lang.annotations.Language
import kotlin.math.roundToInt

/** Whether the bars apply Liquid Glass optical lensing (or frosted blur on API 31–32). */
val LocalBarBlur = staticCompositionLocalOf { false }

/**
 * Optional global Liquid Glass tuning:
 * - [tintedAmount]: 0f = pure clear optical lensing, 1f = solid tinted high-contrast glass.
 * - [tilt]: normalized device tilt (-1..1) driving shifting virtual specular highlights.
 */
@Stable
data class LiquidGlassParams(
    val tintedAmount: Float = 0.08f,
    val tilt: Offset = Offset.Zero,
    val thickness: Float = 1.0f,
    val touchPos: Offset = Offset(-1000f, -1000f),
    val touchGlow: Float = 0f,
)

val LocalLiquidGlassParams = staticCompositionLocalOf { LiquidGlassParams() }

/** Render effects arrived in Android 12; full AGSL optical lensing activates on Android 13 (API 33+). */
val backdropBlurSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Language("AGSL")
private const val FLOW_LIQUID_GLASS_BAR_AGSL = """
    uniform shader uContent;
    uniform float2 uSize;
    uniform float  uBleed;
    uniform float  uRadius;
    uniform float  uThickness;
    uniform float2 uTilt;
    uniform float2 uTouchPos;
    uniform float  uTouchGlow;
    uniform float  uLuminance;
    uniform float  uTinted;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    float2 calcNormal(float2 p, float2 b, float r) {
        float eps = 1.5;
        float dx = sdRoundedBox(p + float2(eps, 0.0), b, r) - sdRoundedBox(p - float2(eps, 0.0), b, r);
        float dy = sdRoundedBox(p + float2(0.0, eps), b, r) - sdRoundedBox(p - float2(0.0, eps), b, r);
        return float2(dx, dy) / max(length(float2(dx, dy)), 0.0001);
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = uSize * 0.5;
        float2 center = halfSize + float2(uBleed, uBleed);
        float2 p = fragCoord - center;
        float d = sdRoundedBox(p, halfSize, uRadius);

        float bevel = mix(22.0, 38.0, clamp(uThickness - 1.0, 0.0, 1.0));
        float edgeDist = clamp(-d / bevel, 0.0, 1.0);
        float rimCurve = pow(1.0 - edgeDist, 2.2);
        float2 normal = calcNormal(p, halfSize, uRadius);

        // Optical water-like refraction along the glass rim (no Gaussian smear)
        float refractMag = 28.0 * uThickness * rimCurve;
        float2 offset = -normal * refractMag;
        float chroma = 2.4 * uThickness * rimCurve;

        float2 maxCoord = uSize + float2(uBleed * 2.0, uBleed * 2.0);
        half3 lensed = half3(
            uContent.eval(clamp(fragCoord + offset - normal * chroma, float2(0.0), maxCoord)).r,
            uContent.eval(clamp(fragCoord + offset, float2(0.0), maxCoord)).g,
            uContent.eval(clamp(fragCoord + offset + normal * chroma, float2(0.0), maxCoord)).b
        );

        // Subtle center dome magnification
        float2 centerPull = fragCoord - normal * (4.5 * uThickness * (1.0 - rimCurve));
        half3 core = uContent.eval(clamp(centerPull, float2(0.0), maxCoord)).rgb;
        half3 base = mix(core, lensed, smoothstep(0.0, 0.45, 1.0 - edgeDist));

        // Adaptive tint + Clear ↔ Tinted control
        half3 tintColor = mix(half3(0.07, 0.08, 0.12), half3(0.97, 0.98, 1.0), uLuminance);
        float tintStrength = mix(0.16, 0.72, uTinted);
        half3 color = mix(base, tintColor, clamp(tintStrength, 0.0, 0.84));

        // Virtual tilt-responsive specular lights & Fresnel edge highlight
        float2 lightDir = normalize(float2(-0.5 + uTilt.x * 0.9, -0.8 + uTilt.y * 0.65));
        float spec = pow(max(dot(normal, lightDir), 0.0), 2.8);
        float bounce = pow(max(dot(normal, -lightDir), 0.0), 3.6) * 0.45;
        float rimMask = smoothstep(0.55, 0.0, edgeDist);
        color += half3(1.0) * (spec * 0.52 + bounce * 0.25) * rimMask * mix(0.60, 0.95, uLuminance);

        // Crisp 1px Fresnel rim defining the lens edge without a solid box
        float innerEdge = smoothstep(2.4, 0.25, -d);
        color += half3(1.0) * innerEdge * mix(0.32, 0.62, spec);

        // Touch-origin internal illumination radiating from under the user's finger
        float2 localTouch = uTouchPos + float2(uBleed, uBleed);
        float tDist = length(fragCoord - localTouch);
        float glowR = 135.0;
        float glow = exp(-(tDist * tDist) / (glowR * glowR * 0.30));
        color += half3(1.0, 0.99, 0.95) * glow * 0.48 * uTouchGlow;

        return half4(clamp(color, half3(0.0), half3(1.0)), 1.0);
    }
"""

/**
 * A page that bars can show through. [backdropSource] records the page into [layer] and draws it; each
 * [backdropBlur] draws that same layer again behind its bar using real-time AGSL Liquid Glass lensing
 * on Android 13+ (or frosted blur on Android 12).
 */
@Stable
class Backdrop internal constructor(
    internal val layer: GraphicsLayer,
    internal val ground: Color,
) {
    internal var positionInRoot: Offset = Offset.Zero
}

/** [ground] shows wherever the page itself is clear, as the window behind it does. */
@Composable
fun rememberBackdrop(ground: Color = MaterialTheme.colorScheme.background): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer, ground) { Backdrop(layer, ground) }
}

/** Records this page for [backdrop]'s bars. It must not hold a bar that blurs the same [backdrop]. */
fun Modifier.backdropSource(backdrop: Backdrop): Modifier =
    onGloballyPositioned { backdrop.positionInRoot = it.positionInRoot() }
        .captureInto(backdrop.layer)

/**
 * Upgrades Flow's bars from frosted blur smear to Apple-style Liquid Glass optical lensing on API 33+,
 * keeping exact API compatibility with every existing call site across Flow (`FlowFloatingNavigationBar`,
 * `FlowNavigationBar`, and `FlowScrollAwayLayout`).
 */
fun Modifier.backdropBlur(
    backdrop: Backdrop,
    tint: Color,
    fallback: Color,
    shape: Shape,
    blurred: () -> Boolean = { true },
): Modifier = this then BackdropBlurElement(backdrop, tint, fallback, shape, blurred)

private data class BackdropBlurElement(
    val backdrop: Backdrop,
    val tint: Color,
    val fallback: Color,
    val shape: Shape,
    val blurred: () -> Boolean,
) : ModifierNodeElement<BackdropBlurNode>() {
    override fun create() = BackdropBlurNode(backdrop, tint, fallback, shape, blurred)

    override fun update(node: BackdropBlurNode) {
        node.backdrop = backdrop
        node.tint = tint
        node.fallback = fallback
        node.shape = shape
        node.blurred = blurred
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "backdropBlur"
    }
}

private class BackdropBlurNode(
    var backdrop: Backdrop,
    var tint: Color,
    var fallback: Color,
    var shape: Shape,
    var blurred: () -> Boolean,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var blurLayer: GraphicsLayer? = null
    private var positionInRoot: Offset = Offset.Zero
    private val liquidShader: RuntimeShader? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(FLOW_LIQUID_GLASS_BAR_AGSL)
        } else {
            null
        }

    override fun ContentDrawScope.draw() {
        val outline = shape.createOutline(size, layoutDirection, this)
        val page = backdrop.layer
        if (!backdropBlurSupported || page.size == IntSize.Zero || !blurred()) {
            drawOutline(outline, fallback)
            drawContent()
            return
        }
        val layer = blurLayer ?: requireGraphicsContext().createGraphicsLayer().also { blurLayer = it }
        val w = size.width
        val h = size.height
        val cornerRadiusPx =
            when {
                shape === RectangleShape -> 0f
                shape is RoundedCornerShape -> (h * 0.5f)
                else -> (h * 0.5f)
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && liquidShader != null) {
            liquidShader.setFloatUniform("uSize", w, h)
            liquidShader.setFloatUniform("uBleed", BLEED_PX.toFloat())
            liquidShader.setFloatUniform("uRadius", cornerRadiusPx)
            liquidShader.setFloatUniform("uThickness", 1.0f)
            liquidShader.setFloatUniform("uTilt", 0f, 0f)
            liquidShader.setFloatUniform("uTouchPos", -1000f, -1000f)
            liquidShader.setFloatUniform("uTouchGlow", 0f)
            liquidShader.setFloatUniform("uLuminance", backdrop.ground.luminance())
            liquidShader.setFloatUniform("uTinted", tint.alpha.coerceIn(0f, 1f))
            layer.renderEffect =
                AndroidRenderEffect
                    .createRuntimeShaderEffect(liquidShader, "uContent")
                    .asComposeRenderEffect()
        } else {
            layer.renderEffect = BlurEffect(BLUR_RADIUS_PX, BLUR_RADIUS_PX, TileMode.Mirror)
        }

        val offset = positionInRoot - backdrop.positionInRoot
        layer.record(IntSize(w.roundToInt() + 2 * BLEED_PX, h.roundToInt() + 2 * BLEED_PX)) {
            drawRect(backdrop.ground)
            translate(BLEED_PX - offset.x, BLEED_PX - offset.y) { drawLayer(page) }
        }
        clipPath(Path().apply { addOutline(outline) }) {
            translate(-BLEED_PX.toFloat(), -BLEED_PX.toFloat()) { drawLayer(layer) }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                drawRect(tint)
            }
        }
        drawContent()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val position = coordinates.positionInRoot()
        if (position != positionInRoot) {
            positionInRoot = position
            invalidateDraw()
        }
    }

    override fun onDetach() {
        blurLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        blurLayer = null
    }
}

private const val BLUR_RADIUS_PX = 64f
private const val BLEED_PX = 64
