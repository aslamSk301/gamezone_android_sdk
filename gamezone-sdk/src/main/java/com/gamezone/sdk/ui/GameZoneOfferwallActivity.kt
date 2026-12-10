package com.gamezone.sdk.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gamezone.sdk.GameZone
import com.gamezone.sdk.api.GameZoneApiClient
import com.gamezone.sdk.models.GameZoneMilestone
import com.gamezone.sdk.models.GameZoneOffer
import kotlinx.coroutines.launch

class GameZoneOfferwallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val userId = intent.getStringExtra(EXTRA_USER_ID).orEmpty()
        val userTier = intent.getIntExtra(EXTRA_USER_TIER, 1)
        val apiClient = GameZone.requireClient()

        setContent {
            GameZoneOfferwallScreen(
                apiClient = apiClient,
                userId = userId,
                userTier = userTier,
                onClose = { finish() },
            )
        }
    }

    companion object {
        const val EXTRA_USER_ID = "gamezone_user_id"
        const val EXTRA_USER_TIER = "gamezone_user_tier"
    }
}

private fun mergeOffersWithActive(
    offers: List<GameZoneOffer>,
    activeOffers: List<GameZoneOffer>,
): List<GameZoneOffer> {
    if (offers.isEmpty() || activeOffers.isEmpty()) return offers
    val activeById = activeOffers.associateBy { it.id }
    return offers.map { offer ->
        val active = activeById[offer.id] ?: return@map offer
        offer.copy(
            milestones = active.progress?.milestones?.takeIf { it.isNotEmpty() } ?: offer.milestones,
            progress = active.progress,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameZoneOfferwallScreen(
    apiClient: GameZoneApiClient,
    userId: String,
    userTier: Int,
    onClose: () -> Unit,
) {
    var allOffers by remember { mutableStateOf<List<GameZoneOffer>>(emptyList()) }
    var activeOffers by remember { mutableStateOf<List<GameZoneOffer>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = All Offers, 1 = My offers
    var mySubTab by remember { mutableIntStateOf(0) } // 0 = Ongoing, 1 = Incomplete
    var selectedFilter by remember { mutableStateOf("all") }
    var sortOrder by remember { mutableStateOf("none") }

    var showTerms by remember { mutableStateOf(!apiClient.hasAcceptedTerms()) }
    var selectedOffer by remember { mutableStateOf<GameZoneOffer?>(null) }

    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    fun refreshLiveProgress(force: Boolean = false) {
        scope.launch {
            try {
                val res = apiClient.fetchOffers(userId, userTier, forceRefresh = force)
                val active = try {
                    apiClient.fetchActiveOffers(userId, userTier)
                } catch (_: Exception) {
                    res.activeOffers
                }
                activeOffers = active
                allOffers = mergeOffersWithActive(res.offers, active)
                errorMessage = null
            } catch (e: Exception) {
                if (allOffers.isEmpty()) {
                    errorMessage = e.message ?: "Failed to load offers"
                }
            } finally {
                isLoading = false
            }
        }
    }

    // Initial load with fresh data (no stale cache flash)
    LaunchedEffect(userId, userTier) {
        isLoading = true
        refreshLiveProgress(force = true)
    }

    // Refresh only when user returns from playing a game (skip initial ON_RESUME)
    var isFirstResume by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (isFirstResume) {
                    isFirstResume = false
                } else {
                    refreshLiveProgress(force = true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val displayedOffers = remember(allOffers, selectedFilter, sortOrder) {
        var list = allOffers
        list = when (selectedFilter) {
            "one-step" -> list.filter { it.milestones.size <= 1 }
            "multi-reward" -> list.filter { it.milestones.size > 1 }
            "gaming" -> list.filter { o ->
                o.packageName.contains("game", ignoreCase = true) ||
                    o.title.contains("game", ignoreCase = true) ||
                    o.milestones.any { it.type == "complete_level" || it.type == "reach_score" }
            }
            else -> list
        }
        when (sortOrder) {
            "high" -> list.sortedByDescending { it.totalRewardCoins }
            "low" -> list.sortedBy { it.totalRewardCoins }
            else -> list
        }
    }

    Scaffold(
        containerColor = Color(0xFFF8F9FA),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            // 1. Top Publisher Banner
            PublisherBanner(
                appName = apiClient.config.appName ?: "GameZone",
                onClose = onClose,
            )

            // 2. Main TabBar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White),
            ) {
                MainTabButton(
                    title = "All Offers",
                    icon = Icons.Rounded.GridView,
                    selected = selectedTab == 0,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 },
                )
                MainTabButton(
                    title = "My offers",
                    icon = Icons.Rounded.AccessTime,
                    selected = selectedTab == 1,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 },
                )
            }
            HorizontalDivider(color = Color(0xFFE5E7EB))

            // 3. Content
            if (selectedTab == 0) {
                // Filter Pills Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val sortText = when (sortOrder) {
                        "high" -> "High ↓"
                        "low" -> "Low ↑"
                        else -> "Sort ▾"
                    }
                    Surface(
                        color = Color(0xFF6D28D9),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            sortOrder = when (sortOrder) {
                                "none" -> "high"
                                "high" -> "low"
                                else -> "none"
                            }
                        },
                    ) {
                        Text(
                            text = sortText,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }

                    FilterChipPill("One-Step", selectedFilter == "one-step") {
                        selectedFilter = if (selectedFilter == "one-step") "all" else "one-step"
                    }
                    FilterChipPill("Multi-Reward", selectedFilter == "multi-reward") {
                        selectedFilter = if (selectedFilter == "multi-reward") "all" else "multi-reward"
                    }
                    FilterChipPill("Gaming", selectedFilter == "gaming") {
                        selectedFilter = if (selectedFilter == "gaming") "all" else "gaming"
                    }
                }

                when {
                    isLoading && allOffers.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color(0xFF7C3AED))
                        }
                    }
                    errorMessage != null && allOffers.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(errorMessage.orEmpty(), color = Color(0xFF475569), textAlign = TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { refreshLiveProgress(force = true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                ) {
                                    Text("Retry", color = Color.White)
                                }
                            }
                        }
                    }
                    displayedOffers.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No offers match the selected filter.",
                                color = Color(0xFF6B7280),
                                fontSize = 14.sp,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(displayedOffers, key = { it.id }) { offer ->
                                OfferCardItem(offer = offer, onClick = { selectedOffer = offer })
                            }
                        }
                    }
                }
            } else {
                // My Offers Tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SubTabPill("Ongoing", mySubTab == 0, Modifier.weight(1f)) { mySubTab = 0 }
                    SubTabPill("Incomplete", mySubTab == 1, Modifier.weight(1f)) { mySubTab = 1 }
                }

                if (mySubTab == 0 && activeOffers.isNotEmpty()) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(activeOffers, key = { it.id }) { active ->
                            ActiveOfferCardItem(
                                offer = active,
                                onClick = { selectedOffer = active },
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("OOPS!", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFF1E293B))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (mySubTab == 0) "Currently, there are no ongoing offers." else "Currently, there are no incomplete offers.",
                                color = Color(0xFF64748B),
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
    }

    // Terms Sheet
    if (showTerms) {
        ModalBottomSheet(
            onDismissRequest = {
                showTerms = false
                onClose()
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(
                    "Terms of Usage",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4F46E5),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "To track your game installs, level milestones, and credit rewards accurately, GameZone processes basic app usage and device attribution data.",
                    fontSize = 13.sp,
                    color = Color(0xFF334155),
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        apiClient.setAcceptedTerms()
                        showTerms = false
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D28D9)),
                ) {
                    Text("I Accept", fontWeight = FontWeight.Bold, color = Color.White)
                }
                TextButton(
                    onClick = {
                        showTerms = false
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reject", color = Color(0xFF64748B))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Offer Details Bottom Sheet
    val detailOffer = selectedOffer
    if (detailOffer != null) {
        val liveDetail = allOffers.find { it.id == detailOffer.id }
            ?: activeOffers.find { it.id == detailOffer.id }
            ?: detailOffer
        OfferDetailsBottomSheet(
            offer = liveDetail,
            apiClient = apiClient,
            userId = userId,
            userTier = userTier,
            onDismiss = { selectedOffer = null },
            onLaunched = {
                refreshLiveProgress(force = true)
                selectedTab = 1
                selectedOffer = null
            },
        )
    }
}

@Composable
private fun PublisherBanner(appName: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF1E293B)),
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(appName, color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Play Games.\nEarn Rewards.",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 26.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text("Surveys • Ads • Referrals • Gift Cards", color = Color(0xFFCBD5E1), fontSize = 10.sp)
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .height(3.dp)
                    .background(Color(0xFF38BDF8), RoundedCornerShape(2.dp)),
            )
        }

        Box(
            modifier = Modifier
                .size(76.dp)
                .background(Color(0xFF1E293B), RoundedCornerShape(20.dp))
                .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(32.dp)
                .background(Color.White.copy(alpha = 0.2f), CircleShape)
                .align(Alignment.Top),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun MainTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF111827) else Color(0xFF6B7280),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                color = if (selected) Color(0xFF111827) else Color(0xFF6B7280),
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) Color(0xFF16A34A) else Color.Transparent),
        )
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Color(0xFF1E1B4B) else Color.White,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) Color(0xFF1E1B4B) else Color(0xFFD1D5DB),
        ),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFF374151),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun SubTabPill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        color = if (selected) Color(0xFF16A34A) else Color(0xFFF1F5F9),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFF1E293B),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun OfferCardItem(offer: GameZoneOffer, onClick: () -> Unit) {
    val prog = offer.progress
    val activityLabel = prog?.currentActivityLabel
    val hasProgress = prog != null && (
        prog.completedMilestones > 0 ||
            activityLabel != null ||
            prog.status == "installed" ||
            prog.status == "clicked"
        )

    val subtitle = when {
        hasProgress && prog != null -> {
            val next = prog.nextMilestone
            val nextProg = next?.currentProgressLabel
            when {
                next == null -> "✓ Completed (${prog.completedMilestones}/${prog.totalMilestones})"
                nextProg != null -> "🔥 $nextProg • ${prog.completedMilestones}/${prog.totalMilestones} Tasks"
                activityLabel != null -> "🔥 $activityLabel • Next: ${next.headline}"
                else -> "🔥 Next: ${next.headline} (${prog.completedMilestones}/${prog.totalMilestones})"
            }
        }
        offer.milestones.isNotEmpty() && offer.milestones.first().headline.isNotEmpty() ->
            "1.${offer.milestones.first().headline}"
        else -> offer.description ?: "Download & Complete Tasks"
    }

    val barValue = if (hasProgress && prog != null) {
        if (prog.completedMilestones > 0) prog.progressFraction else (prog.nextMilestone?.progressFraction ?: 0f)
    } else {
        0f
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5E7EB)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(15.dp)),
            ) {
                NetworkImage(offer.iconUrl, offer.title)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = offer.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xFF111827),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (hasProgress) Color(0xFF16A34A) else Color(0xFF6B7280),
                    fontSize = 12.sp,
                    fontWeight = if (hasProgress) FontWeight.Bold else FontWeight.Medium,
                )
                if (hasProgress && barValue > 0f) {
                    Spacer(Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { barValue },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF16A34A),
                        trackColor = Color(0xFFE2E8F0),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = Color(0xFF1E1B4B),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        text = "🪙 ${offer.totalRewardCoins}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text("View »", color = Color(0xFF1E1B4B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ActiveOfferCardItem(offer: GameZoneOffer, onClick: () -> Unit) {
    val prog = offer.progress ?: return
    val context = LocalContext.current
    val next = prog.nextMilestone
    val nextProg = next?.currentProgressLabel
    val activityLabel = prog.currentActivityLabel

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFC7D2FE)),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp)),
                ) {
                    NetworkImage(offer.iconUrl, offer.title)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(11.dp))
                                Text("IN PROGRESS", color = Color(0xFF16A34A), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        if (activityLabel != null) {
                            Surface(color = Color(0xFFEEF2FF), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    activityLabel,
                                    color = Color(0xFF4F46E5),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(offer.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF111827))
                }
                Surface(color = Color(0xFF1E1B4B), shape = RoundedCornerShape(16.dp)) {
                    Text(
                        "🪙 ${prog.earnedRewardCoins}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Milestones: ${prog.completedMilestones} / ${prog.totalMilestones}", fontSize = 12.sp, color = Color(0xFF475569), fontWeight = FontWeight.SemiBold)
                Text("${(prog.progressFraction * 100).toInt()}% Done", fontSize = 12.sp, color = Color(0xFF4F46E5), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { prog.progressFraction },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                color = Color(0xFF6366F1),
                trackColor = Color(0xFFE2E8F0),
            )

            if (next != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (nextProg != null) "Next: ${next.headline} ($nextProg)" else "Next: ${next.headline}",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E293B),
                            )
                            Text("+${next.rewardCoins} 🪙", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                        }
                        if (next.progressFraction > 0f) {
                            Spacer(Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { next.progressFraction },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFFF59E0B),
                                trackColor = Color(0xFFE2E8F0),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (offer.packageName.isNotEmpty()) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${offer.packageName}")))
                            return@Button
                        } catch (_: Exception) {
                        }
                    }
                    onClick()
                },
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Continue Playing", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfferDetailsBottomSheet(
    offer: GameZoneOffer,
    apiClient: GameZoneApiClient,
    userId: String,
    userTier: Int,
    onDismiss: () -> Unit,
    onLaunched: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLaunching by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp)),
                ) {
                    NetworkImage(offer.iconUrl, offer.title)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(offer.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = Color(0xFF1E1B4B), shape = RoundedCornerShape(12.dp)) {
                            Text("🪙 ${offer.totalRewardCoins}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        val prog = offer.progress
                        val statusLabel = when {
                            prog != null && prog.completedMilestones > 0 ->
                                "${prog.completedMilestones}/${prog.totalMilestones} Done (+${prog.earnedRewardCoins})"
                            prog?.currentActivityLabel != null -> prog.currentActivityLabel!!
                            else -> "Total Reward"
                        }
                        Text(
                            statusLabel,
                            color = if (prog != null && (prog.completedMilestones > 0 || prog.currentActivityLabel != null)) Color(0xFF16A34A) else Color(0xFF64748B),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF64748B))
                }
            }

            HorizontalDivider(color = Color(0xFFE5E7EB))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                if (!offer.description.isNullOrBlank()) {
                    Text(offer.description, color = Color(0xFF475569), fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(18.dp))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tasks to Complete", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                    Text("${offer.milestones.size} Step${if (offer.milestones.size == 1) "" else "s"}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4F46E5))
                }
                Spacer(Modifier.height(12.dp))

                offer.milestones.forEachIndexed { idx, milestone ->
                    MilestoneRow(index = idx, milestone = milestone)
                    Spacer(Modifier.height(10.dp))
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Important Rules", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• Must be a new user (first time installing this app).\n" +
                                "• Do not use VPN, ad-blockers, or private DNS.\n" +
                                "• Rewards are credited automatically upon completing each milestone.",
                            fontSize = 12.sp,
                            color = Color(0xFF475569),
                            lineHeight = 18.sp,
                        )
                    }
                }

                if (errorText != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(errorText.orEmpty(), color = Color(0xFFDC2626), fontSize = 12.sp)
                }
            }

            Button(
                onClick = {
                    if (isLaunching) return@Button
                    isLaunching = true
                    errorText = null
                    scope.launch {
                        try {
                            val res = apiClient.launchOffer(offer.id, userId, userTier)
                            val url = res.playStoreUrl.ifEmpty { "market://details?id=${offer.packageName}" }
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            onLaunched()
                        } catch (e: Exception) {
                            errorText = e.message ?: "Unable to launch offer"
                            isLaunching = false
                        }
                    }
                },
                enabled = !isLaunching,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
            ) {
                if (isLaunching) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Text("Play Now & Earn ${offer.totalRewardCoins} 🪙", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun MilestoneRow(index: Int, milestone: GameZoneMilestone) {
    val done = milestone.isCompleted
    val progressLabel = if (!done) milestone.currentProgressLabel else null

    Surface(
        color = if (done) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (done) Color(0xFF86EFAC) else Color(0xFFE2E8F0)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(if (done) Color(0xFF16A34A) else Color(0xFFE2E8F0), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                } else {
                    Text("${index + 1}", color = Color(0xFF475569), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = milestone.headline.ifEmpty { "Task ${index + 1}" },
                    color = if (done) Color(0xFF64748B) else Color(0xFF111827),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                )
                if (milestone.description.isNotEmpty()) {
                    Text(milestone.description, color = Color(0xFF64748B), fontSize = 12.sp)
                }
                if (progressLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(color = Color(0xFFEEF2FF), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            "Progress: $progressLabel",
                            color = Color(0xFF4F46E5),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { milestone.progressFraction },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF6366F1),
                        trackColor = Color(0xFFE2E8F0),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (done) {
                Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(12.dp)) {
                    Text("✓ Claimed", color = Color(0xFF16A34A), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            } else {
                Surface(color = Color(0xFF1E1B4B), shape = RoundedCornerShape(12.dp)) {
                    Text("🪙 ${milestone.rewardCoins}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
    }
}
