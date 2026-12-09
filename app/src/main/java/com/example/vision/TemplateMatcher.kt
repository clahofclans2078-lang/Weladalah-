package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.model.GameButtonTemplate
import com.example.data.model.TemplateAssetInfo
import com.example.logging.FileLogger
import java.util.EnumMap
import kotlin.math.max
import kotlin.math.roundToInt
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

data class TemplateMatchResult(
  val template: GameButtonTemplate,
  val centerX: Float,
  val centerY: Float,
  val confidence: Float,
)

class TemplateMatcher(
  private val context: Context,
  private val fileLogger: FileLogger,
) {
  private val templates = EnumMap<GameButtonTemplate, Mat>(GameButtonTemplate::class.java)
  private val templateDimensions = EnumMap<GameButtonTemplate, Pair<Int, Int>>(GameButtonTemplate::class.java)

  @Volatile var isOpenCvInitialized: Boolean = false
    private set

  fun initialize(): Boolean {
    if (isOpenCvInitialized) return true
    val loaded = runCatching { OpenCVLoader.initLocal() }.getOrDefault(false)
    isOpenCvInitialized = loaded
    if (loaded) {
      fileLogger.info("OpenCV native library initialized.")
      loadAllTemplates()
    } else {
      fileLogger.error("Failed to initialize OpenCV native library.")
    }
    return loaded
  }

  private fun loadAllTemplates() {
    GameButtonTemplate.entries.forEach { template ->
      runCatching {
        context.assets.open("templates/${template.assetFileName}").use { stream ->
          val bmp = BitmapFactory.decodeStream(stream) ?: return@use
          val rgbaMat = Mat()
          val grayMat = Mat()
          Utils.bitmapToMat(bmp, rgbaMat)
          Imgproc.cvtColor(rgbaMat, grayMat, Imgproc.COLOR_RGBA2GRAY)
          rgbaMat.release()
          templates[template]?.release()
          templates[template] = grayMat
          templateDimensions[template] = bmp.width to bmp.height
          bmp.recycle()
        }
      }.onFailure { err ->
        fileLogger.warn("Template missing or invalid: ${template.assetFileName} (${err.message})")
      }
    }
    fileLogger.info("Loaded ${templates.size}/${GameButtonTemplate.entries.size} OpenCV templates.")
  }

  fun getTemplateInfos(): List<TemplateAssetInfo> {
    return GameButtonTemplate.entries.map { template ->
      val dims = templateDimensions[template]
      TemplateAssetInfo(
        template = template,
        isLoaded = templates.containsKey(template),
        widthPx = dims?.first ?: 0,
        heightPx = dims?.second ?: 0,
      )
    }
  }

  fun findTemplate(
    screenBitmap: Bitmap,
    target: GameButtonTemplate,
    threshold: Float,
    referenceWidth: Int,
    referenceHeight: Int,
  ): TemplateMatchResult? {
    if (!isOpenCvInitialized && !initialize()) return null
    val rawTemplate = templates[target] ?: return null

    val screenRgba = Mat()
    val screenGray = Mat()
    val scaledTemplate = Mat()
    val resultMat = Mat()

    return try {
      Utils.bitmapToMat(screenBitmap, screenRgba)
      Imgproc.cvtColor(screenRgba, screenGray, Imgproc.COLOR_RGBA2GRAY)

      val scaleX = screenBitmap.width.toDouble() / referenceWidth.coerceAtLeast(1)
      val scaleY = screenBitmap.height.toDouble() / referenceHeight.coerceAtLeast(1)
      val scale = ((scaleX + scaleY) / 2.0).coerceIn(0.35, 3.0)

      val targetW = max(12, (rawTemplate.cols() * scale).roundToInt())
      val targetH = max(12, (rawTemplate.rows() * scale).roundToInt())

      if (targetW >= screenGray.cols() || targetH >= screenGray.rows()) {
        return null
      }

      if (targetW == rawTemplate.cols() && targetH == rawTemplate.rows()) {
        rawTemplate.copyTo(scaledTemplate)
      } else {
        Imgproc.resize(
          rawTemplate,
          scaledTemplate,
          Size(targetW.toDouble(), targetH.toDouble()),
          0.0,
          0.0,
          Imgproc.INTER_AREA,
        )
      }

      val resultCols = screenGray.cols() - scaledTemplate.cols() + 1
      val resultRows = screenGray.rows() - scaledTemplate.rows() + 1
      if (resultCols <= 0 || resultRows <= 0) return null

      resultMat.create(resultRows, resultCols, CvType.CV_32FC1)
      Imgproc.matchTemplate(screenGray, scaledTemplate, resultMat, Imgproc.TM_CCOEFF_NORMED)

      val mmr = Core.minMaxLoc(resultMat)
      val confidence = mmr.maxVal.toFloat()
      if (confidence >= threshold) {
        val centerX = (mmr.maxLoc.x + scaledTemplate.cols() / 2.0).toFloat()
        val centerY = (mmr.maxLoc.y + scaledTemplate.rows() / 2.0).toFloat()
        TemplateMatchResult(target, centerX, centerY, confidence)
      } else {
        null
      }
    } catch (e: Exception) {
      fileLogger.warn("matchTemplate error (${target.name}): ${e.message}")
      null
    } finally {
      screenRgba.release()
      screenGray.release()
      scaledTemplate.release()
      resultMat.release()
    }
  }

  fun detectAnyScreenTemplate(
    screenBitmap: Bitmap,
    threshold: Float,
    referenceWidth: Int,
    referenceHeight: Int,
  ): TemplateMatchResult? {
    val priorityOrder =
      listOf(
        GameButtonTemplate.RETURN_HOME,
        GameButtonTemplate.OKAY_CONFIRM,
        GameButtonTemplate.NEXT,
        GameButtonTemplate.END_BATTLE,
        GameButtonTemplate.FIND_MATCH,
        GameButtonTemplate.ATTACK,
      )
    var bestMatch: TemplateMatchResult? = null
    for (template in priorityOrder) {
      val match = findTemplate(screenBitmap, template, threshold, referenceWidth, referenceHeight)
      if (match != null && (bestMatch == null || match.confidence > bestMatch.confidence)) {
        bestMatch = match
      }
    }
    return bestMatch
  }

  fun release() {
    templates.values.forEach { it.release() }
    templates.clear()
  }
}
