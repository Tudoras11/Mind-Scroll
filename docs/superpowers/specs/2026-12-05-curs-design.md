# Rubrica „Curs” — design

## De ce

Feed-ul și Quiz-ul fixează fapte izolate. Cursul explică subiectul în profunzime, pe capitole, cu animații și componente interactive, apoi trimite la Quiz pe același topic. Fiecare curs se scrie după `references/course-authoring.md` din skill-ul `mind-scroll` (fostul `prompt-curs.txt`).

## Obiective

- Fiecare topic poate avea un `course.html` (opțional).
- Ecranul Topicuri arată un buton **Curs** la topicurile care au curs; atingerea deschide cursul pe tot ecranul.
- Cursul rulează într-un WebView offline, în tema topicului, cu setarea de animații a aplicației.
- „Exersează în Quiz” din curs pornește un quiz **doar pe topicul acela**.
- Cursul ajunge pe telefon prin sync, fără update de aplicație (după release-ul care aduce rubrica).

## Non-obiective

- Fără tab nou în bara de jos (varianta aleasă: butonul din Topicuri).
- Fără test în curs, fără progres salvat pe capitole, fără backup al cursului.
- Fără listă separată de cursuri.

## Abordări luate în calcul

1. Al 6-lea tab „Curs” — rubrică vizibilă, dar bara de jos devine aglomerată pe 360 dp.
2. 5 tab-uri, Setări mutat în Statistici — bară aerisită, Setări mai greu de găsit.
3. **Butonul „Curs” pe fiecare topic din Topicuri — ales de utilizator.** Cel mai puțin cod, nimic nu se mută.

Stocare: tabelă Room separată (aleasă) vs. fișiere în `filesDir`. Fișierele ar evita migrarea, dar importul n-ar mai fi atomic cu faptele.

## Cum

**Conținut.** `content/<domeniu>/<topic>/course.html`, opțional. `SiteBuilder` îl pune în bundle ca `"course": "<html…>"`. `TopicBundle.course: String? = null`. Aplicațiile vechi ignoră câmpul → `schemaVersion` rămâne 1. Hash-ul topicului se schimbă → sync-ul aduce cursul.

**Validare** (`ContentValidator`, doar dacă există `course.html`):
- ≤ 250 KB;
- începe cu `<!DOCTYPE html>`;
- fără resurse externe: `src="http`, `url(http`, `<link`, `@import`, `fetch(`;
- fiecare id din `data-fact-ids` există în `facts.json`.

**Baza de date v2.** Tabela nouă `courses(topicId TEXT PK, html TEXT)`, cu `Migration(1, 2)` și test `MigrationTestHelper`. `TopicImporter` scrie sau șterge cursul în aceeași tranzacție. `ContentDao`: `course(topicId): String?` și `courseTopicIds(): Flow<List<String>>`. Cursul nu intră în `topics()`, ca să nu umfle cursorul.

**Topicuri.** `TopicRowUi.hasCourse`. Butonul „Curs” (≥ 48 dp) apare pe rând și apelează `onOpenCourse(topicId)`.

**Ecranul de curs** (în `feature/topics`), rută `course/{id}` în tab-ul Topicuri:
- bară sus: titlul topicului, „Capitolul i / n” și Înapoi;
- WebView prin `AndroidView`, `loadDataWithBaseURL("file:///android_res/", html, …)`;
- injectat înainte de `</head>`: un `<style>` cu `:root{--primary…--on-surface, --font-body/display/mono}` din paleta topicului și `@font-face` spre `file:///android_res/font/<font>.ttf`, cu fallback `system-ui`/`monospace`;
- `data-motion="full|reduced|off"` pus pe `<html>`, din `rememberMotionIntensity()`;
- `blockNetworkLoads = true`; linkurile `https://` se deschid în browser;
- puntea `MindScroll` (`addJavascriptInterface`): `chapter(i, n)` actualizează bara, `openQuiz()` deschide `topic-quiz/{id}`; ambele trec pe firul principal.

**Quiz.** `QuizSource.Topic(id)`: aceeași alegere (`pickQuestions`), filtrată pe topic.

**Release.** Rubrica e funcție nouă → `v0.2.0`. Primul `course.html` (BGP) se scrie după release, ca pas de conținut separat, după `course-authoring.md`.

## Lăsate la latitudinea constructorului

Aranjarea exactă a butonului pe rând, textele de stare goală, cum arată bara de sus a cursului.
