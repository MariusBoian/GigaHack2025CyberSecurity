package md.evo.cyber.core.util

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.tasks.await

object ImageQrDecoder {
    /** Detects QR codes in a still image Uri. Returns the first string payload if any. */
    suspend fun decode(context: Context, uri: Uri): String? {
        val image = InputImage.fromFilePath(context, uri)
        val result = BarcodeScanning.getClient().process(image).await()
        return result.firstOrNull { it.valueType == Barcode.TYPE_URL || it.rawValue != null }?.rawValue
    }
}
