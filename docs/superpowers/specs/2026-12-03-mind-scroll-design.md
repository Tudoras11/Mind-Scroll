# Design — Mind-Scroll: aplicație Android de învățat prin scroll și quiz

Data: 2026-12-03 · Status: draft spre aprobare

Notă de citire: ce e marcat **(decizia mea)** a fost propus de Claude în discuție și nu a fost contestat. Restul a fost cerut sau aprobat explicit de utilizator.

---

## 1. Intenție și de ce

Utilizatorul citește cărți și studiază subiecte variate (filosofie, istorie, networking, finanțe). Vrea să rețină ce a citit, folosind **timpul mort / plictiseala**: deschide aplicația, dă câteva minute de scroll prin fapte scurte, răspunde la quiz-uri intercalate, o închide. Aplicația e pentru el și câțiva prieteni, distribuită în afara Play Store, prin **Obtainium** din **GitHub Releases**.

Conținutul (fapte + întrebări) nu e scris de utilizator: el îi spune lui Claude Code „adaugă topicul X” (titlul cărții, opțional material), iar Claude compune conținutul, alege tema vizuală, face commit și push. Conținutul nou trebuie să ajungă pe telefoane **fără update de aplicație**.

Aplicația va fi **dezvoltată și extinsă mult în viitor**. Arhitectura trebuie să suporte asta fără rescrieri și fără pierderea progresului.

## 2. Utilizatori

- Utilizatorul principal + câțiva prieteni, toți pe Android.
- Fiecare are progresul lui, local pe telefon. Nu există conturi și nici comparare între ei.

## 3. Obiective

1. **Feed vertical de fapte**, un card pe ecran, cu carduri de quiz intercalate. Aplicația se deschide direct în feed.
2. **Selecție de topicuri** pe două niveluri, **domeniu → topic**: „toate”, un domeniu întreg sau topicuri individuale. Selecția se aplică atât în feed, cât și în quiz.
3. **Trei tipuri de întrebări**: variante de răspuns, completare, ordonare („pune în ordine”).
4. **Algoritm inteligent**: repetiție spațiată (SRS) pentru întrebări și fapte. Feed-ul amestecă ce e scadent la recapitulare cu lucruri noi.
5. **Istoric și statistici**: progres per topic, acuratețe, nivel de stăpânire, lista greșelilor, serie de zile (streak), obiectiv zilnic.
6. **Temă vizuală per topic**: paletă, font și fundal animat, alese din cataloage incluse în aplicație. Fără poze.
7. **Animații plăcute și care creează obișnuință** (vezi §9).
8. **Funcționează complet offline** după prima sincronizare. Conținutul se sincronizează automat când există internet.
9. **Conținut nou fără update de aplicație**. Update-urile de aplicație ajung prin Obtainium.
10. **Extensibilitate**: tipuri noi de întrebări, teme noi, schimbări de format și migrări de bază de date, fără pierderea progresului.

## 4. Non-obiective (cel puțin pentru v1)

- Clasament, comparare între prieteni, conturi, sincronizare de progres între dispozitive (posibil mai târziu, vezi §14).
- iOS, Play Store.
- Poze sau imagini în conținut.
- Editor de conținut în aplicație. Conținutul se scrie doar prin repo.
- Notificări push.

## 5. Anti-obiective (eșec chiar dacă „merge”)

- Aplicația are nevoie de internet ca să fie folosită.
- Un update de aplicație șterge sau strică progresul.
- Un topic nou cere un APK nou.
- Un push de conținut generează un release de aplicație. Obtainium ar semnala „update” la fiecare topic, adică spam.
- Animații sacadate sau scroll cu lag. Senzația de fluiditate e esențială pentru produs.
- Quiz-ul de completare penalizează diacriticele, literele mari/mici sau o greșeală minoră de tastare.
- Conținut copiat din cărți. Repo-ul e public, deci textul trebuie să fie original.
- Secrete (cheia de semnare) commise în repo.
- Feed-ul devine repetitiv: aceleași carduri iar și iar, sau un singur topic monopolizează feed-ul când sunt selectate mai multe.

## 6. Constrângeri

