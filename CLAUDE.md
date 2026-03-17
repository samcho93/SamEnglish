# CLAUDE.md — 영어회화 안드로이드 앱 (English Conversation Practice App)

## 프로젝트 개요

기초 학습자를 위한 안드로이드 영어회화 연습 앱.  
일상 대화 및 영화/드라마 대사를 소재로, 대화형 반복 학습과 역할 전환 연습, 최종 테스트를 지원한다.  
큰 글씨, 부드러운 TTS, 단순한 UI로 운전 중이나 시력이 좋지 않은 사용자도 쉽게 사용할 수 있다.

---

## 기술 스택

| 항목 | 선택 |
|------|------|
| 언어 | Kotlin |
| 최소 SDK | API 26 (Android 8.0) |
| 타겟 SDK | API 35 |
| 빌드 시스템 | Gradle (Kotlin DSL, `build.gradle.kts`) |
| UI | Jetpack Compose |
| 아키텍처 | MVVM + StateFlow |
| TTS | Android TextToSpeech (Locale.US, pitch/rate 조정) + 선택적으로 Google Cloud TTS |
| 음성 인식 | Android SpeechRecognizer (RecognitionListener) |
| DI | 없음 (간단한 구조 유지, 필요 시 Hilt 추가) |
| 데이터 | 로컬 JSON 파일 (assets/dialogues/) |
| 내비게이션 | Jetpack Navigation Compose |

---

## 디렉토리 구조

```
app/
├── src/main/
│   ├── assets/
│   │   └── dialogues/
│   │       ├── daily_001.json          # 일상 대화 세트
│   │       ├── daily_002.json
│   │       ├── movie_001.json          # 영화/드라마 대사 세트
│   │       └── ...
│   ├── java/com/example/englishconv/
│   │   ├── MainActivity.kt
│   │   ├── data/
│   │   │   ├── model/
│   │   │   │   ├── Dialogue.kt         # 대화 데이터 모델
│   │   │   │   └── Turn.kt             # 한 줄 대사 모델
│   │   │   └── repository/
│   │   │       └── DialogueRepository.kt
│   │   ├── ui/
│   │   │   ├── home/
│   │   │   │   └── HomeScreen.kt       # 카테고리 선택 화면
│   │   │   ├── practice/
│   │   │   │   ├── PracticeScreen.kt   # 메인 연습 화면
│   │   │   │   └── PracticeViewModel.kt
│   │   │   ├── result/
│   │   │   │   └── ResultScreen.kt     # 결과/통과 화면
│   │   │   └── theme/
│   │   │       ├── Theme.kt
│   │   │       └── Type.kt
│   │   ├── tts/
│   │   │   └── TtsManager.kt           # TTS 래퍼
│   │   └── stt/
│   │       └── SttManager.kt           # 음성 인식 래퍼
│   └── res/
│       └── ...
```

---

## 데이터 모델

### `assets/dialogues/daily_001.json` 형식

```json
{
  "id": "daily_001",
  "category": "daily",
  "title": "Greeting a Colleague",
  "level": "beginner",
  "turns": [
    {
      "role": "A",
      "en": "Good morning! How are you?",
      "ko": "좋은 아침이에요! 어떻게 지내세요?"
    },
    {
      "role": "B",
      "en": "I'm doing great, thanks! And you?",
      "ko": "잘 지내요, 감사해요! 당신은요?"
    },
    {
      "role": "A",
      "en": "Pretty good. Ready for the day!",
      "ko": "꽤 좋아요. 오늘 하루 준비됐어요!"
    }
  ]
}
```

### `Dialogue.kt`

```kotlin
data class Dialogue(
    val id: String,
    val category: String,   // "daily" | "movie"
    val title: String,
    val level: String,      // "beginner"
    val turns: List<Turn>
)

data class Turn(
    val role: String,       // "A" | "B"
    val en: String,
    val ko: String
)
```

---

## TTS 설정 (`TtsManager.kt`)

```kotlin
class TtsManager(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech = TextToSpeech(context, this)
    private var isReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            tts.setSpeechRate(0.85f)   // 기초자 배려: 약간 느리게
            tts.setPitch(1.05f)        // 자연스러운 피치
            isReady = true
        }
    }

    fun speak(text: String, onDone: () -> Unit = {}) {
        if (!isReady) return
        val params = Bundle()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "utt_id")
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { onDone() }
            override fun onError(utteranceId: String?) {}
        })
    }

    fun stop() = tts.stop()
    fun shutdown() = tts.shutdown()
}
```

