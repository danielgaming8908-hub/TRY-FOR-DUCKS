package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.sqrt
import kotlin.random.Random

// --- Local Palette Alignment to ensure compile safety ---
private val SimForestDarkBg = Color(0xFF0F110D)
private val SimForestSurface = Color(0xFF1A1C18)
private val SimForestSubCard = Color(0xFF1C1F18)
private val SimMossyAccent = Color(0xFFD0E8B2)
private val SimMossyAccentDarkText = Color(0xFF1B3700)
private val SimMutedPlumage = Color(0xFF8F9287)
private val SimLightPlumage = Color(0xFFE2E3DC)
private val SimTrackerRed = Color(0xFFEF5350)
private val SimSunsetGold = Color(0xFFFF9800)

// --- Game Models ---
data class SimDuck(
    val id: Int,
    val name: String,
    val species: String,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var happiness: Float = 100f,
    var size: Float = 0.8f, // Scale factor
    var quackMsg: String = "",
    var quackTimer: Int = 0,
    var modelUrl: String,
    var level: Int = 1
)

data class SimFood(
    val id: Int,
    val x: Float,
    val y: Float,
    val type: String, // "Bread crumbs", "Wheat Seeds", "Juicy Larvae"
    val energy: Float,
    val cost: Int
)

data class SimDebris(
    val id: Int,
    val x: Float,
    val y: Float,
    val type: String // "Plastic Bottle", "Crushed Can", "Plastic Ring"
)