- **Repo GitHub public**, unul singur, cu codul aplicației și conținutul.
- **Kotlin + Jetpack Compose**, aplicație nativă Android.
- **Build și release prin GitHub Actions.** Nimeni nu compilează local pentru distribuție.
- **Semnare**: keystore-ul stă în GitHub Secrets, nu în repo. Utilizatorul păstrează o copie de backup offline. Pierderea cheii înseamnă că toată lumea reinstalează și își pierde progresul.
- **`applicationId` fix pentru totdeauna.** Schimbarea lui rupe update-urile Obtainium.
- **`versionCode` strict crescător** la fiecare release.
- **Commit-urile** folosesc adresa de email „noreply” de la GitHub a utilizatorului.
- **Issues și pull request-urile** de la străini se dezactivează sau se ignoră.
- **Conținut original**: fapte parafrazate, cel mult un citat scurt și celebru per topic.

## 7. Abordări luate în considerare

### 7.1 Cum ajunge conținutul pe telefon

| | A. Conținut inclus în APK | **B. Conținut descărcat la runtime (ALES)** |
|---|---|---|
| Topic nou | APK nou prin Actions + update Obtainium | apare automat la următoarea sincronizare |
| Offline | 100% | 100% după prima sincronizare (plus conținut inițial inclus în APK, vezi §8.4) |
| Repo | poate fi privat | public, ca să nu fie nevoie de token |
| Rol Obtainium | aduce și conținut, și cod | aduce doar update-uri de cod |

Ales: **B cu repo public**. Topicurile apar imediat, fără token-uri, iar prietenii pun doar URL-ul repo-ului în Obtainium. Costul acceptat: conținutul e public.

### 7.2 Tehnologie

| | **Kotlin + Compose (ALES)** | Flutter | React Native / Web |
|---|---|---|---|
| Animații și haptice | cele mai bune pe Android | foarte bune | mai greu de făcut fluide / Obtainium nu actualizează web |
| Pe termen lung | standardul Google | bun | — |
| iOS | nu | teoretic, dar sideload-ul pe iOS e nepractic | — |

Ales: **Kotlin + Jetpack Compose**, de utilizator.

## 8. Conținut

### 8.1 Structura în repo

```
content/
  domains.json                       # lista domeniilor: id, nume, ordine, emoji
  <domain-id>/
    <topic-id>/
      topic.json                     # metadate + temă
      facts.json                     # listă de fapte
      questions.json                 # listă de întrebări
      course.html                    # opțional: cursul (vezi §9.1 și 2026-12-05-curs-design.md)
schema/                              # JSON Schema pentru fiecare fișier
```

Domeniile inițiale **(decizia mea, după lista utilizatorului)**:

- `filosofie` — Filosofie & literatură
- `networking` — Inginerie networking
- `istorie` — Istorie
- `finante` — Finanțe

Topicurile inițiale cerute de utilizator: Camus – Străinul; Camus – Mitul lui Sisif; Machiavelli; Nietzsche; Schopenhauer; BGP; MPLS; Imperiul Bizantin; Imperiul Persan; Istoria turcilor; Benjamin Graham – Investitorul inteligent.

### 8.2 Modele (orientative; builderul fixează schema exactă)

**topic.json**
- `schemaVersion` (int)
- `id` (slug stabil, nu se schimbă niciodată)
- `domainId`, `title`, `subtitle` (ex. autorul), `emoji`, `order`
- `theme` (vezi §10.1)
- `attribution`: o listă scurtă de surse (titlul cărții, autorul)

**Fapt**
- `id`: stabil, unic global (ex. `bgp-f-0007`), niciodată refolosit. Dacă textul se editează, id-ul rămâne.
- `text`: scurt, în jur de 280 de caractere maximum, cât să se citească într-un ecran
- `detail`: opțional, extins la atingere
- `tags`: opțional
- `source`: opțional, ex. capitolul
- `quote`: opțional, boolean, dacă textul e citat

**Întrebare** (tip discriminat prin `type`)
- comune: `id`, `type`, `prompt`, `explanation` (afișată după răspuns), `factIds` (opțional, faptele pe care le testează), `difficulty` (1–3, opțional)
- `mcq`: `options` (3–5), `correctIndex` (sau listă, pentru extindere), opțiunile se amestecă la afișare
- `fill`: `answers` (listă de răspunsuri acceptate), opțional `hint`
- `order`: `items` în ordinea corectă (3–6), amestecate la afișare

