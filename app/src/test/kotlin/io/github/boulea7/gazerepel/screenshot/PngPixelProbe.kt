package io.github.boulea7.gazerepel.screenshot

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.InflaterInputStream
import kotlin.math.abs

/**
 * Minimal reader for the Roborazzi store-screen PNGs plus the Success-green
 * pixel predicate used by [StoreScreenScreenshotTest.assertAchievementChecksVisible].
 *
 * Why not `javax.imageio.ImageIO`: the Android unit-test compile classpath is
 * anchored on `android.jar` (the Android boot classpath), which has no
 * `javax.imageio` / `java.desktop` packages, so a compile-time reference does
 * not resolve. Why not `BitmapFactory.decodeFile`: it trips Robolectric's
 * FileDescriptor interceptor on JDK 21 (see the IHDR-only dimension parse in
 * [StoreScreenScreenshotTest]). The committed Roborazzi outputs are always
 * 8-bit, non-interlaced RGB/RGBA PNGs, so decoding IDAT with the JDK
 * `java.util.zip` inflater (java.base, always available) and reversing the
 * five PNG row filters is enough for a real pixel-level regression guard.
 */
object PngPixelProbe {

    data class Raster(
        val width: Int,
        val height: Int,
        /** Bytes per pixel: 3 for PNG color type 2 (RGB), 4 for type 6 (RGBA). */
        val channels: Int,
        /** Reconstructed scanlines, row-major, each row `width * channels` bytes. */
        val pixels: ByteArray,
    )

    /** An sRGB target color for [countNearColorPixels]. */
    data class Rgb(val red: Int, val green: Int, val blue: Int)

    fun readRaster(png: File): Raster {
        val bytes = png.readBytes()
        require(bytes.size >= 33) { "not a PNG (too small): ${png.absolutePath}" }
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        )
        for (i in signature.indices) {
            check(bytes[i] == signature[i]) { "bad PNG signature: ${png.absolutePath}" }
        }

        var pos = 8
        var width = -1
        var height = -1
        var bitDepth = -1
        var colorType = -1
        var interlace = -1
        val idat = ByteArrayOutputStream()
        while (pos + 8 <= bytes.size) {
            val length = uint32(bytes, pos)
            val type = String(bytes, pos + 4, 4, Charsets.US_ASCII)
            val dataStart = pos + 8
            val dataEnd = dataStart + length
            require(dataEnd + 4 <= bytes.size) { "truncated PNG chunk $type: ${png.absolutePath}" }
            when (type) {
                "IHDR" -> {
                    width = uint32(bytes, dataStart)
                    height = uint32(bytes, dataStart + 4)
                    bitDepth = bytes[dataStart + 8].toInt() and 0xFF
                    colorType = bytes[dataStart + 9].toInt() and 0xFF
                    interlace = bytes[dataStart + 12].toInt() and 0xFF
                }
                "IDAT" -> idat.write(bytes, dataStart, length)
                "IEND" -> break
            }
            pos = dataEnd + 4 // skip the 4-byte CRC
        }

        require(width > 0 && height > 0) { "missing IHDR dimensions: ${png.absolutePath}" }
        require(bitDepth == 8) { "only 8-bit PNG is supported, got bitDepth=$bitDepth: ${png.absolutePath}" }
        require(interlace == 0) { "interlaced PNG is unsupported: ${png.absolutePath}" }
        val channels = when (colorType) {
            2 -> 3
            6 -> 4
            else -> error("unsupported PNG color type $colorType: ${png.absolutePath}")
        }