**TTS 선택 우선순위:**
1. 기기에 Google TTS 엔진이 설치된 경우 → `com.google.android.tts` 엔진 명시 지정
2. 없으면 시스템 기본 TTS 사용
3. 선택적으로: Google Cloud Text-to-Speech API (WaveNet 음성) 연동 가능 — API Key 필요

---

## 연습 흐름 (PracticeViewModel 상태 머신)

```
[DialogueLoaded]
      │
      ▼
[Listening: Phase = DEMO]        ← 앱이 A, B 모두 자동 TTS 재생 (전체 시범)
      │  (시범 완료)
      ▼
[Listening: Phase = ROLE_A]      ← 사용자가 A 역할, 앱이 B 역할 TTS
      │  (반복 횟수 도달)
      ▼
[Listening: Phase = ROLE_B]      ← 사용자가 B 역할, 앱이 A 역할 TTS
      │  (반복 횟수 도달)
      ▼
[FinalTest]                      ← 사용자가 한 역할 전체를 STT로 응답, 정확도 평가
      │  (통과)
      ▼
[Pass / Result]
```

### 반복 횟수 기본값

| 단계 | 기본 반복 |
|------|----------|
| 시범(DEMO) | 1회 |
| 역할 A 연습 | 3회 |
| 역할 B 연습 | 3회 |
| 최종 테스트 | 1회 (통과 조건 충족 시 종료) |

---

## 화면 UI 규칙

### 핵심 원칙
- **화면에는 현재 주고받는 문장만 표시** — 대화 목록 스크롤 없음
- **글자 크기: 최소 28sp, 기본 34sp** — 운전 중·시력 약자 배려
- **한 화면 = 현재 Turn 영어 문장 + 한국어 번역**
- 버튼은 크게, 아이콘+텍스트 병행

### PracticeScreen 레이아웃

```
┌─────────────────────────────────────┐
│  [카테고리명]  Phase: A역할 연습 2/3  │  ← 상단 상태바 (작은 글씨)
├─────────────────────────────────────┤
│                                     │
│   A: Good morning!                  │  ← 영어 (34sp, Bold)
│      좋은 아침이에요!                │  ← 한국어 (20sp, Gray)
│                                     │
│   B: I'm doing great, thanks!       │  ← 영어 (34sp)
│      잘 지내요, 감사해요!            │  ← 한국어 (20sp)
│                                     │
│  ┌─────────────────────────────┐    │
│  │  🎤  말하세요... (STT 대기)  │    │  ← 사용자 입력 영역
│  └─────────────────────────────┘    │
│                                     │
│  [🔊 다시 듣기]   [⏭ 건너뛰기]      │  ← 하단 버튼
└─────────────────────────────────────┘
```

---

## STT (음성 인식) 설정 (`SttManager.kt`)

```kotlin
class SttManager(context: Context) {

    private val recognizer = SpeechRecognizer.createSpeechRecognizer(context)

    fun startListening(onResult: (String) -> Unit, onError: () -> Unit) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull() ?: ""
                onResult(text)
            }
            override fun onError(error: Int) { onError() }
            // ... 나머지 오버라이드
        })
        recognizer.startListening(intent)
    }

    fun stop() = recognizer.stopListening()
    fun destroy() = recognizer.destroy()
}
```

---

## 최종 테스트 통과 조건

```kotlin
fun evaluateAnswer(expected: String, spoken: String): Boolean {
    val e = expected.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
    val s = spoken.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
    val similarity = computeSimilarity(e, s)   // 단어 일치율
    return similarity >= 0.70f                  // 70% 이상이면 통과
}

fun computeSimilarity(a: String, b: String): Float {
    val wordsA = a.split(" ").toSet()
    val wordsB = b.split(" ").toSet()
    val intersection = wordsA.intersect(wordsB).size
    return intersection.toFloat() / wordsA.size.coerceAtLeast(1)
}
```

통과 기준: **각 Turn에서 70% 이상 단어 일치 → 전체 Turn 통과율 80% 이상이면 최종 Pass**

---

## 권한 (AndroidManifest.xml)

```xml
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.INTERNET" />
```

런타임 권한: `RECORD_AUDIO` — 첫 연습 시작 시 요청

---

## 빌드 의존성 (`build.gradle.kts` app 모듈)

```kotlin
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui:1.6.8")
    implementation("androidx.compose.material3:material3:1.2.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("com.google.code.gson:gson:2.10.1")   // JSON 파싱
}
```

