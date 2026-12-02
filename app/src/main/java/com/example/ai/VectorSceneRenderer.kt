package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates clean, high-resolution visual concept artwork bitmaps from structured JSON
 * produced by standard Gemini text models (e.g., gemini-2.5-flash) when native raster
 * image models are unavailable due to Firebase Blaze billing or free-tier quota limits.
 */
object VectorSceneRenderer {

    fun buildSceneDesignPrompt(userPrompt: String, aspectHint: String = "square 1:1"): String {
        return """
            You are a visual vector art director. Translate the following scene request into a rich layered 2D vector illustration JSON ($aspectHint) so an Android Canvas renderer can draw a vivid, faithful visual preview.
            Prompt: "$userPrompt"

            Return ONLY valid JSON (no markdown fences) with this exact structure:
            {
              "skyTopColor": "#0B1026",
              "skyMidColor": "#1E1B4B",
              "skyBottomColor": "#4C1D95",
              "horizonGlowColor": "#38BDF8",
              "celestial": {
                "enabled": true,
                "cx": 0.72,
                "cy": 0.28,
                "radius": 0.11,
                "color": "#FDE68A",
                "glowColor": "#F59E0B"
              },
              "particleStyle": "stars|sparkles|bokeh|embers|none",
              "particleColor": "#E0F2FE",
              "layers": [
                {
                  "type": "ridge|wave|skyline|circle|ellipse|rect|polygon",
                  "colorTop": "#312E81",
                  "colorBottom": "#0F172A",
                  "alpha": 0.92,
                  "baseY": 0.65,
                  "amplitude": 0.12,
                  "seed": 42,
                  "cx": 0.5,
                  "cy": 0.5,
                  "w": 0.3,
                  "h": 0.2,
                  "points": [[0.2,0.8],[0.5,0.4],[0.8,0.8]]
                }
              ]
            }
            Rules:
            - All coordinates (cx, cy, w, h, radius, baseY, amplitude, points) must be normalized floats between 0.0 and 1.0.
            - Include 4 to 7 rich layers ordered back-to-front (distant horizon, midground architecture/terrain/subjects, foreground silhouettes, reflections/glows) matching the prompt's colors, mood, and subjects.
            - Use valid 6-digit hex colors (#RRGGBB).
        """.trimIndent()
    }

    fun renderFromGeminiJson(
        rawJson: String,
        prompt: String,
        width: Int = 1024,
        height: Int = 1024
    ): Bitmap {
        val json = extractJsonObject(rawJson)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        val minDim = minOf(w, h)

        val skyTop = parseHexColor(json?.optString("skyTopColor"), Color.rgb(12, 18, 42))
        val skyMid = parseHexColor(json?.optString("skyMidColor"), Color.rgb(34, 24, 78))
        val skyBottom = parseHexColor(json?.optString("skyBottomColor"), Color.rgb(88, 28, 135))
        val horizonGlow = parseHexColor(json?.optString("horizonGlowColor"), Color.rgb(56, 189, 248))

        // 1. Sky / Backdrop 3-stop gradient
        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(skyTop, skyMid, skyBottom),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        // 2. Atmospheric Horizon Glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.62f, maxOf(w, h) * 0.62f,
                intArrayOf(withAlpha(horizonGlow, 115), withAlpha(horizonGlow, 28), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, glowPaint)

        // 3. Atmospheric particles
        val particleStyle = json?.optString("particleStyle", "sparkles")?.lowercase().orEmpty()
        val particleColor = parseHexColor(json?.optString("particleColor"), Color.rgb(224, 242, 254))
        if (particleStyle != "none") {
            drawParticles(canvas, w, h, particleStyle, particleColor, prompt.hashCode())
        }

        // 4. Celestial / Focal Luminous Orb
        val celestial = json?.optJSONObject("celestial")
        val showCelestial = celestial?.optBoolean("enabled", true) ?: true
        if (showCelestial) {
            val cx = ((celestial?.optDouble("cx", 0.72) ?: 0.72).toFloat().coerceIn(0.1f, 0.9f)) * w
            val cy = ((celestial?.optDouble("cy", 0.28) ?: 0.28).toFloat().coerceIn(0.1f, 0.75f)) * h
            val rad = ((celestial?.optDouble("radius", 0.11) ?: 0.11).toFloat().coerceIn(0.03f, 0.32f)) * minDim
            val orbColor = parseHexColor(celestial?.optString("color"), Color.rgb(253, 230, 138))
            val orbGlow = parseHexColor(celestial?.optString("glowColor"), horizonGlow)

            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, rad * 3.2f,
                    intArrayOf(withAlpha(orbGlow, 150), withAlpha(orbGlow, 45), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, rad * 3.2f, haloPaint)

            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx - rad * 0.25f, cy - rad * 0.25f, rad * 1.15f,
                    intArrayOf(Color.WHITE, orbColor, orbGlow),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, rad, orbPaint)
        }

