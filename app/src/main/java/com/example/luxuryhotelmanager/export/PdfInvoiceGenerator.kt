package com.example.luxuryhotelmanager.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Environment
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

/**
 * Branded tax-invoice PDF generator.
 *
 * Layout: A4 portrait, dark themed (matches the in-app aesthetic).
 *
 * Includes:
 *   – Guest information
 *   – Stay details
 *   – Payment summary with CGST 9 % + SGST 9 % breakdown (configurable)
 *   – Outstanding / total amount box
 *   – Payment status badge
 *   – Branded footer
 */
object PdfInvoiceGenerator {
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    private val GOLD = Color.parseColor("#D4AF37")
    private val GOLD_DARK = Color.parseColor("#B8960C")
    private val RICH_BLACK = Color.parseColor("#0A0A0A")
    private val DARK_CHARCOAL = Color.parseColor("#14141A")
    private val OFF_WHITE = Color.parseColor("#F7F4EE")
    private val COOL_GRAY = Color.parseColor("#A8AAB3")
    private val LIGHT_CHARCOAL = Color.parseColor("#454853")
    private val LUXURY_GREEN = Color.parseColor("#35D38B")
    private val LUXURY_ORANGE = Color.parseColor("#F4A847")
    private val LUXURY_RED = Color.parseColor("#E2647A")
    private val LUXURY_BLUE = Color.parseColor("#6FB8F2")

    // GST rate (per-half). Total GST = 2 * GST_HALF. India hotel GST is 12 %/18 %
    // depending on tariff; default to 9 % CGST + 9 % SGST (18 % total) and let
    // it be overridden via the optional [gstRatePercent] argument.
    private const val DEFAULT_GST_PCT = 18.0
    private const val DEFAULT_BUSINESS_NAME = "Luxinn"
    private const val DEFAULT_BUSINESS_TAGLINE = "Hotel Management System"