---

## 홈 화면 카테고리

| 카테고리 | 설명 | 아이콘 |
|----------|------|--------|
| Daily Conversations | 일상 대화 (인사, 쇼핑, 레스토랑 등) | 💬 |
| Movie & Drama Lines | 영화·드라마 명대사 | 🎬 |
| Travel English | 여행 영어 (공항, 호텔 등) | ✈️ |
| Business Basic | 기초 비즈니스 영어 | 💼 |

각 카테고리에 대화 세트 최소 10개 이상 포함.

---

## 구현 순서 (추천)

1. **프로젝트 생성** — Jetpack Compose Empty Activity 템플릿
2. **JSON 모델 + Repository** — assets 로딩, Gson 파싱
3. **TtsManager** — 기본 TTS 동작 확인
4. **HomeScreen** — 카테고리 선택 UI
5. **PracticeViewModel** — 상태 머신 (DEMO → ROLE_A → ROLE_B → TEST)
6. **PracticeScreen** — 큰 글씨 UI, TTS 자동 재생 연결
7. **SttManager** — 음성 인식 연결
8. **평가 로직** — 단어 유사도 계산
9. **ResultScreen** — 통과/실패 화면
10. **대화 콘텐츠 추가** — JSON 파일 20~30개 작성
11. **테스트 및 TTS 엔진 튜닝**

---

## 주의사항 / 제약

- TTS `speak()` 완료 콜백(`onDone`) 기반으로 다음 Turn 진행 — 타이머 대신 콜백 사용
- `SpeechRecognizer`는 반드시 **Main Thread**에서 생성 및 호출
- 화면 회전 시 ViewModel이 상태를 유지해야 하므로 `rememberSaveable` 또는 StateFlow 사용
- 운전 중 사용 고려: 터치 영역 최소 48dp 이상, 대비비 4.5:1 이상 유지
- 최종 테스트에서 STT가 실패할 경우 재시도 최대 3회 허용 후 자동 넘어감

---

## YouTube 자막 연동 (youtube-transcript-api + Claude API)

YouTube 영상 URL을 입력하면 자막을 추출하고, Claude API가 이를 A/B 대화 형식 + 한국어 번역 JSON으로 변환하여 앱에 바로 추가하는 기능.

---

### 전체 아키텍처

```
[Android 앱]
    │  YouTube URL 전송 (HTTP POST)
    ▼
[Python 백엔드 서버 - FastAPI]
    │  youtube-transcript-api로 자막 추출
    │  Claude API로 대화 구조화 + 번역
    ▼
[Dialogue JSON 반환]
    │
    ▼
[Android 앱] → Room DB에 저장 → 홈 화면 "내 대화" 카테고리에 표시
```

---

### 백엔드 서버 (`backend/`)

#### 디렉토리 구조

```
backend/
├── main.py                 # FastAPI 앱 진입점
├── transcript_fetcher.py   # youtube-transcript-api 래퍼
├── claude_converter.py     # Claude API 호출 + JSON 변환
├── models.py               # Pydantic 모델
├── requirements.txt
└── .env                    # ANTHROPIC_API_KEY
```

#### `requirements.txt`

```
fastapi==0.111.0
uvicorn==0.30.1
youtube-transcript-api==0.6.2
anthropic==0.28.0
python-dotenv==1.0.1
pydantic==2.7.4
```

#### `transcript_fetcher.py`

```python
from youtube_transcript_api import YouTubeTranscriptApi
from youtube_transcript_api._errors import NoTranscriptFound, TranscriptsDisabled
import re

def extract_video_id(url: str) -> str:
    """YouTube URL에서 video ID 추출"""
    patterns = [
        r"v=([a-zA-Z0-9_-]{11})",
        r"youtu\.be/([a-zA-Z0-9_-]{11})",
        r"shorts/([a-zA-Z0-9_-]{11})"
    ]
    for p in patterns:
        m = re.search(p, url)
        if m:
            return m.group(1)
    raise ValueError("유효한 YouTube URL이 아닙니다.")

def fetch_transcript(url: str, max_chars: int = 3000) -> str:
    """
    영어 자막 우선 → 없으면 자동생성 자막 사용.
    대화 추출에 충분한 분량(max_chars)만 잘라서 반환.
    """
    video_id = extract_video_id(url)
    try:
        transcript_list = YouTubeTranscriptApi.list_transcripts(video_id)
        # 수동 영어 자막 우선
        try:
            transcript = transcript_list.find_manually_created_transcript(["en"])
        except NoTranscriptFound:
            transcript = transcript_list.find_generated_transcript(["en"])

        entries = transcript.fetch()
        # 타임스탬프 제거, 텍스트만 합치기
        full_text = " ".join(e["text"].replace("\n", " ") for e in entries)
        return full_text[:max_chars]

    except TranscriptsDisabled:
        raise RuntimeError("이 영상은 자막이 비활성화되어 있습니다.")
    except NoTranscriptFound:
        raise RuntimeError("영어 자막을 찾을 수 없습니다.")
```