**Reguli de compatibilitate**
- Aplicația **ignoră tipurile de întrebări pe care nu le cunoaște** și câmpurile necunoscute. Așa, o aplicație veche nu crapă pe conținut nou.
- Un topic cu `schemaVersion` mai mare decât suportă aplicația nu e importat. Aplicația arată „actualizează aplicația pentru topicul X”.
- Ștergerea unui fapt sau a unei întrebări din repo îl scoate din feed, dar istoricul lui rămâne.

### 8.3 Publicare (pipeline de conținut)

- Un workflow GitHub Actions rulează la fiecare push care atinge `content/**`:
  1. validează schema, unicitatea id-urilor, referințele `factIds`, cheile de temă din catalog și limitele de lungime;
  2. generează un **manifest** `index.json` (domenii, topicuri, `schemaVersion`, hash de conținut per topic, dimensiune);
  3. publică `index.json` și fișierele topicurilor pe **GitHub Pages** **(decizia mea: CDN stabil, fără limitele API-ului GitHub)**.
- Acest workflow **nu** creează release de aplicație.
- Dacă validarea eșuează, nu se publică nimic, iar ce era publicat rămâne live.

### 8.4 Sincronizare în aplicație

- La pornire, la pull-to-refresh și periodic în fundal (WorkManager, doar cu rețea), aplicația descarcă `index.json`. Apoi descarcă doar topicurile al căror hash s-a schimbat și le importă atomic în baza de date locală.
- **Conținut inițial**: la build, APK-ul include un snapshot al conținutului, ca prima pornire să meargă fără internet.
- Erorile de rețea nu se arată ca erori. Feed-ul merge mai departe cu ce există local. Un indicator discret arată data ultimei sincronizări.
- Un topic nou apare în selector cu o mică animație „nou”.

## 9. Experiența

### 9.1 Ecrane

1. **Feed** (ecranul de start). Scroll vertical, câte un card pe ecran.
   - **Card de fapt**: domeniu și topic sus, cu emoji și culoarea topicului; textul mare; două butoane, „știam” și „nou pentru mine”; atingerea pe card arată `detail`, dacă există.
   - **Card de quiz**: apare la fiecare 3–5 fapte **(decizia mea)**. Răspunzi pe loc și primești feedback imediat, cu explicația, apoi dai scroll mai departe.
   - Sus: inelul obiectivului zilnic și contorul de serie.
2. **Selector de topicuri**: arbore domeniu → topic, cu bifă pe domeniu (tri-state), bifă pe topic și „Toate”. Fiecare topic arată emoji, procentul de stăpânire și câte carduri sunt scadente. Selecția se păstrează.
3. **Mod quiz**: o sesiune doar cu întrebări din selecție, de exemplu 10 întrebări, cu ecran de rezultat la final. Există pe lângă feed **(decizia mea)**.
4. **Istoric / statistici**:
   - per topic: parcurs/total, acuratețe, nivel de stăpânire, ultima sesiune;
   - global: serie de zile, istoricul obiectivului zilnic (calendar sau heatmap), timp total;
   - **greșelile mele**: listă cu reluare directă într-o sesiune de quiz.
6. **Curs** (din v0.2.0): butonul „Curs” de pe un topic din Topicuri deschide `course.html` pe tot ecranul, într-un WebView offline, în tema topicului. Explică subiectul în profunzime, pe capitole; „Exersează în Quiz” pornește un quiz doar pe acel topic. Detalii: `docs/superpowers/specs/2026-12-05-curs-design.md`.
5. **Setări**: mărimea obiectivului zilnic, vibrații on/off, intensitatea animațiilor, sincronizare manuală, export/import progres (vezi §11.3), ecran „despre” cu atribuiri.

### 9.2 Comportamentul quiz-urilor

