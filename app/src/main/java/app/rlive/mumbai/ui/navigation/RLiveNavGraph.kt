package app.rlive.mumbai.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.background.MumbaiTrainBackdrop
import app.rlive.mumbai.ui.screens.explore.ExploreScreen
import app.rlive.mumbai.ui.screens.home.HomeScreen
import app.rlive.mumbai.ui.screens.live.LiveScreen
import app.rlive.mumbai.ui.screens.live.TrainRunningStatusScreen
import app.rlive.mumbai.ui.screens.map.MapViewScreen
import app.rlive.mumbai.ui.screens.planner.JourneyDetailScreen
import app.rlive.mumbai.ui.screens.planner.PlannerScreen
import app.rlive.mumbai.ui.screens.settings.SettingsScreen
import app.rlive.mumbai.ui.screens.station.StationDetailScreen

sealed class OverlayRoute {
    data object None : OverlayRoute()
    data class StationDetail(val station: Station) : OverlayRoute()
    data object JourneyDetail : OverlayRoute()
    data object TrainStatus : OverlayRoute()
    data object MapView : OverlayRoute()
    data object Settings : OverlayRoute()
}

@Composable
fun RLiveNavHost(viewModel: RLiveViewModel) {
    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var scrollProgress by remember { mutableFloatStateOf(0f) }

    val selectedJourney by viewModel.selectedJourney.collectAsState()
    val selectedTrainStatus by viewModel.selectedTrainStatus.collectAsState()
    val noticeMsg by viewModel.lastNoticeMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(noticeMsg) {
        val msg = noticeMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeNotice()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (overlay !is OverlayRoute.MapView && overlay !is OverlayRoute.TrainStatus) {
            MumbaiTrainBackdrop(scrollProgress = scrollProgress)
        }

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (overlay is OverlayRoute.None) 88.dp else 16.dp)
                )
            }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (val ov = overlay) {
                    is OverlayRoute.MapView -> {
                        MapViewScreen(
                            viewModel = viewModel,
                            onBack = { overlay = OverlayRoute.None },
                            onSelectTrain = { trainNumber, lineId ->
                                viewModel.openTrainRunningStatus(trainNumber, lineId) {
                                    overlay = OverlayRoute.TrainStatus
                                }
                            }
                        )
                    }

                    is OverlayRoute.TrainStatus -> {
                        val st = selectedTrainStatus
                        if (st != null) {
                            TrainRunningStatusScreen(
                                status = st,
                                line = viewModel.getLineById(st.lineId),
                                onBack = { overlay = OverlayRoute.None },
                                onRefresh = { viewModel.refreshSelectedTrainStatus() },
                                onOpenMap = { overlay = OverlayRoute.MapView },
                                onShareGps = { lineId, trainNumber ->
                                    viewModel.prepareShareForTrain(lineId, trainNumber)
                                    overlay = OverlayRoute.None
                                    currentTab = NavTab.LIVE
                                }
                            )
                        } else {
                            overlay = OverlayRoute.None
                        }
                    }

                    is OverlayRoute.Settings -> {
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { overlay = OverlayRoute.None }
                        )
                    }

                    is OverlayRoute.StationDetail -> {
                        StationDetailScreen(
                            station = ov.station,
                            viewModel = viewModel,
                            onBack = { overlay = OverlayRoute.None },
                            onOpenMap = { st ->
                                viewModel.focusStationOnMap(st)
                                overlay = OverlayRoute.MapView
                            },
                            onPlanFrom = { st ->
                                viewModel.selectFromStation(st)
                                overlay = OverlayRoute.None
                                currentTab = NavTab.PLANNER
                            },
                            onPlanTo = { st ->
                                viewModel.selectToStation(st)
                                overlay = OverlayRoute.None
                                currentTab = NavTab.PLANNER
                            }
                        )
                    }

                    is OverlayRoute.JourneyDetail -> {
                        val j = selectedJourney
                        if (j != null) {
                            JourneyDetailScreen(
                                journey = j,
                                viewModel = viewModel,
                                onBack = { overlay = OverlayRoute.None },
                                onOpenMap = { overlay = OverlayRoute.MapView }
                            )
                        } else {
                            overlay = OverlayRoute.None
                        }
                    }

                    is OverlayRoute.None -> {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "mainTabTransition"
                        ) { tab ->
                            when (tab) {
                                NavTab.HOME -> HomeScreen(
                                    viewModel = viewModel,
                                    onScrollProgress = { scrollProgress = it },
                                    onOpenPlanner = { currentTab = NavTab.PLANNER },
                                    onOpenLive = { lineId ->
                                        if (lineId != null) viewModel.selectLiveLine(lineId)
                                        currentTab = NavTab.LIVE
                                    },
                                    onOpenStation = { st ->
                                        viewModel.recordRecentStation(st)
                                        overlay = OverlayRoute.StationDetail(st)
                                    },
                                    onOpenSettings = { overlay = OverlayRoute.Settings }
                                )

                                NavTab.PLANNER -> PlannerScreen(
                                    viewModel = viewModel,
                                    onScrollProgress = { scrollProgress = it },
                                    onOpenJourneyDetail = {
                                        overlay = OverlayRoute.JourneyDetail
                                    }
                                )

                                NavTab.LIVE -> LiveScreen(
                                    viewModel = viewModel,
                                    onScrollProgress = { scrollProgress = it },
                                    onOpenMap = {
                                        viewModel.clearMapRoute()
                                        overlay = OverlayRoute.MapView
                                    },
                                    onOpenTrainStatus = { trainNumber, lineId ->
                                        viewModel.openTrainRunningStatus(trainNumber, lineId) {
                                            overlay = OverlayRoute.TrainStatus
                                        }
                                    },
                                    onOpenSettings = { overlay = OverlayRoute.Settings }
                                )

                                NavTab.EXPLORE -> ExploreScreen(
                                    viewModel = viewModel,
                                    onScrollProgress = { scrollProgress = it },
                                    onOpenStation = { st ->
                                        viewModel.recordRecentStation(st)
                                        overlay = OverlayRoute.StationDetail(st)
                                    },
                                    onOpenMap = {
                                        viewModel.clearMapRoute()
                                        overlay = OverlayRoute.MapView
                                    },
                                    onOpenSettings = { overlay = OverlayRoute.Settings }
                                )
                            }
                        }

                        FloatingPillNav(
                            currentTab = currentTab,
                            onTabSelected = { currentTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}
