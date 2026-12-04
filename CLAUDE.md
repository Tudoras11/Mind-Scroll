# Mind-Scroll

Aplicație Android (Kotlin + Jetpack Compose) de învățat prin scroll și quiz. Pentru orice lucru în acest repo folosește skill-ul `mind-scroll` (construire, funcții noi, topicuri, carduri semnalate, release).

- Design: `docs/superpowers/specs/2026-12-03-mind-scroll-design.md`
- Plan: `docs/superpowers/plans/2026-12-03-mind-scroll.md`

## Reguli permanente

- `applicationId` = `ro.tudoras11.mindscroll` și cheia de semnare **nu se schimbă niciodată**. Keystore-ul nu intră în repo.
- `versionCode` e strict crescător și se derivă din tag-ul `vX.Y.Z`. Doar tag-urile creează release-uri. Un push de conținut nu creează niciodată un release.
- **Baza de date:** fără migrații distructive. Orice schimbare de schemă vine cu `Migration` și cu un test `MigrationTestHelper`. Progresul e legat de id-ul cardului.
- **Formatul conținutului:**
  - aplicația ignoră câmpurile și tipurile de întrebări necunoscute;
  - o schimbare incompatibilă crește `schemaVersion`, iar aplicațiile vechi sar peste acele topicuri;
  - un tip nou de întrebare se adaugă întâi în aplicație (cu release), abia apoi în conținut;
  - id-urile de fapte și întrebări nu se refolosesc niciodată.
- Fonturile, fundalurile și particulele noi intră în catalog (`core/model/.../Catalog.kt`) și în aplicație **înainte** să fie folosite în conținut.
- Aplicația funcționează offline. Erorile de rețea nu se arată ca erori.
- Interfața e în română. Termenii tehnici rămân în engleză.
- Animațiile trebuie să fie fluide, adică 60 fps pe un telefon mid-range, și se reduc când animațiile de sistem sunt oprite.
- Conținutul e scris cu cuvinte proprii: cel mult un citat scurt per topic, iar materialele utilizatorului nu intră în repo.
- Commit-urile se fac cu adresa noreply a lui Tudoras11.
