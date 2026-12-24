package com.krietiva.feature.boosts.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.com.core.theme.KrietivaColors
import org.jetbrains.compose.resources.painterResource

class JudgingPortalScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var selectedTab by remember { mutableStateOf(0) }
        val tabs = listOf("Challenges", "Gigs", "Campaigns")

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Submission Review & Judging", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = KrietivaColors.BackgroundElevated,
                        titleContentColor = KrietivaColors.OnSurface,
                        navigationIconContentColor = KrietivaColors.OnSurface
                    )
                )
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                TabRow(selectedTabIndex = selectedTab, containerColor = KrietivaColors.BackgroundElevated) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Challenge Judging Board", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                    Text("Weighted scoring: 20% Community Votes • 30% Deliverable Tasks • 50% Brand Judge (1–50 slider). Max 2 free revisions. After 72h, auto-finalization routes to Platform Admin for approve/reject (never pays winners directly) and flags whether the brand made the judgement.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                    var judgeScore by remember { mutableStateOf(35f) }
                                    Text("Sample Brand Judge Score: ${judgeScore.toInt()} / 50", color = KrietivaColors.Primary, fontWeight = FontWeight.SemiBold)
                                    Slider(value = judgeScore, onValueChange = { judgeScore = it }, valueRange = 0f..50f)
                                    Button(onClick = { navigator.push(com.krietiva.feature.contests.presentation.screen.ContestFeedScreen()) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Open Live Challenges")
                                    }
                                }
                            }
                        }
                        1 -> {
                            Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Gig Audit Queue (72h Window)", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                    Text("Two-step verification: Admin checks organic traffic → Brand has 72h to Approve or Flag Violation (no revisions — brand supplies the media). Approved payouts enter a 72h clearance hold.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                    Button(onClick = { navigator.push(BoostsScreen()) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Open Gigs Feed")
                                    }
                                }
                            }
                        }
                        2 -> {
                            Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Campaign Deliverable Workspace", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                    Text("Community voting disabled (0%). Evaluate drafts via 3-Point Checklist: Brief Adherence 40% • A/V Quality 30% • Posting & Usage Rights 30%. Includes 1 free revision.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                    Button(onClick = { navigator.push(com.krietiva.feature.marketplace.presentation.screen.MarketplaceHomeScreen()) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Open Campaigns Marketplace")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
