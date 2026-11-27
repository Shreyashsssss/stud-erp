package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AcademicRecord
import com.example.model.RecordType
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationStatus
import com.example.ui.components.CampusHeaderGradient
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.VerificationStatusBadge
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SkyInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsVaultScreen(
    profile: UserProfile,
    activeRole: UserRole,
    recordsState: UiState<List<AcademicRecord>>,
    isBusy: Boolean,
    onAddRecord: (RecordType, String, String, String, String, String, String, Long, String?, () -> Unit) -> Unit,
    onReviewRecord: (String, Boolean) -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<RecordType?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

    val allRecords = (recordsState as? UiState.Success)?.data.orEmpty()
    val filteredRecords = remember(allRecords, selectedFilter) {
        if (selectedFilter == null) allRecords
        else allRecords.filter { it.parsedType == selectedFilter }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Deep Navy Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CampusHeaderGradient())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Column {
                    Text(
                        text = when (activeRole) {
                            UserRole.STUDENT -> "Academic Records Vault"
                            UserRole.MENTOR -> "Mentee Document Verification"
                            UserRole.HOD -> "${profile.parsedDepartment.code} Records Audit"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = "Certificates, semester mark sheets & official transcripts",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            // Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All (${allRecords.size})") },
                        modifier = Modifier.testTag("records_filter_all")
                    )
                }
                items(RecordType.entries) { type ->
                    FilterChip(
                        selected = selectedFilter == type,
                        onClick = { selectedFilter = if (selectedFilter == type) null else type },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("records_filter_${type.name.lowercase()}")
                    )
                }
            }

            when (recordsState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is UiState.Error -> Box(modifier = Modifier.padding(18.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Description,
                        title = "Unable to load vault",
                        message = recordsState.message
                    )
                }

                is UiState.Success -> {
                    if (filteredRecords.isEmpty()) {
                        Box(modifier = Modifier.padding(18.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.WorkspacePremium,
                                title = "No academic records yet",
                                message = if (activeRole == UserRole.STUDENT) {
                                    "Tap the + button to upload your semester mark sheets, course certificates, or transcripts."
                                } else {
                                    "No student documents have been submitted under your scope yet."
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredRecords, key = { it.id }) { record ->
                                AcademicRecordCard(
                                    record = record,
                                    activeRole = activeRole,
                                    isBusy = isBusy,
                                    onVerify = { onReviewRecord(record.id, true) },
                                    onReject = { onReviewRecord(record.id, false) },
                                    onDelete = { onDeleteRecord(record.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeRole == UserRole.STUDENT) {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = NavyPrimary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_record_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add academic record")
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState
        ) {
            AddRecordSheetContent(
                isBusy = isBusy,
                onSubmit = { type, title, issuer, sem, grade, file, mime, sizeKb, uri ->
                    onAddRecord(type, title, issuer, sem, grade, file, mime, sizeKb, uri) {
                        showAddSheet = false
                    }
                },
                onCancel = { showAddSheet = false }
            )
        }
    }
}

@Composable
private fun AcademicRecordCard(
    record: AcademicRecord,
    activeRole: UserRole,
    isBusy: Boolean,
    onVerify: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    val (accentColor, typeIcon) = recordVisuals(record.parsedType)
    val canVerify = (activeRole == UserRole.MENTOR || activeRole == UserRole.HOD) &&
        record.parsedStatus == VerificationStatus.PENDING
    val canDelete = activeRole == UserRole.STUDENT && record.parsedStatus == VerificationStatus.PENDING

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("record_card_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Left vertical accent stripe (Screenshot 2 inspired!)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = record.parsedType.label,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = record.parsedType.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accentColor
                        )
                    }
                    VerificationStatusBadge(status = record.parsedStatus)
                }

                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = buildString {
                        if (activeRole != UserRole.STUDENT) append("${record.studentName} • ")
                        append(record.issuer)
                        append(" • ")
                        append(record.semesterOrYear)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (record.gradeOrScore.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = record.gradeOrScore,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "${record.fileName} (${record.fileSizeKb} KB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, enabled = !isBusy) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete record",
                                tint = CoralError
                            )
                        }
                    }
                }

                if (record.verifiedByName.isNotBlank()) {
                    Text(
                        text = "${record.parsedStatus.label} by ${record.verifiedByName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (record.parsedStatus == VerificationStatus.VERIFIED) EmeraldSuccess else CoralError
                    )
                }

                if (canVerify) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onReject,
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject")
                        }
                        Button(
                            onClick = onVerify,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Verify")
                        }
                    }
                }
            }
        }
    }
}

