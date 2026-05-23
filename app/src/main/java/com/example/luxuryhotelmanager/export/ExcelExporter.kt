package com.example.luxuryhotelmanager.export

import android.content.Context
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

/**
 * Production-grade Excel exporter with append mode, 24 columns, styling, frozen header, and duplicate prevention.
 * Image path columns removed — photos are stored in a separate secure folder.
 */
object ExcelExporter {
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    private val fileDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private val HEADERS = listOf(
        "S.No", "Check-in Date", "Check-out Date", "Guest Name", "DOB", "Gender",
        "Mobile Number", "Full Address", "PIN Code", "Room Number", "Room Type", "Room Cost",
        "Guest Count", "Document Type", "Document Number", "Aadhaar Number",
        "Passport Number", "Payment Method", "Payment Status", "Advance Payment", "Outstanding",
        "Booking Source", "Staff Name", "Invoice Number", "Scan Timestamp"
    )

    /**
     * Get the master Excel file path (in app's external files, accessible via file manager).
     */
    fun getMasterFilePath(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "LuxuryHotel")
        dir.mkdirs()
        return File(dir, "GuestRecords.xlsx")
    }

    /**
     * Append a single guest to the master Excel file.
     * Creates the file with headers if it doesn't exist.
     * Prevents duplicates by checking serial number.
     */
    fun appendGuest(context: Context, guest: GuestEntity): Boolean {
        return try {
            val masterFile = getMasterFilePath(context)
            val workbook: XSSFWorkbook
            val sheet: Sheet

            if (masterFile.exists()) {
                workbook = XSSFWorkbook(FileInputStream(masterFile))
                sheet = workbook.getSheetAt(0)
                // Check for duplicate
                if (isDuplicate(sheet, guest.serialNumber)) {
                    workbook.close()
                    return true // Already exists, skip
                }
            } else {
                workbook = XSSFWorkbook()
                sheet = workbook.createSheet("Guest Records")
                createHeaderRow(workbook, sheet)
            }

            // Find next row
            val nextRow = sheet.lastRowNum + 1
            addGuestRow(sheet, nextRow, guest, workbook)

            // Atomic write: write to temp file, then rename
            val tempFile = File(masterFile.parentFile, "temp_${System.currentTimeMillis()}.xlsx")
            FileOutputStream(tempFile).use { workbook.write(it) }
            workbook.close()

            if (masterFile.exists()) masterFile.delete()
            tempFile.renameTo(masterFile)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Append multiple guests (batch sync for unsynced records).
     */
    fun appendGuests(context: Context, guests: List<GuestEntity>): Boolean {
        if (guests.isEmpty()) return true
        return try {
            val masterFile = getMasterFilePath(context)
            val workbook: XSSFWorkbook
            val sheet: Sheet

            if (masterFile.exists()) {
                workbook = XSSFWorkbook(FileInputStream(masterFile))
                sheet = workbook.getSheetAt(0)
            } else {
                workbook = XSSFWorkbook()
                sheet = workbook.createSheet("Guest Records")
                createHeaderRow(workbook, sheet)
            }

            // Get existing serial numbers for dedup
            val existingSerials = mutableSetOf<String>()
            for (i in 1..sheet.lastRowNum) {
                sheet.getRow(i)?.getCell(0)?.let {
                    existingSerials.add(it.toString())
                }
            }

            var nextRow = sheet.lastRowNum + 1
            for (guest in guests) {
                if (guest.serialNumber !in existingSerials) {
                    addGuestRow(sheet, nextRow, guest, workbook)
                    nextRow++
                }
            }

            val tempFile = File(masterFile.parentFile, "temp_${System.currentTimeMillis()}.xlsx")
            FileOutputStream(tempFile).use { workbook.write(it) }
            workbook.close()
            if (masterFile.exists()) masterFile.delete()
            tempFile.renameTo(masterFile)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Export guests filtered by date range.
     */
    fun exportByDateRange(context: Context, guests: List<GuestEntity>, startDate: Long, endDate: Long): File? {
        val filtered = guests.filter { it.checkInDateTime in startDate..endDate }
        return exportToNewFile(context, filtered, "Report_${fileDateFormat.format(Date(startDate))}_to_${fileDateFormat.format(Date(endDate))}")
    }

    /**
     * Export daily report.
     */
    fun exportDailyReport(context: Context, guests: List<GuestEntity>, date: Long): File? {
        val cal = Calendar.getInstance().apply { timeInMillis = date; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_MONTH, 1)
        val end = cal.timeInMillis
        val filtered = guests.filter { it.checkInDateTime in start until end }
        return exportToNewFile(context, filtered, "DailyReport_${fileDateFormat.format(Date(date))}")
    }

    /**
     * Export monthly report.
     */
    fun exportMonthlyReport(context: Context, guests: List<GuestEntity>, month: Int, year: Int): File? {
        val cal = Calendar.getInstance().apply { set(year, month, 1, 0, 0, 0) }
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val end = cal.timeInMillis
        val filtered = guests.filter { it.checkInDateTime in start until end }
        return exportToNewFile(context, filtered, "MonthlyReport_${year}_${month + 1}")
    }

    /**
     * Full export of all guests to a new file.
     */
    fun exportGuests(context: Context, guests: List<GuestEntity>): File? {
        return exportToNewFile(context, guests, "GuestRecords_${System.currentTimeMillis()}")
    }

    private fun exportToNewFile(context: Context, guests: List<GuestEntity>, name: String): File? {
        return try {
            val workbook = XSSFWorkbook()
            val sheet = workbook.createSheet("Guest Records")
            createHeaderRow(workbook, sheet)
            guests.forEachIndexed { index, guest -> addGuestRow(sheet, index + 1, guest, workbook) }
            // Summary row
            addSummaryRow(sheet, guests, workbook)
            val dir = File(context.getExternalFilesDir(null), "LuxuryHotel/Reports")
            dir.mkdirs()
            val file = File(dir, "$name.xlsx")
            FileOutputStream(file).use { workbook.write(it) }
            workbook.close()
            file
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    private fun createHeaderRow(workbook: XSSFWorkbook, sheet: Sheet) {
        // Freeze header row
        sheet.createFreezePane(0, 1)
        val headerStyle = workbook.createCellStyle().apply {
            fillForegroundColor = IndexedColors.GOLD.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            val font = workbook.createFont()
            font.bold = true
            font.fontHeightInPoints = 11
            font.color = IndexedColors.BLACK.index
            setFont(font)
            borderBottom = BorderStyle.THIN
            borderTop = BorderStyle.THIN
            borderLeft = BorderStyle.THIN
            borderRight = BorderStyle.THIN
            bottomBorderColor = IndexedColors.GREY_25_PERCENT.index
        }
        val row = sheet.createRow(0)
        HEADERS.forEachIndexed { i, h ->
            row.createCell(i).also { cell ->
                cell.setCellValue(h)
                cell.cellStyle = headerStyle
            }
        }
        // Column widths (1/256th of char width)
        val widths = listOf(2000, 5500, 5500, 7000, 3500, 3000, 4500, 10000, 3500, 3500, 4000, 4000,
            3000, 4500, 5000, 5000, 5000, 4500, 4500, 4500, 4000, 4000, 4500, 4500, 5500)
        widths.forEachIndexed { i, w -> sheet.setColumnWidth(i, w) }
    }

    private fun applyBorders(style: CellStyle, workbook: XSSFWorkbook) {
        style.borderBottom = BorderStyle.THIN
        style.borderTop = BorderStyle.THIN
        style.borderLeft = BorderStyle.THIN
        style.borderRight = BorderStyle.THIN
        style.bottomBorderColor = IndexedColors.GREY_25_PERCENT.index
    }

    private fun addGuestRow(sheet: Sheet, rowIndex: Int, guest: GuestEntity, workbook: XSSFWorkbook) {
        val row = sheet.createRow(rowIndex)
        // Alternating row background: even rows = light gray, odd rows = white
        val isEven = rowIndex % 2 == 0
        val bgColor = if (isEven) IndexedColors.GREY_25_PERCENT.index else IndexedColors.WHITE.index

        fun createStyledCell(colIdx: Int): Cell {
            val cell = row.createCell(colIdx)
            val style = workbook.createCellStyle()
            style.fillForegroundColor = bgColor
            style.fillPattern = FillPatternType.SOLID_FOREGROUND
            applyBorders(style, workbook)
            cell.cellStyle = style
            return cell
        }

        createStyledCell(0).setCellValue(guest.serialNumber)
        createStyledCell(1).setCellValue(dateFormat.format(Date(guest.checkInDateTime)))
        createStyledCell(2).setCellValue(if (guest.checkOutDateTime > 0) dateFormat.format(Date(guest.checkOutDateTime)) else "Active")
        createStyledCell(3).setCellValue(guest.fullName)
        createStyledCell(4).setCellValue(guest.dob)
        createStyledCell(5).setCellValue(guest.gender)
        createStyledCell(6).setCellValue(guest.mobileNumber)
        createStyledCell(7).setCellValue(guest.fullAddress)
        createStyledCell(8).setCellValue(guest.pinCode)
        createStyledCell(9).setCellValue(guest.roomNumber)
        createStyledCell(10).setCellValue(guest.roomType)
        createStyledCell(11).setCellValue(guest.roomCost)
        createStyledCell(12).setCellValue(guest.totalGuests.toDouble())
        createStyledCell(13).setCellValue(guest.documentType.name)
        createStyledCell(14).setCellValue(guest.documentNumber)
        createStyledCell(15).setCellValue(guest.aadhaarNumber)
        createStyledCell(16).setCellValue(guest.passportNumber)
        createStyledCell(17).setCellValue(guest.paymentMethod.name)   // NEW: Payment Method
        createStyledCell(18).setCellValue(guest.paymentStatus.name)
        createStyledCell(19).setCellValue(guest.advancePayment)
        val outstanding = guest.totalAmount - guest.advancePayment
        createStyledCell(20).setCellValue(if (outstanding < 0) 0.0 else outstanding)
        createStyledCell(21).setCellValue(guest.bookingSource.name)
        createStyledCell(22).setCellValue(guest.staffName)
        createStyledCell(23).setCellValue(guest.invoiceNumber)
        createStyledCell(24).setCellValue(if (guest.scanTimestamp > 0) dateFormat.format(Date(guest.scanTimestamp)) else "-")
    }

    private fun addSummaryRow(sheet: Sheet, guests: List<GuestEntity>, workbook: XSSFWorkbook) {
        if (guests.isEmpty()) return
        val summaryRowIdx = guests.size + 1  // +1 for header row
        val row = sheet.createRow(summaryRowIdx)
        val summaryStyle = workbook.createCellStyle().apply {
            fillForegroundColor = IndexedColors.LIGHT_YELLOW.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            val font = workbook.createFont()
            font.bold = true
            setFont(font)
            borderBottom = BorderStyle.THIN
            borderTop = BorderStyle.THIN
            borderLeft = BorderStyle.THIN
            borderRight = BorderStyle.THIN
        }

        fun createSummaryCell(colIdx: Int): Cell {
            val cell = row.createCell(colIdx)
            cell.cellStyle = summaryStyle
            return cell
        }

        createSummaryCell(0).setCellValue("TOTAL")
        createSummaryCell(3).setCellValue("${guests.size} Guests")
        val totalRevenue = guests.sumOf { it.totalAmount }
        val totalAdvance = guests.sumOf { it.advancePayment }
        val totalOutstanding = guests.sumOf { maxOf(0.0, it.totalAmount - it.advancePayment) }
        createSummaryCell(11).setCellValue(totalRevenue)
        createSummaryCell(19).setCellValue(totalAdvance)
        createSummaryCell(20).setCellValue(totalOutstanding)
        // Fill remaining cells with the style
        for (i in listOf(1,2,4,5,6,7,8,9,10,12,13,14,15,16,17,18,21,22,23,24)) {
            createSummaryCell(i).setCellValue("")
        }
    }

    private fun isDuplicate(sheet: Sheet, serialNumber: String): Boolean {
        for (i in 1..sheet.lastRowNum) {
            val cell = sheet.getRow(i)?.getCell(0) ?: continue
            if (cell.toString() == serialNumber) return true
        }
        return false
    }
}
