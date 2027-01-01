package com.mmclamp.iconforge.ui.liquid

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtMost
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 玻璃边缘透镜折射：在形状边缘的折射带内，用四分之一圆缓动把背后内容
 * 向内弯折，让玻璃看起来有真实厚度。
 *
 * @param refractionHeight    边缘折射带厚度（px）
 * @param refractionAmount    折射强度（px，贴边处的最大位移）
 * @param depthEffect         叠加径向形变，玻璃面呈现前后厚度感
 * @param chromaticAberration 边缘色散强度，0 关闭；>0 时 RGB 对称分离采样
 */
fun BackdropEffectScope.lens(
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Float = 0f,
) {
    if (!isRuntimeShaderSupported()) return
    if (refractionHeight <= 0f || refractionAmount <= 0f) return

    // 折射要采到形状外的内容，采样垫层必须留出强度大小的余量
    padding = maxOf(padding, refractionAmount)

    val radii = shapeCornerRadiiPx() ?: return
    val sf = downscaleFactor.coerceAtLeast(1f)
    val dispersing = chromaticAberration > 0f

    runtimeShaderEffect(
        key = if (dispersing) "IconForgeLensCa" else "IconForgeLens",
        shaderString = if (dispersing) DISPERSING_LENS_SHADER else LENS_SHADER,
        uniformShaderName = "content",
    ) {
        setFloatUniform("uHalfSize", size.width / sf, size.height / sf)
        setFloatUniform("uOrigin", -padding / sf, -padding / sf)
        setFloatUniform("uRadii", FloatArray(radii.size) { radii[it] / sf })
        setFloatUniform("uBendHeight", refractionHeight / sf)
        setFloatUniform("uBendAmount", refractionAmount / sf)
        setFloatUniform("uDepth", if (depthEffect) 1f else 0f)
        if (dispersing) setFloatUniform("uCa", chromaticAberration)
    }
}

/** 形状四角圆角半径（px，顺序：左上/右上/右下/左下），非圆角形状返回 null。 */
private fun BackdropEffectScope.shapeCornerRadiiPx(): FloatArray? {
    val cornerShape = shape as? CornerBasedShape ?: return null
    val box = size
    val cap = box.minDimension / 2f
    val ltr = layoutDirection == LayoutDirection.Ltr
    val topLeft = (if (ltr) cornerShape.topStart else cornerShape.topEnd).toPx(box, this)
    val topRight = (if (ltr) cornerShape.topEnd else cornerShape.topStart).toPx(box, this)
    val bottomRight = (if (ltr) cornerShape.bottomEnd else cornerShape.bottomStart).toPx(box, this)
    val bottomLeft = (if (ltr) cornerShape.bottomStart else cornerShape.bottomEnd).toPx(box, this)
    return floatArrayOf(
        topLeft.fastCoerceAtMost(cap),
        topRight.fastCoerceAtMost(cap),
        bottomRight.fastCoerceAtMost(cap),
        bottomLeft.fastCoerceAtMost(cap),
    )
}

// 圆角矩形有向距离场（SDF）与四象限半径选取——标准数学。
private const val ROUNDED_BOX_SDF = """
float quadrantRadius(float2 p, float4 r) {
    return p.x > 0.0 ? (p.y < 0.0 ? r.y : r.z) : (p.y < 0.0 ? r.x : r.w);
}

float roundedBoxDist(float2 p, float2 halfSize, float radius) {
    float2 corner = abs(p) - halfSize + radius;
    float outside = length(max(corner, float2(0.0)));
    float inside = min(max(corner.x, corner.y), 0.0);
    return outside + inside - radius;
}
"""

// 折射主 shader：边缘带内按四分之一圆缓动向内弯折采样。
private const val LENS_SHADER = """
uniform shader content;
uniform float2 uHalfSize;
uniform float2 uOrigin;
uniform float4 uRadii;
uniform float uBendHeight;
uniform float uBendAmount;
uniform float uDepth;

$ROUNDED_BOX_SDF

half4 main(float2 coord) {
    float2 halfSize = uHalfSize * 0.5;
    float2 p = coord + uOrigin - halfSize;
    float sd = roundedBoxDist(p, halfSize, quadrantRadius(p, uRadii));
    if (-sd >= uBendHeight) return content.eval(coord);

    // edge：0 = 玻璃腹地，1 = 贴边；四分之一圆缓动出弯折量
    float edge = clamp(1.0 + sd / uBendHeight, 0.0, 1.0);
    float bend = sqrt(edge * (2.0 - edge)) * uBendAmount;

    // 外向法向：圆角区沿角点方向，直边区沿轴
    float2 q = abs(p) - halfSize + quadrantRadius(p, uRadii);
    float2 dir = q.x > 0.0 || q.y > 0.0
        ? sign(p) * normalize(max(q, float2(0.0)))
        : sign(p) * float2(step(q.y, q.x), 1.0 - step(q.y, q.x));
    if (uDepth > 0.0) {
        dir = normalize(dir + uDepth * normalize(p + float2(0.000001, 0.000001)));
    }

    return content.eval(coord - bend * dir);
}
"""

// 色散变体：RGB 对称分离，强度随 p.x·p.y 乘积权重在四角最强、轴上为零。
private const val DISPERSING_LENS_SHADER = """
uniform shader content;
uniform float2 uHalfSize;
uniform float2 uOrigin;
uniform float4 uRadii;
uniform float uBendHeight;
uniform float uBendAmount;
uniform float uDepth;
uniform float uCa;

$ROUNDED_BOX_SDF

half4 main(float2 coord) {
    float2 halfSize = uHalfSize * 0.5;
    float2 p = coord + uOrigin - halfSize;
    float sd = roundedBoxDist(p, halfSize, quadrantRadius(p, uRadii));
    if (-sd >= uBendHeight) return content.eval(coord);

    float edge = clamp(1.0 + sd / uBendHeight, 0.0, 1.0);
    float bend = sqrt(edge * (2.0 - edge)) * uBendAmount;

    float2 q = abs(p) - halfSize + quadrantRadius(p, uRadii);
    float2 dir = q.x > 0.0 || q.y > 0.0
        ? sign(p) * normalize(max(q, float2(0.0)))
        : sign(p) * float2(step(q.y, q.x), 1.0 - step(q.y, q.x));
    if (uDepth > 0.0) {
        dir = normalize(dir + uDepth * normalize(p + float2(0.000001, 0.000001)));
    }

    float2 base = coord - bend * dir;
    float w = uCa * (p.x * p.y) / (halfSize.x * halfSize.y);
    float2 ca = bend * dir * w;

    half4 mid = content.eval(base);
    return half4(
        content.eval(base + ca).r * 0.5 + mid.r * 0.5,
        mid.g,
        content.eval(base - ca).b * 0.5 + mid.b * 0.5,
        mid.a
    );
}
"""
