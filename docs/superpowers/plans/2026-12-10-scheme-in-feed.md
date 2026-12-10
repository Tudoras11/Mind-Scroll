# Fapte cu scheme în feed — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Feed-ul primește, la toate cele 16 topicuri, fapte noi cu scheme simple, animate, desenate de aplicație.

**Architecture:** Conținutul descrie schema ca date (`diagram` pe fapt). Modelul păstrează JSON-ul brut și îl interpretează la afișare. `core/designsystem` calculează o așezare pură, verificabilă în teste, și o desenează pe `Canvas`. `FeedComposer` ține ritmul.

**Tech Stack:** Kotlin, Jetpack Compose (`Canvas`, `TextMeasurer`), Room, kotlinx.serialization, Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-10-scheme-in-feed-design.md`

## Global Constraints

- `schemaVersion` rămâne 1; `text` are sens și fără schemă.
- 7 tipuri: `steps`, `timeline`, `bars`, `cycle`, `layers`, `tree`, `number`.
- Limite: `text` ≤ 140 la faptele cu schemă; `label`, `root` ≤ 24; `when`, `display` ≤ 12; `number.value` ≤ 10; `caption` ≤ 40.
- Număr de `items`: `steps`, `timeline`, `bars`, `layers` 2–5; `cycle` 3–5; `tree` 2–4.
- Animația: `FULL` ≤ 1,2 s, o singură dată; `REDUCED` ~200 ms; `OFF` schema finală direct. Progresul se citește doar la desenare.
- Textul din schemă: ≥ 12 sp, cel mult două rânduri, culoarea `onSurface`.
- Fără migrații distructive. Fără dependențe noi în aplicație. Texte în română, în `strings.xml`.
- Commit-uri cu adresa noreply a lui Tudoras11, pe ramura `scheme-in-feed`. Push, merge în `main` și tag doar cu acordul utilizatorului.

## Review Focus

1. Telefonul cu v0.2.3 a sincronizat deja schemele, apoi aplicația se actualizează → schemele apar după următorul sync (Task 2).
2. Ecran de 320–360 dp și font de sistem mărit la 1,3 sau 2,0 → etichetele nu se suprapun și nu ies din card (Task 4).
3. `diagram` stricat sau de tip necunoscut → topicul se importă, cardul arată textul (Task 1, 5).
4. Derulare rapidă și revenire pe un card → schema nu rămâne goală pe cardul oprit (Task 5).
5. Detaliu deschis pe un ecran mic → tot textul se poate citi, iar trecerea la cardul următor merge (Task 5).

## Fișiere

| Fișier | Rol |
|---|---|
| `core/model/…/Diagram.kt` (nou) | tipurile și `parseDiagram` |
| `core/model/…/DiagramRules.kt` (nou) | limitele din spec |
| `core/data/…/db/Migrations.kt`, `Entities.kt`, `MindScrollDatabase.kt` | baza de date v3 |
| `core/srs/…/FeedComposer.kt` | ritmul |
| `core/designsystem/…/diagram/DiagramLayout.kt` (nou) | așezarea: date + lățime → texte și forme |
| `core/designsystem/…/diagram/TopicDiagram.kt` (nou) | desen, animație, descriere |
| `feature/feed/…/FactCard.kt`, `FeedScreen.kt` | cardul |
| `tools/content-cli/…/ContentValidator.kt` | validarea |

`…` = `src/main/kotlin/ro/tudoras11/mindscroll/<modul>`.

---

### Task 0: Mediul local

- [ ] JDK 17 și Android SDK (`platforms;android-35`, `build-tools;35.0.0`) instalate; `ANDROID_HOME=/root/android-sdk`.
- [ ] `~/.gradle/gradle.properties`: `org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=768m`, `org.gradle.workers.max=2` (mașina are 3,8 GB RAM).
- [ ] Run: `./gradlew test`. Expected: `BUILD SUCCESSFUL` înainte de orice schimbare. Dacă nu, se notează ce pica deja.

### Task 1: Modelul și validarea

**Files:** Create `Diagram.kt`, `DiagramRules.kt`, `DiagramTest.kt`, `DiagramRulesTest.kt` (`core/model`). Modify `Content.kt`, `ContentValidator.kt`, `ContentValidatorTest.kt`, `SiteBuilderTest.kt`.

**Interfaces — Produces:**

```kotlin
data class Fact(/* câmpurile actuale */, val diagram: JsonElement? = null)   // brut; JsonElement, ca o valoare greșită să nu strice topicul

