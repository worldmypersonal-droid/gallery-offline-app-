package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

data class EditTransformSpec(
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val cropAspect: CropAspect = CropAspect.ORIGINAL,
    val brightness: Float = 0f,      // -100f .. +100f
    val contrast: Float = 1f,        // 0.5f .. 1.8f
    val saturation: Float = 1f,      // 0f .. 2f
    val warmth: Float = 0f,          // -50f .. +50f
    val filterPreset: FilterPreset = FilterPreset.ORIGINAL
)

enum class CropAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    THREE_FOUR("3:4", 3f / 4f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Golden"),
    COOL("Arctic"),
    BW("B&W"),
    VINTAGE("Vintage"),
    DRAMATIC("Dramatic")
}

enum class CollageLayout(val label: String, val maxPhotos: Int) {
    TWO_SIDE_BY_SIDE("2 Split", 2),
    TWO_STACKED("2 Stack", 2),
    THREE_HERO_LEFT("3 Editorial", 3),
    FOUR_GRID("4 Grid", 4)
}

data class StorageStats(
    val totalMediaCount: Int = 0,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val trashCount: Int = 0,
    val lockedCount: Int = 0,
    val activeBytes: Long = 0L,
    val trashBytes: Long = 0L
) {
    val totalBytes: Long get() = activeBytes + trashBytes
}

