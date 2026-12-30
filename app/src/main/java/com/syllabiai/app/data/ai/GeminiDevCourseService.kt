package com.syllabiai.app.data.ai

import com.syllabiai.app.data.local.UserPreferencesDataStore
import com.syllabiai.app.domain.model.ChatMessage
import com.syllabiai.app.domain.model.ChatRole
import com.syllabiai.app.domain.model.Course
import com.syllabiai.app.domain.model.CourseModule
import com.syllabiai.app.domain.model.ParsedAssignment
import com.syllabiai.app.domain.model.ParsedModule
import com.syllabiai.app.domain.model.ParsedSyllabus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rapid-prototyping dev client calling the Gemini Interactions API (`v1/interactions`)
 * with `gemini-helium`, plus a deterministic local syllabus parser fallback when offline
 * or when no Gemini API key has been configured yet.
 */
@Singleton
class GeminiDevCourseService @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val prefsDataStore: UserPreferencesDataStore
) : AiCourseService {

    override suspend fun parseSyllabus(
        rawSyllabusText: String,
        sourceName: String
    ): Result<ParsedSyllabus> = withContext(Dispatchers.IO) {
        val apiKey = prefsDataStore.prefsFlow.first().geminiApiKey
        if (apiKey.isBlank()) {
            return@withContext Result.success(
                LocalSyllabusFallbackParser.parse(rawSyllabusText, sourceName)
            )
        }

        val prompt = buildString {
            appendLine("Parse the following course syllabus into a structured Google Classroom-style course plan.")
            appendLine("Extract accurate course title, course code, term, concise course summary, a warm encouraging welcome announcement from the AI course supervisor, weekly modules with learning objectives and starter study guide markdown, and all graded assignments/exams with due date labels and grade weights.")
            appendLine()
            appendLine("SYLLABUS ($sourceName):")
            appendLine(rawSyllabusText.take(28_000))
        }

        val schema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("courseTitle", buildJsonObject { put("type", "string") })
                put("courseCode", buildJsonObject { put("type", "string") })
                put("term", buildJsonObject { put("type", "string") })
                put("courseSummary", buildJsonObject { put("type", "string") })
                put("welcomeAnnouncement", buildJsonObject { put("type", "string") })
                put("modules", buildJsonObject {
                    put("type", "array")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("weekNumber", buildJsonObject { put("type", "integer") })
                            put("title", buildJsonObject { put("type", "string") })
                            put("summary", buildJsonObject { put("type", "string") })
                            put("learningObjectives", buildJsonObject {
                                put("type", "array")
                                put("items", buildJsonObject { put("type", "string") })
                            })
                            put("studyGuideMarkdown", buildJsonObject { put("type", "string") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("weekNumber"))
                            add(JsonPrimitive("title"))
                            add(JsonPrimitive("summary"))
                        })
                    })
                })
                put("assignments", buildJsonObject {
                    put("type", "array")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("title", buildJsonObject { put("type", "string") })
                            put("description", buildJsonObject { put("type", "string") })
                            put("dueDateLabel", buildJsonObject { put("type", "string") })
                            put("weekNumber", buildJsonObject { put("type", "integer") })
                            put("weightPercent", buildJsonObject { put("type", "integer") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("title"))
                            add(JsonPrimitive("description"))
                            add(JsonPrimitive("dueDateLabel"))
                        })
                    })
                })
            })
            put("required", buildJsonArray {
                add(JsonPrimitive("courseTitle"))
                add(JsonPrimitive("courseSummary"))
                add(JsonPrimitive("welcomeAnnouncement"))
                add(JsonPrimitive("modules"))
                add(JsonPrimitive("assignments"))
            })
        }

        val remoteResult = callInteractionsApi(
            apiKey = apiKey,
            systemInstruction = "You are an expert academic AI course supervisor. Always produce valid, student-friendly structured JSON matching the requested schema.",
            inputText = prompt,
            jsonSchema = schema
        )

        remoteResult.fold(
            onSuccess = { rawJson ->
                runCatching { json.decodeFromString<ParsedSyllabus>(rawJson) }
                    .recover { LocalSyllabusFallbackParser.parse(rawSyllabusText, sourceName) }
            },
            onFailure = {
                Result.success(LocalSyllabusFallbackParser.parse(rawSyllabusText, sourceName))
            }
        )
    }

    override suspend fun generateStudyGuide(
        course: Course,
        module: CourseModule
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = prefsDataStore.prefsFlow.first().geminiApiKey
        if (apiKey.isBlank()) {
            return@withContext Result.success(buildOfflineStudyGuide(course, module))
        }

        val prompt = buildString {
            appendLine("Create a clear, structured Markdown study guide for Week ${module.weekNumber}: ${module.title} in ${course.title} (${course.courseCode}).")
            appendLine("Module summary: ${module.summary}")
            if (module.learningObjectives.isNotEmpty()) {
                appendLine("Learning objectives: ${module.learningObjectives.joinToString("; ")}")
            }
            appendLine("Include: 1) Core Concepts, 2) Key Terms/Formulas, 3) Common Pitfalls, and 4) 3 Quick Self-Check Questions.")
            appendLine("Course syllabus context:")
            appendLine(course.syllabusRawText.take(6_000))
        }

        callInteractionsApi(
            apiKey = apiKey,
            systemInstruction = "You are an AI course tutor supervising a student's self-study. Write crisp, practical Markdown notes.",
            inputText = prompt,
            jsonSchema = null
        ).recover { buildOfflineStudyGuide(course, module) }
    }

    override suspend fun askCourseTutor(
        course: Course,
        modules: List<CourseModule>,
        history: List<ChatMessage>,
        question: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = prefsDataStore.prefsFlow.first().geminiApiKey
        if (apiKey.isBlank()) {
            return@withContext Result.success(buildOfflineTutorReply(course, modules, question))
        }

        val conversationContext = history.takeLast(8).joinToString("\n") { msg ->
            val speaker = if (msg.role == ChatRole.USER) "Student" else "AI Supervisor"
            "$speaker: ${msg.content}"
        }

        val prompt = buildString {
            appendLine("Course: ${course.title} (${course.courseCode})")
            appendLine("Modules: ${modules.joinToString { "Week ${it.weekNumber}: ${it.title}" }}")
            appendLine("Syllabus excerpt:\n${course.syllabusRawText.take(6_000)}")
            if (conversationContext.isNotBlank()) {
                appendLine("\nRecent conversation:\n$conversationContext")
            }
            appendLine("\nStudent question: $question")
        }

        callInteractionsApi(
            apiKey = apiKey,
            systemInstruction = "You are the AI course supervisor for ${course.title}. Answer clearly, reference relevant syllabus weeks when helpful, and end with a short check-for-understanding tip or next step.",
            inputText = prompt,
            jsonSchema = null
        ).recover { buildOfflineTutorReply(course, modules, question) }
    }

    private fun callInteractionsApi(
        apiKey: String,
        systemInstruction: String,
        inputText: String,
        jsonSchema: JsonObject?
    ): Result<String> = runCatching {
        val bodyJson = buildJsonObject {
            put("model", "gemini-helium")
            put("system_instruction", systemInstruction)
            put("input", inputText)
            put("store", false)
            if (jsonSchema != null) {
                put("response_format", buildJsonObject {
                    put("type", "text")
                    put("mime_type", "application/json")
                    put("schema", jsonSchema)
                })
            }
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1/interactions?key=$apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Gemini API error ${response.code}: $raw")
            }
            extractTextFromInteractionResponse(raw)
        }
    }

    internal fun extractTextFromInteractionResponse(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val steps = root["steps"]?.jsonArray ?: JsonArray(emptyList())
        val modelOutputs = steps.filter {
            it.jsonObject["type"]?.jsonPrimitive?.content == "model_output"
        }
        val lastOutput = modelOutputs.lastOrNull()?.jsonObject
            ?: error("No model_output step returned by Gemini API.")
        val contentItems = lastOutput["content"]?.jsonArray ?: JsonArray(emptyList())
        return contentItems
            .filter { it.jsonObject["type"]?.jsonPrimitive?.content == "text" }
            .joinToString("\n") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
            .trim()
    }

    private fun buildOfflineStudyGuide(course: Course, module: CourseModule): String = buildString {
        appendLine("# Week ${module.weekNumber}: ${module.title}")
        appendLine()
        appendLine("**Course:** ${course.title} (${course.courseCode})")
        appendLine()
        appendLine("## Overview")
        appendLine(module.summary)
        appendLine()
        if (module.learningObjectives.isNotEmpty()) {
            appendLine("## Learning Objectives")
            module.learningObjectives.forEach { appendLine("- $it") }
            appendLine()
        }
        appendLine("## Self-Check Prompts")
        appendLine("1. Explain the main concept of **${module.title}** in your own words without looking at your notes.")
        appendLine("2. Identify one real-world example or problem from your syllabus readings that applies this week's topic.")
        appendLine("3. Add a Gemini API key in **Account > Dev AI Settings** to unlock full AI-tailored explanations and quizzes.")
    }

    private fun buildOfflineTutorReply(
        course: Course,
        modules: List<CourseModule>,
        question: String
    ): String {
        val matchedModule = modules.firstOrNull { module ->
            question.contains(module.title, ignoreCase = true) ||
                question.contains("week ${module.weekNumber}", ignoreCase = true)
        }
        return buildString {
            appendLine("Here's your **${course.title}** study guide note (offline prototype mode):")
            appendLine()
            if (matchedModule != null) {
                appendLine("Your question relates to **Week ${matchedModule.weekNumber}: ${matchedModule.title}**.")
                appendLine("Focus on: ${matchedModule.summary}")
            } else {
                appendLine("We have ${modules.size} syllabus modules loaded for **${course.title}**.")
                appendLine("Try breaking your question into the specific week or concept from Classwork, or add a Gemini API key in **Account > Dev AI Settings** for live Gemini responses.")
            }
        }
    }
}

