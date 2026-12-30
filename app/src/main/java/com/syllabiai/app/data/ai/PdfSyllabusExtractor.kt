package com.syllabiai.app.data.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedDocument(
    val displayName: String,
    val textContent: String
)

@Singleton
class PdfSyllabusExtractor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun extractFromUri(uri: Uri): Result<ExtractedDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(uri) ?: "syllabus.pdf"
            val mimeType = context.contentResolver.getType(uri).orEmpty()

            val text = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                if (mimeType.contains("text") || fileName.endsWith(".txt", ignoreCase = true)) {
                    inputStream.bufferedReader().readText()
                } else {
                    PDDocument.load(inputStream).use { document ->
                        val stripper = PDFTextStripper()
                        stripper.getText(document)
                    }
                }
            } ?: error("Unable to open selected syllabus file.")

            val cleaned = text
                .replace("\r\n", "\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()

            require(cleaned.isNotBlank()) {
                "No readable text was found in $fileName. Try pasting the syllabus text directly."
            }

            ExtractedDocument(
                displayName = fileName,
                textContent = cleaned
            )
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }
}