sealed interface Diagram {
    data class Steps(val items: List<Label>, val highlight: Int? = null)
    data class Timeline(val items: List<Event>, val highlight: Int? = null)
    data class Bars(val items: List<Bar>, val highlight: Int? = null)
    data class Cycle(val items: List<Label>, val highlight: Int? = null)
    data class Layers(val items: List<Label>, val highlight: Int? = null)
    data class Tree(val root: String, val items: List<Label>, val highlight: Int? = null)
    data class Number(val value: String, val caption: String)
}
data class Label(val label: String)
data class Event(@SerialName("when") val at: String, val label: String)
data class Bar(val label: String, val value: Double, val display: String)

fun parseDiagram(raw: JsonElement?): Diagram?          // null la tip necunoscut, date lipsă sau reguli de structură încălcate
fun diagramErrors(d: Diagram): List<String>            // limitele din Global Constraints, mesaje în română
```

`parseDiagram` întoarce `null` și când `diagramErrors` nu e gol: desenul primește doar date în limite.

- [ ] Teste care pică, în `DiagramTest`: `parses_all_seven_types`; `unknown_type_is_null` (`{"type":"pie"}`); `broken_data_is_null` (`"text"`, `[]`, `{"type":"bars","items":[{"label":"a"}]}`); `topic_with_broken_diagram_still_parses` (`"diagram": 5` → `ParseResult.Ok`, faptul păstrat); `unknown_diagram_survives_roundtrip` (`encodeBundle` → `parseBundle` păstrează JSON-ul brut); `fact_without_diagram_encodes_as_before` (bundle-ul codificat nu conține `"diagram"`, deci hash-urile actuale nu se schimbă).
- [ ] Teste în `DiagramRulesTest`: pentru fiecare limită, valoarea maximă trece și maximul + 1 pică; `bars` cu `-1.0` sau numai zerouri pică; `highlight` = `items.size` pică.
- [ ] Run: `./gradlew :core:model:test`. Expected: FAIL (simboluri lipsă). Implementare. Expected: PASS.
- [ ] Teste în `ContentValidatorTest`: `valid_diagram` fără erori; `unknown_diagram_type` → „tip de schemă necunoscut”; `diagram_label_too_long` → „24”; `diagram_fact_text_too_long` (141 de caractere) → „140”. În `SiteBuilderTest`: `diagram_reaches_bundle`. FAIL → implementare → `./gradlew :tools:content-cli:test` PASS.
- [ ] Commit: `feat: formatul schemelor din fapte și validarea lui`

### Task 2: Baza de date v3

**Files:** Modify `Entities.kt`, `Migrations.kt`, `MindScrollDatabase.kt`, `DataModule.kt`, `TopicImporter.kt`, `StudyRepository.kt` și testele `MigrationTest.kt`, `TopicImporterTest.kt`, `StudyRepositoryTest.kt`. Generat: `core/data/schemas/…/3.json`.

**Interfaces:**
- Consumes: `Fact.diagram: JsonElement?`.
- Produces: `FactEntity.diagramJson: String?`; `MIGRATION_2_3`; `Candidate.hasDiagram: Boolean = false` (câmp nou, ultimul, în `core/srs`), completat de `StudyRepository.candidates`.

- [ ] Test `migrate2To3_keeps_progress_and_clears_hashes`: baza v2 cu un `srs_state`, un `topics` cu hash `h-vechi`, un `facts`; după migrare progresul există, hash-ul e `""`, `diagramJson` e `NULL`, textul faptului e neschimbat.
- [ ] Test `migrate1To3_runs_both`: `runMigrationsAndValidate("m.db", 3, true, MIGRATION_1_2, MIGRATION_2_3)` trece.
- [ ] Teste: `imports_diagram_and_reads_it_back` (inclusiv tip necunoscut, păstrat identic); `reimport_without_diagram_clears_it`; `candidates_mark_facts_with_diagram`.
- [ ] Run: `./gradlew :core:data:testDebugUnitTest`. Expected: FAIL. Implementare: `ALTER TABLE facts ADD COLUMN diagramJson TEXT` și `UPDATE topics SET hash = ''`. Expected: PASS.
- [ ] Commit: `feat: schemele faptelor în baza de date (v3)`

### Task 3: Ritmul din feed

**Files:** Modify `FeedComposer.kt`, `FeedComposerTest.kt`.

**Interfaces:**
- Consumes: `Candidate.hasDiagram`.
- Produces: `FeedConfig.diagramEveryMin = 4`, `diagramEveryMax = 6`. `FeedItem` nu se schimbă; `record` primește în plus `hasDiagram: Boolean = false`, transmis de `FeedViewModel.fill`.

Regula: ținta se trage la întâmplare în 4..6. Sub țintă se aleg fapte fără schemă, dacă există; la țintă, unul cu schemă, dacă există. Filtrul se aplică doar faptelor noi sau scadente; la recapitularea anticipată alegerea rămâne cea actuală. În mulțimea filtrată decide tot `pickFact`.

- [ ] Teste care pică: `diagram_every_4_to_6_text_facts` (500 text, 100 cu schemă, 200 de carduri: distanțele sunt în 4..6); `quizzes_do_not_count_toward_diagram_gap`; `no_diagrams_available_keeps_text_facts`; `only_diagrams_left_are_still_shown`; `known_diagram_is_not_pulled_before_due` (schemă scadentă peste 24 h, fapte text noi: nu apare); `single_topic_keeps_rhythm`.
- [ ] Run: `./gradlew :core:srs:test`. Expected: FAIL → implementare → PASS, inclusiv testele vechi.
- [ ] În `FeedViewModelTest`: `feed_alternates_diagram_facts` (10 fapte text și 3 cu schemă; între două scheme sunt cel puțin 4 fapte text). PASS.
- [ ] Commit: `feat: o schemă la 4–6 fapte în feed`

### Task 4: Desenul celor 7 forme

**Files:** Create `DiagramLayout.kt`, `TopicDiagram.kt`, `DiagramLayoutTest.kt`, `TopicDiagramTest.kt`, `DiagramGalleryTest.kt` (`core/designsystem`), plus textele în `res/values/strings.xml`.

**Interfaces — Produces:**

```kotlin
/** Așezare pură: aceeași intrare dă aceeași ieșire. Ordinea părților dă ordinea apariției. */
internal class DiagramLayout(val size: Size, val parts: List<DiagramPart>)
internal sealed interface DiagramPart { val step: Int }   // Text (layout, topLeft, accent), Box, Line (cu sau fără săgeată), Dot, BarFill, Arc
internal fun layoutDiagram(d: Diagram, measurer: TextMeasurer, style: TextStyle, width: Float, density: Density): DiagramLayout
internal fun DrawScope.drawDiagram(layout: DiagramLayout, progress: Float, colors: ColorScheme)
internal fun partProgress(step: Int, steps: Int, progress: Float): Float   // 0..1, eșalonat, cu decelerare

