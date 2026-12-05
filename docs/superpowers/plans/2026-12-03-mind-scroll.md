# Mind-Scroll Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. If the superpowers plugin is not installed, work task by task yourself with the same TDD rhythm and a review of each task's diff before moving on.

**Goal:** Build Mind-Scroll, a Kotlin/Jetpack Compose Android app: a vertical feed of facts with interleaved quizzes, spaced repetition, per-topic animated themes, local history. Content lives in the public repo, is published to GitHub Pages and syncs without an app update. The app ships through GitHub Releases for Obtainium.

**Architecture:** Multi-module Gradle project. Pure-Kotlin core modules hold the content model, answer checking, SRS and feed composition, and are shared with a JVM CLI that validates content and builds the published site. Android modules hold Room persistence, sync, the design system (themes, fonts, animated backgrounds) and the feature screens. Three GitHub Actions workflows: CI, content publish (Pages), app release (tag → signed APK → GitHub Release).

**Tech Stack:** Kotlin 2.x, Jetpack Compose (BOM), Material 3, kotlinx.serialization, Room (KSP), DataStore, WorkManager, OkHttp, Hilt, Coroutines/Flow; tests with JUnit4, kotlin.test, Turbine, Robolectric, Compose UI test, OkHttp MockWebServer; GitHub Actions + GitHub Pages.

**Spec:** `docs/superpowers/specs/2026-12-03-mind-scroll-design.md` (copy of `references/design.md` in the skill). The design is in Romanian; all UI copy is Romanian.

## Global Constraints

- App name `Mind-Scroll`; `applicationId` **`ro.tudoras11.mindscroll`** — never change it. Kotlin base package `ro.tudoras11.mindscroll`.
- Repo `Tudoras11/Mind-Scroll` (public). Content base URL `https://tudoras11.github.io/Mind-Scroll/`.
- `minSdk 26`. UI language Romanian (strings in `res/values/strings.xml`); technical terms stay English.
- `versionCode` strictly increasing; derived from the release tag (Task 17).
- Keystore never committed; only GitHub Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- Commits use the GitHub noreply address of Tudoras11.
- A content push must never create an app release.
- Unknown question types and unknown JSON fields are ignored, never a crash. Topics with `schemaVersion` > `SUPPORTED_SCHEMA_VERSION` are not imported.
- Room: `exportSchema = true` into `core/data/schemas`; **destructive migrations are forbidden** (no `fallbackToDestructiveMigration*`).
- Progress (SRS state, review log, flags) is keyed by item id and survives any content re-import.
- Fill answers: lowercase, strip diacritics, trim, trim edge punctuation, collapse whitespace; Levenshtein ≤ 1 only for answers with length ≥ 5 **and no digits**; answers with digits must match exactly after normalization.
- Order questions count as correct only when the whole order is perfect.
- Feed: quiz card every 3–5 fact cards; ~70% review / 30% new when reviews are due; never more than 3 consecutive cards from one topic when 2+ topics are selected.
- Theme text contrast ≥ 4.5:1 (WCAG AA) for `onBackground/background` and `onSurface/surface`.
- Target 60 fps on mid-range devices; when the system animator scale is 0, reduce animations.

## Review Focus

1. **Old app meets new content** (unknown question `type`, extra fields, higher `schemaVersion`) → item/topic skipped, app keeps working. Tests in Task 1 and Task 7.
2. **Content edited after the user has progress** (fact text changed, fact removed, question added) → progress kept, removed items leave the feed, history stays. Test in Task 6.
3. **No network on first launch / connection drops mid-sync** → seed content is usable, a half-finished sync leaves the previous content intact. Tests in Task 7.
4. **Empty or exhausted selection** (no topics selected, everything reviewed, topic with only facts) → feed shows a clear state, no crash, no infinite loop. Tests in Task 9.
5. **Day boundaries** (streak and daily goal across midnight, time-zone change) → computed on the device's local date. Tests in Task 15.

---

## File Structure

```
settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml
app/                                  # Application, MainActivity, navigation, Hilt setup, seed assets wiring
core/model/      (pure Kotlin)        # content model + parser, AnswerChecker, Contrast
core/srs/        (pure Kotlin)        # Scheduler, Sm2Scheduler, FeedComposer, StatsCalculator
core/data/       (Android)            # Room DB, DAOs, TopicImporter, repositories, DataStore prefs, backup
core/sync/       (Android)            # ContentApi, ContentSyncer, SeedLoader, SyncWorker
core/designsystem/ (Android)          # TopicTheme→Compose, FontCatalog, BackgroundCatalog (14), motion helpers, particles, haptics
feature/feed/  feature/quiz/  feature/topics/  feature/stats/  feature/settings/
tools/content-cli/ (JVM)              # validate + build site (index.json + topics/*.json)
content/domains.json, content/<domain>/<topic>/{topic,facts,questions}.json
.github/workflows/{ci.yml, content-publish.yml, app-release.yml}
README.md
docs/superpowers/specs/…, docs/superpowers/plans/…
```

## Content format (authoritative; Task 1 encodes it)

`content/domains.json`
```json
{ "schemaVersion": 1, "domains": [ { "id": "networking", "name": "Inginerie networking", "emoji": "🌐", "order": 2 } ] }
```
`content/<domain>/<topic>/topic.json`
```json
{ "schemaVersion": 1, "id": "bgp", "domainId": "networking", "title": "BGP", "subtitle": "Border Gateway Protocol", "emoji": "🛰️", "order": 1,
  "theme": { "palette": { "primary": "#4FD1C5", "accent": "#F6AD55", "background": "#0B1220", "surface": "#111A2E", "onBackground": "#E2E8F0", "onSurface": "#E2E8F0" },
             "font": "mono", "background": { "key": "terminal-packets", "speed": 1.0, "density": 1.0 }, "particle": "bits" },
  "attribution": ["RFC 4271"] }
```
`facts.json`: `{ "facts": [ { "id": "bgp-f-0001", "text": "…", "detail": null, "tags": [], "source": null, "quote": false } ] }`
`questions.json`:
```json
{ "questions": [
  { "id": "bgp-q-0001", "type": "mcq",   "prompt": "…", "options": ["a","b","c","d"], "correct": [1], "explanation": "…", "factIds": ["bgp-f-0001"], "difficulty": 2 },
  { "id": "bgp-q-0002", "type": "fill",  "prompt": "…", "answers": ["LOCAL_PREF","local preference"], "hint": null, "explanation": "…", "factIds": [] },
  { "id": "bgp-q-0003", "type": "order", "prompt": "…", "items": ["Weight","LOCAL_PREF","Locally originated","AS_PATH"], "explanation": "…", "factIds": [] } ] }
```
Rules: ids are `<topicId>-f-NNNN` / `<topicId>-q-NNNN`, never reused; topic/domain ids match `^[a-z0-9]+(-[a-z0-9]+)*$`; fact `text` ≤ 280 chars; mcq 3–5 options; order 3–6 items; font keys: `serif-classic`, `serif-renaissance`, `sans`, `mono`, `display`; background keys: `parchment, heat-haze, rolling-stone, renaissance, mountain-air, fog, terminal-packets, label-swap, mosaic, tiles, steppe, ledger, starfield, organic`; particle keys: `sparks, petals, bits, coins, dust`.

