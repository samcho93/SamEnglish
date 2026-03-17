package com.example.englishconv.ui.practice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.englishconv.data.model.Turn
import com.example.englishconv.stt.SttManager
import com.example.englishconv.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    viewModel: PracticeViewModel,
    dialogueId: String,
    onBack: () -> Unit,
    onResult: (Boolean, Float) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var sttManager by remember { mutableStateOf<SttManager?>(null) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(dialogueId) {
        viewModel.loadDialogue(dialogueId)
    }

    LaunchedEffect(state.dialogue) {
        if (state.dialogue != null && state.phase == Phase.DEMO) {
            viewModel.startDemo()
        }
    }

    LaunchedEffect(state.phase) {
        if (state.phase == Phase.RESULT) {
            onResult(state.passed, state.score)
        }
    }

    DisposableEffect(Unit) {
        sttManager = SttManager(context)
        onDispose {
            sttManager?.destroy()
            viewModel.ttsManager.stop()
        }
    }

    val dialogue = state.dialogue ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            dialogue.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            getPhaseLabel(state.phase, state.repeatCount, state.maxRepeat),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.ttsManager.stop()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "뒤로")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Surface
                )
            )
        },
        containerColor = Background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Phase indicator
            PhaseProgressBar(state.phase)

            // Main content area - fills most of the screen
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                when (state.phase) {
                    Phase.DEMO -> {
                        DemoContent(
                            turns = viewModel.getCurrentPairTurns(),
                            currentIndex = state.currentTurnIndex
                        )
                    }
                    Phase.ROLE_A, Phase.ROLE_B -> {
                        PracticeContent(
                            turns = viewModel.getCurrentPairTurns(),
                            currentIndex = state.currentTurnIndex,
                            userRole = state.userRole,
                            isUserTurn = dialogue.turns.getOrNull(state.currentTurnIndex)?.role == state.userRole,
                            spokenText = state.spokenText,
                            isListening = state.isListening
                        )
                    }
                    Phase.FINAL_TEST -> {
                        TestContent(
                            testTurn = viewModel.getTestCurrentTurn(),
                            spokenText = state.spokenText,
                            isListening = state.isListening,
                            testIndex = state.testTurnIndex,
                            totalTests = dialogue.turns.count { it.role == state.userRole }
                        )
                    }
                    Phase.RESULT -> {}
                }
            }

            // Bottom controls
            BottomControls(
                state = state,
                hasPermission = hasPermission,
                onMicClick = {
                    if (!hasPermission) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@BottomControls
                    }
                    if (state.isListening) {
                        sttManager?.stop()
                    } else {
                        viewModel.onUserTurnReady()
                        sttManager?.startListening(
                            onResult = { viewModel.onSttResult(it) },
                            onPartial = { viewModel.onPartialResult(it) },
                            onError = { viewModel.onSttError() }
                        )
                    }
                },
                onReplay = { viewModel.replayCurrentTurn() },
                onSkip = { viewModel.skipPhase() }
            )
        }
    }
}

@Composable
private fun PhaseProgressBar(phase: Phase) {
    val phases = listOf(Phase.DEMO, Phase.ROLE_A, Phase.ROLE_B, Phase.FINAL_TEST)
    val currentIdx = phases.indexOf(phase).coerceAtLeast(0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        phases.forEachIndexed { idx, p ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (idx <= currentIdx) Primary else SurfaceVariant
                    )
            )
        }
    }
}

@Composable
private fun DemoContent(turns: List<Turn>, currentIndex: Int) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        turns.forEachIndexed { idx, turn ->
            val isActive = (currentIndex % 2 == 0 && idx == 0) ||
                    (currentIndex % 2 == 1 && idx == 1)
            TurnBubble(
                turn = turn,
                isActive = isActive,
                isUserRole = false
            )
        }
    }
}

