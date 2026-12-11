package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.PartyEntity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OcrBillResult(
    val detectedPartyName: String = "",
    val matchedPartyId: Long? = null,
    val billNumber: String = "",
    val billDateMillis: Long? = null,
    val billAmountPaise: Long = 0L,
    val gstAmountPaise: Long = 0L,
    val gstNumber: String = "",
    val rawText: String = "",
    val imagePath: String? = null
)

object BillOcrProcessor {

    suspend fun extractBillFromImageFile(
        context: Context,
        imageFile: File,
        existingParties: List<PartyEntity>
    ): Result<OcrBillResult> {
        return try {
            val image = InputImage.fromFilePath(context, Uri.fromFile(imageFile))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val rawText = suspendCancellableCoroutine<String> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        recognizer.close()
                        if (cont.isActive) cont.resume(visionText.text)
                    }
                    .addOnFailureListener { e ->
                        recognizer.close()
                        if (cont.isActive) cont.resumeWithException(e)
                    }
            }
            Result.success(parseBillText(rawText, existingParties, imageFile.absolutePath))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseBillText(
        rawText: String,
        existingParties: List<PartyEntity>,
        imagePath: String?
    ): OcrBillResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // 1. Extract GSTIN (15-char Indian GST format)
        val gstinRegex = Regex("\\b[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]\\b")
        val gstNumber = gstinRegex.find(rawText.uppercase(Locale.ENGLISH))?.value ?: ""

        // 2. Match existing party by GSTIN or name
        var matchedParty: PartyEntity? = null
        if (gstNumber.isNotEmpty()) {
            matchedParty = existingParties.firstOrNull {
                it.gstNumber.equals(gstNumber, ignoreCase = true)
            }
        }
        if (matchedParty == null) {
            val lowerRaw = rawText.lowercase(Locale.ENGLISH)
            matchedParty = existingParties
                .filter { it.name.length >= 3 }
                .firstOrNull { lowerRaw.contains(it.name.lowercase(Locale.ENGLISH)) }
        }

        // Heuristic supplier name from top lines if not matched
        val detectedPartyName = matchedParty?.name ?: lines.firstOrNull { line ->
            val u = line.uppercase(Locale.ENGLISH)
            line.length in 3..48 &&
                !u.contains("TAX INVOICE") &&
                !u.contains("INVOICE") &&
                !u.contains("GSTIN") &&
                !u.contains("ORIGINAL") &&
                !u.contains("CASH MEMO") &&
                !u.contains("BILL OF SUPPLY") &&
                line.any { it.isLetter() }
        }.orEmpty()

        // 3. Extract Bill / Invoice Number
        val billNoPatterns = listOf(
            Regex("(?i)(?:invoice|inv|bill|voucher|memo)\\s*(?:no|num|number|#)?\\s*[:\\-.]?\\s*([A-Z0-9/\\-]{2,24})"),
            Regex("(?i)(?:no\\.|bill#)\\s*[:\\-]?\\s*([A-Z0-9/\\-]{2,20})")
        )
        var billNumber = ""
        for (line in lines) {
            for (regex in billNoPatterns) {
                val match = regex.find(line)
                if (match != null) {
                    val candidate = match.groupValues[1].trim()
                    if (candidate.any { it.isDigit() }) {
                        billNumber = candidate
                        break
                    }
                }
            }
            if (billNumber.isNotEmpty()) break
        }

        // 4. Extract Date
        val dateRegex = Regex("\\b(\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{2,4}|\\d{4}[/\\-]\\d{1,2}[/\\-]\\d{1,2}|\\d{1,2}\\s+[A-Za-z]{3}\\s+\\d{4})\\b")
        var billDateMillis: Long? = null
        for (line in lines) {
            val match = dateRegex.find(line)
            if (match != null) {
                val parsed = MoneyUtils.parseDate(match.groupValues[1])
                if (parsed != null) {
                    billDateMillis = parsed
                    break
                }
            }
        }

        // 5. Extract Grand Total / Net Bill Amount & GST Amount
        val amountRegex = Regex("(?:₹|Rs\\.?|INR)?\\s*(\\d{1,3}(?:,\\d{2,3})*(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?)")
        var billAmountPaise = 0L
        var gstAmountPaise = 0L
        var cgstPaise = 0L
        var sgstPaise = 0L
        var igstPaise = 0L

        for (line in lines) {
            val lower = line.lowercase(Locale.ENGLISH)
            val amountsOnLine = amountRegex.findAll(line)
                .mapNotNull { m ->
                    val raw = m.groupValues[1]
                    val paise = MoneyUtils.parseToPaise(raw)
                    if (paise > 0L && raw.length <= 14) paise else null
                }
                .toList()
            val lastAmount = amountsOnLine.lastOrNull() ?: continue

            when {
                lower.contains("grand total") || lower.contains("net payable") ||
                    lower.contains("net amount") || lower.contains("bill amount") ||
                    lower.contains("total amount") || lower.contains("invoice total") -> {
                    if (lastAmount > billAmountPaise) billAmountPaise = lastAmount
                }
                lower.contains("cgst") -> {
                    cgstPaise = maxOf(cgstPaise, lastAmount)
                }
                lower.contains("sgst") -> {
                    sgstPaise = maxOf(sgstPaise, lastAmount)
                }
                lower.contains("igst") -> {
                    igstPaise = maxOf(igstPaise, lastAmount)
                }
                lower.contains("total gst") || lower.contains("gst amount") || lower.contains("total tax") -> {
                    gstAmountPaise = maxOf(gstAmountPaise, lastAmount)
                }
            }
        }

        if (gstAmountPaise == 0L) {
            gstAmountPaise = cgstPaise + sgstPaise + igstPaise
        }

        // Fallback: look for "Total" line or largest plausible decimal amount
        if (billAmountPaise == 0L) {
            for (line in lines) {
                val lower = line.lowercase(Locale.ENGLISH)
                if (lower.contains("total") && !lower.contains("sub")) {
                    val amt = amountRegex.findAll(line)
                        .map { MoneyUtils.parseToPaise(it.groupValues[1]) }
                        .maxOrNull() ?: 0L
                    if (amt > billAmountPaise) billAmountPaise = amt
                }
            }
        }

        return OcrBillResult(
            detectedPartyName = detectedPartyName,
            matchedPartyId = matchedParty?.id,
            billNumber = billNumber,
            billDateMillis = billDateMillis,
            billAmountPaise = billAmountPaise,
            gstAmountPaise = gstAmountPaise,
            gstNumber = gstNumber,
            rawText = rawText,
            imagePath = imagePath
        )
    }
}