Published site (built by content-cli): `index.json` = `{ "schemaVersion": 1, "generatedAt": "<ISO>", "movedTo": null, "domains": [...], "topics": [ { "id", "domainId", "schemaVersion", "hash": "<sha256 of bundle file>", "bytes", "path": "topics/<id>.json" } ] }`, and `topics/<id>.json` = `TopicBundle` (`{ "schemaVersion", "topic": {...topic.json}, "facts": [...], "questions": [...] }`).

---

### Task 1: Project scaffold, content model and parser, CI

**Files:**
- Create: Gradle root files, `gradle/libs.versions.toml`, all module `build.gradle.kts` from File Structure (empty modules compile), `app/src/main/.../MainActivity.kt` (shows "Mind-Scroll"), `.gitignore`
- Create: `core/model/src/main/kotlin/ro/tudoras11/mindscroll/model/Content.kt`, `ContentParser.kt`
- Test: `core/model/src/test/kotlin/.../ContentParserTest.kt`
- Create: `.github/workflows/ci.yml`

**Interfaces:**
- Produces:
  - `const val SUPPORTED_SCHEMA_VERSION = 1`
  - `@Serializable data class Domain(id, name, emoji, order: Int)`
  - `@Serializable data class TopicMeta(schemaVersion: Int, id, domainId, title, subtitle: String?, emoji, order: Int, theme: ThemeSpec, attribution: List<String> = emptyList())`
  - `@Serializable data class ThemeSpec(palette: Palette, font: String, background: BackgroundSpec, particle: String? = null)`; `Palette(primary, accent, background, surface, onBackground, onSurface)` as `#RRGGBB` strings; `BackgroundSpec(key: String, speed: Float = 1f, density: Float = 1f)`
  - `@Serializable data class Fact(id, text, detail: String? = null, tags: List<String> = emptyList(), source: String? = null, quote: Boolean = false)`
  - `sealed interface Question { val id; val prompt; val explanation; val factIds: List<String>; val difficulty: Int? }` with `Mcq(options: List<String>, correct: List<Int>)`, `Fill(answers: List<String>, hint: String?)`, `Order(items: List<String>)`
  - `data class TopicBundle(schemaVersion: Int, topic: TopicMeta, facts: List<Fact>, questions: List<Question>)`
  - `@Serializable data class ContentIndex(schemaVersion: Int, generatedAt: String, movedTo: String? = null, domains: List<Domain>, topics: List<IndexEntry>)`; `IndexEntry(id, domainId, schemaVersion: Int, hash, bytes: Long, path)`
  - `sealed interface ParseResult<out T> { data class Ok<T>(val value: T, val skippedQuestions: Int = 0); data class Unsupported(val schemaVersion: Int); data class Invalid(val message: String) }`
  - `object ContentParser { fun parseBundle(json: String): ParseResult<TopicBundle>; fun encodeBundle(b: TopicBundle): String; fun parseIndex(json: String): ParseResult<ContentIndex>; fun parseTopicMeta(json: String); fun parseFacts(json: String): List<Fact>; fun parseQuestions(json: String): Pair<List<Question>, Int /*skipped*/> }`

- [x] **Step 1: Scaffold the Gradle project** — all modules from File Structure, version catalog, Compose + Hilt + KSP + serialization plugins, `applicationId`/`namespace` per Global Constraints. Run: `./gradlew assembleDebug` → BUILD SUCCESSFUL.
- [x] **Step 2: Write the failing tests** in `ContentParserTest`:
  - `parses_all_three_question_types` — bundle with one mcq/fill/order → `Ok`, `questions.map { it::class }` == `[Mcq, Fill, Order]`, `skippedQuestions == 0`.
  - `skips_unknown_question_type` — add `{ "type": "match", ... }` → `Ok`, 3 questions, `skippedQuestions == 1`.
  - `ignores_unknown_fields` — extra `"foo": 1` on topic, fact and question → `Ok`.
  - `rejects_higher_schema_version` — `schemaVersion: 2` → `Unsupported(2)`.
  - `malformed_json_is_invalid` — `"{"` → `Invalid`.
  - `bundle_roundtrip` — `parseBundle(encodeBundle(b))` equals `Ok(b)`.
- [x] **Step 3: Run** `./gradlew :core:model:test` → FAIL (unresolved references).
- [x] **Step 4: Implement** `Content.kt` and `ContentParser.kt`. Use one `Json { ignoreUnknownKeys = true; explicitNulls = false }`; decode `questions` as `List<JsonObject>` and map on `"type"` so unknown types are counted, not thrown.
- [x] **Step 5: Run** `./gradlew :core:model:test` → PASS.
- [x] **Step 6: Add `ci.yml`** — on `pull_request` and `push` to `main`: JDK 17, Gradle cache, `./gradlew test lint`. (Task 3 appends content validation.)
- [x] **Step 7: Commit** `feat: scaffold project, content model and parser, CI`.

### Task 2: Answer checking and contrast

**Files:**
- Create: `core/model/.../AnswerChecker.kt`, `core/model/.../Contrast.kt`
- Test: `core/model/.../AnswerCheckerTest.kt`, `ContrastTest.kt`

