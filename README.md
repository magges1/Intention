# Intention

Begrænser apps som Instagram og Facebook til et fast antal åbninger pr. periode, med en fast varighed pr. åbning, og blokerer dem helt i faste perioder (fx morgen og aften).

## Download

**[Intention.apk](https://github.com/magges1/Intention/releases/download/latest/Intention.apk)** – altid den nyeste version.

## Sådan virker det

- Når du åbner en app på listen, lægger Intention sin egen skærm over den: "Vil du bruge en åbning? 1 af 2 tilbage".
- Trykker du **Åbn**, får du appen i den valgte tid. Når tiden er gået, kommer skærmen tilbage inden for få sekunder.
- Perioden er rullende: "2 × 10 min pr. døgn" betyder højst 2 åbninger inden for de seneste 24 timer.
- I en blokeringsperiode kan ingen apps åbnes, og en igangværende session lukker, når perioden starter.

Blokeringen bruger Androids tilgængelighedstjeneste ligesom BePresent. Intention ser kun, hvilken app der er åben, ikke hvad der står på skærmen.

## Opsætning

1. Installer `Intention.apk` (tillad installation fra ukendte kilder).
2. Åbn Intention → **Slå til** → find Intention under Tilgængelighed (evt. under "Downloadede apps") og slå den til.
   - Står der **"Begrænset indstilling"**: gå til Appinfo for Intention → **⋮** øverst til højre → **Tillad begrænsede indstillinger**, og prøv igen.
3. Tryk **Tillad** på kortet om baggrundsaktivitet, hvis det vises.
4. Tilføj Instagram, Facebook osv. (der er søgning i listen), sæt grænser, og tilføj blokeringsperioder.
5. Afinstaller BePresent eller slå den fra, så de to ikke kæmper.

## Byg selv

GitHub Actions bygger APK'en ved hvert push og lægger den under release-tagget `latest`.
Lokalt: åbn mappen i Android Studio og vælg **Build → Build APK(s)**.