- **mcq**: atingi o variantă și vezi imediat răspunsul corect evidențiat.
- **fill**: răspunsul se normalizează înainte de comparare: litere mici, fără diacritice, fără spații sau punctuație la capete, spații multiple reduse. Pentru răspunsuri de 5 caractere sau mai lungi se acceptă **distanță Levenshtein ≤ 1** **(decizia mea)**. Pentru numere și ani nu se acceptă toleranță. Când răspunsul e acceptat cu o mică greșeală, aplicația arată forma corectă.
- **order**: itemii se reordonează prin drag. Butonul „verifică” arată fiecare item ca fiind corect sau greșit, iar apoi animează itemii în ordinea corectă. Doar ordinea perfectă contează ca răspuns corect pentru SRS **(decizia mea)**.

### 9.3 Animații și senzație (cerință: „plăcute ochiului și să creeze dependență”)

- Scroll cu snap elastic între carduri (fizică de tip spring).
- Când treci la un card din alt topic, culorile se transformă lin dintr-o paletă în alta. Fundalul animat al topicului se schimbă prin crossfade.
- **Răspuns corect**: explozie de particule în culoarea topicului și vibrație scurtă. Contorul de serie crește printr-un „pop”.
- **Răspuns greșit**: cardul se clatină blând, o vibrație dublă ușoară, apoi apare varianta corectă. Nimic punitiv.
- **Serie de răspunsuri corecte la rând** (combo): la 3, 5 și 10, contorul se „aprinde” progresiv.
- **Obiectivul zilnic**: inelul se umple, iar la completare apare o celebrare mai mare, o singură dată pe zi.
- **Nivel de stăpânire** pe topic, de exemplu Începător → Familiar → Solid → Expert → Maestru: o animație de level-up.
- Butoanele „știam” și „nou” au micro-animații la apăsare.
- Ținte de performanță: 60 fps sau mai mult pe telefoane mid-range. Fundalurile animate nu au voie să facă scroll-ul să sacadeze. Se pot simplifica automat dacă e nevoie.
- Dacă sistemul are animațiile dezactivate, aplicația le reduce **(decizia mea)**.

## 10. Teme

### 10.1 Tema unui topic (în `topic.json`)

- `palette`: `primary`, `accent`, `background`, `surface`, `onBackground`, `onSurface` (hex). Contrastul textului trebuie să treacă WCAG AA, inclusiv `primary` pe `surface` și pe `background`: cu el se scriu titlul topicului și răspunsul descoperit.
- `font`: o cheie din catalogul de fonturi
- `background`: o cheie din catalogul de fundaluri, plus parametri opționali (viteză, densitate, culori)
- `particle`: opțional, stilul particulelor de la răspuns corect, de exemplu `sparks`, `petals`, `bits` sau `coins`

### 10.2 Cataloage incluse în aplicație

Fundaluri animate, cele 14 de mai jos **(decizia mea)**:

| Cheie | Descriere |
|---|---|
| `parchment` | hârtie care derivă lent |
| `heat-haze` | aer care tremură |
| `rolling-stone` | piatră, bolovan în mișcare lentă |
| `renaissance` | ornamente care se rotesc lent |
| `mountain-air` | ceață rece, zăpadă fină |
| `fog` | ceață densă, albastru închis |
| `terminal-packets` | grilă și pachete care circulă pe linii |
| `label-swap` | etichete care se schimbă pe un traseu |
| `mosaic` | tesere aurii care sclipesc |
| `tiles` | faianță geometrică care pulsează |
| `steppe` | linii de orizont și vânt |
| `ledger` | grilă de registru cu cifre care urcă |
| `starfield` | stele cu parallax |
| `organic` | forme organice care „respiră” |

Fonturi: 5–6 fonturi cu licență liberă, incluse în aplicație: un serif clasic, un serif renascentist sau display, un sans modern, un monospace, unul pentru titluri.

- Orice cheie necunoscută cade pe un default sigur.
- Un fundal sau un font nou intră în catalog doar printr-un update de aplicație. Topicurile existente nu sunt afectate.

### 10.3 Temele topicurilor inițiale (propuse)

| Topic | Paletă și fundal |
|---|---|
| Camus – Străinul | alb și ocru, `heat-haze` |
| Camus – Mitul lui Sisif | gri piatră, `rolling-stone` |
| Machiavelli | roșu florentin, `renaissance` |
| Nietzsche | albastru-alb rece, `mountain-air` |
| Schopenhauer | albastru închis, `fog` |
| BGP | terminal întunecat, `terminal-packets` |
| MPLS | terminal întunecat, `label-swap` |
| Imperiul Bizantin | auriu și purpuriu, `mosaic` |
| Imperiul Persan | turcoaz, `tiles` |
| Istoria turcilor | roșu, `steppe` |
| Investitorul inteligent | verde, `ledger` |