class LocalMediaStorageManager(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "media").apply { if (!exists()) mkdirs() }

    private val thumbsDir: File
        get() = File(context.filesDir, "thumbs").apply { if (!exists()) mkdirs() }

    private val capturesDir: File
        get() = File(context.cacheDir, "captures").apply { if (!exists()) mkdirs() }

    fun createCameraCaptureTarget(): Pair<File, Uri> {
        val file = File(capturesDir, "CAM_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun getShareUri(filePath: String): Uri? {
        val file = File(filePath)
        if (!file.exists()) return null
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun importFromUris(uris: List<Uri>): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val imported = mutableListOf<MediaItemEntity>()
        val contentResolver = context.contentResolver

        for (uri in uris) {
            runCatching {
                val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
                val isVideo = mimeType.startsWith("video/")
                val originalName = queryDisplayName(uri)
                    ?: if (isVideo) "VID_${System.currentTimeMillis()}.mp4"
                    else "IMG_${System.currentTimeMillis()}.jpg"

                val ext = originalName.substringAfterLast('.', if (isVideo) "mp4" else "jpg")
                    .lowercase(Locale.US)
                    .take(5)
                    .ifBlank { if (isVideo) "mp4" else "jpg" }

                val targetFile = File(mediaDir, "${UUID.randomUUID()}.$ext")
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching

                if (isVideo) {
                    val videoMeta = extractVideoMetadata(targetFile)
                    imported.add(
                        MediaItemEntity(
                            filePath = targetFile.absolutePath,
                            thumbnailPath = videoMeta.thumbnailPath,
                            fileName = originalName,
                            mimeType = mimeType,
                            isVideo = true,
                            durationMs = videoMeta.durationMs,
                            width = videoMeta.width,
                            height = videoMeta.height,
                            sizeBytes = targetFile.length(),
                            dateTakenMillis = System.currentTimeMillis(),
                            sourceCategory = "Imported"
                        )
                    )
                } else {
                    val imageMeta = extractImageMetadata(targetFile)
                    imported.add(
                        MediaItemEntity(
                            filePath = targetFile.absolutePath,
                            fileName = originalName,
                            mimeType = mimeType,
                            isVideo = false,
                            width = imageMeta.width,
                            height = imageMeta.height,
                            sizeBytes = targetFile.length(),
                            dateTakenMillis = imageMeta.dateTakenMillis ?: System.currentTimeMillis(),
                            cameraModel = imageMeta.cameraModel,
                            sourceCategory = "Imported"
                        )
                    )
                }
            }
        }
        imported
    }

    suspend fun importCapturedPhoto(tempFile: File): MediaItemEntity? = withContext(Dispatchers.IO) {
        if (!tempFile.exists() || tempFile.length() == 0L) return@withContext null
        val targetFile = File(mediaDir, "CAM_${System.currentTimeMillis()}.jpg")
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
        val imageMeta = extractImageMetadata(targetFile)
        MediaItemEntity(
            filePath = targetFile.absolutePath,
            fileName = targetFile.name,
            mimeType = "image/jpeg",
            isVideo = false,
            width = imageMeta.width,
            height = imageMeta.height,
            sizeBytes = targetFile.length(),
            dateTakenMillis = imageMeta.dateTakenMillis ?: System.currentTimeMillis(),
            cameraModel = imageMeta.cameraModel ?: "Device Camera",
            caption = "Captured photo",
            tags = "camera",
            sourceCategory = "Camera"
        )
    }

    suspend fun importStarterSamples(): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val oneDayMs = 24L * 60L * 60L * 1000L
        val samples = listOf(
            StarterSampleSpec(
                resId = R.drawable.img_sample_mountain,
                fileName = "Alpine_Lake_Sunset.jpg",
                dateTakenMillis = now - 2L * 3600L * 1000L,
                caption = "Golden hour reflection at the alpine lake",
                tags = "nature, mountains, sunset, landscape",
                cameraModel = "Local Pixel Lens",
                isFavorite = true
            ),
            StarterSampleSpec(
                resId = R.drawable.img_sample_city,
                fileName = "Morning_Cobblestone_Cafe.jpg",
                dateTakenMillis = now - oneDayMs - 3L * 3600L * 1000L,
                caption = "Sunlit cobblestone street and morning espresso",
                tags = "travel, street, city, cafe",
                cameraModel = "Local Pixel Lens",
                isFavorite = false
            )
        )

        samples.mapNotNull { spec ->
            runCatching {
                val targetFile = File(mediaDir, "${UUID.randomUUID()}.jpg")
                val bitmap = BitmapFactory.decodeResource(context.resources, spec.resId)
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                val width = bitmap.width
                val height = bitmap.height
                bitmap.recycle()

                MediaItemEntity(
                    filePath = targetFile.absolutePath,
                    fileName = spec.fileName,
                    mimeType = "image/jpeg",
                    isVideo = false,
                    width = width,
                    height = height,
                    sizeBytes = targetFile.length(),
                    dateTakenMillis = spec.dateTakenMillis,
                    cameraModel = spec.cameraModel,
                    caption = spec.caption,
                    tags = spec.tags,
                    isFavorite = spec.isFavorite,
                    sourceCategory = "Starter"
                )
            }.getOrNull()
        }
    }

    suspend fun renderAndSaveEditedImage(
        sourceItem: MediaItemEntity,
        spec: EditTransformSpec,
        saveAsCopy: Boolean
    ): MediaItemEntity? = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = decodeSampledBitmap(sourceItem.filePath, maxDim = 2400) ?: return@withContext null
            val transformed = applyTransformations(sourceBitmap, spec)
            if (transformed !== sourceBitmap) {
                sourceBitmap.recycle()
            }

            val outputFile = if (saveAsCopy) {
                File(mediaDir, "EDIT_${System.currentTimeMillis()}.jpg")
            } else {
                File(sourceItem.filePath)
            }

            FileOutputStream(outputFile).use { out ->
                transformed.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }

            val finalWidth = transformed.width
            val finalHeight = transformed.height
            transformed.recycle()

            if (saveAsCopy) {
                val baseName = sourceItem.fileName.substringBeforeLast('.')
                sourceItem.copy(
                    id = 0L,
                    filePath = outputFile.absolutePath,
                    thumbnailPath = null,
                    fileName = "${baseName}_edited.jpg",
                    mimeType = "image/jpeg",
                    width = finalWidth,
                    height = finalHeight,
                    sizeBytes = outputFile.length(),
                    dateTakenMillis = System.currentTimeMillis(),
                    isEdited = true,
                    sourceCategory = "Edited"
                )
            } else {
                sourceItem.copy(
                    width = finalWidth,
                    height = finalHeight,
                    sizeBytes = outputFile.length(),
                    isEdited = true,
                    sourceCategory = "Edited"
                )
            }
        }.getOrNull()
    }

    suspend fun createAndSaveCollage(
        items: List<MediaItemEntity>,
        layout: CollageLayout,
        darkBorder: Boolean,
        spacingDpPx: Int = 18
    ): MediaItemEntity? = withContext(Dispatchers.IO) {
        if (items.size < 2) return@withContext null
        runCatching {
            val canvasSize = 1440
            val resultBitmap = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(resultBitmap)
            val bgColor = if (darkBorder) android.graphics.Color.parseColor("#18191B")
            else android.graphics.Color.WHITE
            canvas.drawColor(bgColor)

            val pad = spacingDpPx.toFloat()
            val rects: List<RectF> = when (layout) {
                CollageLayout.TWO_SIDE_BY_SIDE -> {
                    val w = (canvasSize - pad * 3) / 2f
                    val h = canvasSize - pad * 2
                    listOf(
                        RectF(pad, pad, pad + w, pad + h),
                        RectF(pad * 2 + w, pad, canvasSize - pad, pad + h)
                    )
                }
                CollageLayout.TWO_STACKED -> {
                    val w = canvasSize - pad * 2
                    val h = (canvasSize - pad * 3) / 2f
                    listOf(
                        RectF(pad, pad, pad + w, pad + h),
                        RectF(pad, pad * 2 + h, pad + w, canvasSize - pad)
                    )
                }
                CollageLayout.THREE_HERO_LEFT -> {
                    val leftW = (canvasSize - pad * 3) * 0.54f
                    val rightW = (canvasSize - pad * 3) - leftW
                    val rightH = (canvasSize - pad * 3) / 2f
                    listOf(
                        RectF(pad, pad, pad + leftW, canvasSize - pad),
                        RectF(pad * 2 + leftW, pad, canvasSize - pad, pad + rightH),
                        RectF(pad * 2 + leftW, pad * 2 + rightH, canvasSize - pad, canvasSize - pad)
                    )
                }
                CollageLayout.FOUR_GRID -> {
                    val cell = (canvasSize - pad * 3) / 2f
                    listOf(
                        RectF(pad, pad, pad + cell, pad + cell),
                        RectF(pad * 2 + cell, pad, canvasSize - pad, pad + cell),
                        RectF(pad, pad * 2 + cell, pad + cell, canvasSize - pad),
                        RectF(pad * 2 + cell, pad * 2 + cell, canvasSize - pad, canvasSize - pad)
                    )
                }
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            rects.forEachIndexed { index, destRect ->
                val item = items.getOrNull(index) ?: return@forEachIndexed
                val srcBitmap = decodeSampledBitmap(item.displayThumbnailPath, maxDim = 1080)
                    ?: return@forEachIndexed
                drawCenterCroppedBitmap(canvas, srcBitmap, destRect, paint)
                srcBitmap.recycle()
            }

            val outputFile = File(mediaDir, "COLLAGE_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outputFile).use { out ->
                resultBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            resultBitmap.recycle()

            MediaItemEntity(
                filePath = outputFile.absolutePath,
                fileName = outputFile.name,
                mimeType = "image/jpeg",
                isVideo = false,
                width = canvasSize,
                height = canvasSize,
                sizeBytes = outputFile.length(),
                dateTakenMillis = System.currentTimeMillis(),
                caption = "Photo collage (${items.size} photos)",
                tags = "collage",
                sourceCategory = "Collage"
            )
        }.getOrNull()
    }

    fun deletePhysicalFiles(item: MediaItemEntity) {
        runCatching { File(item.filePath).takeIf { it.exists() }?.delete() }
        item.thumbnailPath?.let { thumb ->
            runCatching { File(thumb).takeIf { it.exists() }?.delete() }
        }
    }

    private fun drawCenterCroppedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        dest: RectF,
        paint: Paint
    ) {
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        val dw = dest.width()
        val dh = dest.height()
        val srcRatio = bw / bh
        val dstRatio = dw / dh

        val srcRect = if (srcRatio > dstRatio) {
            val cropW = bh * dstRatio
            val left = (bw - cropW) / 2f
            Rect(left.toInt(), 0, (left + cropW).toInt(), bh.toInt())
        } else {
            val cropH = bw / dstRatio
            val top = (bh - cropH) / 2f
            Rect(0, top.toInt(), bw.toInt(), (top + cropH).toInt())
        }
        canvas.drawBitmap(bitmap, srcRect, dest, paint)
    }

    private fun applyTransformations(source: Bitmap, spec: EditTransformSpec): Bitmap {
        var current = source

        // 1. Rotate & Flip
        if (spec.rotationDegrees % 360 != 0 || spec.flipHorizontal) {
            val matrix = Matrix()
            if (spec.flipHorizontal) {
                matrix.postScale(-1f, 1f)
            }
            if (spec.rotationDegrees % 360 != 0) {
                matrix.postRotate((spec.rotationDegrees % 360).toFloat())
            }
            val rotated = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
            if (rotated !== current && current !== source) current.recycle()
            current = rotated
        }

        // 2. Aspect Ratio Crop
        spec.cropAspect.ratio?.let { targetRatio ->
            val w = current.width.toFloat()
            val h = current.height.toFloat()
            val currentRatio = w / h
            val (cropW, cropH) = if (currentRatio > targetRatio) {
                (h * targetRatio).toInt() to h.toInt()
            } else {
                w.toInt() to (w / targetRatio).toInt()
            }
            val startX = ((w - cropW) / 2f).toInt().coerceAtLeast(0)
            val startY = ((h - cropH) / 2f).toInt().coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(
                current,
                startX,
                startY,
                cropW.coerceAtLeast(1),
                cropH.coerceAtLeast(1)
            )
            if (cropped !== current && current !== source) current.recycle()
            current = cropped
        }

        // 3. ColorMatrix adjustments + preset
        val colorMatrix = buildColorMatrix(spec)
        val output = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        canvas.drawBitmap(current, 0f, 0f, paint)
        if (current !== source) current.recycle()
        return output
    }

    private fun decodeSampledBitmap(path: String, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var inSampleSize = 1
        while (opts.outWidth / inSampleSize > maxDim || opts.outHeight / inSampleSize > maxDim) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }

    private fun extractImageMetadata(file: File): ImageMetadata {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var width = opts.outWidth.coerceAtLeast(0)
        var height = opts.outHeight.coerceAtLeast(0)
        var dateMillis: Long? = null
        var cameraModel: String? = null

        runCatching {
            val exif = ExifInterface(file.absolutePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientation == ExifInterface.ORIENTATION_ROTATE_270
            ) {
                val tmp = width
                width = height
                height = tmp
            }

            val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            if (!dateStr.isNullOrBlank()) {
                val sdf = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                dateMillis = runCatching { sdf.parse(dateStr)?.time }.getOrNull()
            }

            val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
            cameraModel = when {
                model.isNotEmpty() && make.isNotEmpty() && !model.startsWith(make, ignoreCase = true) -> "$make $model"
                model.isNotEmpty() -> model
                make.isNotEmpty() -> make
                else -> null
            }
        }

        return ImageMetadata(width, height, dateMillis, cameraModel)
    }

    private fun extractVideoMetadata(file: File): VideoMetadata {
        val retriever = MediaMetadataRetriever()
        var duration = 0L
        var width = 0
        var height = 0
        var thumbPath: String? = null
        runCatching {
            retriever.setDataSource(file.absolutePath)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null) {
                val thumbFile = File(thumbsDir, "${file.nameWithoutExtension}_thumb.jpg")
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (width == 0) width = frame.width
                if (height == 0) height = frame.height
                frame.recycle()
                thumbPath = thumbFile.absolutePath
            }
        }
        runCatching { retriever.release() }
        return VideoMetadata(duration, width, height, thumbPath)
    }

    private data class StarterSampleSpec(
        val resId: Int,
        val fileName: String,
        val dateTakenMillis: Long,
        val caption: String,
        val tags: String,
        val cameraModel: String,
        val isFavorite: Boolean
    )

    private data class ImageMetadata(
        val width: Int,
        val height: Int,
        val dateTakenMillis: Long?,
        val cameraModel: String?
    )

    private data class VideoMetadata(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val thumbnailPath: String?
    )
}

