# „Vezi în curs”, retenție, simulare de examen și memento — design

Marcaj: **(utilizator)** = cerut sau ales de utilizator; **(decizia mea)** = alegere a lui Claude, de schimbat la nevoie.

## De ce

După repetiția corectată și răspunsul ascuns, aplicația știe ce ai uitat, dar nu te ajută să înțelegi de ce, nu îți arată dacă reții pe termen lung, nu te pune în condiții de examen și nu te cheamă înapoi. Utilizatorul se pregătește pentru ENCOR 350-401.

## Obiective

- După un răspuns greșit, „Vezi în curs” duce direct la capitolul care explică faptul **(utilizator)**.
- Statisticile arată cât la sută răspunzi corect după cel puțin 7 zile de pauză **(utilizator)**.
- Simulare de examen ENCOR: cronometrată, cu întrebări împărțite pe module și raport cu ce ai de reluat **(utilizator)**.
- Memento zilnic local, offline, oprit implicit **(utilizator)**.

## Non-obiective

- Fără schimbări în conținut, în baza de date sau în formatul cursurilor.
- Fără notă de trecere la examen: Cisco nu publică pragul.
- Fără notificări de pe un server și fără alarme exacte.

## Ce ar însemna eșec

- După „Vezi în curs”, întoarcerea arată întrebarea ca nerăspunsă și răspunsul se notează de două ori.
- Examenul trădează răspunsul corect înainte de final.
- Mementoul vine când ai terminat deja obiectivul zilei, sau nu vine deloc când aplicația e închisă.

## 1. „Vezi în curs”

Cursurile au deja `data-fact-ids` în capitole (`<section class="ch">`). Toate cele 828 de întrebări au cel puțin un fapt într-un capitol al cursului.

- `courseChapters(html)` (`core/model`) scoate titlul și faptele fiecărui capitol. O întrebare duce la capitolul primului ei fapt care are unul.
- Butonul apare sub explicație, doar după un răspuns greșit și doar dacă există capitolul: în feed, în Quiz și în „Reia greșelile”.
- Cursul se deschide într-o rută separată, `lesson/{id}?chapter={n}`, peste ecranul curent. Înapoi te întoarce la întrebare. Schimbarea tab-ului închide lecția, ca tab-ul să nu se redeschidă în curs.
- Pagina derulează la capitol după încărcare și încă o dată după ce se așază fonturile.
- Răspunsul dat se păstrează la întoarcere (`rememberSaveable`). Până acum se pierdea și la schimbarea tab-ului.

**Alternative.** O foaie peste întrebare: nu iese din feed, dar cursul are nevoie de tot ecranul. Un câmp `chapter` în conținut: ar dubla ce spun deja cursurile.

## 2. Retenția reală

Un răspuns contează dacă întrebarea a mai fost răspunsă cu cel puțin 7 zile înainte de el. Se numără doar întrebările, nu „mi-am amintit”, care e o apreciere proprie **(decizia mea)**.

Statisticile arată ultimele 30 de zile și, separat, perioada dinainte, ca să se vadă schimbarea. Sub 10 răspunsuri nu apare un procent, ci câte s-au strâns.

## 3. Simularea de examen

- Butonul „Examen” apare la domeniul `ccnp-encor`, în Topicuri. Domeniul e fixat în cod: e singurul legat de un examen **(decizia mea)**.
- Trei lungimi: 20, 50 și 100 de întrebări, cu 72 de secunde pe întrebare, adică 24, 60 și 120 de minute. 120 de minute e durata oficială a examenului; numărul de întrebări nu e publicat, 100 e o presupunere **(decizia mea)**.
- Întrebările se trag la sorți, la fel de multe din fiecare modul. Ponderile din blueprint se adaugă când există module din mai multe domenii ale lui; azi toate trei sunt din Infrastructură.
- Fără verdict, vibrații sau explicații până la final, și fără întoarcere la întrebarea anterioară. „Nu știu” trece mai departe și contează ca greșit, ca ghicitul să nu strice repetiția.
- Cronometrul merge după ceas, deci și cu ecranul stins. La expirare, examenul se închide singur, iar întrebările rămase contează la scor, dar nu intră în istoric.
- „Încheie” și Înapoi întreabă întâi, apoi duc la raport. Examenul în curs supraviețuiește și dacă Android închide aplicația.
- Raport: scor, timp, module de la cel mai slab, apoi capitolele de reluat, cu link spre curs. Răspunsurile se notează ca în Quiz, deci greșelile intră și în „Greșelile mele”.

## 4. Mementoul

- În Setări: comutator, oprit implicit, și ora (implicit 19:00). De la Android 13 se cere permisiunea la pornire.
- Vine doar dacă ai carduri scadente și n-ai atins obiectivul zilei: „12 carduri de recapitulat”, „Circa 3 minute”. Numărul e cel mult cât a rămas din obiectiv; durata socotește 15 secunde pe card.
- `WorkManager`, cu o lucrare care se reprogramează zilnic după ora locală. Android o poate întârzia puțin, în schimb nu cere permisiunea de alarme exacte.
- Dacă Android îl amână peste 3 ore, sare peste ziua aceea, ca să nu sune noaptea.
- Ține de telefon: importul unui backup nu îl pornește și nu îl oprește.
- Dacă notificările sunt blocate, Setările spun asta și duc la setările telefonului.
- La pornirea aplicației lucrarea existentă rămâne: altfel, când Android pornește aplicația chiar pentru memento, l-ar anula.

## Verificare

- Teste pentru fiecare regulă de mai sus, inclusiv că examenul nu arată verdicte și că răspunsul rămâne după întoarcerea din curs.
- Derularea la capitol se încearcă pe un curs real, într-un browser.

## Livrare

Vine cu un release de aplicație. Nu cere conținut nou și nici migrare.
