package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.repository.AccountingSnapshot
import com.example.ui.components.PartyPickerField
import com.example.ui.theme.MonoFontFamily
import com.example.util.AppStrings
import com.example.util.LocalAppStrings
import com.example.util.ReportGenerator
import com.example.util.ReportType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    snapshot: AccountingSnapshot,
    currencySymbol: String,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedReport by remember { mutableStateOf(ReportType.PURCHASE_BILL_REGISTER) }
    var selectedPartyId by remember { mutableStateOf<Long?>(null) }

    val reportTable = remember(selectedReport, snapshot, selectedPartyId, currencySymbol) {
        ReportGenerator.buildReport(
            type = selectedReport,
            snapshot = snapshot,
            selectedPartyId = selectedPartyId,
            currencySymbol = currencySymbol
        )
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ReportGenerator.writePdfToOutputStream(reportTable, out)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onMessage(if (ok) "${strings.exportSuccess} (PDF)" else "PDF export failed.")
            }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ReportGenerator.writeXlsxToOutputStream(reportTable, out)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onMessage(if (ok) "${strings.exportSuccess} (Excel .xlsx)" else "Excel export failed.")
            }
        }
    }

    fun sharePdfQuick() {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                try {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val f = File(dir, "${selectedReport.name.lowercase()}_${System.currentTimeMillis()}.pdf")
                    FileOutputStream(f).use { out ->
                        ReportGenerator.writePdfToOutputStream(reportTable, out)
                    }
                    f
                } catch (_: Exception) {
                    null
                }
            }
            if (file != null) {
                val shareUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, strings.shareExport))
            } else {
                onMessage("Could not prepare PDF for sharing.")
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(strings.reportsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { sharePdfQuick() }) {
                        Icon(Icons.Default.Share, contentDescription = strings.shareExport)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 10 Report Type Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedReport == type,
                        onClick = { selectedReport = type },
                        label = { Text(reportLabel(type, strings)) },
                        modifier = Modifier.testTag("report_chip_${type.name}")
                    )
                }
            }

            // Party Filter + Export Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PartyPickerField(
                    label = strings.partyName,
                    parties = snapshot.parties,
                    selectedPartyId = selectedPartyId,
                    onPartySelected = { selectedPartyId = it.id },
                    allowAllOption = true,
                    onAllSelected = { selectedPartyId = null }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val fileName = "${selectedReport.name.lowercase()}_${System.currentTimeMillis()}.pdf"
                            pdfExportLauncher.launch(fileName)
                        },
                        modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportPdf, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val fileName = "${selectedReport.name.lowercase()}_${System.currentTimeMillis()}.xlsx"
                            excelExportLauncher.launch(fileName)
                        },
                        modifier = Modifier.weight(1f).testTag("export_excel_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportExcel, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Summary KPI Strip for Active Report
            if (reportTable.summaryPairs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    reportTable.summaryPairs.forEach { (label, value) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = value,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable Report Data Preview Table
            val tableScroll = rememberScrollState()
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .horizontalScroll(tableScroll)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        reportTable.headers.forEach { header ->
                            Text(
                                text = header,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(108.dp)
                            )
                        }
                    }
                    HorizontalDivider()

                    if (reportTable.rows.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No records found for this report.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            itemsIndexed(reportTable.rows) { idx, row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .horizontalScroll(tableScroll)
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    row.forEach { cell ->
                                        Text(
                                            text = cell,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(108.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun reportLabel(type: ReportType, strings: AppStrings): String = when (type) {
    ReportType.PURCHASE_BILL_REGISTER -> strings.reportPurchaseRegister
    ReportType.PARTY_LEDGER -> strings.reportPartyLedger
    ReportType.PENDING_BILL_REPORT -> strings.reportPendingBills
    ReportType.PAYMENT_REPORT -> strings.reportPayments
    ReportType.DISCOUNT_REPORT -> strings.reportDiscounts
    ReportType.ADJUSTMENT_REPORT -> strings.reportAdjustments
    ReportType.CASH_PAYMENT_REPORT -> strings.reportCashPayments
    ReportType.UPI_PAYMENT_REPORT -> strings.reportUpiPayments
    ReportType.BANK_PAYMENT_REPORT -> strings.reportBankPayments
    ReportType.PARTY_OUTSTANDING_REPORT -> strings.reportPartyOutstanding
}
