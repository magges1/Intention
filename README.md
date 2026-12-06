# Intention

Begrænser apps som Instagram og Facebook til et fast antal åbninger pr. periode, med en fast varighed pr. åbning, og blokerer dem helt i faste perioder (fx morgen og aften).

Apps'ene bliver **suspenderet** via Shizuku (`pm suspend`). Android nægter at starte en suspenderet app, så den når ikke at åbne, før blokeringen slår til.

## Sådan virker det

- Alle apps på listen er låst som udgangspunkt.
- Du åbner dem via Intention: tryk **Åbn**. Det bruger én åbning, appen frigives i den valgte tid, og så låses den igen automatisk.
- Perioden er rullende: "2 × 10 min pr. døgn" betyder højst 2 åbninger inden for de seneste 24 timer.
- I en blokeringsperiode kan ingen apps åbnes, og en igangværende session lukker, når perioden starter.

## Byg APK'en (vælg én)

**A. GitHub (ingen installation)**
1. Opret et nyt, privat repository på github.com og upload hele mappen (eller `git push`).
2. Gå til fanen **Actions**. Byggeriet starter selv. Ellers vælg "Build APK" → **Run workflow**.
3. Når det er grønt (ca. 3-5 min): åbn kørslen og download **Intention-apk** nederst. Pak zip-filen ud, så har du `app-debug.apk`.

**B. Android Studio**
Åbn mappen, vent på sync, og vælg **Build → Build APK(s)**.

## Opsætning på telefonen

1. Installer **Shizuku** fra Play Butik.
2. Slå **Udviklerindstillinger** til (Indstillinger → Om telefonen → tryk 7 gange på Build-nummer) og aktiver **Trådløs fejlfinding**.
3. I Shizuku: vælg **Start via trådløs fejlfinding** og følg parringen (engangsopsætning).
4. Installer `app-debug.apk` (tillad installation fra ukendte kilder).
5. Åbn Intention → **Giv adgang**.
6. Tilføj Instagram og Facebook, sæt grænser, og tilføj blokeringsperioder.
7. Flyt Intention-ikonet derhen, hvor Instagram lå på hjemskærmen.
8. Afinstaller BePresent eller slå den fra, så de to ikke kæmper.
9. Under Batteri for Intention: tillad baggrundsaktivitet, så sessioner lukker til tiden.

## Godt at vide

- **Efter genstart** skal Shizuku startes igen (trin 3, ca. 30 sek.). Apps'ene forbliver låst imens. De kan bare ikke åbnes, før Shizuku kører igen.
- **Fjern** en app i Intention for at frigive den. Afinstallerer du Intention, forbliver apps'ene låst. Frigiv dem i så fald med `adb shell pm unsuspend com.instagram.android`.
- Notifikationer fra en låst app vises ikke, mens den er låst.