    /**
     * @param gstRatePercent total GST rate to apply on the (room cost - advance);
     *   set to 0 to skip the GST block entirely.
     */
    fun generateInvoice(
        context: Context,
        guest: GuestEntity,
        gstRatePercent: Double = DEFAULT_GST_PCT,
        businessName: String = DEFAULT_BUSINESS_NAME,
        businessTagline: String = DEFAULT_BUSINESS_TAGLINE
    ): File? {
        return try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val pageWidth = 595f
            val margin = 40f

            // Background
            canvas.drawRect(0f, 0f, pageWidth, 842f, Paint().apply { color = RICH_BLACK })
            canvas.drawRect(0f, 0f, pageWidth, 130f, Paint().apply { color = DARK_CHARCOAL })
            canvas.drawLine(0f, 0f, pageWidth, 0f, Paint().apply {
                color = GOLD; strokeWidth = 4f; style = Paint.Style.STROKE
            })

            // Hotel name + tagline
            canvas.drawText(
                businessName.uppercase(),
                margin, 55f,
                Paint().apply { textSize = 32f; isFakeBoldText = true; color = GOLD; isAntiAlias = true }
            )
            canvas.drawText(
                businessTagline.uppercase(),
                margin, 72f,
                Paint().apply { textSize = 13f; color = COOL_GRAY; isAntiAlias = true }
            )

            // Invoice meta on the right
            val invoiceNo = guest.invoiceNumber.ifEmpty { "INV-${guest.id}" }
            val invoiceTitlePaint = Paint().apply { textSize = 20f; isFakeBoldText = true; color = OFF_WHITE; isAntiAlias = true }
            canvas.drawText("TAX INVOICE", pageWidth - margin - 140f, 50f, invoiceTitlePaint)
            val smallPaint = Paint().apply { textSize = 11f; color = COOL_GRAY; isAntiAlias = true }
            canvas.drawText("Invoice: $invoiceNo", pageWidth - margin - 140f, 68f, smallPaint)
            canvas.drawText("Date: ${shortDateFormat.format(Date())}", pageWidth - margin - 140f, 84f, smallPaint)

            // Gold divider
            val goldLinePaint = Paint().apply { color = GOLD; strokeWidth = 1.5f }
            canvas.drawLine(margin, 130f, pageWidth - margin, 130f, goldLinePaint)

            var y = 155f
            val sectionPaint = Paint().apply { textSize = 13f; isFakeBoldText = true; color = GOLD; isAntiAlias = true }
            val bodyPaint = Paint().apply { textSize = 11f; color = OFF_WHITE; isAntiAlias = true }
            val labelPaint = Paint().apply { textSize = 11f; color = COOL_GRAY; isAntiAlias = true }

            fun section(title: String, underline: Float = 160f) {
                canvas.drawText(title, margin, y, sectionPaint)
                y += 6f
                canvas.drawLine(margin, y, margin + underline, y, goldLinePaint)
                y += 16f
            }
            fun row(label: String, value: String) {
                canvas.drawText(label, margin, y, labelPaint)
                canvas.drawText(value, margin + 130f, y, bodyPaint)
                y += 18f
            }
            fun divider() {
                y += 4f
                canvas.drawLine(margin, y, pageWidth - margin, y,
                    Paint().apply { color = LIGHT_CHARCOAL; strokeWidth = 0.5f })
                y += 14f
            }

            // ── Guest Information ──────────────────────────────────────────────
            section("GUEST INFORMATION", 160f)
            row("Full Name:", guest.fullName)
            row("Mobile:", guest.mobileNumber.ifBlank { "—" })
            if (guest.email.isNotBlank()) row("Email:", guest.email)
            row("Document:", "${guest.documentType.name}: ${guest.documentNumber.ifBlank { "—" }}")
            row("Nationality:", guest.nationality)
            if (guest.fullAddress.isNotBlank()) {
                canvas.drawText("Address:", margin, y, labelPaint)
                val chunks = guest.fullAddress.chunked(55)
                chunks.take(3).forEach { c ->
                    canvas.drawText(c, margin + 130f, y, bodyPaint)
                    y += 18f
                }
            }
            divider()

            // ── Stay Details ────────────────────────────────────────────────────
            section("STAY DETAILS", 120f)
            row("Room Number:", guest.roomNumber)
            row("Room Type:", guest.roomType)
            row("Check-in:", dateFormat.format(Date(guest.checkInDateTime)))
            row("Check-out:", if (guest.checkOutDateTime > 0) dateFormat.format(Date(guest.checkOutDateTime)) else "Active")
            row("Total Guests:", "${guest.totalGuests}")
            row("Booking Source:", guest.bookingSource.name)
            divider()

            // ── Payment summary with optional GST breakdown ────────────────────
            section("PAYMENT SUMMARY", 155f)
            val roomCost = guest.roomCost
            val advance = guest.advancePayment
            row("Room Cost:", currency(roomCost))
            row("Advance Paid:", currency(advance))
            row("Payment Method:", guest.paymentMethod.name)

            // GST block — only render if rate > 0
            if (gstRatePercent > 0.0) {
                val taxableBase = (guest.totalAmount).coerceAtLeast(roomCost)
                val totalGst = taxableBase * gstRatePercent / 100.0
                val cgst = totalGst / 2.0
                val sgst = totalGst - cgst
                val gstHalfPct = gstRatePercent / 2.0
                row("CGST @ ${"%.1f".format(gstHalfPct)}%:", currency(cgst))
                row("SGST @ ${"%.1f".format(gstHalfPct)}%:", currency(sgst))
            }

            val outstanding = guest.totalAmount - guest.advancePayment
            val outColor = if (outstanding > 0) LUXURY_RED else LUXURY_GREEN
            canvas.drawText("Outstanding:", margin, y, labelPaint)
            canvas.drawText(
                currency(outstanding),
                margin + 130f, y,
                Paint().apply { textSize = 11f; color = outColor; isAntiAlias = true }
            )
            y += 24f

            // Total amount bordered box
            val boxRect = RectF(margin, y - 4f, pageWidth - margin, y + 28f)
            canvas.drawRoundRect(boxRect, 8f, 8f, Paint().apply { color = Color.parseColor("#21232C") })
            canvas.drawRoundRect(boxRect, 8f, 8f, Paint().apply { color = GOLD; strokeWidth = 1.5f; style = Paint.Style.STROKE })
            canvas.drawText("TOTAL AMOUNT", margin + 10f, y + 18f,
                Paint().apply { textSize = 14f; isFakeBoldText = true; color = COOL_GRAY; isAntiAlias = true })
            canvas.drawText(
                currency(guest.totalAmount),
                pageWidth - margin - 140f, y + 18f,
                Paint().apply { textSize = 16f; isFakeBoldText = true; color = GOLD; isAntiAlias = true }
            )
            y += 42f

            // Payment status badge
            val statusColor = when (guest.paymentStatus) {
                com.example.luxuryhotelmanager.data.entity.PaymentStatus.PAID -> LUXURY_GREEN
                com.example.luxuryhotelmanager.data.entity.PaymentStatus.PENDING -> LUXURY_RED
                com.example.luxuryhotelmanager.data.entity.PaymentStatus.PARTIAL -> LUXURY_ORANGE
                com.example.luxuryhotelmanager.data.entity.PaymentStatus.REFUNDED -> LUXURY_BLUE
            }
            canvas.drawText(
                "Status: ${guest.paymentStatus.name}",
                margin, y,
                Paint().apply { textSize = 12f; isFakeBoldText = true; color = statusColor; isAntiAlias = true }
            )
            y += 24f

            // Footer
            canvas.drawLine(margin, 795f, pageWidth - margin, 795f, goldLinePaint)
            val footerPaint = Paint().apply {
                textSize = 11f; color = COOL_GRAY; isAntiAlias = true; textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Thank you for staying with $businessName!", pageWidth / 2f, 812f, footerPaint)
            canvas.drawText(
                "Generated ${dateFormat.format(Date())} · This is a computer-generated invoice.",
                pageWidth / 2f, 826f,
                Paint().apply {
                    textSize = 9f; color = LIGHT_CHARCOAL; isAntiAlias = true; textAlign = Paint.Align.CENTER
                }
            )

            document.finishPage(page)

            val invoiceDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "LuxinnInvoices"
            )
            invoiceDir.mkdirs()
            val targetFile = if (invoiceDir.canWrite())
                File(invoiceDir, "Invoice_${invoiceNo}.pdf")
            else
                File(context.getExternalFilesDir(null), "Invoice_${invoiceNo}.pdf")

            FileOutputStream(targetFile).use { document.writeTo(it) }
            document.close()
            targetFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun currency(amount: Double): String {
        return "Rs. ${"%,d".format(amount.toLong())}"
    }
}