fun buildColorMatrix(spec: EditTransformSpec): ColorMatrix {
    val cm = ColorMatrix()

    // Filter preset base
    when (spec.filterPreset) {
        FilterPreset.ORIGINAL -> Unit
        FilterPreset.VIVID -> {
            val sat = ColorMatrix().apply { setSaturation(1.35f) }
            val contrast = contrastMatrix(1.12f, 4f)
            cm.postConcat(sat)
            cm.postConcat(contrast)
        }
        FilterPreset.WARM -> {
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.14f, 0f, 0f, 0f, 10f,
                        0f, 1.03f, 0f, 0f, 4f,
                        0f, 0f, 0.86f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        FilterPreset.COOL -> {
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.88f, 0f, 0f, 0f, -4f,
                        0f, 1.01f, 0f, 0f, 2f,
                        0f, 0f, 1.18f, 0f, 12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        FilterPreset.BW -> {
            cm.setSaturation(0f)
            cm.postConcat(contrastMatrix(1.15f, 0f))
        }
        FilterPreset.VINTAGE -> {
            cm.setSaturation(0.75f)
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.10f, 0.08f, 0.02f, 0f, 12f,
                        0.04f, 1.02f, 0.02f, 0f, 8f,
                        0.02f, 0.04f, 0.80f, 0f, 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        FilterPreset.DRAMATIC -> {
            cm.setSaturation(0.85f)
            cm.postConcat(contrastMatrix(1.30f, -12f))
        }
    }

    // Saturation slider
    if (spec.saturation != 1f) {
        val satMatrix = ColorMatrix().apply { setSaturation(spec.saturation) }
        cm.postConcat(satMatrix)
    }

    // Contrast + Brightness slider
    if (spec.contrast != 1f || spec.brightness != 0f) {
        cm.postConcat(contrastMatrix(spec.contrast, spec.brightness))
    }

    // Warmth slider
    if (spec.warmth != 0f) {
        val w = spec.warmth * 0.6f
        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, w,
                    0f, 1f, 0f, 0f, w * 0.25f,
                    0f, 0f, 1f, 0f, -w,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    return cm
}

private fun contrastMatrix(contrast: Float, brightnessOffset: Float): ColorMatrix {
    val translate = (-0.5f * contrast + 0.5f) * 255f + brightnessOffset
    return ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
}
