package com.example.librarysystem.util

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Library QR labels.
 *
 * Payload is the copy number alone (for example `9780553380163-01`). The copy
 * number already starts with the ISBN, so repeating the ISBN would only make
 * the label longer and the QR denser.
 */
object QrCodes {

    private const val SEPARATOR = '|'

    fun payload(copyNo: String): String = copyNo.trim()

    /**
     * Splits a scanned payload into ISBN and copy number. Labels printed before
     * this change still carry `ISBN|COPY_NO`, so both formats are accepted.
     */
    fun parse(raw: String): Pair<String, String>? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val idx = text.indexOf(SEPARATOR)
        if (idx > 0 && idx < text.lastIndex) {
            val isbn = text.substring(0, idx).trim()
            val copyNo = text.substring(idx + 1).trim()
            if (isbn.isNotEmpty() && copyNo.isNotEmpty()) return isbn to copyNo
        }
        val cut = text.lastIndexOf('-')
        val isbn = if (cut > 0) text.substring(0, cut).trim() else text
        return isbn to text
    }

    /** ISBN part of a scanned label, or the raw text when it is not one. */
    fun isbnOf(raw: String): String = parse(raw)?.first ?: raw.trim()

    fun bitmap(content: String, size: Int = 768): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val row = y * size
            for (x in 0 until size) {
                pixels[row + x] = if (matrix[x, y]) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}