/**
 * Deterministic local parser used when offline or before a Gemini API key is configured.
 * Ensures Phase 1 PDF & plain-text syllabus workflows work end-to-end immediately.
 */
object LocalSyllabusFallbackParser {
    private val weekRegex = Regex(
        pattern = """(?im)^(?:week|unit|module|topic)\s*(\d+)\s*[:\-–.]?\s*(.+)$"""
    )
    private val courseCodeRegex = Regex("""\b([A-Z]{2,5}\s?-?\d{3,4}[A-Z]?)\b""")
    private val deadlineRegex = Regex(
        pattern = """(?im)^.*(?:assignment|homework|hw|quiz|midterm|final|exam|project|lab|paper|due)\b.*$"""
    )
    private val weightRegex = Regex("""(\d{1,3})\s*%""")

    fun parse(rawText: String, sourceName: String): ParsedSyllabus {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val firstLine = lines.firstOrNull() ?: sourceName.substringBeforeLast('.')
        val detectedCode = courseCodeRegex.find(rawText.take(600))?.groupValues?.get(1) ?: "STUDY-101"
        val cleanTitle = firstLine
            .removePrefix("Syllabus:")
            .removePrefix("Course:")
            .trim()
            .take(80)
            .ifBlank { "Uploaded Course" }

        val moduleMatches = weekRegex.findAll(rawText).toList()
        val modules = if (moduleMatches.isNotEmpty()) {
            moduleMatches.take(16).mapIndexed { index, match ->
                val weekNum = match.groupValues[1].toIntOrNull() ?: (index + 1)
                val title = match.groupValues[2].trim().take(90)
                ParsedModule(
                    weekNumber = weekNum,
                    title = title,
                    summary = "Core concepts, readings, and practice exercises for $title.",
                    learningObjectives = listOf(
                        "Understand foundational concepts of $title",
                        "Complete assigned readings and practice problems for Week $weekNum"
                    ),
                    studyGuideMarkdown = "# Week $weekNum: $title\n\nAuto-extracted from `$sourceName`. Tap **Generate AI Study Guide** to expand detailed notes."
                )
            }
        } else {
            listOf(
                ParsedModule(
                    weekNumber = 1,
                    title = "Course Foundations & Overview",
                    summary = lines.drop(1).take(3).joinToString(" ").ifBlank {
                        "Introduction to $cleanTitle based on your uploaded syllabus."
                    },
                    learningObjectives = listOf(
                        "Review syllabus expectations and grading breakdown",
                        "Map out key milestones for $cleanTitle"
                    ),
                    studyGuideMarkdown = "# Week 1: Course Foundations\n\nExtracted from `$sourceName`."
                )
            )
        }

        val detectedAssignments = deadlineRegex.findAll(rawText)
            .map { it.value.trim() }
            .distinct()
            .take(12)
            .mapIndexed { idx, line ->
                val weight = weightRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    ?.takeIf { it in 1..100 }
                ParsedAssignment(
                    title = line.take(70),
                    description = line,
                    dueDateLabel = extractDueLabel(line) ?: "Week ${minOf(idx + 2, modules.size.coerceAtLeast(1))}",
                    weekNumber = minOf(idx + 1, modules.size.coerceAtLeast(1)),
                    weightPercent = weight
                )
            }
            .toList()
            .ifEmpty {
                listOf(
                    ParsedAssignment(
                        title = "Syllabus Readiness Check",
                        description = "Review all weekly modules and set your study schedule for $cleanTitle.",
                        dueDateLabel = "This Week",
                        weekNumber = 1,
                        weightPercent = null
                    )
                )
            }

        return ParsedSyllabus(
            courseTitle = cleanTitle,
            courseCode = detectedCode,
            term = "Current Term",
            courseSummary = "Structured into ${modules.size} module(s) and ${detectedAssignments.size} tracked deliverable(s) from $sourceName.",
            welcomeAnnouncement = "Welcome to $cleanTitle! I've organized your syllabus into ${modules.size} weekly module(s) and ${detectedAssignments.size} upcoming task(s). Start with Week 1 in Classwork or ask me anything in the AI Tutor tab.",
            modules = modules,
            assignments = detectedAssignments
        )
    }

    private fun extractDueLabel(line: String): String? {
        val dueRegex = Regex("""(?i)(?:due|on|by)\s+([A-Za-z]{3,9}\s+\d{1,2}|Week\s+\d+)""")
        return dueRegex.find(line)?.groupValues?.get(1)
    }
}
