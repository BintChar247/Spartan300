package com.spartan30.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.spartan30.anim.LocalSpartanFigure
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spartan30.quick.QuickTimerViewModel
import com.spartan30.ui.screens.HistoryScreen
import com.spartan30.ui.screens.HomeScreen
import com.spartan30.ui.screens.QuickTimerScreen
import com.spartan30.ui.screens.SplashScreen
import com.spartan30.ui.screens.SummaryScreen
import com.spartan30.ui.screens.WorkoutScreen
import com.spartan30.ui.theme.Spartan
import com.spartan30.workout.WorkoutViewModel

enum class Route { SPLASH, HOME, WORKOUT, SUMMARY, HISTORY, QUICK_TIMER }

@Composable
fun SpartanApp() {
    val workoutVm: WorkoutViewModel = viewModel()
    val quickVm: QuickTimerViewModel = viewModel()
    var route by rememberSaveable { mutableStateOf(Route.SPLASH) }

    val workout by workoutVm.state.collectAsStateWithLifecycle()
    val settings by workoutVm.settings.collectAsStateWithLifecycle()

    // Re-sync the route with the ViewModel (e.g. after a process restart or when a session ends).
    LaunchedEffect(workout.result, workout.active) {
        when {
            workout.result != null && route == Route.WORKOUT -> route = Route.SUMMARY
            !workout.active && (route == Route.WORKOUT || route == Route.SUMMARY) -> route = Route.HOME
        }
    }

    BackHandler(enabled = route == Route.HISTORY || route == Route.QUICK_TIMER || route == Route.SUMMARY) {
        if (route == Route.SUMMARY) workoutVm.dismissSession()
        if (route == Route.QUICK_TIMER) quickVm.reset()
        route = Route.HOME
    }

    CompositionLocalProvider(LocalSpartanFigure provides settings.spartanFigure) {
    Box(Modifier.fillMaxSize().background(Spartan.Obsidian)) {
        AnimatedContent(
            targetState = route,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "route",
        ) { r ->
            when (r) {
                Route.SPLASH -> SplashScreen(onFinished = { route = Route.HOME })
                Route.HOME -> HomeScreen(
                    vm = workoutVm,
                    onBegin = {
                        workoutVm.begin()
                        route = Route.WORKOUT
                    },
                    onQuickTimer = { route = Route.QUICK_TIMER },
                    onHistory = { route = Route.HISTORY },
                )
                Route.WORKOUT -> WorkoutScreen(vm = workoutVm)
                Route.SUMMARY -> SummaryScreen(
                    vm = workoutVm,
                    onHome = {
                        workoutVm.dismissSession()
                        route = Route.HOME
                    },
                    onHistory = {
                        workoutVm.dismissSession()
                        route = Route.HISTORY
                    },
                )
                Route.HISTORY -> HistoryScreen(vm = workoutVm, onBack = { route = Route.HOME })
                Route.QUICK_TIMER -> QuickTimerScreen(
                    vm = quickVm,
                    onBack = {
                        quickVm.reset()
                        route = Route.HOME
                    },
                )
            }
        }
    }
}
}