**Interfaces:**
- Produces:
  - `object AnswerChecker { fun normalize(s: String): String; fun checkFill(input: String, answers: List<String>): FillResult; fun checkMcq(selected: Set<Int>, correct: List<Int>): Boolean; fun checkOrder(user: List<String>, correct: List<String>): OrderResult }`
  - `sealed interface FillResult { data object Exact; data class Tolerated(val canonical: String); data object Wrong }`
  - `data class OrderResult(val correct: Boolean, val perItem: List<Boolean>)` (perItem[i] = user[i] == correct[i])
  - `object Contrast { fun ratio(fgHex: String, bgHex: String): Double; fun passesAA(fgHex: String, bgHex: String): Boolean /* >= 4.5 */ }`

- [x] **Step 1: Write the failing tests:**
  - `normalize("  Ștefan cel Mare! ") == "stefan cel mare"`; `normalize("ÎNȚELEPCIUNE") == "intelepciune"`
  - `checkFill("stefan cel mare", listOf("Ștefan cel Mare")) == Exact`
  - `checkFill("constantinopol", listOf("Constantinopole")) is Tolerated` and canonical `== "Constantinopole"`
  - `checkFill("conztantinopal", listOf("Constantinopole")) == Wrong` (distance 2)
  - `checkFill("ago", listOf("AGP")) == Wrong` (length < 5, no tolerance)
  - `checkFill("1435", listOf("1453")) == Wrong`; `checkFill("1453", listOf("1453")) == Exact`
  - `checkFill("as path", listOf("AS_PATH", "as path")) == Exact`
  - `checkOrder(listOf("b","a","c"), listOf("a","b","c")) == OrderResult(false, listOf(false,false,true))`
  - `checkMcq(setOf(1), listOf(1))`; `!checkMcq(setOf(0,1), listOf(1))`
  - `Contrast.ratio("#000000","#FFFFFF")` ≈ 21.0 (±0.01); `!Contrast.passesAA("#777777","#888888")`
- [x] **Step 2: Run** `./gradlew :core:model:test` → FAIL.
- [x] **Step 3: Implement.** `normalize`: `java.text.Normalizer` NFD + drop `\p{Mn}`, lowercase(`Locale.ROOT`), trim edge punctuation, collapse whitespace; treat `_` and `-` as spaces. Levenshtein: classic DP. Contrast: WCAG relative luminance.
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: answer checking and WCAG contrast`.

### Task 3: content-cli (validate + build site)

**Files:**
- Create: `tools/content-cli/src/main/kotlin/.../Main.kt`, `ContentValidator.kt`, `SiteBuilder.kt`
- Test: `tools/content-cli/src/test/kotlin/.../ContentValidatorTest.kt`, `SiteBuilderTest.kt` (fixture `src/test/resources/content-ok/`; each bad case copies it and breaks one thing)
- Modify: `.github/workflows/ci.yml` (add `./gradlew :tools:content-cli:run --args="validate content"`)

**Interfaces:**
- Consumes: `ContentParser`, `Contrast`, model types (Task 1–2).
- Produces:
  - `class ContentValidator { fun validate(root: File): List<ValidationError> }`; `data class ValidationError(val file: String, val message: String)`
  - `class SiteBuilder { fun build(root: File, out: File, now: Instant): ContentIndex }` writes `out/index.json` and `out/topics/<id>.json`; `hash` = lowercase hex SHA-256 of the written bundle bytes.
  - CLI: `validate <contentDir>` (exit 1 and print errors if any), `build <contentDir> <outDir>` (validates first).
  - `val FONT_KEYS`, `BACKGROUND_KEYS`, `PARTICLE_KEYS` sets in `core/model/.../Catalog.kt` (values in "Content format") — the app's design system uses the same constants.

- [x] **Step 1: Write the failing tests** — `ContentValidatorTest`: valid fixture → empty list; each bad fixture yields exactly one error mentioning: duplicate id; id not matching `<topicId>-f-NNNN`; `factIds` pointing to a missing fact; unknown font key; unknown background key; contrast below AA; fact text > 280; mcq with 2 options; order with 7 items; `correct` index out of range; topic `domainId` not in `domains.json`; folder name ≠ topic id. `SiteBuilderTest`: building the valid fixture twice gives identical `hash` values; `index.topics.size` equals number of topic folders; `movedTo == null`.
- [x] **Step 2: Run** `./gradlew :tools:content-cli:test` → FAIL.
- [x] **Step 3: Implement** validator and builder (bundles encoded with `ContentParser.encodeBundle`; topics sorted by `order` then `id` for stable output).
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: content-cli validator and site builder`.

### Task 4: Sample BGP topic, publishing workflow, seed assets

**Files:**
- Create: `content/domains.json` (4 domains: `filosofie` "Filosofie & literatură" 📚 1, `networking` "Inginerie networking" 🌐 2, `istorie` "Istorie" 🏛️ 3, `finante` "Finanțe" 📈 4)
- Create: `content/networking/bgp/{topic.json,facts.json,questions.json}` — write it following `references/content-authoring.md` (~40 facts, ~30 questions incl. an `order` question for BGP best-path selection); theme as in "Content format".
- Create: `.github/workflows/content-publish.yml`
- Modify: `app/build.gradle.kts` — task `buildSeedContent` runs content-cli `build ../content $buildDir/generated/seed/seed` and the dir is added to `main` assets; `preBuild` depends on it.

- [x] **Step 1: Write content** and run `./gradlew :tools:content-cli:run --args="validate content"` → no errors.
- [x] **Step 2: Workflow** `content-publish.yml`: on `push` to `main` with `paths: [content/**, tools/**, core/model/**]` + `workflow_dispatch`; permissions `pages: write, id-token: write`; run `build content site`; `actions/upload-pages-artifact` (path `site`) → `actions/deploy-pages`. No release step. Concurrency group `pages`.
- [x] **Step 3: Seed wiring** — run `./gradlew :app:assembleDebug` then `unzip -l app/build/outputs/apk/debug/*.apk | grep seed/index.json` → found.
- [x] **Step 4: Commit** `feat: BGP sample topic, content publish workflow, seed assets`.

### Task 5: SRS scheduler

**Files:**
- Create: `core/srs/.../Scheduler.kt`, `Sm2Scheduler.kt`
- Test: `core/srs/.../Sm2SchedulerTest.kt`

**Interfaces:**
- Produces:
  - `data class SrsState(val itemId: String, val intervalDays: Double, val ease: Double, val dueAt: Instant, val reps: Int, val lapses: Int, val lastReviewedAt: Instant?)`
  - `enum class Grade { WRONG, CORRECT, KNEW_FACT, NEW_FACT }`
  - `interface Scheduler { fun initial(itemId: String, now: Instant): SrsState; fun next(s: SrsState, g: Grade, now: Instant): SrsState; fun pullForward(s: SrsState, now: Instant): SrsState }`
  - `class Sm2Scheduler : Scheduler`