@Composable
private fun PracticeContent(
    turns: List<Turn>,
    currentIndex: Int,
    userRole: String,
    isUserTurn: Boolean,
    spokenText: String,
    isListening: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        turns.forEach { turn ->
            TurnBubble(
                turn = turn,
                isActive = true,
                isUserRole = turn.role == userRole
            )
        }

        if (isUserTurn && spokenText.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = SuccessColor.copy(alpha = 0.1f)
                )
            ) {
                Text(
                    text = spokenText,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = SuccessColor
                )
            }
        }
    }
}

@Composable
private fun TestContent(
    testTurn: Turn?,
    spokenText: String,
    isListening: Boolean,
    testIndex: Int,
    totalTests: Int
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = WarningColor.copy(alpha = 0.1f)
        ) {
            Text(
                text = "테스트 ${testIndex + 1} / $totalTests",
                color = WarningColor,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (testTurn != null) {
            // Show Korean hint only
            Text(
                text = testTurn.ko,
                style = MaterialTheme.typography.headlineMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )

            if (spokenText.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Primary.copy(alpha = 0.08f)
                    )
                ) {
                    Text(
                        text = spokenText,
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Primary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun TurnBubble(
    turn: Turn,
    isActive: Boolean,
    isUserRole: Boolean
) {
    val bgColor = if (turn.role == "A") RoleABg else RoleBBg
    val accentColor = if (turn.role == "A") RoleAColor else RoleBColor

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) bgColor else SurfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isActive) 2.dp else 0.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = turn.role,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                if (isUserRole) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "YOU",
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // English text - LARGE, fills width
            Text(
                text = turn.en,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) TextPrimary else TextHint,
                lineHeight = 40.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Korean translation
            Text(
                text = turn.ko,
                fontSize = 18.sp,
                color = TextSecondary,
                lineHeight = 24.sp
            )
        }
    }
}

@Composable
private fun BottomControls(
    state: PracticeState,
    hasPermission: Boolean,
    onMicClick: () -> Unit,
    onReplay: () -> Unit,
    onSkip: () -> Unit
) {
    val dialogue = state.dialogue ?: return
    val isUserTurn = when (state.phase) {
        Phase.ROLE_A, Phase.ROLE_B -> {
            dialogue.turns.getOrNull(state.currentTurnIndex)?.role == state.userRole
        }
        Phase.FINAL_TEST -> true
        else -> false
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Surface,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Replay button
            FilledTonalButton(
                onClick = onReplay,
                enabled = !state.isListening,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(56.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("다시 듣기", fontSize = 16.sp)
            }

            // Mic button (only when it's user's turn)
            if (isUserTurn && !state.isPlaying) {
                MicButton(
                    isListening = state.isListening,
                    onClick = onMicClick
                )
            }

            // Skip button
            TextButton(
                onClick = onSkip,
                enabled = !state.isPlaying,
                modifier = Modifier.height(56.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("건너뛰기", fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun MicButton(isListening: Boolean, onClick: () -> Unit) {
    val pulseAnim = rememberInfiniteTransition(label = "pulse")
    val scale by pulseAnim.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Button(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier
            .size(72.dp)
            .then(if (isListening) Modifier.scale(scale) else Modifier),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isListening) ErrorColor else Primary
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        Icon(
            Icons.Rounded.Mic,
            contentDescription = if (isListening) "듣는 중" else "말하기",
            modifier = Modifier.size(32.dp),
            tint = Color.White
        )
    }
}

private fun getPhaseLabel(phase: Phase, repeat: Int, maxRepeat: Int): String {
    return when (phase) {
        Phase.DEMO -> "시범 듣기"
        Phase.ROLE_A -> "A역할 연습 ${repeat + 1}/$maxRepeat"
        Phase.ROLE_B -> "B역할 연습 ${repeat + 1}/$maxRepeat"
        Phase.FINAL_TEST -> "최종 테스트"
        Phase.RESULT -> "결과"
    }
}
