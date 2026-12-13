package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.IndiaTravelCatalog
import com.example.data.YatraStrings
import com.example.model.*
import com.example.ui.components.AllIndianLanguagesDialog
import com.example.ui.components.CircuitPhotoImage
import com.example.ui.components.DataSourcesAndArchitectureDialog
import com.example.ui.components.PlacePhotoImage
import com.example.ui.components.openExternalUrl

private data class LaunchCircuit(
    val title: String,
    val city: String,
    val stateCode: String,
    val durationLabel: String,
    val tag: String,
    val imageRes: Int
)

@Composable
fun HomeScreen(
    strings: YatraStrings,
    userName: String,
    language: AppLanguage,
    themeMode: ThemeMode,
    visitedStates: List<String>,
    allPlaces: List<PlaceDetail> = IndiaTravelCatalog.allPlaces,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onQuickPlanCircuit: (city: String, stateCode: String) -> Unit,
    onNavigateToPlan: () -> Unit,
    onNavigateToExploreState: (stateCode: String) -> Unit,
    onOpenPlaceDetail: (PlaceDetail) -> Unit,
    onSignOutClick: () -> Unit
) {
    val context = LocalContext.current
    var showArchitectureDialog by remember { mutableStateOf(false) }
    var showMoreLanguagesDialog by remember { mutableStateOf(false) }

    val tnCircuits = remember {
        listOf(
            LaunchCircuit("Madurai & Chettinad Heritage", "Madurai", "TN", "3 Days • Rail + Auto", "Temples & Food", R.drawable.img_hero_yatra),
            LaunchCircuit("Nilgiris Ooty Toy Train & Ghats", "Ooty", "TN", "3 Days • NMR Rail", "Ghat & e-Pass", R.drawable.img_scenic_ghats),
            LaunchCircuit("Andaman Radhanagar & Havelock", "Swaraj Dweep", "AN", "4 Days • Flight + Ferry", "Islands & Reefs", R.drawable.img_coastal_heritage),
            LaunchCircuit("Lakshadweep Agatti & Bangaram", "Agatti", "LD", "4 Days • Flight + Permit", "Coral Atolls", R.drawable.img_coastal_heritage),
            LaunchCircuit("Mahabalipuram ECR Coastal Trail", "Mahabalipuram", "TN", "2 Days • Coastal", "UNESCO & Beach", R.drawable.img_coastal_heritage),
            LaunchCircuit("Rameswaram & Dhanushkodi", "Rameswaram", "TN", "3 Days • Sethu Exp", "Island & Legend", R.drawable.img_coastal_heritage)
        )
    }

    val nextStates = remember(visitedStates) {
        IndiaTravelCatalog.allRegions.filter { it.code !in visitedStates }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header + Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Namaste, ${userName.substringBefore(" ")}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val next = when (themeMode) {
                                ThemeMode.SYSTEM -> ThemeMode.DARK
                                ThemeMode.DARK -> ThemeMode.LIGHT
                                ThemeMode.LIGHT -> ThemeMode.SYSTEM
                            }
                            onThemeModeChange(next)
                        },
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = when (themeMode) {
                                ThemeMode.DARK -> Icons.Default.DarkMode
                                ThemeMode.LIGHT -> Icons.Default.LightMode
                                ThemeMode.SYSTEM -> Icons.Default.Contrast
                            },
                            contentDescription = "Theme: ${themeMode.label}"
                        )
                    }
                    IconButton(
                        onClick = { showArchitectureDialog = true },
                        modifier = Modifier.testTag("data_sources_button")
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Data Sources & Architecture")
                    }
                    IconButton(
                        onClick = onSignOutClick,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            }
        }

        // Language Switcher: Top 3 Quick Bar (English, Hindi, Telugu) + Key for All Other Indian Languages
        item {
            val isOtherLanguageActive = !language.isPrimaryQuickBar
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Icon(
                        Icons.Default.Translate,
                        contentDescription = "Language",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                items(AppLanguage.quickBarLanguages, key = { it.code }) { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.nativeLabel) },
                        modifier = Modifier.testTag("lang_chip_${lang.code.lowercase()}")
                    )
                }
                item {
                    FilterChip(
                        selected = isOtherLanguageActive,
                        onClick = { showMoreLanguagesDialog = true },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (isOtherLanguageActive) "${language.nativeLabel} • More (${AppLanguage.otherIndianLanguages.size})"
                                else "Other Indian (${AppLanguage.otherIndianLanguages.size})"
                            )
                        },
                        modifier = Modifier.testTag("lang_more_indian_button")
                    )
                }
            }
        }

        // Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(MaterialTheme.shapes.large)
                    .clickable { onNavigateToPlan() }
                    .testTag("home_hero_plan_card")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_yatra),
                    contentDescription = "India Heritage Hero",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.8f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Button(
                        onClick = onNavigateToPlan,
                        modifier = Modifier.testTag("home_quick_plan_button")
                    ) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.quickPlanCta)
                    }
                }
            }
        }

        // Tamil Nadu Launch Circuits
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.featuredCircuitsTitle, style = MaterialTheme.typography.titleLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(tnCircuits) { circuit ->
                        Card(
                            modifier = Modifier
                                .width(230.dp)
                                .clickable { onQuickPlanCircuit(circuit.city, circuit.stateCode) }
                                .testTag("circuit_card_${circuit.city.lowercase()}"),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column {
                                CircuitPhotoImage(
                                    query = "${circuit.city} Tamil Nadu",
                                    cacheKey = "circuit_${circuit.city.lowercase()}",
                                    fallbackRes = circuit.imageRes,
                                    contentDescription = circuit.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                )
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = circuit.tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = circuit.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = circuit.durationLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // What to Explore Next (All-India)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.whatToExploreNext, style = MaterialTheme.typography.titleLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(nextStates) { region ->
                        Surface(
                            modifier = Modifier
                                .width(195.dp)
                                .clickable { onNavigateToExploreState(region.code) }
                                .testTag("next_region_${region.code.lowercase()}"),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${region.code} • ${region.zone}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(region.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = region.highlightTag,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                                Text(
                                    text = "Best: ${region.bestSeason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Place Picks
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Top Picks (${allPlaces.size} Places Across 36 States & UTs)", style = MaterialTheme.typography.titleLarge)
                allPlaces.take(5).forEach { place ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPlaceDetail(place) }
                            .testTag("home_place_${place.id}"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlacePhotoImage(
                                place = place,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(MaterialTheme.shapes.small)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${place.city}, ${place.stateCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(place.name, style = MaterialTheme.typography.titleSmall)
                                Text("${place.category.label} • Best: ${place.bestSeason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "View details")
                        }
                    }
                }
            }
        }

        // Weather Advisory & IMD Link
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weather & Cyclone Advisory", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Winter–Northeast Monsoon window (Dec): Pleasant across Tamil Nadu plains; cool mist in Nilgiris/Kodai (8–16°C). Verify live coastal warnings on IMD Mausam.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = { openExternalUrl(context, "https://mausam.imd.gov.in") }) {
                        Text("IMD")
                    }
                }
            }
        }

        // Emergency Numbers
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.emergencyHeader, style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IndiaTravelCatalog.emergencyContacts) { contact ->
                        OutlinedCard(
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.number}")))
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                Column {
                                    Text(contact.number, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(contact.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showArchitectureDialog) {
        DataSourcesAndArchitectureDialog(onDismiss = { showArchitectureDialog = false })
    }

    if (showMoreLanguagesDialog) {
        AllIndianLanguagesDialog(
            selectedLanguage = language,
            onSelectLanguage = onLanguageChange,
            onDismiss = { showMoreLanguagesDialog = false }
        )
    }
}