## 11. Algoritm și date

### 11.1 Repetiție spațiată **(decizia mea)**

- Fiecare fapt și fiecare întrebare are o stare SRS: interval, ușurință, dată scadentă, număr de repetări, număr de greșeli.
- Algoritmul stă în spatele unei interfețe, ca să poată fi înlocuit mai târziu, de exemplu SM-2 → FSRS, fără pierdere de date. Builderul alege implementarea inițială; SM-2 simplificat e acceptabil.
- Răspunsuri:
  - întrebare corectă: crește intervalul;
  - întrebare greșită: interval scurt, revine în aceeași zi sau a doua zi, iar faptele din `factIds` devin scadente curând;
  - fapt „știam”: interval lung din start;
  - fapt „nou pentru mine”: revine curând, ca să se fixeze.
- Timpul de răspuns se înregistrează pentru algoritmi viitori.

### 11.2 Compoziția feed-ului **(decizia mea)**

- Sursa: doar topicurile selectate.
- Prioritate:
  1. carduri scadente, cele mai întârziate primele;
  2. carduri noi;
  3. când nu mai e nimic scadent sau nou, recapitulare anticipată: cele mai slabe carduri, cu mesajul „ai terminat tot ce era de azi — continui cu recapitulare”.
- **Amestec**: când există carduri scadente, aproximativ 70% din feed e recapitulare și 30% conținut nou.
- **Interleaving**: când sunt selectate mai multe topicuri, nu apar mai mult de 3 carduri la rând din același topic.
- **Quiz-uri**: preferă întrebări legate de faptele văzute recent sau scadente.
- Feed-ul e „infinit”, dar nu repetă același card în aceeași sesiune decât dacă a fost greșit.

### 11.3 Persistență

- Room pentru conținutul importat, starea SRS și jurnalul de recapitulări (fiecare răspuns: id, timestamp, rezultat, latență). DataStore pentru setări și selecție.
- **Migrații de bază de date obligatorii și testate. Migrațiile distructive sunt interzise.**
- Starea SRS e legată de id-ul cardului. Reimportul unui topic nu atinge progresul.
- **Export/import progres** într-un fișier JSON, pentru schimbarea telefonului. Se activează și backup-ul automat Android **(decizia mea)**.

## 12. Build, release, distribuție

- **Workflow `app-release`**: pornește la push pe `main` care atinge `app/**` (sau la tag `v*`, builderul alege, dar trebuie să fie unul singur și previzibil). Rulează teste și lint, construiește APK-ul release semnat și creează un **GitHub Release** cu APK-ul atașat. Numele APK-ului și tag-ul trebuie să conțină versiunea, ca Obtainium s-o detecteze.
- **Workflow `content-publish`**: vezi §8.3. Nu atinge release-urile.
- **Workflow CI** pe pull request-uri și push-uri: teste unitare, lint și validarea conținutului.
- Instrucțiuni pentru prieteni în README: instalezi Obtainium, adaugi URL-ul repo-ului, instalezi aplicația. Fără token.

## 13. Skill-ul pentru Claude Code (livrabil)

Un skill, livrat utilizatorului, cu două fluxuri:

1. **Construirea și dezvoltarea aplicației** după acest design. Include designul ca referință și indică skill-urile externe recomandate (§16).
2. **Adăugarea și extinderea topicurilor**. Utilizatorul spune „adaugă topicul X” (opțional cu material) sau „mai adaugă la X”, iar Claude:
   - scrie aproximativ 40 de fapte și 30 de întrebări la un topic nou, cu toate cele trei tipuri, ordonare acolo unde are sens;
   - respectă stilul: română, termeni tehnici în engleză, fapte atomice și interesante, întrebări care testează înțelegerea, distractori plauzibili, explicații scurte;
   - nu copiază text din cărți. Folosește cel mult un citat scurt și celebru per topic. Materialele primite de la utilizator nu se pun în repo;
   - alege tema din catalog și verifică contrastul;
   - rulează validarea local, face commit și push.

