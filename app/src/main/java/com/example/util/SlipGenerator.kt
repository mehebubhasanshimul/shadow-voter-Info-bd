package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.CandidateProfile
import com.example.data.model.VoterRecord
import java.io.File
import java.io.FileOutputStream

object SlipGenerator {

    fun formatVoterText(voter: VoterRecord, candidate: CandidateProfile? = null): String = buildString {
        appendLine("SHADOW VOTER INFORMATION — ভোটার তথ্য")
        if (candidate != null) {
            appendLine("প্রার্থী: ${candidate.name} | মার্কা: ${candidate.symbol}")
        }
        appendLine("নাম: ${voter.name.ifBlank { "-" }}")
        appendLine("ভোটার নম্বর (ID): ${voter.voterNo.ifBlank { "-" }}")
        appendLine("পিতা / স্বামী: ${voter.father.ifBlank { "-" }}")
        appendLine("মাতা: ${voter.mother.ifBlank { "-" }}")
        appendLine("পেশা: ${voter.occupation.ifBlank { "-" }}")
        appendLine("জন্ম তারিখ: ${voter.dob.ifBlank { "-" }} (${BanglaUtils.toBnNum(voter.age.ifBlank { "-" })} বছর)")
        appendLine("লিঙ্গ: ${voter.gender.ifBlank { "-" }} | ওয়ার্ড: ${BanglaUtils.toBnNum(voter.ward.ifBlank { "-" })}")
        appendLine("ঠিকানা: ${voter.address.ifBlank { "-" }}")
    }.trim()

    fun generateSlipBitmap(
        context: Context,
        voter: VoterRecord,
        candidate: CandidateProfile?,
    ): Bitmap {
        val width = 920
        val height = if (candidate != null) 700 else 620
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.hind_siliguri)
        }.getOrNull() ?: Typeface.DEFAULT

        // White background
        canvas.drawColor(Color.WHITE)

        // Header gradient bar (Midnight Emerald -> Bright Emerald)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), 0f,
                Color.parseColor("#041310"),
                Color.parseColor("#059669"),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 96f, headerPaint)

        // Gold accent stripe
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
        }
        canvas.drawRect(0f, 92f, width.toFloat(), 98f, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }
        canvas.drawText("SHADOW VOTER INFORMATION — ভোটার তথ্য স্লিপ", 32f, 58f, titlePaint)

        var y = 148f
        if (candidate != null) {
            val candBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECFDF5") }
            val candBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6EE7B7")
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            val rect = RectF(32f, 118f, width - 32f, 178f)
            canvas.drawRoundRect(rect, 14f, 14f, candBg)
            canvas.drawRoundRect(rect, 14f, 14f, candBorder)

            val candText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#065F46")
                textSize = 24f
                this.typeface = Typeface.create(typeface, Typeface.BOLD)
            }
            canvas.drawText("প্রার্থী: ${candidate.name}   |   মার্কা: ${candidate.symbol}", 52f, 156f, candText)
            y = 224f
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D9488")
            textSize = 22f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F1C")
            textSize = 22f
            this.typeface = Typeface.create(typeface, Typeface.NORMAL)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1.5f
        }

        val rows = listOf(
            "নাম:" to "${voter.name.ifBlank { "-" }} (${voter.gender.ifBlank { "-" }})",
            "ভোটার নম্বর (ID):" to voter.voterNo.ifBlank { "-" },
            "পিতা / স্বামী:" to voter.father.ifBlank { "-" },
            "মাতা:" to voter.mother.ifBlank { "-" },
            "পেশা ও জন্ম:" to "${voter.occupation.ifBlank { "-" }}  |  ${voter.dob.ifBlank { "-" }}",
            "ওয়ার্ড / ক্রমিক:" to "${BanglaUtils.toBnNum(voter.ward.ifBlank { "-" })}  |  ক্রমিক: ${BanglaUtils.toBnNum(voter.serial.ifBlank { "-" })}",
            "ঠিকানা:" to voter.address.ifBlank { "-" },
        )

        rows.forEachIndexed { idx, (lbl, valText) ->
            canvas.drawText(lbl, 34f, y, labelPaint)
            val endY = if (idx == rows.lastIndex) {
                drawWrappedText(canvas, valText, 245f, y, 635f, 30f, valuePaint)
            } else {
                canvas.drawText(valText.take(46), 245f, y, valuePaint)
                y
            }
            canvas.drawLine(34f, endY + 16f, width - 34f, endY + 16f, dividerPaint)
            y = endY + 56f
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#526661")
            textSize = 17f
            this.typeface = typeface
        }
        canvas.drawText(
            "তথ্যসূত্র: চূড়ান্ত ভোটার তালিকা ২০২৭ | SHADOW VOTER INFORMATION",
            34f,
            height - 22f,
            footerPaint,
        )

        return bitmap
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint,
    ): Float {
        val words = text.split(" ")
        var line = ""
        var curY = y
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line, x, curY, paint)
                line = word
                curY += lineHeight
            } else {
                line = test
            }
        }
        if (line.isNotEmpty()) canvas.drawText(line, x, curY, paint)
        return curY
    }

    fun saveSlipToGallery(
        context: Context,
        voter: VoterRecord,
        candidate: CandidateProfile?,
    ): Result<Uri> = runCatching {
        val bmp = generateSlipBitmap(context, voter, candidate)
        val filename = "shadow-voter-${voter.voterNo.ifBlank { System.currentTimeMillis().toString() }}.png"
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ShadowVoter")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: error("MediaStore URI তৈরি করা যায়নি")
        resolver.openOutputStream(uri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: error("ইমেজ ফাইল লেখা যায়নি")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
        bmp.recycle()
        uri
    }

    fun shareSlipPng(
        context: Context,
        voter: VoterRecord,
        candidate: CandidateProfile?,
    ): Result<Unit> = runCatching {
        val bmp = generateSlipBitmap(context, voter, candidate)
        val dir = File(context.cacheDir, "slips").apply { mkdirs() }
        val file = File(dir, "shadow-voter-${voter.voterNo.ifBlank { "slip" }}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, formatVoterText(voter, candidate))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "ভোটার স্লিপ শেয়ার করুন"))
    }
}
