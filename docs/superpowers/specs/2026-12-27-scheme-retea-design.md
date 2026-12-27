# Scheme de rețea și CCNP mai vizual — design

Marcaj: **(utilizator)** = cerut de utilizator; **(decizia mea)** = decizie a lui Claude. Utilizatorul a delegat brainstormingul și alegerile.

## De ce

Utilizatorul se concentrează de acum doar pe CCNP și vrea fapte noi, multe animații și scheme intuitive **(utilizator)**. Cele 7 forme existente au fost gândite pentru istorie, filosofie și cifre. Nu pot arăta ce întreabă de fapt CCNP: pe unde trece un pachet, cine îi răspunde cui, ce câmpuri are un antet, prin ce diferă două protocoale.

## Obiective

- Patru forme noi, folosibile în orice topic.
- Fapte noi cu scheme în toate modulele ENCOR publicate, câte ~14 pe modul, fiecare legat de o întrebare.
- Cine alege doar CCNP vede o schemă la 2–3 fapte, nu la 4–6.

## Non-obiective

- Fără editor de topologii și fără desen liber din conținut.
- Fără schimbări la schemele și faptele existente.
- Fără mișcare continuă: schema se oprește, ca să nu se bată cu fundalul.

## Abordări

1. **Forme noi desenate de aplicație — aleasă.** Textele se așază singure, animația e fluidă, conținutul rămâne scurt. Cost: un release.
2. Mai multe fapte pe formele vechi. Fără release, dar mai mult, nu mai intuitiv.
3. Desen liber sau WebView pe card. Exclus deja la primul design al schemelor: suprapuneri, respectiv scroll sacadat.

## Formele

| `type` | Arată | Date |
|---|---|---|
| `network` | echipamente pe o grilă 3 × 3, legături (și blocate), un pachet care parcurge drumul | `nodes`: 3–6 × `{label ≤ 8, x 0–2, y 0–2}`, `links`: `{from, to, blocked?}`, `path`: indici de noduri |
| `sequence` | mesaje între participanți, în ordine | `actors`: 2–3 × text ≤ 12, `items`: 2–5 × `{from, to, label ≤ 24}` |
| `packet` | un antet, câmp cu câmp, la scară | `items`: 2–6 × `{label ≤ 24, size, display ≤ 12}` |
| `compare` | două coloane, criteriu cu criteriu | `left`, `right` ≤ 12, `items`: 2–4 × `{label ≤ 20, left ≤ 16, right ≤ 16}` |

`highlight` e opțional la toate. Validatorul refuză și: noduri suprapuse, legături care trec peste alt nod, legături duble, un drum peste o legătură blocată sau inexistentă.

## Animația

- `network`: după ce schema s-a desenat, pachetul face drumul de 4 ori, apoi dispare; drumul rămâne evidențiat. Sare peste noduri, ca să nu le acopere numele.
- `sequence`: 0,7 s pentru fiecare mesaj, ca să poată fi citit. Restul formelor rămân la 1,1 s.
- `REDUCED` și `OFF`: fără pachet; drumul și săgețile spun același lucru.

## Ritmul din feed

Ținta rămâne 4–6 fapte text între scheme când schemele sunt rare. Când raportul text/scheme din topicurile alese scade sub 4, ținta devine raportul, până la raport + 1.

## Ordinea

1. Aplicația: forme, reguli, ritm. Release făcut de utilizator.
2. Abia apoi conținutul cu formele noi (regulă permanentă din `CLAUDE.md`). O aplicație veche ar arăta doar textul.
