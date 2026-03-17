package com.example.englishconv.ui.practice

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.englishconv.data.model.Dialogue
import com.example.englishconv.data.model.Turn
import com.example.englishconv.data.repository.DialogueRepository
import com.example.englishconv.tts.TtsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase {
    DEMO,       // App plays all turns via TTS
    ROLE_A,     // User speaks A, App plays B
    ROLE_B,     // User speaks B, App plays A
    FINAL_TEST, // User speaks assigned role, evaluated
    RESULT      // Show pass/fail
}

data class PracticeState(
    val dialogue: Dialogue? = null,
    val phase: Phase = Phase.DEMO,
    val currentTurnIndex: Int = 0,
    val repeatCount: Int = 0,
    val maxRepeat: Int = 1,
    val isPlaying: Boolean = false,
    val isListening: Boolean = false,
    val spokenText: String = "",
    val userRole: String = "A",
    val testResults: List<Boolean> = emptyList(),
    val testTurnIndex: Int = 0,
    val sttRetryCount: Int = 0,
    val passed: Boolean = false,
    val score: Float = 0f
)

class PracticeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DialogueRepository(application)
    val ttsManager = TtsManager(application)

    private val _state = MutableStateFlow(PracticeState())
    val state: StateFlow<PracticeState> = _state

    fun loadDialogue(dialogueId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dialogue = repository.loadById(dialogueId) ?: return@launch
            _state.update {
                it.copy(
                    dialogue = dialogue,
                    phase = Phase.DEMO,
                    currentTurnIndex = 0,
                    repeatCount = 0,
                    maxRepeat = 1,
                    testResults = emptyList()
                )
            }
        }
    }

    fun startDemo() {
        _state.update { it.copy(phase = Phase.DEMO, currentTurnIndex = 0, isPlaying = true) }
        playCurrentTurn()
    }

    fun startRoleA() {
        _state.update {
            it.copy(
                phase = Phase.ROLE_A,
                currentTurnIndex = 0,
                repeatCount = 0,
                maxRepeat = 3,
                userRole = "A",
                isPlaying = false,
                isListening = false,
                spokenText = ""
            )
        }
    }

    fun startRoleB() {
        _state.update {
            it.copy(
                phase = Phase.ROLE_B,
                currentTurnIndex = 0,
                repeatCount = 0,
                maxRepeat = 3,
                userRole = "B",
                isPlaying = false,
                isListening = false,
                spokenText = ""
            )
        }
    }

    fun startFinalTest() {
        _state.update {
            it.copy(
                phase = Phase.FINAL_TEST,
                currentTurnIndex = 0,
                testTurnIndex = 0,
                testResults = emptyList(),
                sttRetryCount = 0,
                isPlaying = false,
                isListening = false,
                spokenText = ""
            )
        }
    }

    fun playCurrentTurn() {
        val s = _state.value
        val dialogue = s.dialogue ?: return
        if (s.currentTurnIndex >= dialogue.turns.size) {
            onPhaseComplete()
            return
        }
        val turn = dialogue.turns[s.currentTurnIndex]
        _state.update { it.copy(isPlaying = true) }
        ttsManager.speak(turn.en) {
            viewModelScope.launch(Dispatchers.Main) {
                advanceAfterTts()
            }
        }
    }

    private fun advanceAfterTts() {
        val s = _state.value
        val dialogue = s.dialogue ?: return

        when (s.phase) {
            Phase.DEMO -> {
                val next = s.currentTurnIndex + 1
                if (next < dialogue.turns.size) {
                    _state.update { it.copy(currentTurnIndex = next) }
                    playCurrentTurn()
                } else {
                    _state.update { it.copy(isPlaying = false) }
                    onPhaseComplete()
                }
            }
            Phase.ROLE_A, Phase.ROLE_B -> {
                _state.update { it.copy(isPlaying = false) }
                val currentTurn = dialogue.turns[s.currentTurnIndex]
                if (currentTurn.role == s.userRole) {
                    // User's turn - wait for STT
                    _state.update { it.copy(isListening = false, spokenText = "") }
                } else {
                    // Move to next turn
                    moveToNextTurn()
                }
            }
            Phase.FINAL_TEST -> {
                _state.update { it.copy(isPlaying = false) }
                // Wait for user STT
            }
            Phase.RESULT -> {}
        }
    }

    fun onUserTurnReady() {
        // Called when user is ready to speak their turn
        _state.update { it.copy(isListening = true, spokenText = "") }
    }

    fun onSttResult(spokenText: String) {
        val s = _state.value
        val dialogue = s.dialogue ?: return
        _state.update { it.copy(isListening = false, spokenText = spokenText) }

        when (s.phase) {
            Phase.ROLE_A, Phase.ROLE_B -> {
                // In practice mode, just accept and move on
                viewModelScope.launch(Dispatchers.Main) {
                    kotlinx.coroutines.delay(800)
                    moveToNextTurn()
                }
            }
            Phase.FINAL_TEST -> {
                val userTurns = dialogue.turns.filter { it.role == s.userRole }
                if (s.testTurnIndex < userTurns.size) {
                    val expected = userTurns[s.testTurnIndex]
                    val passed = evaluateAnswer(expected.en, spokenText)
                    val results = s.testResults + passed

                    if (s.testTurnIndex + 1 >= userTurns.size) {
                        // All turns tested
                        val passRate = results.count { it }.toFloat() / results.size
                        _state.update {
                            it.copy(
                                testResults = results,
                                passed = passRate >= 0.80f,
                                score = passRate,
                                phase = Phase.RESULT
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                testResults = results,
                                testTurnIndex = s.testTurnIndex + 1,
                                spokenText = "",
                                sttRetryCount = 0
                            )
                        }
                        // Play the other role's turn then wait
                        playNextTestTurn()
                    }
                }
            }
            else -> {}
        }
    }

    fun onSttError() {
        val s = _state.value
        _state.update { it.copy(isListening = false) }

        if (s.phase == Phase.FINAL_TEST && s.sttRetryCount < 3) {
            _state.update { it.copy(sttRetryCount = s.sttRetryCount + 1) }
        } else if (s.phase == Phase.FINAL_TEST) {
            // Auto-skip after 3 retries
            onSttResult("")
        }
    }

    fun onPartialResult(text: String) {
        _state.update { it.copy(spokenText = text) }
    }

    private fun moveToNextTurn() {
        val s = _state.value
        val dialogue = s.dialogue ?: return
        val next = s.currentTurnIndex + 1

        if (next >= dialogue.turns.size) {
            val newRepeat = s.repeatCount + 1
            if (newRepeat >= s.maxRepeat) {
                onPhaseComplete()
            } else {
                _state.update {
                    it.copy(
                        currentTurnIndex = 0,
                        repeatCount = newRepeat,
                        spokenText = ""
                    )
                }
                startCurrentTurn()
            }
        } else {
            _state.update { it.copy(currentTurnIndex = next, spokenText = "") }
            startCurrentTurn()
        }
    }

    private fun startCurrentTurn() {
        val s = _state.value
        val dialogue = s.dialogue ?: return
        val turn = dialogue.turns[s.currentTurnIndex]

        if (turn.role != s.userRole) {
            // App's turn - play TTS
            playCurrentTurn()
        }
        // If user's turn, wait for STT (UI handles this)
    }

    private fun playNextTestTurn() {
        val s = _state.value
        val dialogue = s.dialogue ?: return
        // Find next non-user turn to play
        val otherRole = if (s.userRole == "A") "B" else "A"
        val otherTurns = dialogue.turns.filter { it.role == otherRole }
        if (s.testTurnIndex < otherTurns.size) {
            val turn = otherTurns[s.testTurnIndex]
            _state.update { it.copy(isPlaying = true, currentTurnIndex = dialogue.turns.indexOf(turn)) }
            ttsManager.speak(turn.en) {
                viewModelScope.launch(Dispatchers.Main) {
                    _state.update { it.copy(isPlaying = false) }
                }
            }
        }
    }

    private fun onPhaseComplete() {
        when (_state.value.phase) {
            Phase.DEMO -> startRoleA()
            Phase.ROLE_A -> startRoleB()
            Phase.ROLE_B -> startFinalTest()
            Phase.FINAL_TEST -> {}
            Phase.RESULT -> {}
        }
    }

    fun skipPhase() {
        onPhaseComplete()
    }

    fun replayCurrentTurn() {
        playCurrentTurn()
    }

    fun getCurrentTurn(): Turn? {
        val s = _state.value
        val dialogue = s.dialogue ?: return null
        return dialogue.turns.getOrNull(s.currentTurnIndex)
    }

    fun getCurrentPairTurns(): List<Turn> {
        val s = _state.value
        val dialogue = s.dialogue ?: return emptyList()
        // Show the current pair (A+B) around current index
        val idx = s.currentTurnIndex
        val startIdx = if (idx % 2 == 0) idx else idx - 1
        return dialogue.turns.subList(
            startIdx.coerceAtLeast(0),
            (startIdx + 2).coerceAtMost(dialogue.turns.size)
        )
    }

    fun getTestCurrentTurn(): Turn? {
        val s = _state.value
        val dialogue = s.dialogue ?: return null
        val userTurns = dialogue.turns.filter { it.role == s.userRole }
        return userTurns.getOrNull(s.testTurnIndex)
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
    }

    companion object {
        fun evaluateAnswer(expected: String, spoken: String): Boolean {
            val e = expected.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
            val s = spoken.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
            return computeSimilarity(e, s) >= 0.70f
        }

        fun computeSimilarity(a: String, b: String): Float {
            val wordsA = a.split(" ").filter { it.isNotBlank() }.toSet()
            val wordsB = b.split(" ").filter { it.isNotBlank() }.toSet()
            val intersection = wordsA.intersect(wordsB).size
            return intersection.toFloat() / wordsA.size.coerceAtLeast(1)
        }
    }
}