data class PondRipple(
    val id: Int,
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun DuckSimulatorScreen() {
    val context = LocalContext.current

    // Game stats
    var quackCoins by rememberSaveable { mutableStateOf(200) }
    var pondLevel by rememberSaveable { mutableStateOf(1) }
    var pondTheme by rememberSaveable { mutableStateOf("Emerald Sanctuary") } // Emerald Sanctuary, Midnight Lagoon, Sunset Marsh, Bioluminescent Glow
    var activeTabInSimulator by remember { mutableStateOf(0) } // 0 = Hatch & Upgrade, 1 = Scenery Customizer, 2 = Pond Analytics

    // Feed Options
    val foodOptions = listOf(
        Triple("Breadcrumbs", 2, 8f), // Name, Cost, Energy boost
        Triple("Wheat Seeds", 5, 22f),
        Triple("Juicy Larvae", 12, 60f)
    )
    var selectedFoodIndex by remember { mutableStateOf(0) }

    // Floating Interactive Items Lists
    val simulatedDucks = remember {
        mutableStateListOf(
            SimDuck(
                1, "Bobby", "Mallard", 0.3f, 0.4f, 0.003f, 0.002f, 90f, 0.8f, "", 0,
                "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg"
            ),
            SimDuck(
                2, "Penny", "Wood Duck", 0.7f, 0.6f, -0.004f, 0.003f, 100f, 0.75f, "", 0,
                "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg"
            )
        )
    }

    val simulatedFoods = remember { mutableStateListOf<SimFood>() }
    val simulatedDebris = remember { mutableStateListOf<SimDebris>() }
    val simulatedRipples = remember { mutableStateListOf<PondRipple>() }

    // Simulation Identifiers counters
    var nextDuckId by remember { mutableStateOf(3) }
    var nextFoodId by remember { mutableStateOf(1) }
    var nextDebrisId by remember { mutableStateOf(1) }
    var nextRippleId by remember { mutableStateOf(1) }

    // Active Game Coroutine Physics loop
    LaunchedEffect(Unit) {
        val random = Random(System.currentTimeMillis())
        while (true) {
            delay(60) // smooth update loop

            // Spawn floating debris occasionally (1.2% chance per frame if space exists & debris < 3)
            if (simulatedDebris.size < 3 && random.nextFloat() < 0.012f) {
                simulatedDebris.add(
                    SimDebris(
                        id = nextDebrisId++,
                        x = 0.1f + random.nextFloat() * 0.8f,
                        y = 0.1f + random.nextFloat() * 0.8f,
                        type = listOf("Plastic Bottle", "Crushed Can", "Plastic Ring").random()
                    )
                )
            }

            // Update ripples (expansion & dying away)
            val updatedRipples = simulatedRipples.map { ripple ->
                ripple.copy(
                    radius = ripple.radius + 15f,
                    alpha = (ripple.alpha - 0.08f).coerceAtLeast(0f)
                )
            }.filter { it.alpha > 0.02f }
            simulatedRipples.clear()
            simulatedRipples.addAll(updatedRipples)

            // Update each duck physically
            for (i in simulatedDucks.indices) {
                val duck = simulatedDucks[i]

                // Duck quacking visual text countdown timer
                if (duck.quackTimer > 0) {
                    duck.quackTimer--
                    if (duck.quackTimer == 0) {
                        duck.quackMsg = ""
                    }
                }

                // Happiness slowly decays faster if pond has plastic garbage pollution!
                val garbagePenalty = if (simulatedDebris.isNotEmpty()) 0.25f else 0.08f
                duck.happiness = (duck.happiness - garbagePenalty).coerceAtLeast(10f)

                // Random casual quacking chatter (0.4% chance per frame)
                if (duck.quackTimer == 0 && random.nextFloat() < 0.004f) {
                    val phrase = listOf(
                        "Quack!", "QUACK! 🪙", "Squeak?", "Honk-Honk!",
                        "Fine weather for a swim!", "Water feels amazing!"
                    ).random()
                    duck.quackMsg = phrase
                    duck.quackTimer = 35 // display for ~2 seconds
                    
                    // Casual happy quacking awards minor pocket coins!
                    if (phrase.contains("🪙") || random.nextFloat() < 0.5f) {
                        quackCoins += (2 * pondLevel)
                    }
                }

                // Sighting Destination Targeting physics: Chase food if present
                if (simulatedFoods.isNotEmpty()) {
                    // Find closest piece of food
                    var closestFood = simulatedFoods[0]
                    var minDist = Float.MAX_VALUE
                    for (food in simulatedFoods) {
                        val dx = food.x - duck.x
                        val dy = food.y - duck.y
                        val d = sqrt(dx*dx + dy*dy)
                        if (d < minDist) {
                            minDist = d
                            closestFood = food
                        }
                    }

                    // Glide towards closest food item
                    val dx = closestFood.x - duck.x
                    val dy = closestFood.y - duck.y
                    val dist = sqrt(dx*dx + dy*dy)

                    if (dist > 0.04f) {
                        // Swim direction vector
                        val swimSpeed = 0.012f + (0.003f * pondLevel)
                        duck.x += (dx / dist) * swimSpeed
                        duck.y += (dy / dist) * swimSpeed
                    } else {
                        // DUCK REACHED THE FOOD! EAT ACTION TRIGGERED!
                        simulatedFoods.remove(closestFood)
                        duck.happiness = (duck.happiness + 20f).coerceAtMost(100f)
                        duck.size = (duck.size + 0.06f).coerceAtMost(2.2f) // Feed to Grow bigger!
                        duck.level++
                        duck.quackMsg = "YUMMY! 🪙 +${closestFood.energy.toInt()}"
                        duck.quackTimer = 30

                        // Earn coins scaled by food quality value and pond multipliers!
                        quackCoins += (closestFood.energy.toInt() * pondLevel)
                    }
                } else {
                    // Wander around peacefully bumping nicely off the virtual borders
                    duck.x += duck.vx
                    duck.y += duck.vy

                    // Collision checking (Pond circular borders approximated by square clamping)
                    if (duck.x < 0.05f) {
                        duck.x = 0.05f
                        duck.vx = -duck.vx
                    }
                    if (duck.x > 0.95f) {
                        duck.x = 0.95f
                        duck.vx = -duck.vx
                    }
                    if (duck.y < 0.05f) {
                        duck.y = 0.05f
                        duck.vy = -duck.vy
                    }
                    if (duck.y > 0.95f) {
                        duck.y = 0.95f
                        duck.vy = -duck.vy
                    }

                    // Tiny drift adjustments to prevent mechanical straight line bouncing
                    if (random.nextFloat() < 0.02f) {
                        duck.vx = (duck.vx + (random.nextFloat() - 0.5f) * 0.002f).coerceIn(-0.010f, 0.010f)
                        duck.vy = (duck.vy + (random.nextFloat() - 0.5f) * 0.002f).coerceIn(-0.010f, 0.010f)
                    }
                }
            }

            // Force recomposition
            val triggerRecompose = simulatedDucks.toList()
            simulatedDucks.clear()
            simulatedDucks.addAll(triggerRecompose)
        }
    }

    // Main layout
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SimForestDarkBg)
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- Game Dashboard Status Row ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = SimForestSurface),
            border = BorderStroke(1.dp, SimMossyAccent.copy(alpha = 0.15f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Coins status
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SimSunsetGold.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Paid,
                            contentDescription = "Quack Coins",
                            tint = SimSunsetGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("QUACK BUDGET", color = SimMutedPlumage, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text("$quackCoins 🪙", color = SimLightPlumage, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Level badge
                Surface(
                    color = SimMossyAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SimMossyAccent.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("POND RATING", color = SimMossyAccent, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        Text("LVL $pondLevel", color = SimMossyAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Population stats
                Column(horizontalAlignment = Alignment.End) {
                    Text("POPULATION", color = SimMutedPlumage, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text("${simulatedDucks.size} / ${4 + pondLevel * 2} Ducks", color = SimLightPlumage, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- Interactive Water Pond Arena Box ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .shadow(10.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    colors = if (simulatedDebris.isNotEmpty()) {
                        listOf(SimTrackerRed.copy(alpha = 0.5f), Color.Transparent, SimTrackerRed.copy(alpha = 0.5f))
                    } else {
                        listOf(SimMossyAccent.copy(alpha = 0.3f), Color.Transparent, SimMossyAccent.copy(alpha = 0.3f))
                    }
                )
            )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(28.dp))
                    // Tap on the pond to feed them!
                    .pointerInput(selectedFoodIndex, quackCoins) {
                        detectTapGestures { offset ->
                            val currentFoodSel = foodOptions[selectedFoodIndex]
                            val foodCost = currentFoodSel.second

                            if (quackCoins >= foodCost) {
                                quackCoins -= foodCost

                                // Normalize tap to 0f..1f values
                                val rx = offset.x / size.width
                                val ry = offset.y / size.height

                                // Spawn Food
                                simulatedFoods.add(
                                    SimFood(
                                        id = nextFoodId++,
                                        x = rx,
                                        y = ry,
                                        type = currentFoodSel.first,
                                        energy = currentFoodSel.third,
                                        cost = foodCost
                                    )
                                )

                                // Spawn Ripple Effect
                                simulatedRipples.add(
                                    PondRipple(
                                        id = nextRippleId++,
                                        x = offset.x,
                                        y = offset.y,
                                        radius = 10f,
                                        alpha = 0.8f
                                    )
                                )
                            } else {
                                Toast
                                    .makeText(
                                        context,
                                        "Insufficient coins. Wait for ducks to quack!",
                                        Toast.LENGTH_SHORT
                                    )
                                    .show()
                            }
                        }
                    }
            ) {
                val pWidth = maxWidth
                val pHeight = maxHeight

                // Custom themes gradients
                val pondGradients = when (pondTheme) {
                    "Midnight Lagoon" -> listOf(Color(0xFF030A1C), Color(0xFF082D5C))
                    "Sunset Marsh" -> listOf(Color(0xFF4C1512), Color(0xFF8C340D))
                    "Bioluminescent Glow" -> listOf(Color(0xFF071F1E), Color(0xFF144D4B))
                    else -> listOf(Color(0xFF0A1E14), Color(0xFF0C422F)) // Emerald Sanctuary
                }

                // Water base canvas background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(pondGradients))
                )

                // Render decorative water floating lily pads
                listOf(
                    Pair(0.15f, 0.2f), Pair(0.8f, 0.15f), Pair(0.45f, 0.8f), Pair(0.85f, 0.75f), Pair(0.12f, 0.7f)
                ).forEachIndexed { index, pos ->
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (pos.first * pWidth.value).dp,
                                y = (pos.second * pHeight.value).dp
                            )
                            .size((22 + (index * 4)).dp)
                            .clip(CircleShape)
                            .background(Color(0xFF104E35).copy(alpha = 0.5f))
                            .border(1.dp, Color(0xFF1CB57A).copy(alpha = 0.4f), CircleShape)
                    )
                }

                // Render active Expandable water ripples
                simulatedRipples.forEach { ripple ->
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = ripple.x - (ripple.radius / 2)
                                translationY = ripple.y - (ripple.radius / 2)
                            }
                            .size(ripple.radius.dp)
                            .border(
                                width = (1 + (1 - ripple.alpha) * 3).dp,
                                color = SimMossyAccent.copy(alpha = ripple.alpha),
                                shape = CircleShape
                            )
                    )
                }

                // Render Dropped Food elements
                simulatedFoods.forEach { food ->
                    val foodColor = when (food.type) {
                        "Wheat Seeds" -> Color(0xFFFBC02D)
                        "Juicy Larvae" -> Color(0xFFE57373)
                        else -> Color(0xFFFFF176) // Breadcrumbs
                    }
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (food.x * pWidth.value).dp,
                                y = (food.y * pHeight.value).dp
                            )
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(foodColor)
                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    )
                }

                // Render Floating Rubbish Trash (Debris clicker!)
                simulatedDebris.forEach { trash ->
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (trash.x * pWidth.value).dp,
                                y = (trash.y * pHeight.value).dp
                            )
                            .size(34.dp)
                            .clickable {
                                // Clear pollution and award high-priority coins!
                                simulatedDebris.remove(trash)
                                quackCoins += 15
                                Toast
                                    .makeText(
                                        context,
                                        "Saved pond environment! +15 🪙",
                                        Toast.LENGTH_SHORT
                                    )
                                    .show()
                            }
                            .background(SimTrackerRed.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .border(0.5.dp, SimTrackerRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (trash.type) {
                                "Plastic Bottle" -> Icons.Default.DeleteOutline
                                "Crushed Can" -> Icons.Default.LocalDrink
                                else -> Icons.Default.Eco
                            },
                            contentDescription = "Cleanup Pollution",
                            tint = SimTrackerRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Render Ducks
                simulatedDucks.forEach { duck ->
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (duck.x * pWidth.value).dp,
                                y = (duck.y * pHeight.value).dp
                            )
                            .size((48 * duck.size).dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Floating Text Bubble above Duck of active quacks!
                            AnimatedVisibility(
                                visible = duck.quackMsg.isNotBlank(),
                                enter = slideInVertically(initialOffsetY = { 20 }) + fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { -20 }) + fadeOut()
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.5.dp, SimMossyAccent.copy(alpha = 0.4f)),
                                    modifier = Modifier.padding(bottom = 2.dp)
                                ) {
                                    Text(
                                        text = duck.quackMsg,
                                        color = SimMossyAccent,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            // Visual Avatar representation
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(SimForestSubCard)
                                    .border(1.5.dp, SimMossyAccent, CircleShape)
                            ) {
                                AsyncImage(
                                    model = duck.modelUrl,
                                    contentDescription = duck.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            // Tiny visual label & Health indicator line
                            Text(
                                text = "${duck.name} (Lvl ${duck.level})",
                                color = SimLightPlumage,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                // Overlay alerts for Water pollution
                if (simulatedDebris.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SimTrackerRed.copy(alpha = 0.8f))
                            .padding(8.dp)
                            .align(Alignment.BottomCenter),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "ALERT: PLASTIC POLLUTION IN WATER! TAP GARBAGE TO DISPOSE!",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // Water Help text on top of screen
                Text(
                    text = "TAP WATER TO BROADCAST FEED",
                    color = SimLightPlumage.copy(alpha = 0.35f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                )
            }
        }

        // --- Active Menu: Food Bar Selection & Feed Panel ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SimForestSurface, RoundedCornerShape(20.dp))
                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "AVIAN DIETARY DISPENSARY",
                fontWeight = FontWeight.Black,
                fontSize = 10.sp,
                color = SimMossyAccent,
                letterSpacing = 1.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                foodOptions.forEachIndexed { idx, foodItem ->
                    val isSelected = selectedFoodIndex == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedFoodIndex = idx }
                            .border(
                                1.dp,
                                if (isSelected) SimMossyAccent else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(14.dp)
                            ),
                        color = if (isSelected) SimMossyAccent.copy(alpha = 0.07f) else SimForestSubCard
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = when (idx) {
                                    0 -> Icons.Default.Circle
                                    1 -> Icons.Outlined.Eco
                                    else -> Icons.Default.BugReport
                                },
                                contentDescription = foodItem.first,
                                tint = if (isSelected) SimMossyAccent else SimMutedPlumage,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = foodItem.first,
                                color = SimLightPlumage,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Cost: ${foodItem.second}🪙",
                                color = if (quackCoins >= foodItem.second) SimSunsetGold else SimTrackerRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        // --- Shop Controls tab navigation ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SimForestSubCard, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf("Hatch & Upgrades", "Scenery Scapes", "AvSpace Statistics").forEachIndexed { idx, name ->
                val active = activeTabInSimulator == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) SimMossyAccent else Color.Transparent)
                        .clickable { activeTabInSimulator = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = name,
                        color = if (active) SimMossyAccentDarkText else SimMutedPlumage,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // --- Sub Controls Area based on selected Simulator Control tab ---
        when (activeTabInSimulator) {
            0 -> { // Hatching Egg shop & Pond expansion upgrades
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimForestSurface, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "POND POPULATION NURSERY",
                        color = SimMossyAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Standard Egg Button
                        Button(
                            onClick = {
                                val cost = 75
                                if (quackCoins >= cost) {
                                    val currentMax = 4 + pondLevel * 2
                                    if (simulatedDucks.size >= currentMax) {
                                        Toast.makeText(context, "Pond capacity reached! Upgrade rating.", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    quackCoins -= cost
                                    val nextSpecies = listOf("Mallard", "Wood Duck", "Canvasback").random()
                                    val nextUrl = when (nextSpecies) {
                                        "Mallard" -> "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg"
                                        "Wood Duck" -> "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg"
                                        else -> "https://upload.wikimedia.org/wikipedia/commons/1/15/Canvasback_aythya_valisineria_m.jpg"
                                    }
                                    simulatedDucks.add(
                                        SimDuck(
                                            id = nextDuckId++,
                                            name = listOf("Gizmo", "Scooter", "Daisy", "Waddles").random(),
                                            species = nextSpecies,
                                            x = 0.2f + Random.nextFloat() * 0.6f,
                                            y = 0.2f + Random.nextFloat() * 0.6f,
                                            vx = (Random.nextFloat() - 0.5f) * 0.008f,
                                            vy = (Random.nextFloat() - 0.5f) * 0.008f,
                                            happiness = 100f,
                                            size = 0.8f,
                                            modelUrl = nextUrl
                                        )
                                    )
                                    Toast.makeText(context, "Hatched Common Egg! New $nextSpecies spawned.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Standard Egg costs 75🪙", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SimForestSubCard, contentColor = SimLightPlumage),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Egg, null, tint = SimMossyAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Hatch Common", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("75 🪙", fontSize = 9.sp, color = SimSunsetGold)
                            }
                        }

                        // Exotic Egg Button
                        Button(
                            onClick = {
                                val cost = 150
                                if (quackCoins >= cost) {
                                    val currentMax = 4 + pondLevel * 2
                                    if (simulatedDucks.size >= currentMax) {
                                        Toast.makeText(context, "Pond capacity reached! Upgrade rating.", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    quackCoins -= cost
                                    val nextSpecies = listOf("Mandarin", "Harlequin", "Hooded Merganser").random()
                                    val nextUrl = when (nextSpecies) {
                                        "Mandarin" -> "https://upload.wikimedia.org/wikipedia/commons/9/99/Aix_galericulata_-_Mandarin_duck_-_%D7%9E%D7%A0%D7%93%D7%A8%D7%99%D7%9F_%D7%A1%D7%99%D7%A0%D7%99.jpg"
                                        "Harlequin" -> "https://upload.wikimedia.org/wikipedia/commons/a/af/Histrionicus_histrionicus_ad_m_01_cropped.jpg"
                                        else -> "https://upload.wikimedia.org/wikipedia/commons/7/7a/Hooded_Merganser_Lophodytes_cucullatus_Male_1000px.jpg"
                                    }
                                    simulatedDucks.add(
                                        SimDuck(
                                            id = nextDuckId++,
                                            name = listOf("Irida", "Prince", "Symphony", "Royal").random(),
                                            species = nextSpecies,
                                            x = 0.2f + Random.nextFloat() * 0.6f,
                                            y = 0.2f + Random.nextFloat() * 0.6f,
                                            vx = (Random.nextFloat() - 0.5f) * 0.008f,
                                            vy = (Random.nextFloat() - 0.5f) * 0.008f,
                                            happiness = 100f,
                                            size = 0.85f,
                                            modelUrl = nextUrl
                                        )
                                    )
                                    Toast.makeText(context, "Hatched Exotic Egg! New rare $nextSpecies spawned.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Exotic Egg costs 150🪙", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SimForestSubCard, contentColor = SimLightPlumage),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Celebration, null, tint = SimSunsetGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Hatch Exotic", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("150 🪙", fontSize = 9.sp, color = SimSunsetGold)
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                    // Expand rating upgrade
                    val upgradeCost = pondLevel * 180
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(0.6f)) {
                            Text("Upgrade Pond Rating", color = SimLightPlumage, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Expands max population and unlocks visual multipliers.", color = SimMutedPlumage, fontSize = 10.sp)
                        }
                        Button(
                            onClick = {
                                if (quackCoins >= upgradeCost) {
                                    quackCoins -= upgradeCost
                                    pondLevel++
                                    Toast.makeText(context, "Pond expanded! Population and multipliers boosted.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Requires $upgradeCost🪙", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SimMossyAccent, contentColor = SimMossyAccentDarkText),
                            modifier = Modifier.weight(0.4f)
                        ) {
                            Text("Expand ($upgradeCost🪙)", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            1 -> { // Custom water themes
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimForestSurface, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "POND SCENERY PRESETS",
                        color = SimMossyAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )

                    listOf(
                        Pair("Emerald Sanctuary", "Default calm spring reed colors and bright water ripples"),
                        Pair("Midnight Lagoon", "Breathtaking dark galactic blue starry reflection"),
                        Pair("Sunset Marsh", "Radiant deep red & golden sunset cloud reflections"),
                        Pair("Bioluminescent Glow", "Cyan cyber-organic fluorescent plankton reflection")
                    ).forEach { preset ->
                        val isSelected = pondTheme == preset.first
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { pondTheme = preset.first }
                                .border(
                                    1.dp,
                                    if (isSelected) SimMossyAccent else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                ),
                            color = if (isSelected) SimMossyAccent.copy(alpha = 0.07f) else SimForestSubCard
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = preset.first,
                                    tint = if (isSelected) SimMossyAccent else SimMutedPlumage,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(preset.first, color = SimLightPlumage, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(preset.second, color = SimMutedPlumage, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }

            2 -> { // Display general statistics of the Ducks currently in play
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimForestSurface, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "BIOMETRIC POPULATION METRICS",
                        color = SimMossyAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )

                    if (simulatedDucks.isEmpty()) {
                        Text("No ducks present in the pond.", color = SimMutedPlumage, fontSize = 11.sp)
                    } else {
                        simulatedDucks.forEach { duck ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SimForestSubCard, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(duck.name, color = SimLightPlumage, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    Text("Species: ${duck.species} · Level ${duck.level}", color = SimMutedPlumage, fontSize = 10.sp)
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Happiness: ", color = SimMutedPlumage, fontSize = 10.sp)
                                    LinearProgressIndicator(
                                        progress = duck.happiness / 100f,
                                        modifier = Modifier
                                            .width(70.dp)
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = if (duck.happiness > 50f) SimMossyAccent else SimTrackerRed,
                                        trackColor = Color.Black.copy(alpha = 0.5f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("${duck.happiness.toInt()}%", color = SimLightPlumage, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- Active Quick Pollution Clean Up Spawner alert Button ---
        Button(
            onClick = {
                // Manually trigger cleaning event
                if (simulatedDebris.isEmpty()) {
                    val random = Random(System.currentTimeMillis())
                    listOf("Plastic Bottle", "Crushed Can", "Plastic Ring").forEach { item ->
                        simulatedDebris.add(
                            SimDebris(
                                id = nextDebrisId++,
                                x = 0.15f + random.nextFloat() * 0.7f,
                                y = 0.15f + random.nextFloat() * 0.7f,
                                type = item
                            )
                        )
                    }
                    Toast.makeText(context, "Pond polluted! Tap garbage elements to clean!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Rubbish is already floating inside!", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (simulatedDebris.isNotEmpty()) SimTrackerRed else SimForestSurface,
                contentColor = if (simulatedDebris.isNotEmpty()) Color.White else SimLightPlumage
            ),
            border = BorderStroke(1.dp, if (simulatedDebris.isNotEmpty()) SimTrackerRed else SimMossyAccent.copy(alpha = 0.15f))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CleaningServices,
                    contentDescription = "Cleanup Alert",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (simulatedDebris.isNotEmpty()) "CRITICAL: DISPOSE WASTE NOW!" else "MANUALLY CALL WATER CLEANUP DUTY",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