        val inflated = InflaterInputStream(ByteArrayInputStream(idat.toByteArray())).readBytes()
        val stride = width * channels
        val raw = ByteArray(height * stride)
        val previous = ByteArray(stride)
        val current = ByteArray(stride)
        var src = 0
        var dst = 0
        for (y in 0 until height) {
            val filter = inflated[src++].toInt() and 0xFF
            System.arraycopy(inflated, src, current, 0, stride)
            src += stride
            val bpp = channels // bytes per complete pixel at bit depth 8
            when (filter) {
                0 -> Unit // None
                1 -> { // Sub: add the reconstructed byte bpp positions left
                    for (x in 0 until stride) {
                        val left = if (x >= bpp) current[x - bpp].toInt() and 0xFF else 0
                        current[x] = ((current[x].toInt() and 0xFF) + left).toByte()
                    }
                }
                2 -> { // Up: add the reconstructed byte directly above
                    for (x in 0 until stride) {
                        val up = previous[x].toInt() and 0xFF
                        current[x] = ((current[x].toInt() and 0xFF) + up).toByte()
                    }
                }
                3 -> { // Average of left and up
                    for (x in 0 until stride) {
                        val left = if (x >= bpp) current[x - bpp].toInt() and 0xFF else 0
                        val up = previous[x].toInt() and 0xFF
                        current[x] = ((current[x].toInt() and 0xFF) + (left + up) / 2).toByte()
                    }
                }
                4 -> { // Paeth predictor
                    for (x in 0 until stride) {
                        val left = if (x >= bpp) current[x - bpp].toInt() and 0xFF else 0
                        val up = previous[x].toInt() and 0xFF
                        val upLeft = if (x >= bpp) previous[x - bpp].toInt() and 0xFF else 0
                        val predictor = left + up - upLeft
                        val paeth = when {
                            abs(predictor - left) <= abs(predictor - up) &&
                                abs(predictor - left) <= abs(predictor - upLeft) -> left
                            abs(predictor - up) <= abs(predictor - upLeft) -> up
                            else -> upLeft
                        }
                        current[x] = ((current[x].toInt() and 0xFF) + paeth).toByte()
                    }
                }
                else -> error("unsupported PNG row filter $filter: ${png.absolutePath}")
            }
            System.arraycopy(current, 0, raw, dst, stride)
            dst += stride
            System.arraycopy(current, 0, previous, 0, stride)
        }
        return Raster(width, height, channels, raw)
    }

    /**
     * Counts pixels matching the GazeTokens.Success color (#3F7A5B) with
     * anti-aliasing tolerance: r in 40..120, g in 95..160, b in 65..120 and
     * g clearly greener than r. The compact settlement chips' 15dp
     * CheckCircle glyphs are the only large source of this exact green.
     */
    fun countSuccessGreenPixels(png: File): Int {
        val raster = readRaster(png)
        val pixels = raster.pixels
        val channels = raster.channels
        var count = 0
        var i = 0
        while (i + 2 < pixels.size) {
            val red = pixels[i].toInt() and 0xFF
            val green = pixels[i + 1].toInt() and 0xFF
            val blue = pixels[i + 2].toInt() and 0xFF
            if (red in 40..120 && green in 95..160 && blue in 65..120 && green > red + 15) {
                count++
            }
            i += channels
        }
        return count
    }

    /**
     * Counts pixels whose RGB channels are each within [tolerance] (absolute
     * 0..255 difference) of [target]. Large opaque fills match almost exactly;
     * the tolerance only absorbs anti-aliased edges and rasterization noise.
     *
     * This backs the disabled-CTA regression: the empty-input challenge dialog
     * must paint the explicit warm-grey `#E8E1D6` container (new
     * [io.github.boulea7.gazerepel.tokens.GazeTokens.DisabledButtonContainer])
     * instead of the PICO `enabled=false` disable-alpha wash that produced the
     * old clay-ish `#E8C9BC` fill at ~1.45:1 text contrast.
     */
    fun countNearColorPixels(png: File, target: Rgb, tolerance: Int = 12): Int {
        val raster = readRaster(png)
        val pixels = raster.pixels
        val channels = raster.channels
        var count = 0
        var i = 0
        while (i + 2 < pixels.size) {
            val red = pixels[i].toInt() and 0xFF
            val green = pixels[i + 1].toInt() and 0xFF
            val blue = pixels[i + 2].toInt() and 0xFF
            if (abs(red - target.red) <= tolerance &&
                abs(green - target.green) <= tolerance &&
                abs(blue - target.blue) <= tolerance
            ) {
                count++
            }
            i += channels
        }
        return count
    }

    private fun uint32(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)
}
