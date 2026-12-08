package ru.psrd.familybudget

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal

data class ReceiptScanResult(
    val qrText: String?,
    val fiscalAmountMinor: Long?,
    val recognizedText: String
)

object ReceiptProcessor {
    suspend fun scan(context: Context, uri: Uri): ReceiptScanResult = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        val scanner = BarcodeScanning.getClient()
        val qrText = try {
            Tasks.await(scanner.process(image)).firstOrNull { it.rawValue != null }?.rawValue
        } finally {
            scanner.close()
        }

        val tessRoot = File(context.filesDir, "tesseract")
        val tessData = File(tessRoot, "tessdata")
        val russianModel = File(tessData, "rus.traineddata")
        if (!russianModel.exists()) {
            tessData.mkdirs()
            context.assets.open("tessdata/rus.traineddata").use { input ->
                russianModel.outputStream().use { output -> input.copyTo(output) }
            }
        }

        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: error("Не удалось прочитать изображение чека")
        val tess = TessBaseAPI()
        val text = try {
            check(tess.init(tessRoot.absolutePath, "rus")) { "Не удалось запустить русское распознавание текста" }
            tess.setImage(bitmap)
            tess.getUTF8Text().orEmpty()
        } finally {
            tess.recycle()
            bitmap.recycle()
        }

        ReceiptScanResult(qrText, parseFiscalAmount(qrText), text.trim())
    }

    private fun parseFiscalAmount(qr: String?): Long? {
        if (qr.isNullOrBlank()) return null
        val params = qr.substringAfter('?', qr).split('&').mapNotNull { part ->
            val index = part.indexOf('=')
            if (index <= 0) null else part.substring(0, index) to part.substring(index + 1)
        }.toMap()
        val amount = params["s"]?.replace(',', '.')?.toBigDecimalOrNull() ?: return null
        return try { amount.movePointRight(2).longValueExact().takeIf { it > 0 } } catch (_: Exception) { null }
    }
}
