package com.syllabiai.app.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.syllabiai.app.data.ai.PdfSyllabusExtractor
import com.syllabiai.app.data.local.UserPreferencesDataStore
import com.syllabiai.app.data.local.UserPrefs
import com.syllabiai.app.data.repository.AuthRepository
import com.syllabiai.app.data.repository.CourseRepository
import com.syllabiai.app.data.repository.StudentSession
import com.syllabiai.app.domain.model.Assignment
import com.syllabiai.app.domain.model.Course
import com.syllabiai.app.domain.model.CourseDetail
import com.syllabiai.app.domain.model.CourseModule
import com.syllabiai.app.domain.model.CourseOverview
import com.syllabiai.app.domain.model.ParsedSyllabus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val courseRepository: CourseRepository,
    private val prefsDataStore: UserPreferencesDataStore
) : ViewModel() {

    val session: StateFlow<StudentSession> = authRepository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudentSession())

    val userPrefs: StateFlow<UserPrefs> = prefsDataStore.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPrefs())

    val courses: StateFlow<List<CourseOverview>> = courseRepository.observeCourseOverviews()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allAssignments: StateFlow<List<Pair<Assignment, Course?>>> =
        courseRepository.observeAllAssignmentsWithCourse()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun signInDevMode(name: String, email: String) {
        viewModelScope.launch {
            authRepository.signInDevMode(name, email)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun saveGeminiApiKey(key: String) {
        viewModelScope.launch {
            prefsDataStore.saveGeminiApiKey(key)
        }
    }

    fun toggleAssignmentComplete(assignment: Assignment) {
        viewModelScope.launch {
            courseRepository.toggleAssignmentComplete(assignment)
        }
    }

    fun deleteCourse(courseId: Long) {
        viewModelScope.launch {
            courseRepository.deleteCourse(courseId)
        }
    }

    fun loadSampleCourse() {
        viewModelScope.launch {
            val sampleText = """
                CS 201: Data Structures and Algorithms
                Term: Spring 2027
                Week 1: Asymptotic Analysis and Recursion — Big-O notation, recurrences, and divide-and-conquer.
                Week 2: Linked Lists, Stacks, and Queues — Memory layout, amortized analysis, and circular buffers.
                Week 3: Trees, Heaps, and Priority Queues — Binary search trees, AVL rotations, and heap sort.
                Week 4: Graph Traversal and Shortest Paths — BFS, DFS, topological sort, and Dijkstra's algorithm.
                Assignment 1: Complexity & Recursion Problem Set (15%) due Week 2
                Assignment 2: Custom Heap & Priority Scheduler Lab (20%) due Week 3
                Midterm Exam: Foundations through Trees (30%) due Week 4
            """.trimIndent()
            val parsed = courseRepository.parseSyllabusPreview(sampleText, "CS201_Syllabus.txt").getOrNull()
                ?: return@launch
            courseRepository.saveParsedCourse(parsed, sampleText, "CS201_Syllabus.txt")
        }
    }
}

data class SyllabusUploadUiState(
    val sourceName: String = "Pasted Syllabus",
    val rawText: String = "",
    val isExtracting: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isSaving: Boolean = false,
    val parsedPreview: ParsedSyllabus? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class SyllabusUploadViewModel @Inject constructor(
    private val pdfExtractor: PdfSyllabusExtractor,
    private val courseRepository: CourseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SyllabusUploadUiState())
    val uiState: StateFlow<SyllabusUploadUiState> = _uiState.asStateFlow()

    fun onRawTextChanged(text: String) {
        _uiState.update { it.copy(rawText = text, errorMessage = null) }
    }

    fun onPdfOrTextFilePicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtracting = true, errorMessage = null) }
            pdfExtractor.extractFromUri(uri).fold(
                onSuccess = { doc ->
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            sourceName = doc.displayName,
                            rawText = doc.textContent,
                            parsedPreview = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            errorMessage = err.message ?: "Failed to read file."
                        )
                    }
                }
            )
        }
    }

    fun analyzeSyllabus() {
        val state = _uiState.value
        if (state.rawText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Upload a PDF/text file or paste your syllabus first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            courseRepository.parseSyllabusPreview(state.rawText, state.sourceName).fold(
                onSuccess = { parsed ->
                    _uiState.update { it.copy(isAnalyzing = false, parsedPreview = parsed) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = err.message ?: "Could not analyze syllabus."
                        )
                    }
                }
            )
        }
    }

    fun updatePreviewTitle(newTitle: String) {
        _uiState.update { state ->
            state.copy(parsedPreview = state.parsedPreview?.copy(courseTitle = newTitle))
        }
    }

    fun saveCourse(onSaved: (Long) -> Unit) {
        val state = _uiState.value
        val preview = state.parsedPreview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val courseId = courseRepository.saveParsedCourse(preview, state.rawText, state.sourceName)
            _uiState.update { it.copy(isSaving = false) }
            onSaved(courseId)
        }
    }
}