**Când se scrie conținutul inițial (decizia mea).** Construirea aplicației include **un singur topic de probă** (BGP), ca să fie testate pipeline-ul, feed-ul și toate cele trei tipuri de întrebări. Celelalte 10 topicuri se adaugă după aceea, prin fluxul 2, câte unul pe rând, ca utilizatorul să le poată verifica pe măsură ce apar.

**Corectitudinea faptelor (decizia mea).**
- Claude verifică pe web afirmațiile de care nu e sigur (date, cifre, detalii tehnice) înainte să le scrie.
- Utilizatorul e verificatorul final, citind în aplicație.
- Aplicația are un buton **„semnalează”** (apăsare lungă pe card). Cardul ajunge într-o listă locală în Setări, iar lista se poate copia ca text și da lui Claude spre corectare.

## 14. Direcții viitoare (nu în v1, dar arhitectura nu trebuie să le blocheze)

- Clasament sau comparare între prieteni (ar cere un backend și conturi).
- Sincronizarea progresului între dispozitive.
- Tipuri noi de întrebări (adevărat/fals, asociere, cloze cu mai multe goluri).
- Fundaluri și teme noi.
- Algoritm FSRS.
- Notificări.
- Widget pe ecranul principal cu „faptul zilei”.

## 15. Identificatori permanenți

Se stabilesc o singură dată și nu se mai schimbă: numele aplicației, `applicationId`, owner-ul și numele repo-ului GitHub. Fără domeniu custom **(decizia mea)**: conținutul se servește de la `https://<owner>.github.io/<repo>/`.

Ca plasă de siguranță, `index.json` poate conține un câmp opțional `movedTo`. Aplicația îl memorează și folosește de atunci noul URL de bază, deci o mutare ulterioară a conținutului nu rupe aplicațiile instalate.

| Identificator | Valoare |
|---|---|
| Numele aplicației | **Mind-Scroll** |
| Repo GitHub | **`Tudoras11/Mind-Scroll`** (public) — `https://github.com/Tudoras11/Mind-Scroll` |
| `applicationId` | **`ro.tudoras11.mindscroll`** **(decizia mea)** |
| URL de bază pentru conținut | **`https://tudoras11.github.io/Mind-Scroll/`** |
| URL pentru Obtainium | `https://github.com/Tudoras11/Mind-Scroll` |

Commit-urile folosesc adresa „noreply” a lui Tudoras11, din GitHub → Settings → Emails.

## 16. Skill-uri externe recomandate (instalate în proiect, în `.claude/skills/` sau ca plugin)

| Skill | Ce aduce | Instalare |
|---|---|---|
| **chrisbanes/skills** (Chris Banes, echipa Android de la Google) — principal | `compose-animations`, `compose-performance`, `compose-state-and-effects`, `compose-ui-testing-patterns`, `kotlin-concurrency-and-flow`, `gradle-run` | `/plugin marketplace add chrisbanes/skills` apoi `/plugin install chrisbanes-skills@chrisbanes-skills` |
| **lottiefiles/motion-design-skill** | principii de motion design: timing, easing, coregrafie, micro-interacțiuni. Valorile CSS se traduc în spring-uri Compose | `npx skills add lottiefiles/motion-design-skill --skill motion-design --agent claude-code` |
| **aldefy/compose-skill** (`compose-expert`) — opțional | referință largă Compose bazată pe codul sursă androidx: teme, baseline profiles. Se suprapune parțial cu Chris Banes, deci se folosește doar pentru teme și performanță | `/plugin marketplace add aldefy/compose-skill` apoi `/plugin install compose-expert` |

Skill-urile terțe se citesc înainte de instalare și se fixează la un commit sau o versiune.

## 17. Ce rămâne la builder

- Versiunile exacte de biblioteci, `minSdk` (recomandat 26 sau mai mult), împărțirea în module, arhitectura internă (recomandat: straturi UI / domain / data), dependency injection.
- Parametrii exacți SRS, duratele și curbele animațiilor, layout-ul exact al ecranelor, iconița aplicației.
- Schema JSON exactă, cu respectarea câmpurilor și regulilor din §8.