Values (pin these): initial → `interval 0, ease 2.5, dueAt now, reps 0, lapses 0`. `CORRECT`: reps 0 → 1 d, reps 1 → 3 d, else `interval * ease`; `ease = min(3.0, ease + 0.05)`; reps+1. `WRONG`: interval 0, `dueAt = now + 10 min`, `ease = max(1.3, ease - 0.2)`, lapses+1, reps 0. `KNEW_FACT`: reps 0 → 14 d, else `interval * 2.5`; reps+1. `NEW_FACT`: reps 0 → 1 d, else `interval * ease`; reps+1. `pullForward`: `dueAt = min(dueAt, now + 10 min)`. Always `dueAt = now + interval` except where stated; `lastReviewedAt = now`.

- [x] **Step 1: Write failing tests** — one per rule above with a fixed `Instant`, plus `ease_never_below_1_3` (10 WRONGs) and `ease_never_above_3_0` (30 CORRECTs).
- [x] **Step 2: Run** `./gradlew :core:srs:test` → FAIL.
- [x] **Step 3: Implement** `Sm2Scheduler`.
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: SM-2 based scheduler`.

### Task 6: Room database and topic importer

**Files:**
- Create: `core/data/.../db/{MindScrollDatabase.kt, Entities.kt, Daos.kt, Converters.kt}`, `core/data/.../TopicImporter.kt`, `core/data/.../di/DataModule.kt`
- Test: `core/data/src/test/.../TopicImporterTest.kt` (Robolectric, in-memory DB)

**Interfaces:**
- Consumes: model types (Task 1), `SrsState`/`Grade` (Task 5).
- Produces:
  - Entities: `DomainEntity(id PK, name, emoji, order)`; `TopicEntity(id PK, domainId, title, subtitle, emoji, order, themeJson, attributionJson, hash, schemaVersion)`; `FactEntity(id PK, topicId, text, detail, source, quote, active: Boolean)`; `QuestionEntity(id PK, topicId, type, payloadJson, active: Boolean)` (payload = encoded `Question`); `SrsStateEntity(itemId PK, …SrsState fields)`; `ReviewLogEntity(id autoPK, itemId, topicId, at, grade, latencyMs: Long?)`; `FlagEntity(itemId PK, at, note: String?)`.
  - `MindScrollDatabase` version 1, name `"mindscroll.db"`, `exportSchema = true`.
  - `class TopicImporter(db) { suspend fun import(bundle: TopicBundle, hash: String); suspend fun importDomains(domains: List<Domain>) }` — single transaction: upsert topic, upsert facts/questions with `active = true`, set `active = false` for this topic's ids not in the bundle; never touches SRS, log or flags.
  - DAOs used later: `ContentDao.activeItemsForTopics(topicIds: Set<String>): Flow<List<…>>`, `ContentDao.topics(): Flow<List<TopicEntity>>`, `SrsDao.get(ids)`, `SrsDao.upsert(state)`, `ReviewLogDao.insert(...)`, `ReviewLogDao.between(from, to)`, `FlagDao.*`.

- [x] **Step 1: Write failing tests** (`TopicImporterTest`):
  - `import_then_reimport_with_edited_text_keeps_srs` — import, write SrsState for `bgp-f-0001`, reimport with changed text → text updated, SrsState unchanged.
  - `removed_fact_becomes_inactive_and_keeps_history` — reimport without `bgp-f-0002` → `active == false`, its ReviewLog rows still present, not returned by `activeItemsForTopics`.
  - `new_question_is_added_active`.
- [x] **Step 2: Run** `./gradlew :core:data:testDebugUnitTest` → FAIL.
- [x] **Step 3: Implement** entities, DAOs, importer, Hilt module. Commit the generated `schemas/1.json`. Every future schema change adds a `Migration` plus a `MigrationTestHelper` test from the previous version.
- [x] **Step 3b: Guard** — add a CI step to `ci.yml`: `! grep -rn "fallbackToDestructiveMigration" --include=*.kt .` (fails the build if it appears).
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: Room database and topic importer`.

### Task 7: Content sync and seed

**Files:**
- Create: `core/sync/.../{ContentApi.kt, ContentSyncer.kt, SeedLoader.kt, SyncWorker.kt, SyncPrefs.kt}`
- Test: `core/sync/src/test/.../ContentSyncerTest.kt` (MockWebServer + in-memory DB), `SeedLoaderTest.kt`

**Interfaces:**
- Consumes: `ContentParser`, `TopicImporter`, DAOs.
- Produces:
  - `class ContentApi(client: OkHttpClient) { suspend fun get(url: String): String }`
  - `class SyncPrefs(dataStore) { val baseUrl: Flow<String>; suspend fun setBaseUrl(url: String); val lastSyncAt: Flow<Instant?>; suspend fun markSynced(now); val unsupportedTopics: Flow<List<String>>; suspend fun setUnsupported(ids: List<String>); val newTopics: Flow<List<String>>; suspend fun setNew(ids: List<String>) }` — default `BuildConfig.CONTENT_BASE_URL = "https://tudoras11.github.io/Mind-Scroll/"`.
  - `class ContentSyncer(api, importer, contentDao, prefs, clock) { suspend fun sync(): SyncResult }`; `data class SyncResult(val updated: List<String>, val skippedUnsupported: List<String>, val failed: List<String>, val newTopics: List<String>)`.
  - `class SeedLoader(assets, importer, contentDao) { suspend fun loadIfEmpty() }` — reads `seed/index.json` + `seed/topics/*`.
  - `SyncWorker` (CoroutineWorker) — periodic 6 h, `NetworkType.CONNECTED`, plus one-off on app start; `SyncScheduler.schedule(context)`.

Behavior: fetch `index.json`; if `movedTo != null` → `prefs.setBaseUrl(movedTo)` and use it from the next sync; import domains; for each entry with `hash` ≠ stored hash: if `schemaVersion > SUPPORTED_SCHEMA_VERSION` → skippedUnsupported; else download, verify SHA-256 equals `hash` (mismatch → failed), parse, import. Each topic import is its own transaction, so one failure never affects others. Any network exception → return result with what succeeded; never throw to UI.

