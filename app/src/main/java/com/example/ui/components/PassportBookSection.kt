package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PassportEntry
import com.example.model.PlaceDetail
import com.example.ui.theme.VisitedEmerald
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PassportBookPaginator {
    const val COMPARTMENTS_PER_PAPER = 4

    /**
     * Arranges passport stamps chronologically across unlimited papers (4 stamp compartments per paper).
     * Automatically appends extra empty papers once filled AND respects user-requested [minPages].
     */
    fun paginateEntries(
        entries: List<PassportEntry>,
        minPages: Int = 1
    ): List<List<PassportEntry?>> {
        val chronological = entries.sortedWith(
            compareBy<PassportEntry> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                .thenBy { it.visitDate }
                .thenBy { it.id }
        )
        val pages = if (chronological.isEmpty()) {
            mutableListOf(List<PassportEntry?>(COMPARTMENTS_PER_PAPER) { null })
        } else {
            chronological.chunked(COMPARTMENTS_PER_PAPER).map { chunk ->
                List(COMPARTMENTS_PER_PAPER) { idx -> chunk.getOrNull(idx) }
            }.toMutableList()
        }

        if (pages.last().all { it != null }) {
            pages += List(COMPARTMENTS_PER_PAPER) { null }
        }
        val targetCount = minPages.coerceAtLeast(1)
        while (pages.size < targetCount) {
            pages += List(COMPARTMENTS_PER_PAPER) { null }
        }
        return pages
    }
}

fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

