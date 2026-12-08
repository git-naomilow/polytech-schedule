package kz.polytech.schedule.parser

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

class AndroidTesseractOcrEngine(context: Context) : CellOcrEngine, AutoCloseable {

    private val tessApi: TessBaseAPI

    init {
        val baseDir = context.filesDir
        val tessDataDir = File(baseDir, "tessdata")
        if (!tessDataDir.exists()) {
            tessDataDir.mkdirs()
        }
        val trainedFile = File(tessDataDir, "rus.traineddata")
        if (!trainedFile.exists() || trainedFile.length() < 100_000L) {
            context.assets.open("tessdata/rus.traineddata").use { input ->
                trainedFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }

        tessApi = TessBaseAPI()
        val ok = tessApi.init(baseDir.absolutePath, "rus")
        if (!ok) {
            throw IllegalStateException("Не удалось инициализировать локальный OCR (rus.traineddata)")
        }
        tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
    }

    @Synchronized
    override fun recognizeLine(argbPixels: IntArray, width: Int, height: Int, digitsOnly: Boolean): String {
        val bmp = Bitmap.createBitmap(argbPixels, width, height, Bitmap.Config.ARGB_8888)
        try {
            tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
            if (digitsOnly) {
                tessApi.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "0123456789,.")
            } else {
                tessApi.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "")
            }
            tessApi.setImage(bmp)
            val text = tessApi.utF8Text?.trim().orEmpty()
            tessApi.clear()
            return text
        } finally {
            bmp.recycle()
        }
    }

    @Synchronized
    override fun recognizeWord(argbPixels: IntArray, width: Int, height: Int): String {
        val bmp = Bitmap.createBitmap(argbPixels, width, height, Bitmap.Config.ARGB_8888)
        try {
            tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_WORD
            tessApi.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "")
            tessApi.setImage(bmp)
            val text = tessApi.utF8Text?.trim().orEmpty()
            tessApi.clear()
            return text
        } finally {
            tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
            bmp.recycle()
        }
    }

    @Synchronized
    override fun recognizeSingleDigit(argbPixels: IntArray, width: Int, height: Int): String {
        val bmp = Bitmap.createBitmap(argbPixels, width, height, Bitmap.Config.ARGB_8888)
        try {
            tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_CHAR
            tessApi.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "123456")
            tessApi.setImage(bmp)
            val text = tessApi.utF8Text?.trim().orEmpty()
            tessApi.clear()
            return text
        } finally {
            tessApi.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
            bmp.recycle()
        }
    }

    override fun close() {
        runCatching { tessApi.recycle() }
    }
}
