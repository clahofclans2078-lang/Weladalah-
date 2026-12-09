package com.example.vision

import android.graphics.Bitmap
import com.example.data.model.LootReading
import com.example.logging.FileLogger
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine

class LootOcrReader(private val fileLogger: FileLogger) {

  private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

  suspend fun readLoot(screenBitmap: Bitmap): LootReading {
    // Top-left HUD area in Clash of Clans scouting view containing Available Gold & Elixir
    val cropX = (screenBitmap.width * 0.02f).roundToInt().coerceIn(0, screenBitmap.width - 2)
    val cropY = (screenBitmap.height * 0.07f).roundToInt().coerceIn(0, screenBitmap.height - 2)
    val cropW = (screenBitmap.width * 0.28f).roundToInt().coerceIn(2, screenBitmap.width - cropX)
    val cropH = (screenBitmap.height * 0.22f).roundToInt().coerceIn(2, screenBitmap.height - cropY)

    val cropped = Bitmap.createBitmap(screenBitmap, cropX, cropY, cropW, cropH)
    val upscaled = Bitmap.createScaledBitmap(cropped, cropW * 2, cropH * 2, true)
    if (cropped !== upscaled) cropped.recycle()

    return try {
      val inputImage = InputImage.fromBitmap(upscaled, 0)
      val resultText = recognizeTextAsync(inputImage)
      parseLootFromLines(resultText)
    } catch (e: Exception) {
      fileLogger.warn("ML Kit OCR error: ${e.message}")
      LootReading(timestampMs = System.currentTimeMillis())
    } finally {
      upscaled.recycle()
    }
  }

  private suspend fun recognizeTextAsync(image: InputImage): List<Pair<Int, String>> =
    suspendCancellableCoroutine { continuation ->
      recognizer
        .process(image)
        .addOnSuccessListener { visionText ->
          val lines =
            visionText.textBlocks
              .flatMap { it.lines }
              .sortedBy { it.boundingBox?.top ?: Int.MAX_VALUE }
              .map { (it.boundingBox?.top ?: 0) to it.text }
          if (continuation.isActive) continuation.resume(lines)
        }
        .addOnFailureListener {
          if (continuation.isActive) continuation.resume(emptyList())
        }
    }

  private fun parseLootFromLines(lines: List<Pair<Int, String>>): LootReading {
    val parsedNumbers =
      lines.mapNotNull { (_, rawLine) ->
        val normalized =
          rawLine
            .replace('O', '0')
            .replace('o', '0')
            .replace('I', '1')
            .replace('l', '1')
            .replace('S', '5')
            .replace('B', '8')
        val digitsOnly = normalized.filter { it.isDigit() }
        digitsOnly.toLongOrNull()?.takeIf { it >= 100L }
      }

    val gold = parsedNumbers.getOrNull(0)
    val elixir = parsedNumbers.getOrNull(1)
    val rawSummary = lines.joinToString(" | ") { it.second }

    return LootReading(
      gold = gold,
      elixir = elixir,
      rawText = rawSummary,
      timestampMs = System.currentTimeMillis(),
    )
  }

  fun close() {
    recognizer.close()
  }
}