data class CourseDetailUiState(
    val detail: CourseDetail? = null,
    val selectedTab: Int = 0,
    val expandedModuleIds: Set<Long> = emptySet(),
    val generatingModuleId: Long? = null,
    val activeStudyGuideTitle: String? = null,
    val activeStudyGuideMarkdown: String? = null,
    val isTutorReplying: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class CourseDetailViewModel @Inject constructor(
    private val courseRepository: CourseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CourseDetailUiState())
    val uiState: StateFlow<CourseDetailUiState> = _uiState.asStateFlow()

    private var observingCourseId: Long? = null

    fun loadCourse(courseId: Long) {
        if (observingCourseId == courseId) return
        observingCourseId = courseId
        viewModelScope.launch {
            courseRepository.observeCourseDetail(courseId).collect { detail ->
                _uiState.update { current ->
                    val defaultExpanded = if (current.expandedModuleIds.isEmpty() && detail != null) {
                        detail.modules.firstOrNull()?.id?.let { setOf(it) } ?: emptySet()
                    } else {
                        current.expandedModuleIds
                    }
                    current.copy(detail = detail, expandedModuleIds = defaultExpanded)
                }
            }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun toggleModuleExpanded(moduleId: Long) {
        _uiState.update { state ->
            val next = if (moduleId in state.expandedModuleIds) {
                state.expandedModuleIds - moduleId
            } else {
                state.expandedModuleIds + moduleId
            }
            state.copy(expandedModuleIds = next)
        }
    }

    fun openStudyGuide(title: String, markdown: String) {
        _uiState.update {
            it.copy(activeStudyGuideTitle = title, activeStudyGuideMarkdown = markdown)
        }
    }

    fun closeStudyGuide() {
        _uiState.update {
            it.copy(activeStudyGuideTitle = null, activeStudyGuideMarkdown = null)
        }
    }

    fun generateStudyGuide(module: CourseModule) {
        val course = _uiState.value.detail?.course ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(generatingModuleId = module.id, errorMessage = null) }
            courseRepository.generateOrRefreshStudyGuide(course, module).fold(
                onSuccess = { markdown ->
                    _uiState.update {
                        it.copy(
                            generatingModuleId = null,
                            activeStudyGuideTitle = "Week ${module.weekNumber}: ${module.title}",
                            activeStudyGuideMarkdown = markdown
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            generatingModuleId = null,
                            errorMessage = err.message ?: "Failed to generate study guide."
                        )
                    }
                }
            )
        }
    }

    fun toggleAssignmentComplete(assignment: Assignment) {
        viewModelScope.launch {
            courseRepository.toggleAssignmentComplete(assignment)
        }
    }

    fun sendTutorQuestion(question: String) {
        val detail = _uiState.value.detail ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isTutorReplying = true, errorMessage = null) }
            courseRepository.sendTutorMessage(
                course = detail.course,
                modules = detail.modules,
                history = detail.chatMessages,
                userQuestion = question
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
            _uiState.update { it.copy(isTutorReplying = false) }
        }
    }
}
