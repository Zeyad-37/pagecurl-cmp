// Forked from oleksandrbalan/pagecurl v1.5.1 (Apache-2.0) and converted to Compose Multiplatform.
// Changes vs upstream:
//   - Removed android.graphics.Bitmap/Canvas, android.os.Build, Path.asAndroidPath(), DrawScope.nativeCanvas imports
//   - java.lang.Float.max replaced with kotlin.math.max (CMP-compatible)
//   - prepareShadow() / prepareShadowApi28() / prepareShadowImage() replaced by expect fun DrawScope.drawCurlPageShadow(...)
//     so that Android and iOS can provide platform-specific shadow implementations
//   - The curl geometry moved to CurlGeometry.kt and follows PageCurlConfig.bindingSide
package com.zeyadgasser.pagecurl.page

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.utils.Polygon
import kotlin.math.PI
import kotlin.math.atan2

@ExperimentalPageCurlApi
internal fun Modifier.drawCurl(
    config: PageCurlConfig,
    posA: Offset,
    posB: Offset,
    bindingSide: PageCurlConfig.BindingSide,
): Modifier = drawWithCache {
    when (val geometry = curlGeometry(size, posA, posB, bindingSide)) {
        CurlGeometry.Hidden -> drawNothing()
        CurlGeometry.Flat -> drawOnlyContent()
        is CurlGeometry.Folded -> {
            // That is the easy part, prepare a lambda to draw the content clipped by the curl line
            val drawClippedContent = prepareClippedContent(geometry.front)
            // That is the tricky part, prepare a lambda to draw the back-page with the shadow
            val drawCurl = prepareCurl(config, geometry, bindingSide)

            onDrawWithContent {
                drawClippedContent()
                drawCurl()
            }
        }
    }
}

/**
 * The simple method to draw the whole unmodified content.
 */
private fun CacheDrawScope.drawOnlyContent(): DrawResult =
    onDrawWithContent {
        drawContent()
    }

/**
 * The simple method to draw nothing.
 */
private fun CacheDrawScope.drawNothing(): DrawResult =
    onDrawWithContent {
        /* Empty */
    }

private fun CacheDrawScope.prepareClippedContent(
    front: Polygon,
): ContentDrawScope.() -> Unit {
    val path = front.toPath()
    return result@{
        // Draw a content clipped by the constructed path
        clipPath(path) {
            this@result.drawContent()
        }
    }
}

@ExperimentalPageCurlApi
private fun CacheDrawScope.prepareCurl(
    config: PageCurlConfig,
    geometry: CurlGeometry.Folded,
    bindingSide: PageCurlConfig.BindingSide,
): ContentDrawScope.() -> Unit {
    val polygon = geometry.back
    val topCurlOffset = geometry.top
    val bottomCurlOffset = geometry.bottom

    // Calculate the angle in radians between X axis and the curl line, this is used to rotate mirrored content to the
    // right position of the curled back-page
    val lineVector = topCurlOffset - bottomCurlOffset
    val angle = PI.toFloat() - atan2(lineVector.y, lineVector.x) * 2

    // Prepare the platform shadow draw ONCE per cache invalidation (mirrors upstream's
    // CacheDrawScope prepareShadow): paints/paths/bitmaps are built here, and the returned lambda
    // only issues draw calls — the per-frame draw path allocates nothing.
    val drawShadow: ContentDrawScope.() -> Unit =
        if (config.shadowAlpha == 0f || config.shadowRadius == 0.dp) {
            { /* No shadow is requested */ }
        } else {
            prepareCurlPageShadow(
                polygon = polygon,
                shadowColor = config.shadowColor,
                shadowAlpha = config.shadowAlpha,
                shadowRadius = config.shadowRadius.toPx(),
                shadowOffset = shadowOffsetInPageSpace(
                    offsetPx = Offset(config.shadowOffset.x.toPx(), config.shadowOffset.y.toPx()),
                    angle = angle,
                    bindingSide = bindingSide,
                ),
            )
        }

    return result@{
        withTransform({
            // Mirror in X axis the drawing as back-page should be mirrored
            scale(-1f, 1f, pivot = bottomCurlOffset)
            // Rotate the drawing according to the curl line
            rotateRad(angle, pivot = bottomCurlOffset)
        }) {
            // Draw shadow first via the prepared platform lambda
            this@result.drawShadow()

            // And finally draw the back-page with an overlay with alpha
            clipPath(polygon.toPath()) {
                this@result.drawContent()

                val overlayAlpha = 1f - config.backPageContentAlpha
                drawRect(config.backPageColor.copy(alpha = overlayAlpha))
            }
        }
    }
}

/**
 * Prepares the platform-specific shadow rendering for the page curl effect. Runs in
 * [CacheDrawScope] (once per geometry change); the returned lambda runs per frame and must not
 * allocate.
 *
 * On Android: `Paint.setShadowLayer` + `nativeCanvas.drawPath` on API 28+; below API 28 the shadow
 * is rasterized into a software bitmap (hardware canvases only honor `setShadowLayer` for text
 * before 28 — upstream's `prepareShadowImage` fallback, required while minSdk < 28).
 * On iOS: a Skia blur `MaskFilter` on the shadow path — the same blur model as Android, so the
 * `shadowRadius`/`shadowOffset`/`shadowAlpha` config parameters mean the same thing on both
 * platforms.
 *
 * @param polygon The curled page shape (the shadow is this polygon offset outward by
 *   [shadowRadius] and shifted by [shadowOffset]).
 * @param shadowColor The base color of the shadow (alpha is controlled by [shadowAlpha]).
 * @param shadowAlpha The opacity of the shadow (0f = invisible, 1f = fully opaque).
 * @param shadowRadius The blur radius of the shadow, in pixels.
 * @param shadowOffset The offset of the shadow relative to the polygon, already rotated to match
 *   the curl angle.
 */
@ExperimentalPageCurlApi
internal expect fun CacheDrawScope.prepareCurlPageShadow(
    polygon: Polygon,
    shadowColor: Color,
    shadowAlpha: Float,
    shadowRadius: Float,
    shadowOffset: Offset,
): ContentDrawScope.() -> Unit