- [x] **Step 1: Write failing tests:**
  - `imports_only_changed_topics` — stored hash equal for `a`, different for `b` → `updated == ["b"]`, request count to `topics/a.json` == 0.
  - `unsupported_schema_is_skipped` — entry `schemaVersion 2` → in `skippedUnsupported`, DB unchanged.
  - `hash_mismatch_keeps_previous_content` — server returns bundle whose hash differs → `failed == ["b"]`, old facts of `b` still active.
  - `network_drop_midway_keeps_completed_topics` — server answers index + topic `a`, then socket disconnect for `b` → `a` imported, no exception.
  - `movedTo_updates_base_url`.
  - `SeedLoaderTest.loads_seed_into_empty_db_once` — second call imports nothing.
- [x] **Step 2: Run** `./gradlew :core:sync:testDebugUnitTest` → FAIL.
- [x] **Step 3: Implement.**
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: content sync, seed loader, background sync`.

### Task 8: Topic selection

**Files:**
- Create: `core/data/.../SelectionRepository.kt`, `core/model/.../Selection.kt`
- Test: `core/model/.../SelectionTest.kt`, `core/data/.../SelectionRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class Selection(val all: Boolean = true, val domains: Set<String> = emptySet(), val topics: Set<String> = emptySet())`
  - `fun Selection.resolve(topics: List<Pair<String /*topicId*/, String /*domainId*/>>): Set<String>` — `all` → every topic (incl. future ones); otherwise topics whose domain is in `domains` (incl. future ones in that domain) ∪ `topics`.
  - `enum class TriState { ON, OFF, PARTIAL }`; `fun Selection.domainState(domainId, topicsInDomain: List<String>): TriState`
  - `fun Selection.toggleAll() / toggleDomain(domainId, topicsInDomain, allDomains) / toggleTopic(topicId, domainId, topicsInDomain, allDomains): Selection` (`allDomains` is needed to go from `all` to "all minus X"; selecting every domain normalizes back to `Selection()`) — toggling a topic inside a fully-selected domain converts the domain to explicit topics minus that one.
  - `class SelectionRepository(dataStore) { val selection: Flow<Selection>; suspend fun update(f: (Selection) -> Selection) }`
- [x] **Step 1: Failing tests:** default resolves to all; `all` includes a topic added later; domain selection includes a later topic of that domain; toggling one topic in a full domain yields `PARTIAL`; toggling every topic off yields `OFF` and `resolve` empty; persistence round-trip.
- [x] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: topic selection model and persistence`.

### Task 9: Feed composer

**Files:**
- Create: `core/srs/.../FeedComposer.kt`
- Test: `core/srs/.../FeedComposerTest.kt`

**Interfaces:**
- Consumes: `SrsState` (Task 5).
- Produces:
  - `enum class ItemKind { FACT, QUESTION }`
  - `data class Candidate(val itemId: String, val topicId: String, val kind: ItemKind, val state: SrsState?, val linkedFactIds: List<String> = emptyList())` (`state == null` ⇒ new)
  - `sealed interface FeedItem { data class Fact(val itemId: String, val topicId: String); data class Quiz(val itemId: String, val topicId: String); data object AllCaughtUp; data object Empty }`
  - `data class FeedConfig(val reviewShare: Double = 0.7, val maxSameTopicRun: Int = 3, val quizEveryMin: Int = 3, val quizEveryMax: Int = 5, val wrongRetryGap: Int = 5)`
  - `class FeedSession(…)` — mutable session memory: shown ids, wrong ids with position, facts since last quiz, last topics.
  - `class FeedComposer(config: FeedConfig, random: Random) { fun next(now: Instant, candidates: List<Candidate>, session: FeedSession): FeedItem; fun record(session: FeedSession, item: FeedItem, wrong: Boolean = false) }`

Algorithm (pin):
1. `candidates` empty → `Empty`.
2. Pool = candidates not shown this session, plus wrong questions whose gap ≥ `wrongRetryGap` cards.
3. If `factsSinceQuiz >= target` (target drawn uniformly in `[quizEveryMin, quizEveryMax]` after each quiz) and a question is available → pick a quiz: prefer due questions whose `linkedFactIds` intersect facts shown this session, then most overdue due question, then a new question. Otherwise pick a fact.
4. Kind pool split: due (`state.dueAt <= now`) and new (`state == null`). If both non-empty → choose due with probability `reviewShare`. Due ordered by most overdue; new ordered by topic `order` then id (caller passes in that order).
5. Topic run: if 2+ topics have items and the last `maxSameTopicRun` cards share a topic, exclude that topic for this pick.
6. Nothing due or new → emit `AllCaughtUp` once per session, then early review: not-due items sorted by `dueAt` ascending.
- [x] **Step 1: Failing tests** (seeded `Random(42)`):
  - `empty_candidates_gives_Empty`
  - `quiz_appears_every_3_to_5_facts` — 200 picks over plenty of items: every gap between quizzes is within 3..5.
  - `review_share_about_70_percent` — 1000 picks with ample due and new facts → due share in 0.65..0.75.
  - `never_more_than_3_in_a_row_from_one_topic` — 2 topics, 300 picks.
  - `single_topic_selection_is_not_blocked_by_run_rule`
  - `wrong_question_returns_after_gap`
  - `exhausted_emits_AllCaughtUp_once_then_early_review` — and `next` keeps returning items (no loop with nothing).
  - `topic_with_only_facts_never_requests_quiz` — no exception, only `Fact` items.
  - `quiz_prefers_question_linked_to_recent_fact`
