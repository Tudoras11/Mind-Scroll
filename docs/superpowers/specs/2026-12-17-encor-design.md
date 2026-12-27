# CCNP ENCOR (350-401) — 14 topicuri noi — design

Marcaj: **(utilizator)** = cerut sau ales de utilizator; **(decizia mea)** = propunere a lui Claude, de confirmat odată cu documentul.

## De ce

Utilizatorul se pregătește pentru examenul **Cisco 350-401 ENCOR** și vrea să-l învețe în Mind-Scroll, cu feed, quiz și curs **(utilizator)**. Scopul este examenul, deci conținutul urmărește blueprint-ul oficial, nu o ordine pedagogică proprie.

Sursa structurii: blueprint-ul oficial **v1.2** (a înlocuit v1.1 pe 19 martie 2026): <https://learningcontent.cisco.com/documents/marketing/exam-topics/350-401-ENCORE-v1.2.pdf>. Domeniile: Arhitectură 15%, Virtualizare 10%, Infrastructură 30%, Network Assurance 10%, Securitate 20%, Automatizare și AI 15%.

## Obiective

- 14 topicuri noi, care acoperă **tot** blueprint-ul v1.2, fiecare obiectiv numerotat (1.1 … 6.7) având cel puțin un loc clar de tratare într-un modul **(utilizator: examen; împărțirea: decizia mea)**.
- Fiecare topic are fapte, întrebări și `course.html`, ca cele existente.
- Întrebările seamănă cu cele de examen: scenarii, „ce se întâmplă dacă”, interpretarea unei configurări sau a unui output de `show`.
- După ce parcurgi cele 14 topicuri, poți răspunde la întrebările de pe fiecare obiectiv din blueprint.

## Non-obiective

- Fără laborator practic CCIE și fără subiecte din afara blueprint-ului (de exemplu MPLS L3VPN în detaliu, BGP avansat). Pentru ele rămân topicurile existente **(decizia mea)**.
- Fără copiat din cărți sau din materiale Cisco. Conținutul e scris cu cuvinte proprii, cel mult un citat scurt per topic (regulă permanentă din `CLAUDE.md`).
- Fără funcții noi în aplicație pentru ENCOR. Dacă pe parcurs apare nevoia (de exemplu blocuri de cod în întrebări), se tratează ca cerere separată, cu release.

## Ce ar însemna eșec

- Un obiectiv din blueprint rămâne neacoperit, sau e tratat superficial pentru că modulul a fost prea încărcat.
- Cursuri care repetă documentația Cisco în loc să explice de ce funcționează lucrurile.
- Fapte care se contrazic între module (de exemplu valori implicite de timere).
- Un modul atât de mare încât depășește limita de 250 KB a cursului.

## Constrângeri (din repo)

- Un topic = `topic.json` + `facts.json` + `questions.json` + `course.html` (opțional, dar aici obligatoriu).
- Curs: cel mult 250 KB, fără resurse externe, `data-fact-ids` valide. Cursurile existente au ~12 capitole și 45–100 KB.
- Topicurile existente au 49–107 fapte și 31–72 întrebări. Țintă pentru ENCOR: 50–90 fapte și 35–60 întrebări pe modul **(decizia mea)**.
- Tipuri de întrebări suportate: `mcq`, `fill`, `order`. Alte tipuri se adaugă întâi în aplicație, cu release.
- Id-urile de fapte și de întrebări nu se refolosesc. Formatul: `<topic>-f-0001`, `<topic>-q-0001`.
- Temele (fundal, font, particule) trebuie să existe în `Catalog.kt` înainte de folosire. Pentru ENCOR refolosim ce există: fundalul `terminal-packets`, fontul `mono`, particula `bits`, cu paletă de culori proprie pe modul **(decizia mea)**, ca să nu avem nevoie de release.
- Faptele cu scheme animate (`diagram`, din `2026-12-10-scheme-in-feed-design.md`) se folosesc unde ajută: topologii, mașini de stări, fluxuri de pachete. Țintă 8–12 pe modul **(decizia mea)**.
- Conținutul se publică printr-un push pe `main` care schimbă `content/`; nu creează release.

## Abordări

1. **A. 14 topicuri într-un domeniu nou „CCNP ENCOR” (recomandarea mea).** Un rând nou în `domains.json`; modulele stau grupate în ordinea blueprint-ului; quiz pe topic; ponderile se pot respecta. Cost: 14 cursuri de scris, pe rând.
2. **B. Aceleași 14 topicuri în „Inginerie networking”.** Fără domeniu nou, dar lista ar crește de la 3 la 17 și s-ar amesteca cu BGP, MPLS și securitate.
3. **C. 6 topicuri, câte unul pe domeniu.** Listă scurtă, dar Infrastructura (30%) ar umple singură limita de 250 KB și ar rămâne la suprafață; quiz-ul pe topic ar amesteca subiecte fără legătură.

**Alegere: A (utilizator, 2026-12-18).** Domeniul nou `ccnp-encor` („CCNP ENCOR”, 🎓, order 7).

## Modulele

Id-urile sunt propuneri; `order` continuă în ordinea blueprint-ului. Domeniul nou: `id: "ccnp-encor"`, `name: "CCNP ENCOR"` **(decizia mea)**.

