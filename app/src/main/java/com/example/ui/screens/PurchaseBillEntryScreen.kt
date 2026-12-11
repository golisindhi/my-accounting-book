package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.local.AuditLogEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentMode
import com.example.data.local.PurchaseBillEntity
import com.example.ui.components.AuditHistoryBottomSheet
import com.example.ui.components.DatePickerField
import com.example.ui.components.PartyPickerField
import com.example.ui.components.paymentModeDisplayName
import com.example.util.ImageStorageManager
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils
import com.example.util.OcrBillResult
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseBillEntryScreen(
    existingBill: PurchaseBillEntity?,
    initialPartyId: Long?,
    startInScanMode: Boolean,
    parties: List<PartyEntity>,
    billAuditLogs: List<AuditLogEntity>,
    onBack: () -> Unit,
    onRunOcr: suspend (File) -> Result<OcrBillResult>,
    onQuickAddParty: (PartyEntity, (Long) -> Unit) -> Unit,
    onSaveBill: (bill: PurchaseBillEntity, initialPaidPaise: Long, initialPaymentMode: String) -> Unit,
    onDeleteBill: (PurchaseBillEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPartyId by remember(existingBill, initialPartyId) {
        mutableStateOf(existingBill?.partyId ?: initialPartyId)
    }
    var billNumber by remember(existingBill) { mutableStateOf(existingBill?.billNumber ?: "") }
    var billDateMillis by remember(existingBill) { mutableLongStateOf(existingBill?.billDate ?: System.currentTimeMillis()) }
    var billAmountStr by remember(existingBill) {
        mutableStateOf(existingBill?.let { MoneyUtils.paiseToEditableString(it.billAmountPaise) } ?: "")
    }
    var gstAmountStr by remember(existingBill) {
        mutableStateOf(existingBill?.let { MoneyUtils.paiseToEditableString(it.gstAmountPaise) } ?: "")
    }
    var gstNumber by remember(existingBill) { mutableStateOf(existingBill?.gstNumber ?: "") }
    var initialPaidStr by remember { mutableStateOf("") }
    var initialPaymentMode by remember { mutableStateOf(PaymentMode.CASH) }
    var notes by remember(existingBill) { mutableStateOf(existingBill?.notes ?: "") }
    var billImagePath by remember(existingBill) { mutableStateOf(existingBill?.billImagePath) }
    var isScanned by remember(existingBill, startInScanMode) { mutableStateOf(existingBill?.isScanned ?: startInScanMode) }

    var isProcessingOcr by remember { mutableStateOf(false) }
    var ocrRawText by remember { mutableStateOf("") }
    var detectedPartyName by remember { mutableStateOf("") }
    var showRawOcr by remember { mutableStateOf(false) }
    var showCameraOverlay by remember { mutableStateOf(false) }
    var showQuickPartyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAuditSheet by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun processCapturedImage(file: File, runOcr: Boolean) {
        billImagePath = file.absolutePath
        if (!runOcr) return
        scope.launch {
            isProcessingOcr = true
            isScanned = true
            val res = onRunOcr(file)
            isProcessingOcr = false
            res.onSuccess { ocr ->
                ocrRawText = ocr.rawText
                detectedPartyName = ocr.detectedPartyName
                if (ocr.matchedPartyId != null) selectedPartyId = ocr.matchedPartyId
                if (ocr.billNumber.isNotBlank()) billNumber = ocr.billNumber
                if (ocr.billDateMillis != null) billDateMillis = ocr.billDateMillis
                if (ocr.billAmountPaise > 0L) billAmountStr = MoneyUtils.paiseToEditableString(ocr.billAmountPaise)
                if (ocr.gstAmountPaise > 0L) gstAmountStr = MoneyUtils.paiseToEditableString(ocr.gstAmountPaise)
                if (ocr.gstNumber.isNotBlank()) gstNumber = ocr.gstNumber
            }.onFailure {
                errorMessage = "OCR could not read text automatically. You can fill in fields manually."
            }
        }
    }

    var pendingPhotoPickerRunOcr by remember { mutableStateOf(startInScanMode) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = ImageStorageManager.copyUriToInternalStorage(context, uri, isBill = true)
            if (savedPath != null) {
                processCapturedImage(File(savedPath), runOcr = pendingPhotoPickerRunOcr)
            }
        }
    }

    // Runtime CAMERA permission launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showCameraOverlay = true
        } else {
            errorMessage = "Camera permission denied. You can upload a bill image from Gallery instead."
        }
    }

    fun requestCameraScan() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            showCameraOverlay = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (showCameraOverlay) {
        CameraXBillCaptureOverlay(
            onCaptured = { file ->
                showCameraOverlay = false
                processCapturedImage(file, runOcr = true)
            },
            onCancel = { showCameraOverlay = false }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            existingBill != null -> strings.editPurchaseBill
                            startInScanMode -> strings.scanPurchaseBill
                            else -> strings.manualPurchaseBill
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (existingBill != null) {
                        IconButton(onClick = { showAuditSheet = true }) {
                            Icon(Icons.Default.History, contentDescription = strings.auditHistory)
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = strings.delete)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // OCR Bill Scanner / Photo Attachment Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.scanPurchaseBill,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.ocrPreviewTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { requestCameraScan() },
                            modifier = Modifier.weight(1f).testTag("bill_capture_camera_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.captureCamera, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                pendingPhotoPickerRunOcr = true
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("bill_upload_gallery_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.uploadGallery, maxLines = 1)
                        }
                    }

                    if (isProcessingOcr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(strings.extractingOcr, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (!billImagePath.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            AsyncImage(
                                model = File(billImagePath!!),
                                contentDescription = strings.billPhotoOptional,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { billImagePath = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Default.Close, contentDescription = strings.removePhoto, tint = Color.White)
                            }
                        }
                    }

                    if (ocrRawText.isNotBlank()) {
                        TextButton(onClick = { showRawOcr = !showRawOcr }) {
                            Text(if (showRawOcr) "Hide ${strings.ocrRawText}" else "View ${strings.ocrRawText}")
                        }
                        AnimatedVisibility(visible = showRawOcr) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = ocrRawText,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp).fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (detectedPartyName.isNotBlank() && selectedPartyId == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Detected party: $detectedPartyName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showQuickPartyDialog = true }) {
                                Text("+ ${strings.addParty}")
                            }
                        }
                    }
                }
            }

            // Party Selector + Quick Add Party button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PartyPickerField(
                    label = "${strings.partyName} *",
                    parties = parties,
                    selectedPartyId = selectedPartyId,
                    onPartySelected = { party ->
                        selectedPartyId = party.id
                        if (gstNumber.isBlank() && party.gstNumber.isNotBlank()) {
                            gstNumber = party.gstNumber
                        }
                        errorMessage = null
                    },
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    IconButton(
                        onClick = { showQuickPartyDialog = true },
                        modifier = Modifier.size(52.dp).testTag("bill_quick_add_party")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = strings.addParty, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            OutlinedTextField(
                value = billNumber,
                onValueChange = {
                    billNumber = it
                    errorMessage = null
                },
                label = { Text("${strings.billNumber} *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("bill_number_input"),
                shape = RoundedCornerShape(12.dp)
            )

            DatePickerField(
                label = "${strings.billDate} *",
                dateMillis = billDateMillis,
                onDateSelected = { billDateMillis = it }
            )

            OutlinedTextField(
                value = billAmountStr,
                onValueChange = {
                    billAmountStr = it
                    errorMessage = null
                },
                label = { Text("${strings.billAmount} *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("bill_amount_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = gstAmountStr,
                    onValueChange = { gstAmountStr = it },
                    label = { Text(strings.gstAmountOptional) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = gstNumber,
                    onValueChange = { gstNumber = it.uppercase() },
                    label = { Text("GSTIN") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Optional immediate paid amount when creating a new bill
            if (existingBill == null) {
                OutlinedTextField(
                    value = initialPaidStr,
                    onValueChange = { initialPaidStr = it },
                    label = { Text(strings.paidAmountOptional) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bill_initial_paid_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                if (MoneyUtils.parseToPaise(initialPaidStr) > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK_TRANSFER).forEach { mode ->
                            FilterChip(
                                selected = initialPaymentMode == mode,
                                onClick = { initialPaymentMode = mode },
                                label = { Text(paymentModeDisplayName(mode, strings)) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(strings.notes) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    val pId = selectedPartyId
                    val billAmtPaise = MoneyUtils.parseToPaise(billAmountStr)
                    val gstAmtPaise = MoneyUtils.parseToPaise(gstAmountStr)
                    val initPaidPaise = if (existingBill == null) MoneyUtils.parseToPaise(initialPaidStr) else 0L

                    if (pId == null || pId <= 0L) {
                        errorMessage = "Please select a party."
                        return@Button
                    }
                    if (billNumber.isBlank()) {
                        errorMessage = "Please enter bill number."
                        return@Button
                    }
                    if (billAmtPaise <= 0L) {
                        errorMessage = "Please enter a valid bill amount."
                        return@Button
                    }
                    if (initPaidPaise > billAmtPaise) {
                        errorMessage = "Paid amount cannot exceed bill amount."
                        return@Button
                    }

                    val entity = (existingBill ?: PurchaseBillEntity(
                        partyId = pId,
                        billNumber = billNumber.trim(),
                        billDate = billDateMillis,
                        billAmountPaise = billAmtPaise
                    )).copy(
                        partyId = pId,
                        billNumber = billNumber.trim(),
                        billDate = billDateMillis,
                        billAmountPaise = billAmtPaise,
                        gstAmountPaise = gstAmtPaise,
                        gstNumber = gstNumber.trim(),
                        notes = notes.trim(),
                        billImagePath = billImagePath,
                        isScanned = isScanned
                    )
                    onSaveBill(entity, initPaidPaise, initialPaymentMode)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_bill_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(strings.saveBill, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showQuickPartyDialog) {
        PartyFormDialog(
            initialParty = if (detectedPartyName.isNotBlank()) {
                PartyEntity(name = detectedPartyName, gstNumber = gstNumber)
            } else null,
            onDismiss = { showQuickPartyDialog = false },
            onSave = { newParty ->
                showQuickPartyDialog = false
                onQuickAddParty(newParty) { createdId ->
                    selectedPartyId = createdId
                }
            }
        )
    }

    if (showDeleteConfirm && existingBill != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.delete) },
            text = { Text("Delete Purchase Bill #${existingBill.billNumber}? Linked bill allocations will be removed.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeleteBill(existingBill)
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showAuditSheet && existingBill != null) {
        AuditHistoryBottomSheet(
            title = "Bill #${existingBill.billNumber} — ${strings.auditHistory}",
            logs = billAuditLogs,
            onDismiss = { showAuditSheet = false }
        )
    }
}

@Composable
private fun CameraXBillCaptureOverlay(
    onCaptured: (File) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    var isCapturing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
                // ignore cleanup errors
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture
                        )
                    } catch (_: Exception) {
                        // Camera unavailable
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 44.dp, start = 16.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close camera", tint = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Align Purchase Bill clearly & tap Capture",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                onClick = {
                    if (isCapturing) return@Surface
                    isCapturing = true
                    val outputFile = ImageStorageManager.createBillPhotoFile(context)
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                    imageCapture.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                isCapturing = false
                                onCaptured(outputFile)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                isCapturing = false
                                onCancel()
                            }
                        }
                    )
                },
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(72.dp).testTag("camerax_shutter_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCapturing) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Capture",
                            tint = Color(0xFF0F4C81),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
}