#### `claude_converter.py`

```python
import anthropic
import json
import os
from dotenv import load_dotenv

load_dotenv()
client = anthropic.Anthropic(api_key=os.environ["ANTHROPIC_API_KEY"])

SYSTEM_PROMPT = """
You are an English conversation curriculum designer for Korean beginners.
Given raw YouTube subtitle text, extract a natural 2-person dialogue (6~12 turns).
Rules:
- Only use sentences that appear (or are paraphrased) from the subtitle text.
- Alternate roles: A speaks first, then B, then A, etc.
- Each sentence must be beginner-friendly (short, clear, common vocabulary).
- Provide a Korean translation for every English line.
- Output ONLY valid JSON. No markdown, no explanation.

Output format:
{
  "title": "<short descriptive title in English>",
  "category": "youtube",
  "level": "beginner",
  "source_url": "<will be filled by server>",
  "turns": [
    {"role": "A", "en": "...", "ko": "..."},
    {"role": "B", "en": "...", "ko": "..."}
  ]
}
"""

def convert_to_dialogue(raw_text: str, source_url: str) -> dict:
    response = client.messages.create(
        model="claude-opus-4-5",
        max_tokens=1500,
        system=SYSTEM_PROMPT,
        messages=[
            {"role": "user", "content": f"YouTube subtitle text:\n\n{raw_text}"}
        ]
    )
    raw_json = response.content[0].text.strip()
    dialogue = json.loads(raw_json)
    dialogue["source_url"] = source_url
    # 고유 ID 생성
    import hashlib, time
    uid = hashlib.md5(source_url.encode()).hexdigest()[:8]
    dialogue["id"] = f"yt_{uid}"
    return dialogue
```

#### `main.py`

```python
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from transcript_fetcher import fetch_transcript
from claude_converter import convert_to_dialogue

app = FastAPI(title="English Conv - YouTube Importer")

class ImportRequest(BaseModel):
    url: str

@app.post("/import")
async def import_youtube(req: ImportRequest):
    try:
        raw_text = fetch_transcript(req.url)
        dialogue = convert_to_dialogue(raw_text, req.url)
        return dialogue
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    except RuntimeError as e:
        raise HTTPException(status_code=422, detail=str(e))
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"서버 오류: {e}")

@app.get("/health")
def health():
    return {"status": "ok"}
```

서버 실행:
```bash
uvicorn main:app --host 0.0.0.0 --port 8000
```

---

### Android 앱 추가 구현

#### 의존성 추가 (`build.gradle.kts`)

```kotlin
// 기존 의존성에 추가
implementation("com.squareup.retrofit2:retrofit:2.11.0")
implementation("com.squareup.retrofit2:converter-gson:2.11.0")
implementation("androidx.room:room-runtime:2.6.1")
implementation("androidx.room:room-ktx:2.6.1")
kapt("androidx.room:room-compiler:2.6.1")
```

#### 네트워크 모델 (`data/remote/YoutubeImportApi.kt`)

```kotlin
interface YoutubeImportApi {
    @POST("import")
    suspend fun importDialogue(
        @Body request: ImportRequest
    ): Dialogue
}

data class ImportRequest(val url: String)

// Retrofit 인스턴스 (개발: localhost, 배포: 실제 서버 URL)
object RetrofitClient {
    private const val BASE_URL = "http://10.0.2.2:8000/"  // 에뮬레이터용 localhost
    // 실기기 테스트 시: "http://<서버IP>:8000/"

    val api: YoutubeImportApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(YoutubeImportApi::class.java)
    }
}
```

#### Room DB (`data/local/`)

```kotlin
// DialogueEntity.kt
@Entity(tableName = "dialogues")
data class DialogueEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val level: String,
    val sourceUrl: String?,
    val turnsJson: String          // Turn 리스트를 JSON 직렬화하여 저장
)

// DialogueDao.kt
@Dao
interface DialogueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(dialogue: DialogueEntity)

    @Query("SELECT * FROM dialogues WHERE category = :category")
    fun getByCategory(category: String): Flow<List<DialogueEntity>>

    @Query("SELECT * FROM dialogues")
    fun getAll(): Flow<List<DialogueEntity>>

    @Delete
    suspend fun delete(dialogue: DialogueEntity)
}
```