| # | Id topic | Modul | Blueprint v1.2 | Notă |
|---|---|---|---|---|
| 1 | `encor-design-ha-qos` | Design enterprise, HA și QoS | 1.1, 1.4 | 2-tier/3-tier/fabric/cloud; redundanță, FHRP, SSO; interpretarea configurațiilor QoS |
| 2 | `encor-sdwan-sda` | SD-WAN și SD-Access | 1.2, 1.3 | elemente de control și de date; beneficii și limite; interoperare cu campusul clasic |
| 3 | `encor-virtualizare` | Virtualizare: hypervisor, VRF, GRE/IPsec | 2.1, 2.2 | tip 1 și 2, VM, virtual switching; VRF; tunelare |
| 4 | `encor-lisp-vxlan` | LISP și VXLAN | 2.3 | |
| 5 | `encor-layer2` | Layer 2: trunk, EtherChannel, STP | 3.1 | 802.1Q, depanare EtherChannel, RSTP/MST, root guard, BPDU guard |
| 6 | `encor-ospf-eigrp` | OSPF și EIGRP | 3.2.a, 3.2.b | concepte comparate; configurare OSPFv2/v3 |
| 7 | `encor-pbr-ebgp` | PBR și eBGP | 3.2.c, 3.2.d | sprijinit pe topicul existent `bgp`; fără a-l repeta |
| 8 | `encor-servicii-ip` | NTP/PTP, NAT/PAT, HSRP/VRRP | 3.3.a–c | |
| 9 | `encor-multicast` | Multicast | 3.3.d | RPF, PIM SM, IGMP, SSM, bidir, MSDP |
| 10 | `encor-assurance` | Assurance: debug, SNMP, syslog, NetFlow, SPAN, IP SLA | 4.1–4.4 | |
| 11 | `encor-securitate-acces` | AAA, ACL, CoPP, securitatea REST API | 5.1, 5.2, 5.3 | |
| 12 | `encor-securitate-design` | Securitate de design: apărare, endpoint, NGFW, TrustSec, MACsec | 5.4 | se leagă de topicul existent `securitate-cibernetica` |
| 13 | `encor-python-json-yang` | Python, JSON, YANG, răspunsuri REST | 6.1, 6.2, 6.3, 6.5 | |
| 14 | `encor-catalyst-center-automatizare` | Catalyst Center, NETCONF/RESTCONF, EEM, orchestrare | 4.5, 4.6, 6.4, 6.6, 6.7 | Catalyst Center se numea înainte DNA Center |

Acoperire pe domenii: Arhitectură 1–2, Virtualizare 3–4, Infrastructură 5–9, Assurance 10 (+14), Securitate 11–12, Automatizare 13–14.

## Ordinea de lucru (decizia mea)

1. **Pilot: modulul 5, Layer 2.** Făcut 2026-12-18 (`encor-layer2`: 71 de fapte, 12 scheme, 60 de întrebări, curs cu 13 capitole). E tema cea mai „de bază” a examenului și fixează șablonul: ce adâncime au faptele, cum arată o întrebare de examen, cum se folosesc schemele. După pilot, ajustăm regulile de aici.
2. Apoi în ordinea ponderii: Infrastructură (6, 7, 8, 9; modulul 6, `encor-ospf-eigrp`, făcut 2026-12-18: 74 de fapte, 12 scheme, 56 de întrebări, curs cu 14 capitole; modulul 7, `encor-pbr-ebgp`, făcut 2026-12-18: 57 de fapte, 10 scheme, 55 de întrebări, curs cu 13 capitole; modulul 8, `encor-servicii-ip`, făcut 2026-12-27: 82 de fapte, 11 scheme, 67 de întrebări, curs cu 15 capitole; modulul 9, `encor-multicast`, făcut 2026-12-27: 67 de fapte, 10 scheme, 60 de întrebări, curs cu 15 capitole), Securitate (11, 12), Arhitectură (1, 2), Automatizare (13, 14), Virtualizare (3, 4), Assurance (10).
3. Fiecare modul e o cerere separată (o rundă de brainstorming scurtă, apoi scris). Un push de conținut per modul.

## Reguli comune pentru toate modulele (decizia mea)

- Fiecare modul începe cu lista obiectivelor din blueprint pe care le acoperă; fiecare capitol din curs indică obiectivul.
- Faptele spun un singur lucru, verificabil, cu exemple de `show` sau de configurare cu Cisco IOS XE unde se potrivește (ca în BGP și MPLS).
- Valorile implicite (timere, priorități, costuri) se verifică în documentația Cisco la scriere și se trec în fapte, ca să nu se contrazică între module.
- Întrebările au cel puțin o treime de dificultate 2–3 (scenarii și depanare), nu doar definiții.
- Interfața rămâne în română; termenii tehnici rămân în engleză.

## Rămas în seama celui care scrie

- Titlul și subtitlul exact al fiecărui topic, emoji-ul, paleta de culori.
- Ce capitole are fiecare curs, în limita de ~12 și 250 KB.
- Împărțirea exactă faptelor între module la subiectele de graniță (de exemplu HSRP apare în 1.1 și în 3.3.c).

## De decis cu utilizatorul

- Dacă blueprint-ul se schimbă (v1.3), modulele afectate se actualizează; ce se șterge sau se adaugă respectă regula „id-urile nu se refolosesc”.
