# Fapte cu scheme în feed — design

Marcaj: **(utilizator)** = cerut sau ales de utilizator; **(decizia mea)** = propunere a lui Claude, de confirmat odată cu documentul.

## De ce

Feed-ul are doar carduri cu text. Utilizatorul vrea, la toate topicurile, și fapte cu scheme animate: simple, care dau ritm feed-ului și se prind dintr-o privire **(utilizator)**. Cursurile rămân locul explicațiilor pas cu pas.

## Obiective

- Fapte **noi**, în plus față de cele 880 existente, fiecare cu o schemă animată **(utilizator)**.
- Toate cele 16 topicuri le au **(utilizator)**: 8–12 pe topic, circa 160 în total **(decizia mea)**.
- Schema se înțelege în câteva secunde, fără atingere.
- Schemele vin regulat în feed, nu în grupuri.

## Non-obiective

- Faptele existente nu primesc scheme și nu se schimbă.
- Fără scheme interactive, fără zoom, fără editor.
- Fără scheme în întrebări și în cursuri. Fără întrebări noi obligatorii.
- Fără setare nouă: se respectă intensitatea animațiilor din Setări.

## Ce ar însemna eșec

- Scheme decorative, care repetă textul fără să arate o relație, o ordine sau o proporție.
- Text tăiat sau suprapus pe un telefon mic.
- Scroll sacadat.

## Abordări

1. **Șabloane desenate de aplicație, cu datele în conținut — ales de utilizator.** Arată unitar, se mișcă fluid, textele se așază singure. O formă nouă cere release.
2. Desen liber descris în conținut (puncte, linii, mișcare). Libertate totală, dar fiecare schemă se așază manual și textele se pot suprapune.
3. SVG/HTML într-un WebView pe card. Exclus: un WebView în fiecare pagină din feed riscă să sacadeze scroll-ul.

## Formatul

Câmp opțional `diagram` pe fapt. Aplicațiile vechi îl ignoră și arată doar textul, deci `schemaVersion` rămâne 1. De aceea **`text` trebuie să aibă sens și fără schemă**.

| `type` | Formă | Date |
|---|---|---|
| `steps` | pași legați cu săgeți | `items`: 2–5 × `{label}` |
| `timeline` | cronologie verticală | `items`: 2–5 × `{when, label}` |
| `bars` | comparație cu bare, de la zero | `items`: 2–5 × `{label, value, display}` |
| `cycle` | ciclu închis | `items`: 3–5 × `{label}` |
| `layers` | straturi, de sus în jos | `items`: 2–5 × `{label}` |
| `tree` | o rădăcină și ramurile ei, un singur nivel | `root`, `items`: 2–4 × `{label}` |
| `number` | un număr mare | `value` (text), `caption` |

Patru forme pentru rețelistică, adăugate în `2026-12-27-scheme-retea-design.md`: `network`, `sequence`, `packet`, `compare`.

La formele cu `items`, `highlight` (opțional) e indexul elementului scos în evidență.

```json
{"id": "imperiul-otoman-f-0048", "text": "…", "detail": "…",
 "diagram": {"type": "timeline", "highlight": 1, "items": [
   {"when": "1299", "label": "întemeierea"},
   {"when": "1453", "label": "Constantinopol"},
   {"when": "1922", "label": "sfârșitul"}]}}
```

**Limite, verificate în `ContentValidator`:** la faptele cu schemă, `text` ≤ 140 de caractere; `label` și `root` ≤ 24; `when` și `display` ≤ 12; `number.value` ≤ 10; `caption` ≤ 40; `bars.value` finit și ≥ 0, cu cel puțin o valoare > 0; numărul de elemente ca în tabel; `highlight` în interval; tip necunoscut = eroare. La `bars`, `display` e textul afișat, iar `value` dă lungimea barei.

## Aplicația

**Model** (`core/model`). `Fact.diagram: JsonObject?` păstrează JSON-ul brut. O funcție separată îl transformă în `Diagram?` (interfață sigilată); tip necunoscut sau date stricate → `null`, iar cardul arată doar textul. Păstrat brut, un tip adăugat într-o versiune viitoare apare imediat după actualizare, fără resincronizare.

