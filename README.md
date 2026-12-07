# Intention 📵

Gratis Android-app, der hjælper dig med at bruge Instagram, Facebook, TikTok og lignende med vilje i stedet for på autopilot.

- **Begræns antal åbninger:** fx 2 gange om dagen, 10 minutter ad gangen.
- **Skærmfri tid:** alt er lukket i faste tidsrum, fx morgen og aften.
- **Streaks 🔥:** hvor mange dage i træk du har holdt dig til din intention.
- **Virker også i browseren:** instagram.com, facebook.com, tiktok.com osv. følger samme regler som appen.
- **Ugeoversigt** over åbninger og tid, plus en **widget** til hjemmeskærmen.

Når du åbner en app, du har begrænset, spørger Intention først: *"Vil du bruge en åbning? 1 af 2 tilbage."*

---

## Sådan installerer du den (ca. 5 minutter)

### 1. Sæt Play Protect på pause
Google blokerer apps, der ikke kommer fra Play Butik, når de beder om den tilladelse, Intention skal bruge. Derfor skal du slå scanningen fra, mens du installerer:

1. Åbn **Play Butik**.
2. Tryk på dit **profilbillede** øverst til højre → **Play Protect**.
3. Tryk på **⚙️ tandhjulet** øverst til højre.
4. Slå **Scan apps med Play Protect** **fra**.

### 2. Hent appen
1. Åbn dette link på telefonen: **[Hent Intention.apk](https://github.com/magges1/Intention/releases/download/latest/Intention.apk)**
2. Hvis telefonen advarer om filen, så vælg **Hent alligevel**.

### 3. Installer
1. Åbn den hentede fil (træk notifikationen ned, eller find den i **Filer → Downloads**).
2. Spørger telefonen, om browseren må installere apps, så tryk **Indstillinger** → slå **Tillad fra denne kilde** til → gå tilbage.
3. Tryk **Installer**.

### 4. Slå Play Protect til igen
Gentag trin 1, men slå **Scan apps med Play Protect** **til** igen.

### 5. Slå blokeringen til
1. Åbn **Intention**, og tryk **Slå til**.
2. Find **Intention** under Tilgængelighed (ofte under **Downloadede apps** eller **Installerede apps**), og slå den til.
3. **Er den grå, eller står der "Begrænset indstilling"?**
   Gå tilbage til Intention → tryk **Åbn Appinfo** → **⋮** øverst til højre → **Tillad begrænsede indstillinger**. Prøv så igen.
4. Vises kortet om baggrundsaktivitet, så tryk **Tillad**. Ellers kan telefonen lukke blokeringen for at spare strøm.

### 6. Vælg dine apps
1. Tryk **+ Tilføj app**, og søg fx efter Instagram.
2. Vælg antal åbninger, periode og minutter pr. åbning → **Gem**.
3. Vil du have **skærmfri tid** (fx 21:00–07:00, hvor alt er lukket), så tryk **+ Tilføj** i boksen Skærmfri tid.

Færdig! Prøv at åbne Instagram. Nu spørger Intention først. 🎉

**Widget:** Tryk længe på hjemmeskærmen → **Widgets** → **Intention**.

---

## Opdateringer
Intention giver selv besked, når der er en ny version. Tryk **Hent opdatering** i appen, og følg de tre trin på kortet. Ligesom ved installationen skal Play Protect på pause et øjeblik.

## Ofte stillede spørgsmål

**Er det sikkert?**
Koden er åben, så alle kan se den her på siden. Intention ser kun, *hvilken* app der er åben. I browsere ser den desuden adressen, fx instagram.com, men intet andet på skærmen. Den sender ingen data nogen steder hen. Den eneste forbindelse til internettet er tjekket for opdateringer.

**Hvorfor skal jeg slå Play Protect fra?**
Appen er ikke i Play Butik. Google blokerer automatisk apps uden for butikken, der bruger tilgængelighedsfunktionen, fordi svindlere misbruger den. Slå det til igen bagefter.

**Hvad bryder min streak?**
Hvis du lemper en grænse, sletter skærmfri tid eller slår blokeringen fra. At bruge dine åbninger er helt okay.

**Instagram blinker kort, før Intention dukker op?**
Det er normalt. Android lader først apps reagere, når en app er åbnet. BePresent og lignende apps gør det samme.

**Hvilke browsere virker blokeringen i?**
Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, Vivaldi og DuckDuckGo.

**Hvordan sletter jeg den?**
Afinstaller den som enhver anden app.

---

<sub>[Privatlivspolitik](PRIVACY.md)</sub>

<sub>Kanaler: `main` udgives som release `latest` (linket ovenfor). `dev` er en testkanal, der udgives som pre-release `dev`.</sub>

<sub>For udviklere: GitHub Actions bygger APK'en ved hvert push og udgiver den under release-tagget `latest`. Lokalt: åbn mappen i Android Studio → **Build → Build APK(s)**.</sub>