- [x] **Step 2: Run** `./gradlew :core:srs:test` → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: feed composer`.

### Task 10: Design system — themes, fonts, animated backgrounds, motion

**Files:**
- Create: `core/designsystem/.../{TopicThemeMapper.kt, FontCatalog.kt, BackgroundCatalog.kt, backgrounds/*.kt (one file per key), AnimatedTopicTheme.kt, Motion.kt, ParticleBurst.kt, Haptics.kt}`, fonts in `core/designsystem/src/main/res/font/` (OFL: EB Garamond → `serif-classic`, Cinzel → `serif-renaissance`, Inter → `sans`, JetBrains Mono → `mono`, Playfair Display → `display`; licenses in `res/raw/` and shown in Settings → Despre)
- Test: `core/designsystem/src/test/.../{TopicThemeMapperTest.kt, BackgroundCatalogTest.kt}` (Robolectric Compose)

**Interfaces:**
- Consumes: `ThemeSpec`, `FONT_KEYS`, `BACKGROUND_KEYS`, `PARTICLE_KEYS`.
- Produces:
  - `data class TopicTheme(val colors: ColorScheme, val font: FontFamily, val background: BackgroundSpec, val particle: String)`; `fun ThemeSpec.toTopicTheme(): TopicTheme`; `val DefaultTopicTheme`
  - `@Composable fun AnimatedTopicTheme(target: TopicTheme, intensity: MotionIntensity = FULL, content: @Composable () -> Unit)` — animates every color with `animateColorAsState` (spring, `dampingRatio 0.9`, `stiffness Spring.StiffnessLow`) and crossfades the background.
  - `@Composable fun AnimatedBackground(spec: BackgroundSpec, colors: ColorScheme, intensity: MotionIntensity, modifier: Modifier)` — `Canvas` + `withFrameNanos`/`rememberInfiniteTransition`; unknown key → `default` gradient drift.
  - `enum class MotionIntensity { FULL, REDUCED, OFF }`; `@Composable fun rememberMotionIntensity(setting: MotionIntensity): MotionIntensity` — returns `OFF` when `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`.
  - `object MindMotion { val cardSpring; val pop; val shake }` (spec objects); `@Composable fun ParticleBurst(trigger: Int, style: String, color: Color, modifier: Modifier = Modifier, intensity: MotionIntensity = FULL)`; `class Haptics(view) { fun correct(); fun wrong(); fun celebrate() }` (respect the setting from Task 16).
- [x] **Step 1: Failing tests:** unknown font key → default font; unknown background key → `default` renderer; palette hex → expected `Color`; every key in `BACKGROUND_KEYS` has a renderer (catalog completeness); every key in `FONT_KEYS` resolves; `AnimatedBackground` with `OFF` draws a static frame (no infinite transition started — assert via test clock that no frames are requested).
- [x] **Step 2: Run** `./gradlew :core:designsystem:testDebugUnitTest` → FAIL.
- [x] **Step 3: Implement.** Backgrounds draw on `Canvas` only (no bitmaps, no per-frame allocations); use the reference skills `compose-animations`, `compose-performance` and `motion-design` (see SKILL.md).
- [x] **Step 4: Run** → PASS. Add a `@Preview` gallery screen listing all 14 backgrounds (debug only) for visual review.
- [x] **Step 5: Commit** `feat: design system with topic themes and animated backgrounds`.

### Task 11: Feed screen

**Files:**
- Create: `feature/feed/.../{FeedViewModel.kt, FeedScreen.kt, FactCard.kt, FeedHeader.kt, AllCaughtUpCard.kt}`
- Create: `core/data/.../StudyRepository.kt` (glue: candidates for selection, apply grade, log review, flags)
- Test: `feature/feed/src/test/.../{FeedViewModelTest.kt, FactCardTest.kt}`

**Interfaces:**
- Consumes: `FeedComposer`, `Scheduler`, `SelectionRepository`, DAOs, `AnimatedTopicTheme`, `ParticleBurst`, `Haptics`.
- Produces:
  - `class StudyRepository { val topics: Flow<List<TopicEntity>>; fun candidates(topicIds: Set<String>): Flow<List<Candidate>>; suspend fun grade(itemId: String, topicId: String, grade: Grade, latencyMs: Long?, now: Instant); fun reviewsBetween(from, to): Flow<List<ReviewLogEntity>>; suspend fun flag(itemId: String, note: String?); suspend fun fact(id): Fact; suspend fun question(id): Question }` plus `TopicEntity.themeSpec()` and `QuestionEntity.toQuestion()` (core:data cannot depend on designsystem, so the ViewModel maps `ThemeSpec` → `TopicTheme`) — `grade` with `WRONG` on a question also calls `pullForward` on its `factIds`.
  - `FeedViewModel` exposing `StateFlow<FeedUiState>` (`items: List<FeedCardUi>` pre-fetched 3 ahead, `daily: DailyProgress`, `combo: Int`) and `onKnew(id)`, `onNew(id)`, `onAnswered(id, correct, latencyMs)`, `onFlag(id, note)`, `onPageChanged(index)`, `refresh()`. `FeedComposer.recordWrong(session, itemId)` marks a pre-fetched quiz as wrong after the fact. Screen: `FeedScreen(onOpenSelector)` → stateless `FeedContent(state, …)`.
- UI: `VerticalPager` (one card per page, `snapAnimationSpec = MindMotion.cardSpring`); the current page's topic drives `AnimatedTopicTheme`; `FactCard` shows emoji + topic title top, text large, tap toggles `detail`, long-press → flag bottom sheet; buttons "știam" / "nou pentru mine" with press scale micro-animation; `FeedHeader` = daily goal ring + streak + combo counter + a discreet last-sync label. Pull-to-refresh triggers `ContentSyncer.sync()`; sync errors are never shown as errors. Strings in Romanian.
- [x] **Step 1: Failing tests:** `onKnew` grades `KNEW_FACT` and advances; `onNew` grades `NEW_FACT`; long-press opens flag sheet and `flag` is stored; `AllCaughtUp` renders text "Ai terminat tot ce era de azi — continui cu recapitulare"; selection change rebuilds the feed; empty selection renders "Alege cel puțin un topic" with a button to the selector.
- [x] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: feed screen`.

### Task 12: Quiz cards and feedback

**Files:**
- Create: `feature/quiz/.../{QuizCard.kt, McqContent.kt, FillContent.kt, OrderContent.kt, AnswerFeedback.kt, ComboCounter.kt}`
- Modify: `feature/feed/.../FeedScreen.kt` (render `FeedItem.Quiz` with `QuizCard`)
- Test: `feature/quiz/src/test/.../{McqContentTest.kt, FillContentTest.kt, OrderContentTest.kt}`

**Interfaces:**
- Consumes: `AnswerChecker`, `ParticleBurst`, `MindMotion`, `Haptics`.
- Produces: `@Composable fun QuizCard(question: Question, theme: TopicTheme, onAnswered: (correct: Boolean, latencyMs: Long) -> Unit)` — options shuffled once per display (`remember(question.id)`); explanation shown after answer; continues on scroll.
- Feedback (pin): correct → `ParticleBurst` in `theme.particle` style + `Haptics.correct()` + combo pop; wrong → horizontal shake (`MindMotion.shake`) + `Haptics.wrong()` + reveal correct answer; combo glow tiers at 3, 5, 10. `Fill` with `Tolerated` shows "Corect (forma exactă: …)". `Order` uses drag-to-reorder; "Verifică" marks each row ✓/✗ then animates rows into the correct order.
- [x] **Step 1: Failing tests:** mcq tap on correct option calls `onAnswered(true, _)` and highlights it; fill "stefan cel mare" vs "Ștefan cel Mare" → correct; fill tolerated shows canonical text; order wrong shows per-row marks and reports `false`; options order is stable across recomposition.
- [x] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat: quiz cards with answer feedback`.

### Task 13: Topic selector screen

**Files:**
- Create: `feature/topics/.../{TopicsViewModel.kt, TopicsScreen.kt}`
- Test: `feature/topics/src/test/.../TopicsScreenTest.kt`

**Interfaces:**
- Consumes: `SelectionRepository`, `Selection` helpers, `ContentDao.topics()`, `StatsCalculator.mastery` (Task 15 — until then show 0%).
- UI: "Toate" row; per domain a tri-state checkbox row with emoji; topics nested with emoji, title, subtitle, mastery %, due count; topics added in the last sync show a "nou" badge with a short pulse; topics skipped as unsupported (persisted by `SyncPrefs.unsupportedTopics: Flow<List<String>>`, written by `ContentSyncer`) show "Actualizează aplicația pentru topicul X".
- [x] **Step 1: Failing tests:** tapping a domain toggles all its topics; one topic off in a full domain shows partial state; "Toate" off then on restores all; due count rendered from data.
- [x] **Step 2–4:** run → FAIL, implement, run → PASS.
- [x] **Step 5: Commit** `feat: topic selector`.

### Task 14: Quiz-only mode

**Files:**
- Create: `feature/quiz/.../{QuizSessionViewModel.kt, QuizSessionScreen.kt, QuizResultScreen.kt}`
- Test: `feature/quiz/src/test/.../QuizSessionViewModelTest.kt`

**Interfaces:**
- Consumes: `StudyRepository`, `QuizCard`, selection.
- Produces: `QuizSessionViewModel` (Hilt) with `open(source: QuizSource)` (once per ViewModel, so rotation does not restart the session) and `retryMistakes()`, where `sealed interface QuizSource { data object Selection; data class Mistakes(val ids: List<String>) }`; session length 10 (fewer if not enough); order: due questions first, then new, then weakest.
- Result screen: score, per-topic breakdown, "Reia greșelile" button, celebration when ≥ 80%.
- [x] **Step 1: Failing tests:** session caps at 10; fewer available → session of that size; `Mistakes` source uses exactly those ids; result counts correct answers; every answer is graded through `StudyRepository.grade`.
- [x] **Step 2–4:** FAIL → implement → PASS.
- [x] **Step 5: Commit** `feat: quiz-only mode`.

### Task 15: Stats, history, daily goal, streak, mastery

**Files:**
- Create: `core/srs/.../StatsCalculator.kt`; `feature/stats/.../{StatsViewModel.kt, StatsScreen.kt, MistakesScreen.kt}`
- Test: `core/srs/.../StatsCalculatorTest.kt`

**Interfaces:**
- Produces:
  - `data class ReviewEvent(val itemId: String, val topicId: String, val at: Instant, val grade: Grade)`
  - `object StatsCalculator { fun mastery(states: List<SrsState?>): Double; fun level(mastery: Double): MasteryLevel; fun accuracy(events: List<ReviewEvent>): Double?; fun dailyCounts(events, zone: ZoneId): Map<LocalDate, Int>; fun streak(daily: Map<LocalDate, Int>, goal: Int, today: LocalDate): Int; fun mistakes(events): List<String> }`
  - `enum class MasteryLevel(val label: String) { INCEPATOR("Începător"), FAMILIAR("Familiar"), SOLID("Solid"), EXPERT("Expert"), MAESTRU("Maestru") }`
- Pinned definitions: mastery = (Σ over items: 1.0 if interval ≥ 21 d, 0.5 if 7 ≤ interval < 21, else 0) / item count; levels `<0.10, <0.35, <0.60, <0.85, ≥0.85`. Accuracy = CORRECT / (CORRECT + WRONG) for questions; `null` when none. A day counts toward the streak when its count ≥ daily goal (default **20** cards); today not yet reaching the goal does not break the streak. Mistakes = questions whose latest event is `WRONG`, newest first. Days computed with the device `ZoneId`.
- UI: per-topic list (emoji, level, mastery bar, accuracy, seen/total, last session); global streak, total time (sum of latencies), 12-week heatmap of daily goal; "Greșelile mele" → list → "Reia" opens `QuizSource.Mistakes`. Level-up animation when a topic's level rises (compare with last seen level stored in DataStore). Daily goal completion → one big celebration per day.
- [x] **Step 1: Failing tests:** mastery and level thresholds at boundaries (0.0999→Începător, 0.10→Familiar, 0.85→Maestru); accuracy ignores fact grades; `streak` counts consecutive goal days ending yesterday when today is below goal; events at 23:59 and 00:01 local fall on different days; changing zone from `Europe/Bucharest` to `UTC` moves an event at 01:00 local to the previous day; `mistakes` drops questions later answered correctly.
- [x] **Step 2–4:** FAIL → implement → PASS.
- [x] **Step 5: Commit** `feat: stats, streak, mastery, mistakes`.

### Task 16: Settings, flags, progress export/import, about

**Files:**
- Create: `feature/settings/.../{SettingsViewModel.kt, SettingsScreen.kt, FlagsScreen.kt, AboutScreen.kt}`, `core/data/.../{SettingsRepository.kt, ProgressBackup.kt}`
- Modify: `app/src/main/AndroidManifest.xml` (`android:allowBackup="true"`, backup rules include the DB and DataStore)
- Test: `core/data/src/test/.../ProgressBackupTest.kt`, `feature/settings/src/test/.../FlagsScreenTest.kt`

**Interfaces:**
- Produces:
  - `data class Settings(val dailyGoal: Int = 20, val haptics: Boolean = true, val motion: MotionIntensity = FULL)`; `SettingsRepository { val settings: Flow<Settings>; suspend fun update(f) }`
  - `@Serializable data class BackupFile(val version: Int = 1, val exportedAt: String, val srs: List<…>, val reviewLog: List<…>, val flags: List<…>, val selection: Selection, val settings: …)`
  - `class ProgressBackup { suspend fun export(out: OutputStream); suspend fun import(input: InputStream): ImportResult }` — import replaces progress tables in one transaction; content tables untouched; rejects `version` > 1 with a clear message.
- UI: daily goal (10/20/30/50), haptics toggle, motion (Complet/Redus/Oprit), "Sincronizează acum" with last sync time, export/import via SAF, "Carduri semnalate" list with "Copiază lista" (text: one line per item `id — topic — text`), "Despre" with attributions from topics and font licenses.
- Implemented: `MotionIntensity` lives in `core:model` (`designsystem.MotionIntensity` is a typealias) so `Settings` can be stored and backed up. `MainActivity` provides `LocalMotionSetting` and `LocalHapticsEnabled`; `rememberMotionIntensity()` and `rememberHaptics()` read them. The daily goal shares the `daily_goal` key with `StatsPrefs`. `StudyRepository.flagged` gives `FlaggedCard(id, topic, text, note)`; the copied line ends with ` — note` when there is one. `SyncScheduler.syncNow(context)` waits for the network. `SettingsScreen(onOpenFlags, onOpenAbout)`; `FlagsScreen` and `AboutScreen` take the **same** `SettingsViewModel` (Task 17). Auto Backup keeps its defaults (DB + DataStore included).
- [x] **Step 1: Failing tests:** export → wipe → import restores identical SRS rows and log count; import of `version 2` returns error and changes nothing; flags list copy text format matches; toggling haptics off makes `Haptics` no-op.
- [x] **Step 2–4:** FAIL → implement → PASS.
- [x] **Step 5: Commit** `feat: settings, flags, progress backup`.

### Task 17: Navigation, app shell, release workflow, README

**Files:**
- Modify: `app/.../MainActivity.kt`, create `app/.../MindScrollNavHost.kt` (start = feed; bottom bar or top actions: Feed · Quiz · Topicuri · Statistici · Setări)
- Wire the screens built in Tasks 11–16 (Setări → `SettingsScreen(onOpenFlags, onOpenAbout)`; `FlagsScreen`/`AboutScreen` share its `SettingsViewModel`): `FeedScreen(onOpenSelector)` → `TopicsScreen()`; Quiz → `QuizSessionScreen(QuizSource.Selection, onClose)`; Statistici → `StatsScreen(onOpenMistakes)`; `MistakesScreen(viewModel, onRetry, onBack)` gets the **same** `StatsViewModel` as `StatsScreen` (scope it to a shared nav graph) and `onRetry(ids)` opens `QuizSessionScreen(QuizSource.Mistakes(ids), onClose)`.
- Modify: `app/build.gradle.kts` (signing config from env vars; `versionName`/`versionCode` from `-PappVersion=X.Y.Z`: code = `X*10000 + Y*100 + Z`; release APK name `Mind-Scroll-vX.Y.Z.apk`; R8 + baseline profile)
- Create: `.github/workflows/app-release.yml`, `README.md`
- Test: `app/src/test/.../VersionCodeTest.kt`

- [x] **Step 1: Failing test:** `versionCode("1.2.3") == 10203`; `versionCode("0.1.0") == 100`; invalid string throws.
- [x] **Step 2: Run** → FAIL. **Step 3: Implement** version helper (in `buildSrc` or a small included build) and wire it. **Step 4: Run** → PASS.
- [x] **Step 5: Workflow** `app-release.yml`: on `push` tags `v*.*.*`; decode `KEYSTORE_BASE64` to a temp file; `./gradlew test :app:assembleRelease -PappVersion=${GITHUB_REF_NAME#v}`; create a GitHub Release named the tag with the APK attached (`softprops/action-gh-release` or `gh release create`). Permissions `contents: write`. No other workflow creates releases. The repo is SHA-256: do not use `actions/checkout`; copy the manual checkout step from `ci.yml`.
- [x] **Step 6: README** (Romanian): what the app is; for friends — install Obtainium, "Add app", paste `https://github.com/Tudoras11/Mind-Scroll`, install; for the owner — how to release (`git tag v1.0.0 && git push --tags`), how content publishes, link to setup in the skill.
- [x] **Step 7: Verify end to end:** `./gradlew test lint assembleRelease -PappVersion=0.1.0` locally with a throwaway debug keystore → APK produced; push tag `v0.1.0` → release with `Mind-Scroll-v0.1.0.apk`; Pages serves `https://tudoras11.github.io/Mind-Scroll/index.json`; install on a phone via Obtainium; airplane mode → feed works from seed; back online → sync works.
- [x] **Step 8: Commit** `feat: app shell, navigation, release workflow, README`.

### Task 18: Performance and polish pass

**Files:** as touched.
- [x] **Step 1 (amânat, 2026-12-05):** nu e generat. Compose aduce deja profilele bibliotecilor prin `profileinstaller`; un profil propriu cere un dispozitiv sau un emulator în CI. De reluat doar dacă Pasul 3 arată jank la pornire sau la primul scroll. Original: Generate a baseline profile for feed scrolling and quiz answering (Macrobenchmark module `:benchmark`, optional to run in CI).
- [x] **Step 2 (2026-12-05, fără schimbări):** citirile la fiecare frame sunt deja amânate: timpul fundalului și particulele în `Canvas`, shake prin `offset {}`, scale/translation prin `graphicsLayer {}`; Kotlin 2.2 are strong skipping. Singura citire în compunere: culorile animate din `AnimatedTopicTheme` (`ColorScheme` e static în M3, deci la schimbarea topicului feed-ul se recompune ~1 s, la fiecare frame). Primul suspect dacă Pasul 3 arată jank la crossfade. Original: Run the `compose-performance` skill's checks on `FeedScreen`, `QuizCard`, `AnimatedBackground`: no unstable params in hot paths, deferred reads for animated values (`graphicsLayer {}` / `drawBehind {}` lambdas).
- [x] **Step 3 (2026-12-05, confirmat de utilizator pe telefon; crossfade-ul între topicuri rămâne de văzut când apare al doilea topic):** Manual check on a mid-range device with "Profile GPU rendering": feed scroll and theme crossfade without janky frames; with system animations off, backgrounds are static.
- [x] **Step 4: Commit** `perf: baseline profile and animation performance pass`.
