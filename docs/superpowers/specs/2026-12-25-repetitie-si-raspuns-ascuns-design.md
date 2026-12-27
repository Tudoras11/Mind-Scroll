# Repetiție corectată și carduri cu răspuns ascuns — design

Marcaj: **(utilizator)** = cerut sau ales de utilizator; **(decizia mea)** = alegere a lui Claude, de schimbat la nevoie.

## De ce

La revederea unui fapt, ambele butoane („știam”, „nou pentru mine”) măresc intervalul de 2,5 ori: aplicația nu poate afla că ai uitat. În plus, la revedere textul e afișat întreg, deci recitești în loc să-ți amintești. Cardurile noi vin oricât de multe restanțe ai, iar restanțele cresc fără limită.

## Obiective

- La revedere, butoanele devin „mi-am amintit” și „am uitat”; un fapt uitat revine curând **(utilizator)**.
- Când sunt multe restanțe, cardurile noi se opresc singure **(utilizator)**.
- Întrebările noi vin întâi din faptele deja văzute **(utilizator)**.
- La revedere, partea-cheie a faptului e acoperită până ceri răspunsul **(utilizator)**. Așa se verifică și cele 343 de fapte fără întrebare.
- Progresul salvat rămâne.

## Non-obiective

- Fără FSRS, fără notificări, fără setări noi.
- Întrebările (grilele) nu se schimbă. Calculul nivelului pe topic nu se schimbă.

## Ce ar însemna eșec

- Un feed cu două topicuri când sunt alese mai multe (bug raportat și reparat înainte).
- Un răspuns care se vede altundeva pe card cât e acoperit: în detaliu, în schemă, în restul textului sau citit de TalkBack.

## Abordări

1. **Câmp separat `hide` pe fapt, cu fragmente din `text` — aleasă.** Aplicațiile vechi ignoră câmpul și arată textul normal; `text` rămâne curat.
2. Marcaje în `text` (`{{179}}`). Mai scurt de scris, dar aplicațiile vechi ar afișa acoladele.
3. Alegerea automată a cuvintelor (numere, nume proprii). Fără muncă la conținut, dar acoperă des ce nu trebuie.

## Repetiția

**Note** (`core/srs`). Notă nouă `FORGOT_FACT`, separată de `NEW_FACT`, ca istoricul să le deosebească.

| Situație | Interval | Ease |
|---|---|---|
| prima vedere, „știam” | 14 zile | la fel |
| prima vedere, „nou pentru mine” | 1 zi | la fel |
| revedere, „mi-am amintit” | × ease | +0,05 (max. 3,0) |
| revedere, „am uitat” | 0, scadent în 10 minute | −0,2 (min. 1,3) |
| „mi-am amintit” după ce ai uitat | 1 zi | +0,05 |
| orice răspuns bun, înainte de scadență | crește doar cu partea din interval care a trecut; dacă n-ar depăși intervalul actual, planul rămâne neschimbat | +0,05, doar dacă intervalul crește |

„Am uitat” = răspuns greșit la o întrebare, „mi-am amintit” = răspuns corect **(decizia mea)**. Până acum „știam” înmulțea mereu cu 2,5; faptele salvate au ease 2,5, deci ritmul lor nu sare.

**În aceeași sesiune**, un fapt uitat revine după cel puțin 5 carduri, ca o întrebare greșită.

**Pauza cardurilor noi** (`FeedComposer`). Dacă scadentele din topicurile alese depășesc obiectivul zilnic, feed-ul nu mai aduce fapte și întrebări noi. Două excepții **(decizia mea)**:
- un topic din care n-ai văzut încă nimic poate da carduri noi, ca să apară toate topicurile alese;
- dacă toate scadentele au fost deja arătate în sesiune, cardurile noi revin.

Simulare, 90 de zile, 85% răspunsuri corecte: la 20 de carduri pe zi rămân 31 de restanțe în loc de 303 (fără prima excepție).

**Întrebările noi** sunt alese întâi dintre cele legate de un fapt văzut, în feed și în sesiunea de quiz.

## Răspunsul ascuns

**Format.** Câmp opțional `hide` pe fapt: 1–3 fragmente, copiate exact din `text`. `schemaVersion` rămâne 1.

```json
{"id": "bgp-f-0002", "text": "BGP rulează peste TCP, portul 179.", "hide": ["179"]}
```

Se acoperă toate aparițiile fragmentului, doar ca întreg („12” nu acoperă „2012”). `ContentValidator` cere: 1–3 fragmente, fără spații la capete, fiecare prezent în text, fără suprapuneri, cel mult 60% din text acoperit.

**Baza de date v4.** Coloană nouă `facts.hideJson TEXT` (nullable), cu `Migration(3, 4)`. Migrarea golește `topics.hash`, ca la v2 și v3: conținutul se poate publica înainte sau după release, iar aplicația actualizată îl aduce din nou.

**Backup.** `ProgressBackup.VERSION` = 2: o aplicație veche nu cunoaște `FORGOT_FACT` și cere actualizarea, în loc să spună că fișierul e stricat. Backup-urile vechi se importă în continuare.

**Cardul.** La prima vedere, neschimbat. La revedere, cu `hide`:
- fragmentele sunt acoperite cu o bandă de lungime fixă, care nu trădează lungimea; TalkBack citește „răspuns ascuns”;
- schema și detaliul așteaptă răspunsul, fiindcă îl pot conține;
- „arată răspunsul” sau o atingere pe card îl descoperă, evidențiat; apoi apar „am uitat” și „mi-am amintit”.

La revedere fără `hide`: textul întreg, cu butoanele noi.

## Verificare

- Teste: `Sm2Scheduler`, `FeedComposer`, `pickQuestions`, migrarea 3→4, import/citire `hide`, backup, `ContentValidator`, cardul (acoperit, descoperit, prima vedere).
- Conținutul: un script caută răspunsul acoperit în restul textului.

## Ordinea livrării

Release-ul aplicației (`vX.Y.0`) aduce comportamentul. Conținutul marcat poate fi publicat și înainte: aplicațiile vechi ignoră câmpul.