        // 5. Scene Layers
        val layers = json?.optJSONArray("layers")
        if (layers != null && layers.length() > 0) {
            for (i in 0 until layers.length()) {
                val layer = layers.optJSONObject(i) ?: continue
                drawLayer(canvas, w, h, minDim, layer)
            }
        } else {
            drawDefaultAtmosphericLayers(canvas, w, h, skyMid, skyBottom, horizonGlow)
        }

        // 6. Soft cinematic vignette at edges
        val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.5f, maxOf(w, h) * 0.75f,
                intArrayOf(Color.TRANSPARENT, Color.argb(95, 4, 6, 18)),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, vignette)

        return bitmap
    }

    private fun drawLayer(
        canvas: Canvas,
        w: Float,
        h: Float,
        minDim: Float,
        layer: JSONObject
    ) {
        val type = layer.optString("type", "ridge").lowercase().trim()
        val colorTop = parseHexColor(layer.optString("colorTop"), Color.rgb(49, 46, 129))
        val colorBottom = parseHexColor(layer.optString("colorBottom"), Color.rgb(15, 23, 42))
        val alphaFloat = layer.optDouble("alpha", 0.92).toFloat().coerceIn(0.15f, 1f)
        val alphaInt = (alphaFloat * 255).toInt().coerceIn(25, 255)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, 0f, h,
                withAlpha(colorTop, alphaInt),
                withAlpha(colorBottom, alphaInt),
                Shader.TileMode.CLAMP
            )
        }

        when (type) {
            "ridge" -> {
                val baseY = (layer.optDouble("baseY", 0.65).toFloat().coerceIn(0.2f, 0.95f)) * h
                val amp = (layer.optDouble("amplitude", 0.14).toFloat().coerceIn(0.03f, 0.4f)) * h
                val seed = layer.optInt("seed", 42)
                val rng = Random(seed)
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    val steps = 14
                    for (s in 1..steps) {
                        val px = (s.toFloat() / steps) * w
                        val waveOffset = sin(s * 0.75 + seed) * amp * 0.65
                        val jitter = (rng.nextFloat() - 0.5f) * amp * 0.65f
                        val py = (baseY - waveOffset.toFloat() + jitter).coerceIn(h * 0.12f, h * 0.96f)
                        lineTo(px, py)
                    }
                    lineTo(w, h)
                    close()
                }
                canvas.drawPath(path, paint)
            }

            "wave" -> {
                val baseY = (layer.optDouble("baseY", 0.72).toFloat().coerceIn(0.2f, 0.95f)) * h
                val amp = (layer.optDouble("amplitude", 0.06).toFloat().coerceIn(0.01f, 0.25f)) * h
                val seed = layer.optInt("seed", 7)
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    val steps = 24
                    for (s in 1..steps) {
                        val t = s.toFloat() / steps
                        val px = t * w
                        val py = baseY + sin(t * PI * 3.0 + seed).toFloat() * amp
                        lineTo(px, py)
                    }
                    lineTo(w, h)
                    close()
                }
                canvas.drawPath(path, paint)
            }

            "skyline" -> {
                val baseY = (layer.optDouble("baseY", 0.68).toFloat().coerceIn(0.25f, 0.92f)) * h
                val maxBuildingH = (layer.optDouble("amplitude", 0.25).toFloat().coerceIn(0.06f, 0.55f)) * h
                val seed = layer.optInt("seed", 19)
                val rng = Random(seed)
                var xCursor = 0f
                while (xCursor < w) {
                    val bw = w * (0.045f + rng.nextFloat() * 0.06f)
                    val bh = maxBuildingH * (0.35f + rng.nextFloat() * 0.65f)
                    val topY = (baseY - bh).coerceAtLeast(h * 0.15f)
                    canvas.drawRect(xCursor, topY, xCursor + bw - 2f, h, paint)
                    xCursor += bw
                }
            }

            "circle" -> {
                val cx = (layer.optDouble("cx", 0.5).toFloat().coerceIn(0f, 1f)) * w
                val cy = (layer.optDouble("cy", 0.5).toFloat().coerceIn(0f, 1f)) * h
                val rad = (layer.optDouble("w", 0.22).toFloat().coerceIn(0.02f, 0.7f)) * minDim * 0.5f
                paint.shader = RadialGradient(
                    cx, cy, rad.coerceAtLeast(1f),
                    withAlpha(colorTop, alphaInt),
                    withAlpha(colorBottom, alphaInt),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, rad, paint)
            }

            "ellipse" -> {
                val cx = (layer.optDouble("cx", 0.5).toFloat().coerceIn(0f, 1f)) * w
                val cy = (layer.optDouble("cy", 0.5).toFloat().coerceIn(0f, 1f)) * h
                val rw = (layer.optDouble("w", 0.35).toFloat().coerceIn(0.03f, 1.0f)) * w * 0.5f
                val rh = (layer.optDouble("h", 0.22).toFloat().coerceIn(0.03f, 1.0f)) * h * 0.5f
                canvas.drawOval(RectF(cx - rw, cy - rh, cx + rw, cy + rh), paint)
            }

            "rect" -> {
                val cx = (layer.optDouble("cx", 0.5).toFloat().coerceIn(0f, 1f)) * w
                val cy = (layer.optDouble("cy", 0.5).toFloat().coerceIn(0f, 1f)) * h
                val rw = (layer.optDouble("w", 0.3).toFloat().coerceIn(0.02f, 1.0f)) * w * 0.5f
                val rh = (layer.optDouble("h", 0.2).toFloat().coerceIn(0.02f, 1.0f)) * h * 0.5f
                val corner = minDim * 0.025f
                canvas.drawRoundRect(RectF(cx - rw, cy - rh, cx + rw, cy + rh), corner, corner, paint)
            }

            "polygon" -> {
                val pts = layer.optJSONArray("points")
                if (pts != null && pts.length() >= 3) {
                    val path = Path()
                    for (pIdx in 0 until pts.length()) {
                        val pt = pts.optJSONArray(pIdx) ?: continue
                        val px = (pt.optDouble(0, 0.5).toFloat().coerceIn(0f, 1f)) * w
                        val py = (pt.optDouble(1, 0.5).toFloat().coerceIn(0f, 1f)) * h
                        if (pIdx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun drawDefaultAtmosphericLayers(
        canvas: Canvas,
        w: Float,
        h: Float,
        mid: Int,
        bottom: Int,
        glow: Int
    ) {
        val backRidge = JSONObject().apply {
            put("type", "ridge")
            put("colorTop", String.format("#%06X", 0xFFFFFF and mid))
            put("colorBottom", String.format("#%06X", 0xFFFFFF and bottom))
            put("alpha", 0.85)
            put("baseY", 0.62)
            put("amplitude", 0.16)
            put("seed", 11)
        }
        val frontWave = JSONObject().apply {
            put("type", "wave")
            put("colorTop", String.format("#%06X", 0xFFFFFF and glow))
            put("colorBottom", String.format("#%06X", 0xFFFFFF and bottom))
            put("alpha", 0.72)
            put("baseY", 0.78)
            put("amplitude", 0.04)
            put("seed", 29)
        }
        drawLayer(canvas, w, h, minOf(w, h), backRidge)
        drawLayer(canvas, w, h, minOf(w, h), frontWave)
    }

    private fun drawParticles(
        canvas: Canvas,
        w: Float,
        h: Float,
        style: String,
        baseColor: Int,
        seed: Int
    ) {
        val rng = Random(seed)
        val count = when (style) {
            "bokeh" -> 26
            "embers" -> 42
            else -> 65
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(count) {
            val px = rng.nextFloat() * w
            val py = rng.nextFloat() * h * (if (style == "stars") 0.68f else 0.92f)
            val rad = when (style) {
                "bokeh" -> minOf(w, h) * (0.012f + rng.nextFloat() * 0.035f)
                "embers" -> minOf(w, h) * (0.002f + rng.nextFloat() * 0.006f)
                else -> minOf(w, h) * (0.0015f + rng.nextFloat() * 0.0045f)
            }
            val alpha = when (style) {
                "bokeh" -> (28 + rng.nextInt(55))
                else -> (90 + rng.nextInt(150))
            }
            paint.color = withAlpha(baseColor, alpha)
            canvas.drawCircle(px, py, rad, paint)
        }
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            JSONObject(trimmed.substring(start, end + 1))
        }.getOrNull()
    }

    private fun parseHexColor(raw: String?, fallback: Int): Int {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return fallback
        val normalized = if (clean.startsWith("#")) clean else "#$clean"
        return runCatching { Color.parseColor(normalized) }.getOrDefault(fallback)
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }
}
