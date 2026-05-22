package com.example

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.DuckScan
import com.example.network.DuckResult
import com.example.ui.DuckUiState
import com.example.ui.DuckViewModel
import com.example.ui.theme.MyApplicationTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- Immersive UI Earthy Forest Theme Palette ---
val ForestDarkBg = Color(0xFF0F110D)          // Deep background
val ForestSurface = Color(0xFF1A1C18)         // Primary cards with subtle borders
val ForestSurfaceVariant = Color(0xFF23261F)  // Secondary discovery cards
val ForestSubCard = Color(0xFF1C1F18)         // Navigation/Tab container
val MossyAccent = Color(0xFFD0E8B2)           // Glowing Mossy Sage Green
val MossyAccentDarkText = Color(0xFF1B3700)   // Deep green forest text on Mossy buttons
val MutedPlumage = Color(0xFF8F9287)          // Muted gray/olive mud for subtitles
val LightPlumage = Color(0xFFE2E3DC)          // Clear readable light text
val TrackerRed = Color(0xFFEF5350)
val TrackerRedBg = Color(0xFF2B1615)
val SunsetGold = Color(0xFFFF9800)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ForestDarkBg
                ) { innerPadding ->
                    DuckAppContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun DuckAppContent(
    modifier: Modifier = Modifier,
    viewModel: DuckViewModel = viewModel()
) {
    val context = LocalContext.current
    val previousScans by viewModel.previousScans.collectAsState()
    val previousSightings by viewModel.previousSightings.collectAsState()
    val forumPosts by viewModel.forumPosts.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Scanner, 1 = Sightings, 2 = Encyclopedia, 3 = Forum
    var activeDetailScan by remember { mutableStateOf<DuckScan?>(null) }
    var activeDetailSighting by remember { mutableStateOf<com.example.data.DuckSighting?>(null) }
    var activeDetailEncyclopedia by remember { mutableStateOf<EncyclopediaDuck?>(null) }
    var activePostComments by remember { mutableStateOf<com.example.data.ForumPost?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showClearSightingsConfirm by remember { mutableStateOf(false) }

    // Media Picker Activity Launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.identifyFromUri(uri, context)
            selectedTab = 0 // Switch to identify tab to show scan analysis!
        }
    }

    // Sighting creation states
    var isAddingSighting by remember { mutableStateOf(false) }
    var sightingSpecies by remember { mutableStateOf("") }
    var sightingDate by remember { mutableStateOf("2026-05-22") }
    var sightingTime by remember { mutableStateOf("18:19") }
    var sightingGps by remember { mutableStateOf("Lat: 45.109, Lon: -93.220") }
    var sightingNotes by remember { mutableStateOf("") }
    var sightingImageUri by remember { mutableStateOf<String?>(null) }

    // Sighting custom image selector launcher
    val sightingPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            sightingImageUri = uri.toString()
        }
    }

    // Forum post creation states
    var isPostingForum by remember { mutableStateOf(false) }
    var forumAuthor by remember { mutableStateOf("") }
    var forumSpecies by remember { mutableStateOf("") }
    var forumDescription by remember { mutableStateOf("") }
    var forumHelpNeeded by remember { mutableStateOf(false) }
    var forumGps by remember { mutableStateOf("Lat: 45.109, Lon: -93.220") }
    var forumImageUri by remember { mutableStateOf<String?>(null) }

    val forumPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            forumImageUri = uri.toString()
        }
    }

    // Curated high-quality Wikipedia sample ducks for seamless emulator test!
    val sampleDucks = listOf(
        SampleDuckItem(
            name = "Mallard Duck",
            ref = "mallard",
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg",
            description = "The classic green-headed dabbling duck, common across wetlands worldwide."
        ),
        SampleDuckItem(
            name = "Wood Duck",
            ref = "wood_duck",
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg",
            description = "One of the most colorful North American waterfowl, with unique visual patterns."
        ),
        SampleDuckItem(
            name = "Mandarin Duck",
            ref = "mandarin_duck",
            imageUrl = "https://upload.wikimedia.org/wikipedia/commons/9/99/Aix_galericulata_-_Mandarin_duck_-_%D7%9E%D7%A0%D7%93%D7%A8%D7%99%D7%9F_%D7%A1%D7%99%D7%A0%D7%99.jpg",
            description = "A striking waterfowl native to East Asia, sporting spectacular orange sails."
        )
    )

    Column(modifier = modifier) {
        // --- 1. Immersive Top Header Panel ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "QuackID",
                    color = MossyAccent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "FIELD MONITOR ALPHA",
                    color = MutedPlumage,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Interactive statistics counters
                Surface(
                    color = MossyAccent.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MossyAccent.copy(alpha = 0.20f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = "Sightings Count",
                            tint = MossyAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = (previousScans.size + previousSightings.size).toString(),
                            color = MossyAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Profile Ring
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ForestSubCard)
                        .border(1.dp, MossyAccent.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Profile",
                        tint = MossyAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // --- 2. Custom Immersive Nav Bar / Tabs ---
        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .fillMaxWidth()
                .background(ForestSubCard, RoundedCornerShape(24.dp))
                .border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(24.dp))
                .padding(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabButton(
                    modifier = Modifier.weight(if (selectedTab == 0) 1.5f else 0.8f),
                    selected = selectedTab == 0,
                    icon = Icons.Default.Explore,
                    label = "Scanner",
                    onClick = { selectedTab = 0 }
                )
                TabButton(
                    modifier = Modifier.weight(if (selectedTab == 1) 1.5f else 0.8f),
                    selected = selectedTab == 1,
                    icon = Icons.Default.MenuBook,
                    label = "Sightings",
                    onClick = { selectedTab = 1 }
                )
                TabButton(
                    modifier = Modifier.weight(if (selectedTab == 2) 1.5f else 0.8f),
                    selected = selectedTab == 2,
                    icon = Icons.Default.AutoStories,
                    label = "Library",
                    onClick = { selectedTab = 2 }
                )
                TabButton(
                    modifier = Modifier.weight(if (selectedTab == 3) 1.5f else 0.8f),
                    selected = selectedTab == 3,
                    icon = Icons.Default.Forum,
                    label = "Outpost",
                    onClick = { selectedTab = 3 }
                )
                TabButton(
                    modifier = Modifier.weight(if (selectedTab == 4) 1.5f else 0.8f),
                    selected = selectedTab == 4,
                    icon = Icons.Default.SportsEsports,
                    label = "Pond Sim",
                    onClick = { selectedTab = 4 }
                )
            }
        }

        // --- 3. Body Scroll Content ---
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                0 -> { // SCANNER TAB
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Interactive Duck Pond Sim quick link promo banner
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedTab = 4 }
                                    .shadow(6.dp, RoundedCornerShape(20.dp)),
                                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(MossyAccent.copy(alpha = 0.3f), SunsetGold.copy(alpha = 0.3f))
                                    )
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(ForestSurface, Color(0xFF142416))
                                            )
                                        )
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(MossyAccent.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SportsEsports,
                                            contentDescription = "Pond Sim Icon",
                                            tint = MossyAccent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "AQUATIC POND SIMULATOR",
                                                color = MossyAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 1.sp
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(SunsetGold.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "GAME",
                                                    color = SunsetGold,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Hatch rare species, earn Quack Coins, and customize your sanctuary pond. Clean plastic debris to keep ducks happy!",
                                            color = LightPlumage.copy(alpha = 0.85f),
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowForward,
                                        contentDescription = "Enter",
                                        tint = MossyAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Action Core Card (Upload/Camera HUD Viewfinder)
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(8.dp, RoundedCornerShape(28.dp))
                                    .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(28.dp)),
                                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                shape = RoundedCornerShape(28.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(290.dp)
                                ) {
                                    // Radially glowing target overlay background
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(MossyAccent.copy(alpha = 0.08f), Color.Transparent),
                                                    radius = 420f
                                                )
                                            )
                                    )

                                    // Glowing red LIVE status dot indicator
                                    val statusPulse = rememberInfiniteTransition(label = "LivePulse")
                                    val statusBlinkAlpha by statusPulse.animateFloat(
                                        initialValue = 0.2f,
                                        targetValue = 1f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(1000, easing = LinearEasing),
                                            repeatMode = RepeatMode.Reverse
                                        ),
                                        label = "Blinky"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(16.dp)
                                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(TrackerRed.copy(alpha = statusBlinkAlpha))
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "LIVE ACOUSTIC & VISUAL ID",
                                            color = LightPlumage,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                    }

                                    // Tactical target lens focus graphics
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(bottom = 80.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier.size(110.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            // Focus radar rings
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .border(1.dp, MossyAccent.copy(alpha = 0.06f), CircleShape)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(80.dp)
                                                    .border(1.5.dp, MossyAccent.copy(alpha = 0.12f), CircleShape)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(CircleShape)
                                                    .background(ForestSubCard)
                                                    .border(1.dp, MossyAccent.copy(alpha = 0.25f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.FilterCenterFocus,
                                                    contentDescription = "Reticule Focus",
                                                    tint = MossyAccent,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }

                                            // Animated horizontal scanner light passing through the scope lens
                                            val scopePulse = rememberInfiniteTransition(label = "ScopeScanner")
                                            val laserLevel by scopePulse.animateFloat(
                                                initialValue = 0f,
                                                targetValue = 1f,
                                                animationSpec = infiniteRepeatable(
                                                    animation = tween(2200, easing = EaseInOutCubic),
                                                    repeatMode = RepeatMode.Reverse
                                                ),
                                                label = "laser"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.8f)
                                                    .height(1.dp)
                                                    .align(Alignment.Center)
                                                    .offset(y = (-45 + (laserLevel * 90)).dp)
                                                    .background(
                                                        brush = Brush.horizontalGradient(
                                                            colors = listOf(Color.Transparent, MossyAccent, Color.Transparent)
                                                        )
                                                    )
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Text(
                                            text = "Position duck specimen inside target viewfinder scope lens",
                                            color = MutedPlumage,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 32.dp)
                                        )
                                    }

                                    // Camera Picker action bar at bottom
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.70f))
                                                )
                                            )
                                            .padding(14.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("upload_photo_button"),
                                            shape = RoundedCornerShape(20.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MossyAccent,
                                                contentColor = MossyAccentDarkText
                                            )
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PhotoCamera,
                                                    contentDescription = "Trigger Lens Scan",
                                                    tint = MossyAccentDarkText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Scan Specimen Photo",
                                                    color = MossyAccentDarkText,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Curated Demo Presets Section
                        item {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Field Presets (Acoustic & Visual Patterns)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MossyAccent,
                                        letterSpacing = 0.5.sp
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "Special Patterns",
                                        tint = MossyAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    items(sampleDucks) { item ->
                                        Card(
                                            modifier = Modifier
                                                .width(185.dp)
                                                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(18.dp))
                                                .clickable {
                                                    viewModel.identifyFromSampleUrl(item.imageUrl, item.ref, context)
                                                },
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = ForestSurfaceVariant)
                                        ) {
                                            Column {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(105.dp)
                                                ) {
                                                    AsyncImage(
                                                        model = item.imageUrl,
                                                        contentDescription = item.name,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                                                                )
                                                            )
                                                    )
                                                    Text(
                                                        text = "LOAD PATTERN",
                                                        color = MossyAccent,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 9.sp,
                                                        letterSpacing = 1.sp,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(8.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text(
                                                        text = item.name,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        color = LightPlumage
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = item.description,
                                                        color = MutedPlumage,
                                                        fontSize = 11.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        lineHeight = 14.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ACTIVE STATUS RENDERER (Loading / Success Result / Error Box)
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AnimatedVisibility(
                                    visible = uiState != DuckUiState.Idle,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp)
                                    ) {
                                        when (val state = uiState) {
                                            is DuckUiState.Loading -> {
                                                // Majestic Pulsing Loading Card
                                                PulsingLoadingBanner()
                                            }
                                            is DuckUiState.Success -> {
                                                // Rich Result Visualizer Card
                                                SuccessResultCard(
                                                    result = state.result,
                                                    localImagePath = state.localImagePath,
                                                    onDismiss = { viewModel.resetUiState() }
                                                )
                                            }
                                            is DuckUiState.Error -> {
                                                // Clear Descriptive Error Panel
                                                ErrorPanel(
                                                    message = state.message,
                                                    onRetryReset = { viewModel.resetUiState() }
                                                )
                                            }
                                            else -> {}
                                        }
                                    }
                                }
                             }
                        }
                    }
                }

                1 -> { // 'MY SIGHTINGS' FIELD LOGBOOK TAB
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        // Header with Add Sighting button and clear button
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "FIELD SIGHTINGS ARCHIVE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MossyAccent,
                                letterSpacing = 0.5.sp
                            )
                            
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { isAddingSighting = !isAddingSighting },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isAddingSighting) TrackerRed else MossyAccent,
                                        contentColor = MossyAccentDarkText
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAddingSighting) Icons.Default.Close else Icons.Default.Add,
                                        contentDescription = "Toggle Form",
                                        tint = if (isAddingSighting) Color.White else MossyAccentDarkText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isAddingSighting) "Cancel" else "Log Sighting",
                                        color = if (isAddingSighting) Color.White else MossyAccentDarkText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (previousSightings.isNotEmpty()) {
                                    IconButton(
                                        onClick = { showClearSightingsConfirm = true },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(ForestSurface, RoundedCornerShape(10.dp))
                                            .border(1.dp, TrackerRed.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteSweep,
                                            contentDescription = "Clear All Sightings",
                                            tint = TrackerRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Sighting Creator Expanded Form Panel with Gradients
                        AnimatedVisibility(
                            visible = isAddingSighting,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                                    .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(20.dp)),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = ForestSurface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(ForestSurface, ForestSubCard.copy(alpha = 0.7f))
                                            )
                                        )
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "RECORD WATERFOWL OBSERVATION",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        color = MossyAccent,
                                        letterSpacing = 1.sp
                                    )

                                    TextField(
                                        value = sightingSpecies,
                                        onValueChange = { sightingSpecies = it },
                                        placeholder = { Text("Species Name (e.g. Mallard, Teal)", color = MutedPlumage, fontSize = 12.sp) },
                                        modifier = Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(10.dp)),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = ForestSubCard,
                                            unfocusedContainerColor = ForestSubCard,
                                            focusedTextColor = LightPlumage,
                                            unfocusedTextColor = LightPlumage,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        singleLine = true
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TextField(
                                            value = sightingDate,
                                            onValueChange = { sightingDate = it },
                                            label = { Text("Date", color = MossyAccent, fontSize = 9.sp) },
                                            modifier = Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(10.dp)),
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = ForestSubCard,
                                                unfocusedContainerColor = ForestSubCard,
                                                focusedTextColor = LightPlumage,
                                                unfocusedTextColor = LightPlumage,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent
                                            ),
                                            singleLine = true
                                        )

                                        TextField(
                                            value = sightingTime,
                                            onValueChange = { sightingTime = it },
                                            label = { Text("Time", color = MossyAccent, fontSize = 9.sp) },
                                            modifier = Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(10.dp)),
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = ForestSubCard,
                                                unfocusedContainerColor = ForestSubCard,
                                                focusedTextColor = LightPlumage,
                                                unfocusedTextColor = LightPlumage,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent
                                            ),
                                            singleLine = true
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TextField(
                                            value = sightingGps,
                                            onValueChange = { sightingGps = it },
                                            label = { Text("GPS Coordinates", color = MossyAccent, fontSize = 9.sp) },
                                            modifier = Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(10.dp)),
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = ForestSubCard,
                                                unfocusedContainerColor = ForestSubCard,
                                                focusedTextColor = LightPlumage,
                                                unfocusedTextColor = LightPlumage,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent
                                            ),
                                            singleLine = true
                                        )

                                        Button(
                                            onClick = {
                                                val rLat = 44.9 + (Math.random() * 0.4)
                                                val rLon = -93.3 - (Math.random() * 0.4)
                                                sightingGps = String.format(Locale.US, "Lat: %.4f, Lon: %.4f", rLat, rLon)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = ForestSubCard),
                                            border = BorderStroke(1.dp, MossyAccent.copy(alpha = 0.2f)),
                                            modifier = Modifier.height(50.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MyLocation,
                                                contentDescription = "Mock Location",
                                                tint = MossyAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // Upload or preset picture chooser
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "ATTACH SPECIMEN PHOTOGRAPH (OPTIONAL)",
                                            color = MutedPlumage,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = {
                                                    sightingPhotoLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = ForestSubCard),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(Icons.Default.CloudUpload, null, tint = MossyAccent, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Pick Photo", color = LightPlumage, fontSize = 11.sp)
                                            }

                                            // Quick preset selection buttons for simulation ease!
                                            Text("Presets:", color = MutedPlumage, fontSize = 10.sp)
                                            listOf("Mallard", "Wood Duck", "Mandarin").forEach { label ->
                                                val targetUrl = when (label) {
                                                    "Mallard" -> "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg"
                                                    "Wood Duck" -> "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg"
                                                    else -> "https://upload.wikimedia.org/wikipedia/commons/9/99/Aix_galericulata_-_Mandarin_duck_-_%D7%9E%D7%A0%D7%93%D7%A8%D7%99%D7%9F_%D7%A1%D7%99%D7%A0%D7%99.jpg"
                                                }
                                                Surface(
                                                    modifier = Modifier
                                                        .clickable { sightingImageUri = targetUrl }
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(if (sightingImageUri == targetUrl) MossyAccent.copy(alpha = 0.2f) else ForestSubCard)
                                                        .border(1.dp, if (sightingImageUri == targetUrl) MossyAccent else Color.Transparent, RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                ) {
                                                    Text(label, color = if (sightingImageUri == targetUrl) MossyAccent else LightPlumage, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        if (sightingImageUri != null) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Check, null, tint = MossyAccent, modifier = Modifier.size(12.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Photo attached successfully", color = MossyAccent, fontSize = 10.sp)
                                            }
                                        }
                                    }

                                    TextField(
                                        value = sightingNotes,
                                        onValueChange = { sightingNotes = it },
                                        placeholder = { Text("Enter personal field observer notes (e.g., swimming patterns, weather conditions)...", color = MutedPlumage, fontSize = 12.sp) },
                                        modifier = Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(10.dp)),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = ForestSubCard,
                                            unfocusedContainerColor = ForestSubCard,
                                            focusedTextColor = LightPlumage,
                                            unfocusedTextColor = LightPlumage,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        maxLines = 4
                                    )

                                    Button(
                                        onClick = {
                                            if (sightingSpecies.isNotBlank()) {
                                                viewModel.addSighting(
                                                    speciesName = sightingSpecies,
                                                    date = sightingDate,
                                                    time = sightingTime,
                                                    gps = sightingGps,
                                                    notes = sightingNotes,
                                                    imagePath = sightingImageUri
                                                )
                                                // Reset and collapse
                                                sightingSpecies = ""
                                                sightingNotes = ""
                                                sightingImageUri = null
                                                isAddingSighting = false
                                                Toast.makeText(context, "Sighting committed to offline logbook", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Please specify a species", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MossyAccent, contentColor = MossyAccentDarkText)
                                    ) {
                                        Text("COMMIT FIELD REPORT", fontWeight = FontWeight.Black, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        // Listing previous user-made sightings
                        if (previousSightings.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPasteSearch,
                                        contentDescription = "Empty Journal",
                                        tint = MossyAccent.copy(alpha = 0.15f),
                                        modifier = Modifier.size(100.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "SIGHTINGS ARCHIVE EMPTY",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = LightPlumage,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Log observations manually using the 'Log Sighting' tool above to record visual, GPS, and date records.",
                                        color = MutedPlumage,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(previousSightings, key = { it.id }) { sighting ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .shadow(2.dp, RoundedCornerShape(20.dp))
                                                .clickable { activeDetailSighting = sighting },
                                            colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                            shape = RoundedCornerShape(20.dp),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f))
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Photo thumbnail
                                                Box(
                                                    modifier = Modifier
                                                        .size(70.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(ForestSubCard)
                                                        .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (sighting.imagePath != null) {
                                                        AsyncImage(
                                                            model = sighting.imagePath,
                                                            contentDescription = sighting.speciesName,
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    } else {
                                                        Icon(Icons.Default.Photo, null, tint = MossyAccent.copy(alpha = 0.4f), modifier = Modifier.size(24.dp))
                                                    }
                                                }

                                                Spacer(modifier = Modifier.width(14.dp))

                                                // Body Sighting text briefing
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sighting.speciesName, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = LightPlumage)
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                                                        Icon(Icons.Default.MyLocation, "Location Pin", tint = MossyAccent, modifier = Modifier.size(11.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(sighting.gpsLocation, fontSize = 11.sp, color = MutedPlumage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.CalendarToday, "Timestamp", tint = MutedPlumage, modifier = Modifier.size(10.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("${sighting.dateString} · ${sighting.timeString}", fontSize = 10.sp, color = MutedPlumage)
                                                    }
                                                }

                                                // Trash/Delete Button
                                                IconButton(onClick = { viewModel.deleteSighting(sighting.id) }) {
                                                    Icon(Icons.Default.Delete, "Discard Sighting", tint = TrackerRed.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                2 -> { // WATERFOWL ENCYCLOPEDIA TAB
                    var searchEncyclopediaQuery by remember { mutableStateOf("") }
                    val filteredEncyclopedia = encyclopediaList.filter {
                        it.commonName.contains(searchEncyclopediaQuery, ignoreCase = true) ||
                        it.scientificName.contains(searchEncyclopediaQuery, ignoreCase = true)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "AVIAN RESEARCH LIBRARY",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MossyAccent,
                            letterSpacing = 0.5.sp
                        )

                        // Real-time Search catalog query filter
                        TextField(
                            value = searchEncyclopediaQuery,
                            onValueChange = { searchEncyclopediaQuery = it },
                            placeholder = { Text("Filter species database...", color = MutedPlumage, fontSize = 12.sp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = ForestSurface,
                                unfocusedContainerColor = ForestSurface,
                                disabledContainerColor = ForestSurface,
                                focusedTextColor = LightPlumage,
                                unfocusedTextColor = LightPlumage,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            leadingIcon = {
                                Icon(Icons.Default.Search, "Search", tint = MossyAccent, modifier = Modifier.size(20.dp))
                            },
                            trailingIcon = {
                                if (searchEncyclopediaQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchEncyclopediaQuery = "" }) {
                                        Icon(Icons.Default.Close, "Clear", tint = MutedPlumage, modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true
                        )

                        if (filteredEncyclopedia.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.MenuBook, null, tint = MossyAccent.copy(alpha = 0.15f), modifier = Modifier.size(80.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("No matching bird cataloged.", color = LightPlumage, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredEncyclopedia) { duck ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { activeDetailEncyclopedia = duck },
                                        shape = RoundedCornerShape(20.dp),
                                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Photo Avatar
                                            Box(
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                                            ) {
                                                AsyncImage(
                                                    model = duck.imageUrl,
                                                    contentDescription = duck.commonName,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(14.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(duck.commonName, fontWeight = FontWeight.Black, color = LightPlumage, fontSize = 17.sp)
                                                Text(duck.scientificName, fontStyle = FontStyle.Italic, color = MutedPlumage, fontSize = 12.sp)
                                                
                                                Spacer(modifier = Modifier.height(4.dp))
                                                
                                                // Conservation badge
                                                Surface(
                                                    color = when (duck.conservationStatus) {
                                                        "Least Concern" -> MossyAccent.copy(alpha = 0.1f)
                                                        "Vulnerable" -> SunsetGold.copy(alpha = 0.1f)
                                                        else -> TrackerRed.copy(alpha = 0.1f)
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(1.dp, when (duck.conservationStatus) {
                                                        "Least Concern" -> MossyAccent.copy(alpha = 0.2f)
                                                        "Vulnerable" -> SunsetGold.copy(alpha = 0.2f)
                                                        else -> TrackerRed.copy(alpha = 0.2f)
                                                    })
                                                ) {
                                                    Text(
                                                        text = duck.conservationStatus.uppercase(Locale.getDefault()),
                                                        color = when (duck.conservationStatus) {
                                                            "Least Concern" -> MossyAccent
                                                            "Vulnerable" -> SunsetGold
                                                            else -> TrackerRed
                                                        },
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Icon(
                                                imageVector = Icons.Default.ArrowForwardIos,
                                                contentDescription = "Details",
                                                tint = MutedPlumage.copy(alpha = 0.5f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> { // TACTICAL PEER DISCUSSION BOARD (COMMUNITY FORUM)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Header with Post Toggle button
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "OUTPOST FORUM SIGNAL CHANNELS",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MossyAccent,
                                letterSpacing = 0.5.sp
                            )

                            Button(
                                onClick = { isPostingForum = !isPostingForum },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isPostingForum) TrackerRed else MossyAccent,
                                    contentColor = MossyAccentDarkText
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPostingForum) Icons.Default.Close else Icons.Default.Share,
                                    contentDescription = "Toggle Posting Form",
                                    tint = if (isPostingForum) Color.White else MossyAccentDarkText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPostingForum) "Cancel" else "Broadcast Signal",
                                    color = if (isPostingForum) Color.White else MossyAccentDarkText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Broadcast Signal Expandable Form Panel
                        AnimatedVisibility(
                            visible = isPostingForum,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(18.dp)),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = ForestSurface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("BROADCAST OBSERVATION SIGNAL", color = MossyAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                                    
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextField(
                                            value = forumAuthor,
                                            onValueChange = { forumAuthor = it },
                                            placeholder = { Text("Observer Handle (Name)", color = MutedPlumage, fontSize = 11.sp) },
                                            modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)),
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = ForestSubCard,
                                                unfocusedContainerColor = ForestSubCard,
                                                focusedTextColor = LightPlumage,
                                                unfocusedTextColor = LightPlumage,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent
                                            ),
                                            singleLine = true
                                        )

                                        TextField(
                                            value = forumGps,
                                            onValueChange = { forumGps = it },
                                            placeholder = { Text("Local Fix Coordinates", color = MutedPlumage, fontSize = 11.sp) },
                                            modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)),
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = ForestSubCard,
                                                unfocusedContainerColor = ForestSubCard,
                                                focusedTextColor = LightPlumage,
                                                unfocusedTextColor = LightPlumage,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent
                                            ),
                                            singleLine = true
                                        )
                                    }

                                    // Classify Help checkbox
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(ForestSubCard).padding(horizontal = 8.dp, vertical = 4.dp).clickable { forumHelpNeeded = !forumHelpNeeded }
                                    ) {
                                        Checkbox(
                                            checked = forumHelpNeeded,
                                            onCheckedChange = { forumHelpNeeded = it },
                                            colors = CheckboxDefaults.colors(checkedColor = MossyAccent, uncheckedColor = MutedPlumage)
                                        )
                                        Text("Request Classifying Help from Peer Scouts", color = LightPlumage, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    if (!forumHelpNeeded) {
                                        TextField(
                                            value = forumSpecies,
                                            onValueChange = { forumSpecies = it },
                                            placeholder = { Text("Species Name (e.g. Harlequin Duck)", color = MutedPlumage, fontSize = 12.sp) },
                                            modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp)),
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = ForestSubCard,
                                                unfocusedContainerColor = ForestSubCard,
                                                focusedTextColor = LightPlumage,
                                                unfocusedTextColor = LightPlumage,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent
                                            ),
                                            singleLine = true
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Select Picture Attachment
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                forumPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ForestSubCard),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Default.CloudUpload, null, tint = MossyAccent, modifier = Modifier.size(13.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Set Image", color = LightPlumage, fontSize = 10.sp)
                                        }

                                        Text("Select Preset:", color = MutedPlumage, fontSize = 10.sp)
                                        listOf("Mallard", "Wood", "Mandarin").forEach { tag ->
                                            val tUrl = when (tag) {
                                                "Mallard" -> "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg"
                                                "Wood" -> "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg"
                                                else -> "https://upload.wikimedia.org/wikipedia/commons/9/99/Aix_galericulata_-_Mandarin_duck_-_%D7%9E%D7%A0%D7%93%D7%A8%D7%99%D7%9F_%D7%A1%D7%99%D7%A0%D7%99.jpg"
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .clickable { forumImageUri = tUrl }
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (forumImageUri == tUrl) MossyAccent.copy(alpha = 0.2f) else ForestSubCard)
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            ) {
                                                Text(tag, color = if (forumImageUri == tUrl) MossyAccent else LightPlumage, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    TextField(
                                        value = forumDescription,
                                        onValueChange = { forumDescription = it },
                                        placeholder = { Text("Write a description or detail your classification doubts...", color = MutedPlumage, fontSize = 12.sp) },
                                        modifier = Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(8.dp)),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = ForestSubCard,
                                            unfocusedContainerColor = ForestSubCard,
                                            focusedTextColor = LightPlumage,
                                            unfocusedTextColor = LightPlumage,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        )
                                    )

                                    Button(
                                        onClick = {
                                            if (forumDescription.isNotBlank()) {
                                                viewModel.createForumPost(
                                                    author = forumAuthor,
                                                    species = forumSpecies,
                                                    description = forumDescription,
                                                    imageUri = forumImageUri,
                                                    gps = forumGps,
                                                    isHelpRequested = forumHelpNeeded
                                                )
                                                // Reset and collapse
                                                forumSpecies = ""
                                                forumDescription = ""
                                                forumImageUri = null
                                                isPostingForum = false
                                                Toast.makeText(context, "Sighting signal broadcasted to Outpost Forum", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Write a post description first", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(42.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MossyAccent, contentColor = MossyAccentDarkText),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("TRANSMIT SIGNAL FEED", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // Listing of available forum posts
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(forumPosts, key = { it.id }) { post ->
                                val isMutedByModerator = post.reportCount > 0

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 1.dp,
                                            color = if (isMutedByModerator) TrackerRed.copy(alpha = 0.4f) else if (post.isHelpRequested) SunsetGold.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.05f),
                                            shape = RoundedCornerShape(22.dp)
                                        ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isMutedByModerator) TrackerRedBg.copy(alpha = 0.6f) else ForestSurface
                                    ),
                                    shape = RoundedCornerShape(22.dp)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        // Card Header Details
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier.size(32.dp).clip(CircleShape).background(ForestSubCard).border(1.dp, MossyAccent.copy(alpha = 0.3f), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Default.Waves, null, tint = MossyAccent, modifier = Modifier.size(14.dp))
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(post.authorName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = LightPlumage)
                                                    Text(
                                                        text = SimpleDateFormat("MMM dd · hh:mm a", Locale.getDefault()).format(Date(post.timestamp)),
                                                        fontSize = 10.sp,
                                                        color = MutedPlumage
                                                    )
                                                }
                                            }

                                            // Help Requested outline tag
                                            if (isMutedByModerator) {
                                                Surface(
                                                    color = TrackerRed.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, TrackerRed)
                                                ) {
                                                    Text("MODERATION FLAG", color = TrackerRed, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                                }
                                            } else if (post.isHelpRequested) {
                                                Surface(
                                                    color = SunsetGold.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, SunsetGold)
                                                ) {
                                                    Text("HELP CLASSIFY", color = SunsetGold, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                                }
                                            } else {
                                                Surface(
                                                    color = MossyAccent.copy(alpha = 0.08f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, MossyAccent.copy(alpha = 0.2f))
                                                ) {
                                                    Text(post.speciesName.uppercase(Locale.getDefault()), color = MossyAccent, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                                }
                                            }
                                        }

                                        // Sighting Image inside post
                                        if (post.imageUri != null) {
                                            Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                                                AsyncImage(
                                                    model = post.imageUri,
                                                    contentDescription = "Forum Image Attachment",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                                                )
                                                if (post.gpsLocation != null) {
                                                    Row(
                                                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(Icons.Default.MyLocation, null, tint = MossyAccent, modifier = Modifier.size(10.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(post.gpsLocation, color = LightPlumage, fontSize = 9.sp)
                                                    }
                                                }
                                            }
                                        }

                                        // Body text description block
                                        Text(
                                            text = post.description,
                                            color = LightPlumage,
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp,
                                            modifier = Modifier.padding(top = 10.dp, start = 14.dp, end = 14.dp, bottom = 10.dp)
                                        )

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Sighting Post Admin Moderation dashboard OR Normal Scout control row
                                        if (isMutedByModerator) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().background(TrackerRedBg.copy(alpha = 0.8f)).padding(horizontal = 14.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Spam flag detected by forum members.", color = LightPlumage, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    TextButton(
                                                        onClick = { viewModel.createForumPost(post.authorName, post.speciesName, post.description, post.imageUri, post.gpsLocation, post.isHelpRequested) // repost/clone without flag
                                                                  viewModel.deleteForumPost(post.id) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                                    ) {
                                                        Text("APPROVE/CLEAR", color = MossyAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    TextButton(
                                                        onClick = { viewModel.deleteForumPost(post.id) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                                    ) {
                                                        Text("PURGE POST", color = TrackerRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                TextButton(
                                                    onClick = { activePostComments = post }
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Comment, null, tint = MossyAccent, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Review Discussions Map", color = MossyAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.5.sp)
                                                    }
                                                }

                                                // Flag button for basic moderation
                                                IconButton(
                                                    onClick = {
                                                        viewModel.reportForumPost(post.id)
                                                        Toast.makeText(context, "Sighting flagged for peer moderator review", Toast.LENGTH_SHORT).show()
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Flag, "Report Sighting", tint = MutedPlumage.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> { // DUCK GAME SIMULATOR
                    com.example.ui.DuckSimulatorScreen()
                }
            }
        }
    }

    // --- Sighting Detail Dialog ---
    activeDetailSighting?.let { sighting ->
        Dialog(onDismissRequest = { activeDetailSighting = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .shadow(12.dp, RoundedCornerShape(24.dp))
                    .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                        if (sighting.imagePath != null) {
                            AsyncImage(
                                model = sighting.imagePath,
                                contentDescription = sighting.speciesName,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize().background(ForestSubCard), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Photo, null, tint = MossyAccent.copy(alpha = 0.3f), modifier = Modifier.size(42.dp))
                            }
                        }
                        IconButton(
                            onClick = { activeDetailSighting = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                .size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, "Close", tint = MossyAccent, modifier = Modifier.size(18.dp))
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))))
                        
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                            Text(sighting.speciesName, color = MossyAccent, fontSize = 24.sp, fontWeight = FontWeight.Black)
                            Text("FIELD REPORT OBSERVATION", color = MutedPlumage, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }

                    LazyColumn(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            DetailBlock(title = "DATE & TIME ACQUIRED", content = "${sighting.dateString} at ${sighting.timeString}", icon = Icons.Outlined.CalendarToday)
                        }
                        item {
                            DetailBlock(title = "TACTICAL GPS COORDINATES", content = sighting.gpsLocation, icon = Icons.Outlined.MyLocation)
                        }
                        item {
                            DetailBlock(title = "FIELD OBSERVER NOTES", content = sighting.notes.ifBlank { "No physical characteristics logged." }, icon = Icons.Outlined.EditNote)
                        }
                    }
                }
            }
        }
    }

    // --- Encyclopedia Detail Dialog ---
    activeDetailEncyclopedia?.let { duck ->
        EncyclopediaDetailDialog(
            duck = duck,
            onDismiss = { activeDetailEncyclopedia = null }
        )
    }

    // --- Comment discussions overlay Dialog ---
    activePostComments?.let { post ->
        ForumCommentDialog(
            post = post,
            viewModel = viewModel,
            onDismiss = { activePostComments = null }
        )
    }

    // --- Detail Overlay Dialog ---
    activeDetailScan?.let { scan ->
        JournalDetailDialog(
            scan = scan,
            onDismiss = { activeDetailScan = null }
        )
    }

    // --- Clear All Scans Confirmation Dialog ---
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = ForestSurface,
            title = {
                Text(
                    text = "PURGE SPECIES ARCHIVE?",
                    color = TrackerRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 0.5.sp
                )
            },
            text = {
                Text(
                    text = "This action deletes all cached catalog entries from local flash memory. This cannot be undone.",
                    color = LightPlumage,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearJournal()
                        showClearConfirm = false
                        Toast.makeText(context, "Archive purged", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("PURGE ALL", color = TrackerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("CANCEL", color = MutedPlumage, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // --- Clear All Sightings Confirmation Dialog ---
    if (showClearSightingsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearSightingsConfirm = false },
            containerColor = ForestSurface,
            title = {
                Text(
                    text = "PURGE SIGHTINGS ARCHIVE?",
                    color = TrackerRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 0.5.sp
                )
            },
            text = {
                Text(
                    text = "This action permanently deletes all custom sightings from local memory. This cannot be undone.",
                    color = LightPlumage,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearSightings()
                        showClearSightingsConfirm = false
                        Toast.makeText(context, "Sightings archive purged", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("PURGE SIGHTINGS", color = TrackerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSightingsConfirm = false }) {
                    Text("CANCEL", color = MutedPlumage, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

// --- Composable: PulsingLoadingBanner ---
@Composable
fun PulsingLoadingBanner() {
    val infiniteTransition = rememberInfiniteTransition(label = "RadarLoading")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseText"
    )

    val labels = listOf(
        "Ping satellite telemetry uplink...",
        "Resolving digital plumage properties...",
        "Consulting acoustic avian databases...",
        "Formatting diagnostic taxonomy report..."
    )
    var activeLabelIndex by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1800)
            activeLabelIndex = (activeLabelIndex + 1) % labels.size
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp))
            .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(85.dp)
                    .clip(CircleShape)
                    .background(ForestSubCard)
                    .border(1.dp, MossyAccent.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MossyAccent,
                    modifier = Modifier.size(62.dp),
                    strokeWidth = 3.dp
                )
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Tactical Processing",
                    tint = MossyAccent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "TAXONOMY ANALYSIS PROGRESS INDEX",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MutedPlumage,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = labels[activeLabelIndex],
                color = MossyAccent.copy(alpha = pulseAlpha),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

// --- Composable: SuccessResultCard ---
@Composable
fun SuccessResultCard(
    result: DuckResult,
    localImagePath: String,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp))
            .border(1.5.dp, MossyAccent.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column {
            // Header Color band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ForestSubCard)
                    .border(
                        BorderStroke(0.5.dp, Color.White.copy(alpha = 0.05f)),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Success",
                            tint = MossyAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SPECIMEN MATCH VERIFIED",
                            color = MossyAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(28.dp)
                            .background(Color.White.copy(alpha = 0.05f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = LightPlumage,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(18.dp)) {
                // Image + Core Bio Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(95.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    ) {
                        AsyncImage(
                            model = File(localImagePath),
                            contentDescription = "Identified Duck",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = result.speciesName,
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp,
                            color = MossyAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = result.scientificName,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp,
                            color = MutedPlumage,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Confidence Indicator Pill
                        Surface(
                            color = MossyAccent.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MossyAccent.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                              ) {
                                Icon(
                                    imageVector = Icons.Filled.Insights,
                                    contentDescription = "Confidence",
                                    tint = MossyAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${result.confidenceScore}% Accurately Confident",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MossyAccent
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                Spacer(modifier = Modifier.height(14.dp))

                // Bio Description section
                Text(
                    text = "SPECIMEN BRIEFING",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MossyAccent,
                    letterSpacing = 1.sp
                )
                Text(
                    text = result.description,
                    fontSize = 12.sp,
                    color = LightPlumage,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                // Habitat + Diet Grid
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NATURAL HABITAT",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MossyAccent,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = result.habitat,
                            fontSize = 12.sp,
                            color = LightPlumage,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DIET & COGNITION",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MossyAccent,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = result.diet,
                            fontSize = 12.sp,
                            color = LightPlumage,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tactical Fact Glow Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ForestSubCard)
                        .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = "Fun Fact",
                                tint = MossyAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "FIELD INTEL",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MossyAccent,
                                letterSpacing = 1.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = result.funFact,
                            fontSize = 11.5.sp,
                            color = LightPlumage,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }
    }
}

// --- Composable: ErrorPanel ---
@Composable
fun ErrorPanel(
    message: String,
    onRetryReset: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp))
            .border(1.dp, TrackerRed.copy(alpha = 0.3f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = TrackerRedBg),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Error,
                contentDescription = "Telemetry Failed",
                tint = TrackerRed,
                modifier = Modifier.size(42.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "TELEMETRY LINK FAILURE",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TrackerRed,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = message,
                fontSize = 12.sp,
                color = LightPlumage,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onRetryReset,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MossyAccent,
                    contentColor = MossyAccentDarkText
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Dismiss & Realign Scope",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

// --- Composable: JournalEntryCard ---
@Composable
fun JournalEntryCard(
    scan: DuckScan,
    onViewDetails: () -> Unit,
    onDelete: () -> Unit
) {
    var expandedDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(20.dp))
            .clickable { onViewDetails() },
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rounded Local Photo
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            ) {
                AsyncImage(
                    model = File(scan.imagePath),
                    contentDescription = scan.speciesName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Body information
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scan.speciesName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = LightPlumage
                )
                Text(
                    text = scan.scientificName,
                    fontStyle = FontStyle.Italic,
                    fontSize = 12.sp,
                    color = MutedPlumage
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Date",
                        tint = MossyAccent,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = SimpleDateFormat("MMM dd, yyyy · hh:mm a", Locale.getDefault()).format(Date(scan.timestamp)),
                        fontSize = 10.sp,
                        color = MutedPlumage
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Option Actions
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Confidence Stamp
                Surface(
                    color = MossyAccent.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MossyAccent.copy(alpha = 0.2f))
                ) {
                    Text(
                        text = "${scan.confidenceScore}% Acc",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MossyAccent
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Mini Delete trigger
                IconButton(onClick = { expandedDelete = true }) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete",
                        tint = TrackerRed.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (expandedDelete) {
        AlertDialog(
            onDismissRequest = { expandedDelete = false },
            containerColor = ForestSurface,
            title = {
                Text(
                    text = "DELETE SCAN ENTRY?",
                    color = TrackerRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 0.5.sp
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently discard the observation stats for ${scan.speciesName} from local memory?",
                    color = LightPlumage,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        expandedDelete = false
                    }
                ) {
                    Text("DELETE RECORD", color = TrackerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { expandedDelete = false }) {
                    Text("CANCEL", color = MutedPlumage, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

// --- Composable: JournalDetailDialog ---
@Composable
fun JournalDetailDialog(
    scan: DuckScan,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp))
                .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = ForestSurface),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Majestic Banner of Selected Duck Photo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    AsyncImage(
                        model = File(scan.imagePath),
                        contentDescription = scan.speciesName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    // Top close button
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            .size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MossyAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Bottom subtle gradient shade
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = scan.speciesName,
                            color = MossyAccent,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = scan.scientificName,
                            color = MutedPlumage,
                            fontSize = 14.sp,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Dialogue Content Text
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        DetailBlock(title = "SPECIMEN DESCRIPTION", content = scan.description, icon = Icons.Outlined.Info)
                    }
                    item {
                        DetailBlock(title = "NATURAL HABITAT", content = scan.habitat, icon = Icons.Outlined.Landscape)
                    }
                    item {
                        DetailBlock(title = "FEEDING & DIET", content = scan.diet, icon = Icons.Outlined.Restaurant)
                    }
                    item {
                        // Fun Fact Block
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ForestSubCard)
                                .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Lightbulb,
                                        contentDescription = "Fact",
                                        tint = MossyAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "FIELD TRIVIA KNOWLEDGE",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MossyAccent,
                                        letterSpacing = 1.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = scan.funFact,
                                    fontSize = 11.5.sp,
                                    color = LightPlumage,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailBlock(
    title: String,
    content: String,
    icon: ImageVector
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MossyAccent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = MossyAccent,
                letterSpacing = 1.sp
            )
        }
        Text(
            text = content,
            fontSize = 12.sp,
            color = LightPlumage,
            modifier = Modifier.padding(start = 21.dp, top = 3.dp),
            lineHeight = 16.sp
        )
    }
}

// --- Dynamic Models Representing Sample Preset Ducks ---
data class SampleDuckItem(
    val name: String,
    val ref: String,
    val imageUrl: String,
    val description: String
)

@Composable
fun TabButton(
    modifier: Modifier = Modifier,
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) MossyAccent else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "tabBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MossyAccentDarkText else MutedPlumage,
        animationSpec = tween(durationMillis = 200),
        label = "tabContent"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(backgroundColor)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

// --- Encyclopedia Models & static database ---
data class EncyclopediaDuck(
    val commonName: String,
    val scientificName: String,
    val appearance: String,
    val habitat: String,
    val diet: String,
    val migration: String,
    val conservationStatus: String,
    val funFacts: List<String>,
    val imageUrl: String
)

val encyclopediaList = listOf(
    EncyclopediaDuck(
        commonName = "Mallard",
        scientificName = "Anas platyrhynchos",
        appearance = "Drakes feature a shimmering bottle-green head, bright yellow beak, and steel-blue speculum wing bars bordered by black and white. Females have mottled brown plumage with orange beak highlights.",
        habitat = "Highly adaptable; inhabits almost any freshwater wetland, lake, marsh, public park, and agricultural pool.",
        diet = "Omnivorous dabbler. Forages on aquatic vegetation, seeds, small invertebrates, insects, and grains.",
        migration = "Warm-temperate or cold-subarctic migratory. Travels in massive V-formations to southerly wintering waters.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "Feeds as a 'dabbler' by tipping face-down in shallow water with its tail pointing straight up to nibble submerged vegetation.",
            "Features a specialized oil gland near the tail base that coats feathers in a completely waterproof shield."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg"
    ),
    EncyclopediaDuck(
        commonName = "Wood Duck",
        scientificName = "Aix sponsa",
        appearance = "Slicked-back head crest with vivid white stripes, dark green/purple iridescent crown, rich chestnut-red breast patterned with white stars, and gold flank panels.",
        habitat = "Wooded swamps, river forest ponds, and shallow lakes with overhanging tree branches.",
        diet = "Acorns, seeds, berries, wild grapes, emerging aquatic insects, and water snails.",
        migration = "Semi-migratory. Northern populations fly south in compact tight flocks during late autumn.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "Equipped with strong sharp claws on its webbed toes, letting it confidently grip tree limbs and climb tree trunks.",
            "Fledgling ducklings must take a blind 'leap of faith' from nesting boxes up to 50 feet high down to the forest floor, landing completely uninjured."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg"
    ),
    EncyclopediaDuck(
        commonName = "Mandarin Duck",
        scientificName = "Aix galericulata",
        appearance = "Spectacular deep-orange facial sideburns, prominent orange fan-like wing sails, dark bronze-green back, white eyebrow lines, and an iridescent rainbow crest.",
        habitat = "High mountain valleys, densely forested river banks, and shallow marsh lakes native to East Asia.",
        diet = "Pin acorns, aquatic plants, land snails, small field worms, and millet seeds.",
        migration = "Migrates from northern Asian breeding territories to warmer river deltas in Eastern China and Japan.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "Mandarin ducks form lifelong monogamous pair bonds, serving as traditional Asian symbols of love and marriage fidelity.",
            "Like their wood duck relatives, Mandarin hens nest in elevated hollow tree branches rather than on the ground."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/9/99/Aix_galericulata_-_Mandarin_duck_-_%D7%9E%D7%A0%D7%93%D7%A8%D7%99%D7%9F_%D7%A1%D7%99%D7%A0%D7%99.jpg"
    ),
    EncyclopediaDuck(
        commonName = "Harlequin Duck",
        scientificName = "Histrionicus histrionicus",
        appearance = "Striking deep-slate blue body heavily accented with white circular bands, collar rings, crescent facial highlights, and rich chestnut-red flanks.",
        habitat = "Rocky coastal shorelines, sea cliffs, offshore wave reefs, and rushing glacial mountain streams.",
        diet = "Subaquatic insect larvae, sea snails, limpets, sand fleas, crabs, and kelp weeds.",
        migration = "Altitudinal immigrant, moving down from turbulent high-altitude summer rivers straight into maritime coastal waves for wintering.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "Thrives in turbulent whitewater rapids and pounding ocean waves that would easily crush other bird species against sea cliffs.",
            "Has a reinforced bone structure and high bone density which act as shock absorbers against rocky wave impacts."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/a/af/Histrionicus_histrionicus_ad_m_01_cropped.jpg"
    ),
    EncyclopediaDuck(
        commonName = "King Eider",
        scientificName = "Somateria spectabilis",
        appearance = "Large robust arctic sea duck. Drake has a flat glowing orange-yellow bill shield, pale blue head crown, mint-green cheeks, black wing sails, and cream chest.",
        habitat = "Remote arctic tundra tundra pools for breeding; deep ice-free ocean channels and subarctic seas.",
        diet = "Sea urchins, starfish, marine mollusks, and subaquatic sea snails.",
        migration = "Extreme arctic high-migrant. Flies in enormous coastal flocks over cold subarctic waters.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "Capable of diving to extreme depths of up to 180 feet below sea levels in freezing oceans to pull starfish from the seabed.",
            "Females line their sub-zero tundra nests with hyper-insulating breast down plucked from their own plumage."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/6/6f/King_Eider_Male_Somateria_spectabilis_1600px.jpg"
    ),
    EncyclopediaDuck(
        commonName = "Canvasback",
        scientificName = "Aythya valisineria",
        appearance = "Large diving duck with a sloping forehead, long black bill, rich chestnut-red head, bright ruby red eyes, and a sleek, chalk-white canvas-like back.",
        habitat = "Vast open prairie lakes, freshwater estuaries, and marsh lagoons.",
        diet = "Mainly subaquatic vegetation tuber bulbs (specifically wild celery), pondweed, and freshwater snails.",
        migration = "Migrates in giant wedge formations high in the upper atmosphere from Canadian prairies down to open bays.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "One of the fastest flying ducks in North America, clocked at speeds exceeding 70 miles per hour during strong winds.",
            "Its scientific name *valisineria* is named after wild celery, its absolute culinary item of choice."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/1/15/Canvasback_aythya_valisineria_m.jpg"
    ),
    EncyclopediaDuck(
        commonName = "Hooded Merganser",
        scientificName = "Lophodytes cucullatus",
        appearance = "Compact diving duck with a giant inflatable black-and-white fan crest on the head, bright yellow iris, white-barred black breast sides, and tawny-cinnamon flanks.",
        habitat = "Swift woodland rivers, swamp creeks, beaver ponds, and wooded estuary wetlands.",
        diet = "Small river fish, crayfish, river beetles, frogs, and underwater dragonfly nymphs.",
        migration = "Intermediate short-distance migrant, traveling towards coastlines when lakes freeze over.",
        conservationStatus = "Least Concern",
        funFacts = listOf(
            "The Hooded Merganser can compress or expand its head crest instantly, utilizing a white fan shape for mating displays.",
            "Has specialized third eyelids (nictitating membranes) that act as clear underwater goggles for pursuing quick fish."
        ),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/7/7a/Hooded_Merganser_Lophodytes_cucullatus_Male_1000px.jpg"
    )
)

// --- Composable: EncyclopediaDetailDialog ---
@Composable
fun EncyclopediaDetailDialog(
    duck: EncyclopediaDuck,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp))
                .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = ForestSurface),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Banner with gradient overlay
                Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                    AsyncImage(
                        model = duck.imageUrl,
                        contentDescription = duck.commonName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            .size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, "Close", tint = MossyAccent, modifier = Modifier.size(18.dp))
                    }
                    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))))
                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Text(duck.commonName, color = MossyAccent, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text(duck.scientificName, color = MutedPlumage, fontSize = 14.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
                    }
                }
                
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().padding(18.dp), 
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DetailBlock(title = "CONSERVATION STATUS", content = duck.conservationStatus, icon = Icons.Outlined.Verified)
                    }
                    item {
                        DetailBlock(title = "VISUAL APPEARANCE", content = duck.appearance, icon = Icons.Outlined.Info)
                    }
                    item {
                        DetailBlock(title = "NATURAL HABITAT", content = duck.habitat, icon = Icons.Outlined.Landscape)
                    }
                    item {
                        DetailBlock(title = "FEEDING & DIET", content = duck.diet, icon = Icons.Outlined.Restaurant)
                    }
                    item {
                        DetailBlock(title = "MIGRATION INFRASTRUCTURE", content = duck.migration, icon = Icons.Default.Navigation)
                    }
                    item {
                        // Display Trivia List
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ForestSubCard)
                                .border(1.dp, MossyAccent.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lightbulb, "Trivia", tint = MossyAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AVIAN TRIVIA REPORT", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MossyAccent, letterSpacing = 1.sp)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            duck.funFacts.forEachIndexed { idx, fact ->
                                Row(modifier = Modifier.padding(bottom = 6.dp)) {
                                    Text("• ", color = MossyAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(fact, color = LightPlumage, fontSize = 11.5.sp, lineHeight = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Composable: ForumCommentDialog ---
@Composable
fun ForumCommentDialog(
    post: com.example.data.ForumPost,
    viewModel: DuckViewModel,
    onDismiss: () -> Unit
) {
    val comments by viewModel.getCommentsForPost(post.id).collectAsState(initial = emptyList())
    var commentAuthor by remember { mutableStateOf("") }
    var commentText by remember { mutableStateOf("") }
    val context = LocalContext.current

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp))
                .border(1.dp, MossyAccent.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = ForestSurface),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PEER REVIEW FEEDBACK", color = MossyAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("Post by ${post.authorName}", color = LightPlumage, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp).background(Color.White.copy(alpha = 0.05f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, "Close", tint = MossyAccent, modifier = Modifier.size(16.dp))
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Comments List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (comments.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No peer suggestions yet. Be the first to classify!", color = MutedPlumage, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        items(comments) { comment ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ForestSubCard)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(comment.authorName.ifBlank { "Anonymous scout" }, color = MossyAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(comment.timestamp)), color = MutedPlumage, fontSize = 9.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        IconButton(
                                            onClick = { viewModel.deleteComment(comment.id) },
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, "Delete Comment", tint = TrackerRed.copy(alpha = 0.6f), modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(comment.content, color = LightPlumage, fontSize = 12.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                Spacer(modifier = Modifier.height(12.dp))

                // Adding comment input form
                Text("ADD YOUR CLASSIFICATION / REVIEW", color = MutedPlumage, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = commentAuthor,
                        onValueChange = { commentAuthor = it },
                        placeholder = { Text("Your Handle", color = MutedPlumage, fontSize = 11.sp) },
                        modifier = Modifier.weight(0.4f).height(44.dp).clip(RoundedCornerShape(8.dp)),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = ForestSubCard,
                            unfocusedContainerColor = ForestSubCard,
                            focusedTextColor = LightPlumage,
                            unfocusedTextColor = LightPlumage,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true
                    )
                    TextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text("Write comments or suggest species...", color = MutedPlumage, fontSize = 11.sp) },
                        modifier = Modifier.weight(0.6f).height(44.dp).clip(RoundedCornerShape(8.dp)),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = ForestSubCard,
                            unfocusedContainerColor = ForestSubCard,
                            focusedTextColor = LightPlumage,
                            unfocusedTextColor = LightPlumage,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true
                    )
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Button(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            viewModel.addComment(post.id, commentAuthor, commentText)
                            commentText = ""
                            Toast.makeText(context, "Feedback recorded", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MossyAccent, contentColor = MossyAccentDarkText)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Send, null, tint = MossyAccentDarkText, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Broadcast Review", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

