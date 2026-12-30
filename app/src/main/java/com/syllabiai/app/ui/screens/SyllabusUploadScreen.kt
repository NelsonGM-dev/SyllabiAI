package com.syllabiai.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.syllabiai.app.ui.viewmodel.SyllabusUploadUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyllabusUploadScreen(
    uiState: SyllabusUploadUiState,
    onBack: () -> Unit,
    onFilePicked: (android.net.Uri) -> Unit,
    onRawTextChanged: (String) -> Unit,
    onAnalyze: () -> Unit,
    onPreviewTitleChanged: (String) -> Unit,
    onConfirmCreate: () -> Unit
) {
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onFilePicked(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upload Course Syllabus", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedButton(
                onClick = {
                    filePickerLauncher.launch(arrayOf("application/pdf", "text/plain"))
                },
                enabled = !uiState.isExtracting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    if (uiState.isExtracting) "Reading PDF / Text..."
                    else "Pick Syllabus File (PDF or TXT)"
                )
            }

            Text(
                text = "Source: ${uiState.sourceName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = uiState.rawText,
                onValueChange = onRawTextChanged,
                label = { Text("Or paste syllabus text here") },
                placeholder = { Text("Paste weekly schedule, topics, readings, and exam dates...") },
                minLines = 6,
                maxLines = 12,
                modifier = Modifier.fillMaxWidth()
            )

            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = onAnalyze,
                enabled = !uiState.isAnalyzing && uiState.rawText.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isAnalyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("AI Supervisor is structuring your course...")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Analyze Syllabus & Preview Classroom")
                }
            }

            uiState.parsedPreview?.let { preview ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                "Course Preview Ready",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedTextField(
                            value = preview.courseTitle,
                            onValueChange = onPreviewTitleChanged,
                            label = { Text("Course Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "${preview.courseCode} • ${preview.modules.size} module(s) • ${preview.assignments.size} assignment(s)",
                            style = MaterialTheme.typography.labelLarge
                        )

                        preview.modules.take(4).forEach { module ->
                            Text(
                                text = "• Week ${module.weekNumber}: ${module.title}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (preview.modules.size > 4) {
                            Text(
                                text = "+ ${preview.modules.size - 4} more module(s)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onConfirmCreate,
                            enabled = !uiState.isSaving,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (uiState.isSaving) "Saving Classroom..." else "Create AI Classroom")
                        }
                    }
                }
            }
        }
    }
}
