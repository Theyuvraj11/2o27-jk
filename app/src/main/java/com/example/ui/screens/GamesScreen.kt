package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SquadConstants
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

private data class MemoryCardState(
    val id: Int,
    val emoji: String,
    val flipped: Boolean = false,
    val matched: Boolean = false,
)

private data class ActiveCritter(
    val id: Int,
    val emoji: String,
    val xFraction: Float,
    val yFraction: Float,
)

@Composable
fun GamesScreen(
    tapBestScore: Int,
    onRecordTapScore: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.games_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.games_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("game_tab_memory"),
                ) {
                    Text(stringResource(R.string.games_memory_tab))
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("game_tab_tap"),
                ) {
                    Text(stringResource(R.string.games_tap_tab))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(targetState = selectedTab, label = "game_tab_content") { tab ->
                if (tab == 0) {
                    MemoryMatchGame()
                } else {
                    CritterTapGame(
                        bestScore = tapBestScore,
                        onGameOver = onRecordTapScore,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MemoryMatchGame() {
    fun buildShuffledDeck(): List<MemoryCardState> =
        (SquadConstants.ANIMAL_SET + SquadConstants.ANIMAL_SET)
            .shuffled()
            .mapIndexed { idx, emoji -> MemoryCardState(id = idx, emoji = emoji) }

    var deck by remember { mutableStateOf(buildShuffledDeck()) }
    var openIndices by remember { mutableStateOf<List<Int>>(emptyList()) }
    var moves by remember { mutableIntStateOf(0) }
    var isLocked by remember { mutableStateOf(false) }

    val matchedPairs = deck.count { it.matched } / 2
    val won = matchedPairs == SquadConstants.ANIMAL_SET.size

    LaunchedEffect(openIndices) {
        if (openIndices.size == 2) {
            isLocked = true
            val (a, b) = openIndices
            moves += 1
            if (deck[a].emoji == deck[b].emoji) {
                deck = deck.mapIndexed { idx, card ->
                    if (idx == a || idx == b) card.copy(matched = true) else card
                }
                openIndices = emptyList()
                isLocked = false
            } else {
                delay(750L)
                deck = deck.mapIndexed { idx, card ->
                    if (idx == a || idx == b) card.copy(flipped = false) else card
                }
                openIndices = emptyList()
                isLocked = false
            }
        }
    }

    val reset: () -> Unit = {
        deck = buildShuffledDeck()
        openIndices = emptyList()
        moves = 0
        isLocked = false
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatChip(
                    label = stringResource(R.string.games_memory_moves, moves),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                StatChip(
                    label = stringResource(R.string.games_memory_matched, matchedPairs),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4 rows x 3 columns grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in 0 until 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (col in 0 until 3) {
                            val index = row * 3 + col
                            val card = deck[index]
                            val revealed = card.flipped || card.matched
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = when {
                                    card.matched -> MaterialTheme.colorScheme.tertiaryContainer
                                    revealed -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    width = if (card.matched) 2.dp else 1.dp,
                                    color = when {
                                        card.matched -> MaterialTheme.colorScheme.tertiary
                                        revealed -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(enabled = !isLocked && !revealed) {
                                        deck = deck.mapIndexed { i, c ->
                                            if (i == index) c.copy(flipped = true) else c
                                        }
                                        openIndices = openIndices + index
                                    }
                                    .testTag("memory_card_$index"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (revealed) card.emoji else "?",
                                        fontSize = if (revealed) 34.sp else 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = won) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.games_memory_win, moves),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = reset,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("memory_restart_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.games_memory_restart))
            }
        }
    }
}

@Composable
private fun CritterTapGame(
    bestScore: Int,
    onGameOver: (Int) -> Unit,
) {
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var timeLeft by remember { mutableIntStateOf(20) }
    var score by remember { mutableIntStateOf(0) }
    var nextId by remember { mutableIntStateOf(0) }
    val critters = remember { mutableStateListOf<ActiveCritter>() }

    // Countdown timer
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft -= 1
        }
        running = false
        finished = true
        critters.clear()
        onGameOver(score)
    }

    // Spawner loop
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val rng = Random(System.currentTimeMillis())
        while (running) {
            val id = nextId++
            val critter = ActiveCritter(
                id = id,
                emoji = SquadConstants.ANIMAL_SET.random(rng),
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
            )
            critters.add(critter)
            delay(520L)
            if (critters.size > 4) {
                critters.removeAt(0)
            }
        }
    }

    val startGame: () -> Unit = {
        critters.clear()
        timeLeft = 20
        score = 0
        finished = false
        running = true
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = stringResource(R.string.games_tap_time, timeLeft),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = stringResource(R.string.games_tap_score, score),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = stringResource(R.string.games_tap_best, bestScore),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { timeLeft / 20f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                val critterSizeDp = 62.dp
                val maxOffsetX = (constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { critterSizeDp.toPx() }).coerceAtLeast(1f)
                val maxOffsetY = (constraints.maxHeight - with(androidx.compose.ui.platform.LocalDensity.current) { critterSizeDp.toPx() }).coerceAtLeast(1f)

                if (!running) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (finished) "🏆" else "🐾",
                            fontSize = 44.sp,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (finished) {
                                stringResource(R.string.games_tap_over, score)
                            } else {
                                stringResource(R.string.games_tap_hint)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    critters.forEach { critter ->
                        val offsetX = (critter.xFraction * maxOffsetX).roundToInt()
                        val offsetY = (critter.yFraction * maxOffsetY).roundToInt()
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 4.dp,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .offset { IntOffset(offsetX, offsetY) }
                                .size(critterSizeDp)
                                .clip(CircleShape)
                                .clickable {
                                    score += 1
                                    critters.removeAll { it.id == critter.id }
                                }
                                .testTag("tap_critter_${critter.id}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = critter.emoji, fontSize = 30.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = startGame,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_tap_game_button"),
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(if (finished) R.string.games_tap_play_again else R.string.games_tap_start))
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = contentColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            maxLines = 1,
        )
    }
}