private fun recordVisuals(type: RecordType): Pair<Color, ImageVector> = when (type) {
    RecordType.MARKSHEET -> RoyalIndigo to Icons.Filled.School
    RecordType.CERTIFICATE -> AmberAccent to Icons.Filled.WorkspacePremium
    RecordType.TRANSCRIPT -> SkyInfo to Icons.Filled.Description
    RecordType.ID_CARD -> EmeraldSuccess to Icons.Filled.Badge
}

@Composable
private fun AddRecordSheetContent(
    isBusy: Boolean,
    onSubmit: (RecordType, String, String, String, String, String, String, Long, String?) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var recordType by remember { mutableStateOf(RecordType.MARKSHEET) }
    var title by remember { mutableStateOf("") }
    var issuer by remember { mutableStateOf("University Examination Cell") }
    var semesterOrYear by remember { mutableStateOf("Sem 5 (2026)") }
    var gradeOrScore by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var fileMime by remember { mutableStateOf("application/pdf") }
    var fileSizeKb by remember { mutableLongStateOf(0L) }
    var fileUriString by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun inspectUri(uri: Uri) {
        fileUriString = uri.toString()
        fileMime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        var name = "document_record"
        var sizeKb = 120L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeKb = (cursor.getLong(sizeIdx) / 1024L).coerceAtLeast(1L)
                }
            }
        }
        fileName = name
        fileSizeKb = sizeKb
        errorMsg = null
    }

    // Zero-permission Photo Picker & SAF Document Picker (Google Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) inspectUri(uri) }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) inspectUri(uri) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Upload Academic Record", style = MaterialTheme.typography.headlineSmall)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RecordType.entries) { t ->
                FilterChip(
                    selected = recordType == t,
                    onClick = { recordType = t },
                    label = { Text(t.label) }
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text("Document Title") },
            placeholder = { Text("e.g., Semester 5 Mark Sheet / AWS Cloud Certificate") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("record_title_input")
        )
        OutlinedTextField(
            value = issuer,
            onValueChange = { issuer = it },
            label = { Text("Issuing Authority") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = semesterOrYear,
                onValueChange = { semesterOrYear = it },
                label = { Text("Semester / Year") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = gradeOrScore,
                onValueChange = { gradeOrScore = it },
                label = { Text("SGPA / Grade") },
                placeholder = { Text("9.1 SGPA") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Zero-permission File / Image Picker Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { documentPicker.launch(arrayOf("application/pdf", "image/*")) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick PDF", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick Photo", maxLines = 1)
            }
        }

        OutlinedTextField(
            value = fileName,
            onValueChange = { fileName = it; errorMsg = null },
            label = { Text("File Name (auto-filled when picked)") },
            placeholder = { Text("sem5_marksheet.pdf") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("record_filename_input")
        )

        if (!errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    when {
                        title.trim().length < 2 -> errorMsg = "Enter a document title."
                        issuer.trim().length < 2 -> errorMsg = "Enter the issuing organization."
                        fileName.trim().isEmpty() -> errorMsg = "Pick a file or enter a filename."
                        else -> onSubmit(
                            recordType,
                            title.trim(),
                            issuer.trim(),
                            semesterOrYear.trim().ifBlank { "2026" },
                            gradeOrScore.trim(),
                            fileName.trim(),
                            fileMime,
                            fileSizeKb,
                            fileUriString
                        )
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp)
                    .testTag("submit_record_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Save to Vault")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