#### YouTube Import 화면 (`ui/youtube/YoutubeImportScreen.kt`)

```
┌─────────────────────────────────────┐
│  ←  YouTube에서 대화 가져오기         │
├─────────────────────────────────────┤
│                                     │
│  YouTube URL을 붙여넣으세요           │
│  ┌───────────────────────────────┐  │
│  │ https://youtu.be/...          │  │
│  └───────────────────────────────┘  │
│                                     │
│  💡 영어 자막이 있는 영상을 사용하세요  │
│     (드라마, 영화 클립 추천)          │
│                                     │
│        [ 📥 가져오기 ]               │  ← 큰 버튼
│                                     │
│  ──── 가져오는 중... ────             │  ← 로딩 상태
│  ✅ 완료! "Greeting Scene" 추가됨     │  ← 성공 상태
│                                     │
│  [ 바로 연습하기 ]  [ 목록으로 ]       │
└─────────────────────────────────────┘
```

#### YoutubeImportViewModel

```kotlin
class YoutubeImportViewModel : ViewModel() {

    sealed class ImportState {
        object Idle : ImportState()
        object Loading : ImportState()
        data class Success(val dialogue: Dialogue) : ImportState()
        data class Error(val message: String) : ImportState()
    }

    private val _state = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = _state

    fun importFromUrl(url: String, dao: DialogueDao) {
        viewModelScope.launch {
            _state.value = ImportState.Loading
            try {
                val dialogue = RetrofitClient.api.importDialogue(ImportRequest(url))
                // Room에 저장
                dao.insert(dialogue.toEntity())
                _state.value = ImportState.Success(dialogue)
            } catch (e: Exception) {
                _state.value = ImportState.Error(e.message ?: "알 수 없는 오류")
            }
        }
    }
}
```

---

### 홈 화면 카테고리 업데이트

| 카테고리 | 설명 | 아이콘 | 데이터 소스 |
|----------|------|--------|------------|
| Daily Conversations | 일상 대화 | 💬 | assets JSON |
| Movie & Drama Lines | 영화·드라마 명대사 | 🎬 | assets JSON |
| Travel English | 여행 영어 | ✈️ | assets JSON |
| Business Basic | 기초 비즈니스 영어 | 💼 | assets JSON |
| **📺 YouTube 가져오기** | **URL로 자막 추출** | **📺** | **백엔드 + Room DB** |
| **내가 추가한 대화** | **YouTube로 저장한 세트** | **⭐** | **Room DB** |

---

### 구현 순서 추가 (기존 11단계 이후)

12. **백엔드 서버 구축** — FastAPI + youtube-transcript-api + anthropic SDK 설치 및 로컬 테스트
13. **Room DB 추가** — `DialogueEntity`, `DialogueDao`, `AppDatabase` 구현
14. **Retrofit 연동** — `YoutubeImportApi`, `RetrofitClient` 구현
15. **YoutubeImportScreen + ViewModel** — URL 입력 → 로딩 → 저장 흐름 구현
16. **홈 화면 업데이트** — "YouTube 가져오기" 카테고리 및 저장된 대화 목록 표시
17. **백엔드 배포** — Railway / Render / GCP Cloud Run 등에 배포 후 BASE_URL 변경

---

### 주의사항 (YouTube 연동)

- `youtube-transcript-api`는 자동 생성 자막(auto-caption)도 지원하나 품질 편차 있음 — 수동 자막 영상 권장
- 저작권 고려: 추출된 자막은 학습 목적으로만 사용, 앱 외부 배포 금지
- Claude API 호출 비용 절감: 자막 텍스트를 3,000자로 제한 (`max_chars`)
- 백엔드 서버 주소는 `BuildConfig`로 환경별 분리 (debug/release)
- 네트워크 오류 시 앱이 크래시되지 않도록 `try-catch` + 사용자 안내 메시지 필수

---

## 향후 확장 고려

- 학습 이력 저장 및 통계 (Room DB 확장)
- 발음 점수 피드백 (외부 발음 평가 API)
- Google Cloud WaveNet TTS로 더 자연스러운 음성
- Claude API 직접 연동 → 주제 입력만으로 대화 자동 생성