@Composable
fun TopicDiagram(diagram: Diagram, active: Boolean, intensity: MotionIntensity, modifier: Modifier = Modifier)

@Composable
fun diagramDescription(diagram: Diagram): String   // „Cronologie: 1299, întemeierea; 1453, Constantinopol”
```

`step` e elementul căruia îi aparține partea; o săgeată apare odată cu elementul spre care duce. `highlight` se vede prin umplere `primary` la ~20% și contur `primary`; textul rămâne `onSurface`.

- [ ] Teste de așezare care pică, pentru fiecare formă cu numărul maxim de elemente și etichete de lungime maximă (cu și fără spații), la lățimi de 272 și 312 dp și la font 1,0, 1,3 și 2,0: `texts_stay_inside_width`, `texts_do_not_overlap`, `text_at_least_12sp`.
- [ ] Teste: `short_steps_are_horizontal` (3 × „AS 1”) și `long_steps_are_vertical`; `bar_lengths_are_proportional` (10 și 5 → raport 2,0); `zero_bar_has_zero_length`; `part_progress_ends_at_one` (toate părțile sunt 1 la `progress = 1`, 0 la `progress = 0`).
- [ ] Teste Compose: `description_lists_items_in_order`; `off_shows_final_state_without_animation`; `full_finishes_within_1200_ms` (ceasul de test avansat manual).
- [ ] Run: `./gradlew :core:designsystem:testDebugUnitTest`. Expected: FAIL → implementare → PASS.
- [ ] `DiagramGalleryTest` (Robolectric, `GraphicsMode.NATIVE`): scrie PNG-uri în `build/diagrams/` pentru cele 7 forme, pe o temă întunecată și una deschisă, la font 1,0 și 1,3, plus `progress = 0.5`. Rulează mereu și verifică doar că imaginile nu sunt goale.
- [ ] Privește fiecare PNG: fără text tăiat, fără suprapuneri, ierarhie clară. Corectează ce nu arată bine.
- [ ] Commit: `feat: cele 7 forme de scheme, cu animație`

### Task 5: Cardul

**Files:** Modify `FactCard.kt`, `FeedScreen.kt`, `FactCardTest.kt`.

**Interfaces:**
- Consumes: `parseDiagram`, `TopicDiagram`, `MotionIntensity`.
- Produces: `FactCard(…, active: Boolean, intensity: MotionIntensity)`; `active = pager.settledPage == page`.

Interiorul cardului devine derulabil doar când conținutul nu încape (`verticalScroll` + înălțime minimă egală cu a cardului, `Arrangement.SpaceBetween`), ca eticheta, conținutul centrat și îndemnul să rămână așezate ca acum.

- [ ] Teste care pică: `card_shows_diagram_and_text`; `unknown_diagram_shows_only_text`; `diagram_plays_when_page_settles` și `diagram_is_complete_after_returning` (înainte, înapoi, apoi ceasul avansat: starea finală); `long_detail_is_reachable_on_small_screen` (320×480 dp, font 1,3: `performScrollTo` pe detaliu, apoi „știam” trece la cardul următor); `swipe_still_changes_page_when_card_scrolls`.
- [ ] Run: `./gradlew :feature:feed:testDebugUnitTest`. Expected: FAIL → implementare → PASS, inclusiv testele vechi.
- [ ] Imagini cu cardul întreg, la 360×640 dp, pe 3 teme diferite. Verificare vizuală.
- [ ] Run: `./gradlew test lint`. Expected: `BUILD SUCCESSFUL`.
- [ ] Commit: `feat: fapte cu scheme în cardurile din feed`

### Task 6: Regulile pentru conținut

**Files:** `/root/.claude/skills/mind-scroll/references/content-authoring.md`, `scripts/validate_content.py`, `SKILL.md` (în afara repo-ului).

- [ ] `content-authoring.md`: secțiunea „Scheme”, cu tabelul tipurilor, limitele și regulile din spec („Conținutul”); ținta de 8–12 pe topic.
- [ ] `validate_content.py`: aceleași limite ca `DiagramRules.kt`; avertisment sub 8 scheme sau sub 4 forme diferite pe topic.
- [ ] Verificare: un `facts.json` de probă cu câte o greșeală din fiecare limită dă câte o eroare; conținutul actual trece.

### Task 7: Aprobare și release

- [ ] Utilizatorul vede imaginile din Task 4 și 5; se fac corecturile cerute.
- [ ] Cu acordul lui: merge în `main`, push, CI verde (`ci.yml`).
- [ ] Cu acordul lui: tag `v0.3.0`; Release-ul conține `Mind-Scroll-v0.3.0.apk`.

### Task 8: Conținutul pentru BGP

**Files:** Modify `content/networking/bgp/facts.json`.

- [ ] 8–12 fapte noi de la `bgp-f-0075`, cu cel puțin 4 forme; cifrele verificate pe web; niciun fapt existent modificat.
- [ ] Run: `python3 -I ~/.claude/skills/mind-scroll/scripts/validate_content.py /root/Mind-Scroll/content bgp` și `./gradlew :tools:content-cli:run --args="validate content"`. Expected: fără erori.
- [ ] Cardurile reale, randate ca imagini și verificate. Commit: `content: extend bgp (N fapte cu scheme)`.
- [ ] Cu acordul utilizatorului: push. El verifică pe telefon aspectul și fluiditatea înainte de Task 9.

### Task 9: Celelalte 15 topicuri

Pentru fiecare topic, aceiași pași ca la Task 8, câte un commit: mpls, securitate-cibernetica, inteligenta-artificiala, investitorul-inteligent, darwin-originea-speciilor, imperiul-bizantin, imperiul-otoman, imperiul-persan, istoria-turcilor, stoicism, machiavelli, nietzsche, schopenhauer, camus-strainul, camus-mitul-lui-sisif.

- [ ] La topicurile de filosofie: fără `bars` cu valori inventate; se potrivesc `steps`, `layers`, `tree`, `cycle`, `timeline`.
- [ ] La final: validatorul oficial pe tot conținutul, un tabel cu numărul de scheme și de forme pe topic, apoi push cu acordul utilizatorului.
- [ ] Secțiunea „Stare” din `SKILL.md` actualizată.
