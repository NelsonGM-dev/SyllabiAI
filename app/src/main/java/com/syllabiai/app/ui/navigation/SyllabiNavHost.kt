package com.syllabiai.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.syllabiai.app.ui.screens.CourseDetailScreen
import com.syllabiai.app.ui.screens.CoursesHomeScreen
import com.syllabiai.app.ui.screens.PlannerScreen
import com.syllabiai.app.ui.screens.ProfileScreen
import com.syllabiai.app.ui.screens.SignInScreen
import com.syllabiai.app.ui.screens.SyllabusUploadScreen
import com.syllabiai.app.ui.viewmodel.CourseDetailViewModel
import com.syllabiai.app.ui.viewmodel.MainViewModel
import com.syllabiai.app.ui.viewmodel.SyllabusUploadViewModel

object Routes {
    const val COURSES = "courses"
    const val PLANNER = "planner"
    const val PROFILE = "profile"
    const val UPLOAD = "upload"
    const val COURSE_DETAIL = "course/{courseId}"

    fun courseDetail(courseId: Long) = "course/$courseId"
}

@Composable
fun SyllabiAppRoot(
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val session by mainViewModel.session.collectAsStateWithLifecycle()
    val userPrefs by mainViewModel.userPrefs.collectAsStateWithLifecycle()
    val courses by mainViewModel.courses.collectAsStateWithLifecycle()
    val allAssignments by mainViewModel.allAssignments.collectAsStateWithLifecycle()

    if (!session.isSignedIn) {
        SignInScreen(
            isAuth0Configured = session.isAuth0Configured,
            onContinueDevMode = mainViewModel::signInDevMode
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in setOf(Routes.COURSES, Routes.PLANNER, Routes.PROFILE)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.COURSES,
                        onClick = {
                            navController.navigate(Routes.COURSES) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.School, contentDescription = null) },
                        label = { Text("Courses") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PLANNER,
                        onClick = {
                            navController.navigate(Routes.PLANNER) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Checklist, contentDescription = null) },
                        label = { Text("Planner") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PROFILE,
                        onClick = {
                            navController.navigate(Routes.PROFILE) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        label = { Text("Account") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.COURSES,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.COURSES) {
                CoursesHomeScreen(
                    courses = courses,
                    onOpenCourse = { id -> navController.navigate(Routes.courseDetail(id)) },
                    onAddSyllabus = { navController.navigate(Routes.UPLOAD) },
                    onLoadSampleCourse = mainViewModel::loadSampleCourse,
                    onDeleteCourse = mainViewModel::deleteCourse
                )
            }

            composable(Routes.PLANNER) {
                PlannerScreen(
                    items = allAssignments,
                    onToggleAssignment = mainViewModel::toggleAssignmentComplete,
                    onOpenCourse = { id -> navController.navigate(Routes.courseDetail(id)) }
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    session = session,
                    userPrefs = userPrefs,
                    onSaveGeminiKey = mainViewModel::saveGeminiApiKey,
                    onSignOut = mainViewModel::signOut
                )
            }

            composable(Routes.UPLOAD) {
                val uploadViewModel: SyllabusUploadViewModel = hiltViewModel()
                val uploadState by uploadViewModel.uiState.collectAsStateWithLifecycle()

                SyllabusUploadScreen(
                    uiState = uploadState,
                    onBack = { navController.popBackStack() },
                    onFilePicked = uploadViewModel::onPdfOrTextFilePicked,
                    onRawTextChanged = uploadViewModel::onRawTextChanged,
                    onAnalyze = uploadViewModel::analyzeSyllabus,
                    onPreviewTitleChanged = uploadViewModel::updatePreviewTitle,
                    onConfirmCreate = {
                        uploadViewModel.saveCourse { newCourseId ->
                            navController.navigate(Routes.courseDetail(newCourseId)) {
                                popUpTo(Routes.COURSES)
                            }
                        }
                    }
                )
            }

            composable(
                route = Routes.COURSE_DETAIL,
                arguments = listOf(navArgument("courseId") { type = NavType.LongType })
            ) { entry ->
                val courseId = entry.arguments?.getLong("courseId") ?: return@composable
                val detailViewModel: CourseDetailViewModel = hiltViewModel()
                val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(courseId) {
                    detailViewModel.loadCourse(courseId)
                }

                CourseDetailScreen(
                    uiState = detailState,
                    onBack = { navController.popBackStack() },
                    onSelectTab = detailViewModel::selectTab,
                    onToggleModule = detailViewModel::toggleModuleExpanded,
                    onOpenStudyGuide = detailViewModel::openStudyGuide,
                    onCloseStudyGuide = detailViewModel::closeStudyGuide,
                    onGenerateStudyGuide = detailViewModel::generateStudyGuide,
                    onToggleAssignment = detailViewModel::toggleAssignmentComplete,
                    onSendTutorQuestion = detailViewModel::sendTutorQuestion
                )
            }
        }
    }
}