**Baza de date v3** (`core/data`). Coloană nouă `facts.diagramJson TEXT` (nullable), cu `Migration(2, 3)`. Migrarea golește `topics.hash`, ca la v2: altfel, cine a sincronizat schemele cu o aplicație veche nu le-ar mai primi. Progresul rămâne neatins. `TopicImporter` scrie câmpul, `StudyRepository.fact` îl citește, iar `candidates` marchează faptele cu schemă.

**Ritmul** (`FeedComposer`). După 4–6 fapte fără schemă, ales la întâmplare, urmează un fapt cu schemă, dacă există unul nou sau scadent. Între timp se aleg fapte fără schemă cât există. Quiz-urile nu intră la numărătoare. Regulile existente (cel mult 3 carduri la rând din același topic, proporția de recapitulare, quiz la 3–5 fapte) rămân. O schemă știută nu revine mai devreme doar pentru ritm. Valorile sunt **decizia mea**.

**Desenul** (`core/designsystem`). Un composable `TopicDiagram(diagram, progress, …)`, pe `Canvas` + `TextMeasurer`, cu culorile și fontul temei. Evidențierea folosește `primary`; textul rămâne pe `onSurface`, ca să păstreze contrastul.
- `steps` stă pe orizontală dacă încap toate etichetele, altfel pe verticală.
- Etichetele se rup pe cel mult două rânduri; textul nu coboară sub 12 sp.

**Cardul** (`FactCard`). Ordinea: topic, schemă, text, detaliu la atingere. Semnalarea și butoanele rămân la fel. Dacă nu încape tot (ecran mic, font mare, detaliu deschis), interiorul cardului se derulează.

**Animația** **(decizia mea)**:
- pornește când cardul devine pagina curentă și se așază; reia la revenirea pe card;
- `FULL`: elementele apar pe rând, barele cresc, săgețile se trasează; cel mult 1,2 s, apoi schema stă pe loc, ca să nu concureze cu fundalul animat;
- `REDUCED`: apariție simplă, ~200 ms; `OFF`: schema finală, direct;
- progresul se citește doar în faza de desenare.

**Accesibilitate.** Schema are o descriere în română, generată din date („Cronologie: 1299, întemeierea; 1453, …”).

## Conținutul

- Id-uri noi, după cel mai mare id existent din fiecare topic. Fiecare fapt are `detail`, ca până acum.
- Schema arată ceva ce textul singur spune greu: ordine, proporție, structură, ciclu. Forma se alege după idee. Cel puțin 4 forme diferite pe topic.
- Cifrele și datele se verifică pe web. `bars` doar cu valori reale, comparabile; niciodată valori inventate pentru idei filosofice.
- Un fapt nou nu reia un fapt existent.
- Regulile intră și în `references/content-authoring.md` și în `validate_content.py` din skill, ca topicurile viitoare să aibă scheme de la început.

## Teste și verificare

- `core/model`: fiecare formă, tip necunoscut, date stricate, păstrarea JSON-ului brut la codificare.
- `core/data`: migrarea 2→3 păstrează un `srs_state` și golește hash-ul; importul și citirea schemei.
- `core/srs`: ritmul 4–6; fără scheme disponibile; cu un singur topic; nicio schemă adusă înainte de scadență.
- `core/designsystem` și `feature/feed`: descrierea pentru accesibilitate, schema finală la `OFF`, cardul fără schemă neschimbat, tipul necunoscut arată doar textul.
- `tools/content-cli`: câte un test pentru fiecare limită; `diagram` ajunge în bundle.
- **Verificare vizuală (decizia mea):** instalez JDK 17 și Android SDK pe mașina asta, în afara repo-ului (câțiva GB; sunt 12 GB liberi). Pot rula testele local și pot genera imagini cu cele 7 forme, la 360 dp lățime și cu font mărit, pe care utilizatorul le vede **înainte de release**. Fluiditatea se verifică abia pe telefon.

## Livrare

1. Codul, pe `main`, cu CI verde.
2. Utilizatorul vede imaginile cu cele 7 forme.
3. Release `v0.3.0`, cu acordul utilizatorului.
4. Conținutul: întâi un topic, BGP, verificat pe telefon; apoi celelalte 15, câte un commit pe topic. Fără release.

Efect de știut: cu fapte noi, procentul de stăpânire al topicurilor scade puțin, până le parcurgi.

## Lăsate la latitudinea constructorului

Proporțiile exacte ale formelor, curbele de animație, împărțirea pe fișiere.
