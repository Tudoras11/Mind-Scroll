# Mind-Scroll

Aplicație Android pentru învățat prin scroll. Arată un feed vertical de fapte scurte, cu quiz-uri intercalate (variante, completare, pune în ordine). Are repetiție spațiată, statistici și o temă animată pentru fiecare topic. Merge complet offline.

Conținutul stă în `content/` și se publică pe GitHub Pages. Topicurile noi ajung pe telefon fără update de aplicație.

## Instalare (pentru prieteni)

1. Instalează [Obtainium](https://github.com/ImranR98/Obtainium) pe telefon.
2. În Obtainium apasă **Add app**, lipește `https://github.com/Tudoras11/Mind-Scroll` și confirmă.
3. Apasă **Install**. Obtainium îți va arăta singur update-urile.

## Pentru proprietar

- **Release de aplicație:** `git tag vX.Y.Z && git push origin vX.Y.Z`. Workflow-ul `app-release` rulează testele, construiește APK-ul semnat și creează Release-ul cu `Mind-Scroll-vX.Y.Z.apk`. `versionCode` = `X*10000 + Y*100 + Z`, deci fiecare tag trebuie să fie mai mare decât precedentul.
- **Conținut:** un push pe `main` care schimbă `content/` validează și publică site-ul pe Pages (`content-publish`). Nu creează release.
- **Configurarea făcută o singură dată** (cheia de semnare, secretele `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, Pages) e descrisă în skill-ul `mind-scroll`, în `references/setup.md`.
