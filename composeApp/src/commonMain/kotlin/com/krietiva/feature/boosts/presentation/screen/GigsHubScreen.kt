package com.krietiva.feature.boosts.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.com.core.theme.KrietivaColors
import org.jetbrains.compose.resources.painterResource

class GigsHubScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Gigs Hub", fontWeight = FontWeight.Bold) },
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
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Choose how you want to earn or hire",
                    color = KrietivaColors.OnSurfaceVariant,
                    fontSize = 14.sp
                )

                GigHubCard(
                    emoji = "📢",
                    title = "Amplify",
                    subtitle = "Pay-Per-View media distribution. Share brand media and earn 200 Kr per 1,000 verified views.",
                    colors = listOf(Color(0xFF00ACC1), Color(0xFF007C91)),
                    onClick = { navigator.push(BoostsScreen()) }
                )

                GigHubCard(
                    emoji = "🎤",
                    title = "Service Tasks & Hire Me",
                    subtitle = "Post what you can do (sing at weddings, DJ, birthday shoutouts, editing) or hire creators directly in Kr.",
                    colors = listOf(Color(0xFF7E57C2), Color(0xFF512DA8)),
                    onClick = { navigator.push(ServiceTasksScreen()) }
                )
            }
        }
    }

    @Composable
    private fun GigHubCard(
        emoji: String,
        title: String,
        subtitle: String,
        colors: List<Color>,
        onClick: () -> Unit
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(colors), RoundedCornerShape(18.dp))
                .clickable { onClick() }
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(emoji, fontSize = 36.sp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(subtitle, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                }
            }
        }
    }
}
