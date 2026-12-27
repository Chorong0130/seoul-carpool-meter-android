package com.suin.seoulcarpoolmeter.receipt

import android.content.*
import android.graphics.*
import androidx.core.content.FileProvider
import com.suin.seoulcarpoolmeter.meter.*
import java.io.File
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

fun money(value: Long) = formatWon(value).removeSuffix("원")
fun km(meters: Double) = "%.2f".format(Locale.KOREA, meters / 1000)
fun clock(ms: Long) = "%02d:%02d:%02d".format(Locale.KOREA,
    ms / 3600000, ms / 60000 % 60, ms / 1000 % 60)

fun duration(ms: Long): String {
    val h = ms / 3600000
    return (if (h > 0) "${h}시간 " else "") + "${ms / 60000 % 60}분 ${ms / 1000 % 60}초"
}

fun period(r: FareReceipt): String {
    fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    val a = date(r.startedAtMillis)
    val b = date(r.endedAtMillis)
    val full = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    val end = if (a.toLocalDate() == b.toLocalDate()) DateTimeFormatter.ofPattern("HH:mm") else full
    return a.format(full) + " ~ " + b.format(end)
}

fun surcharge(b: FareBreakdown): String {
    val night = "심야 ${b.nightPercent}%"
    return when {
        b.outOfSeoul && b.nightPercent > 0 ->
            "$night + 시계외 20% = 중복할증 ${b.totalSurchargePercent}%"
        b.outOfSeoul -> "시계외 20%"
        b.nightPercent > 0 -> night
        else -> "할증 없음"
    }
}

fun rows(b: FareBreakdown) = listOf(
    "기본요금" to b.baseFare, "거리요금" to b.distanceFare,
    "시간요금" to b.timeFare, "할증" to b.surchargeFare
)

fun buildShareText(receipt: FareReceipt) = with(receipt.breakdown) {
    buildString {
        appendLine("🚕 서울 카풀 미터기 정산")
        appendLine("운행: ${period(receipt)} (${duration(elapsedMillis)})")
        appendLine("구간: ${receipt.mode} · ${km(distanceMeters)} km (저속 ${duration(slowMillis)})")
        appendLine()
        for ((label, amount) in rows(receipt.breakdown)) {
            append("$label  ${formatWon(amount)}")
            if (label == "할증") append(" (${surcharge(receipt.breakdown)})")
            appendLine()
        }
        appendLine("────────────────")
        append("합계  ${formatWon(totalFare)}")
    }
}

@Suppress("UNUSED_PARAMETER")
fun renderReceiptBitmap(context: Context, receipt: FareReceipt): Bitmap {
    val bitmap = Bitmap.createBitmap(1080, 1600, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val amber = 0xFFFFB000.toInt()
    val red = 0xFFFF3B30.toInt()
    val muted = 0xFFA1A6B0.toInt()
    fun line(y: Float, color: Int, width: Float = 2f) {
        p.color = color
        canvas.drawRect(72f, y, 1008f, y + width, p)
    }
    fun text(s: String, y: Int, size: Int, color: Int = Color.WHITE,
             right: Boolean = false, mono: Boolean = false) {
        p.color = color
        p.typeface = Typeface.create(if (mono) "monospace" else "sans-serif",
            if (size >= 50) Typeface.BOLD else Typeface.NORMAL)
        p.textSize = size.toFloat()
        if (p.measureText(s) > 930f) p.textSize *= 930f / p.measureText(s)
        p.textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
        canvas.drawText(s, if (right) 1008f else 72f, y.toFloat(), p)
    }
    val b = receipt.breakdown
    canvas.drawColor(0xFF0B0C0E.toInt())
    line(66f, amber, 12f)
    text("SEOUL CARPOOL METER", 155, 34, amber, mono = true)
    text("서울 카풀 미터기 영수증", 258, 68)
    text(period(receipt), 365, 39, muted, mono = true)
    text("${receipt.mode}   ·   ${km(b.distanceMeters)} km", 445, 48)
    text("운행 ${duration(b.elapsedMillis)}   ·   저속 ${duration(b.slowMillis)}", 526, 36, muted)
    line(595f, muted)
    rows(b).forEachIndexed { i, (label, amount) ->
        text(label, 700 + 100 * i, 44, muted)
        text(formatWon(amount), 700 + 100 * i, 48, right = true, mono = true)
    }
    text(surcharge(b), 1080, 36, amber, true)
    line(1150f, red, 6f)
    text("합계", 1250, 48)
    text(formatWon(b.totalFare), 1390, 112, amber, true, true)
    text("dev.yoon · 서울 카풀 미터기", 1520, 32, muted)
    return bitmap
}

fun saveReceiptPng(context: Context, receipt: FareReceipt): File {
    val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
    val file = File(dir, "receipt_$stamp.png")
    val bitmap = renderReceiptBitmap(context, receipt)
    try {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    } finally {
        bitmap.recycle()
    }
    return file
}

fun shareReceipt(context: Context, receipt: FareReceipt) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider",
        saveReceiptPng(context, receipt))
    val send = Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, buildShareText(receipt))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "영수증 공유"))
}

fun copyShareText(context: Context, receipt: FareReceipt): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("운행 영수증", buildShareText(receipt)))
    return true
}