@Composable
fun PassportBookSection(
    entries: List<PassportEntry>,
    allPlaces: List<PlaceDetail>,
    onStampHereClick: () -> Unit,
    onOpenMemory: (PassportEntry) -> Unit
) {
    var userMinPages by remember { mutableIntStateOf(5) }
    val pages = remember(entries, userMinPages) {
        PassportBookPaginator.paginateEntries(entries, minPages = userMinPages)
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    val isDark = isSystemInDarkTheme()
    val paperBackground = if (isDark) Color(0xFF231E18) else Color(0xFFFDF8EC)
    val paperInk = if (isDark) Color(0xFFF3E6C8) else Color(0xFF2B2218)
    val coverNavy = if (isDark) Color(0xFF1A2844) else Color(0xFF162447)
    val goldAccent = Color(0xFFD4AF37)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Book Event Header & Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Travel Passport Book", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Unlimited Pages • 4 Stamp Compartments per Paper • Auto-stamped",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onStampHereClick,
                modifier = Modifier.testTag("add_passport_stamp_button")
            ) {
                Icon(Icons.Default.Approval, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Stamp")
            }
        }

        // Paper Selector Strip + Unlimited "+ Add Page" Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        if (pagerState.currentPage > 0) {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    }
                },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier.testTag("passport_prev_page_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Paper")
            }

            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(pages.size) { pageIdx ->
                    val filledCount = pages[pageIdx].count { it != null }
                    FilterChip(
                        selected = pagerState.currentPage == pageIdx,
                        onClick = { scope.launch { pagerState.animateScrollToPage(pageIdx) } },
                        label = {
                            Text(
                                text = "Page ${pageIdx + 1} ($filledCount/4)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("passport_paper_tab_${pageIdx + 1}")
                    )
                }
                item {
                    AssistChip(
                        onClick = {
                            val nextIndex = pages.size
                            userMinPages = maxOf(userMinPages, pages.size) + 1
                            scope.launch { pagerState.animateScrollToPage(nextIndex) }
                        },
                        leadingIcon = {
                            Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("+ New Page", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("passport_add_page_button")
                    )
                }
            }

            IconButton(
                onClick = {
                    scope.launch {
                        if (pagerState.currentPage < pages.lastIndex) {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        } else {
                            val nextIndex = pages.size
                            userMinPages = maxOf(userMinPages, pages.size) + 1
                            pagerState.animateScrollToPage(nextIndex)
                        }
                    }
                },
                modifier = Modifier.testTag("passport_next_page_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next or New Paper")
            }
        }

        // Physical Passport Book Pager (Unlimited Pages)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("passport_book_pager")
        ) { pageIdx ->
            val slots = pages[pageIdx]
            val pageNumber = (pageIdx + 1).toString().padStart(2, '0')
            val filledOnPage = slots.count { it != null }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = paperBackground,
                border = BorderStroke(2.dp, coverNavy),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(coverNavy)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoStories,
                                    contentDescription = null,
                                    tint = goldAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "BHARAT YATRA PASSPORT",
                                    color = goldAccent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                            Text(
                                text = "PAGE $pageNumber • $filledOnPage/4 • ∞",
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Paper Divided Into 4 Equal Compartments (2 x 2 Grid)
                    Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            drawLine(
                                color = paperInk.copy(alpha = 0.22f),
                                start = Offset(size.width / 2f, 6f),
                                end = Offset(size.width / 2f, size.height - 6f),
                                strokeWidth = 2f,
                                pathEffect = dash
                            )
                            drawLine(
                                color = paperInk.copy(alpha = 0.22f),
                                start = Offset(6f, size.height / 2f),
                                end = Offset(size.width - 6f, size.height / 2f),
                                strokeWidth = 2f,
                                pathEffect = dash
                            )
                            drawCircle(
                                color = goldAccent.copy(alpha = 0.14f),
                                radius = size.minDimension * 0.24f,
                                center = Offset(size.width / 2f, size.height / 2f),
                                style = Stroke(width = 3f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (rowIdx in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    for (colIdx in 0..1) {
                                        val globalSlotNum = pageIdx * 4 + (rowIdx * 2 + colIdx) + 1
                                        val entry = slots[rowIdx * 2 + colIdx]
                                        Box(modifier = Modifier.weight(1f)) {
                                            PassportCompartmentSlot(
                                                slotNumber = globalSlotNum,
                                                entry = entry,
                                                allPlaces = allPlaces,
                                                paperInk = paperInk,
                                                onStampHereClick = onStampHereClick,
                                                onOpenMemory = onOpenMemory
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(coverNavy.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "P<INDYATRA<<PASSPORT<<PAGE$pageNumber<<UNLIMITED<<<<",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = paperInk.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportCompartmentSlot(
    slotNumber: Int,
    entry: PassportEntry?,
    allPlaces: List<PlaceDetail>,
    paperInk: Color,
    onStampHereClick: () -> Unit,
    onOpenMemory: (PassportEntry) -> Unit
) {
    val slotLabel = "STAMP #${slotNumber.toString().padStart(2, '0')}"

    if (entry == null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, paperInk.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp)
                .clickable { onStampHereClick() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = slotLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = paperInk.copy(alpha = 0.55f),
                    fontFamily = FontFamily.Monospace
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .border(1.5.dp, paperInk.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Approval,
                            contentDescription = "Empty Stamp Slot $slotNumber",
                            tint = paperInk.copy(alpha = 0.35f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "Empty Compartment",
                        style = MaterialTheme.typography.labelMedium,
                        color = paperInk.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
                OutlinedButton(
                    onClick = onStampHereClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("passport_empty_slot_button_$slotNumber")
                ) {
                    Text("Stamp Here", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    } else {
        val stampColor = when (slotNumber % 3) {
            0 -> Color(0xFF8E24AA)
            1 -> VisitedEmerald
            else -> Color(0xFFD95D24)
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.2.dp, stampColor.copy(alpha = 0.55f)),
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp)
                .clickable { onOpenMemory(entry) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    PassportStampPhoto(
                        entry = entry,
                        allPlaces = allPlaces,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .rotate(-12f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.88f))
                            .border(2.dp, stampColor, CircleShape)
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${entry.stateCode} ✓",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = stampColor
                        )
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = slotLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = entry.placeName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = null,
                            tint = stampColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = entry.visitDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = stampColor,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { onOpenMemory(entry) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("passport_slot_button_$slotNumber")
                ) {
                    Icon(Icons.Default.PhotoAlbum, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("View Stamp", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}
