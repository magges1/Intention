"""App Store texts for all 8 languages. Run to (re)generate ios/store/metadata for fastlane deliver."""
import os

NAME = "Intent: App Limiter"
SUPPORT = "https://github.com/magges1/Intention/issues"
PRIVACY = "https://github.com/magges1/Intention/blob/main/PRIVACY.md"

T = {
"en-US": dict(
subtitle="Fewer opens. Years back.",
promo="Choose the apps that pull you in, decide how many times a day you may open them, and see the years of your life you get back.",
keywords="screen time,app blocker,focus,digital detox,limit apps,social media,habit,phone addiction,detox",
description="""Intent helps you take back your time – one app open at a time.

Most screen time apps count minutes. Intent counts opens. Choose the apps that pull you in, decide how many times a day you may open them and for how long. When your opens are used up, the app stays closed until tomorrow.

SEE WHAT IT'S WORTH
Answer a few questions and see how many years of your life your phone takes at today's pace – and how many you get back when you reach your goal. Your dashboard shows how you're doing every day.

WHAT YOU GET
• Limit opens per day for any app, category or website
• Decide how long each open lasts
• Screen-free time: close everything at night or during dinner
• Streaks for every limit you keep
• Your real screen time, counted on your iPhone
• An evening message at 9 pm and a look back at your week on Sundays
• Available in 8 languages

PRIVATE BY DESIGN
Intent is built on Apple's Screen Time framework. Everything stays on your iPhone: no account, no ads, no tracking, no data collected."""),

"da": dict(
subtitle="Færre åbninger. År tilbage.",
promo="Vælg de apps, der trækker i dig, bestem hvor mange gange om dagen du må åbne dem, og se de år af dit liv, du får tilbage.",
keywords="skærmtid,blokering,fokus,digital detox,begræns apps,sociale medier,vane,mobilafhængighed,detox",
description="""Intent hjælper dig med at tage din tid tilbage – én åbning ad gangen.

De fleste skærmtidsapps tæller minutter. Intent tæller åbninger. Vælg de apps, der trækker i dig, og bestem hvor mange gange om dagen du må åbne dem, og hvor længe. Når dine åbninger er brugt, er appen lukket til i morgen.

SE HVAD DET ER VÆRD
Svar på et par spørgsmål, og se hvor mange år af dit liv telefonen tager i dag – og hvor mange du får tilbage, når du når dit mål. Oversigten viser hver dag, hvordan det går.

DET FÅR DU
• Begræns antal åbninger om dagen for apps, kategorier og hjemmesider
• Bestem hvor længe hver åbning varer
• Skærmfri tid: luk alt om natten eller under aftensmaden
• Streaks for hver grænse, du holder
• Din rigtige skærmtid, talt på din iPhone
• En aftenbesked kl. 21 og et tilbageblik på ugen om søndagen
• På 8 sprog

PRIVAT FRA START
Intent er bygget på Apples Skærmtid. Alt bliver på din iPhone: ingen konto, ingen reklamer, ingen sporing, ingen data indsamlet."""),

"de-DE": dict(
subtitle="Weniger öffnen. Jahre zurück.",
promo="Wähle die Apps, die dich reinziehen, bestimme, wie oft am Tag du sie öffnen darfst, und sieh, wie viele Lebensjahre du zurückbekommst.",
keywords="bildschirmzeit,app sperre,fokus,digital detox,apps begrenzen,soziale medien,gewohnheit,handysucht",
description="""Intent hilft dir, deine Zeit zurückzuholen – eine Öffnung nach der anderen.

Die meisten Bildschirmzeit-Apps zählen Minuten. Intent zählt Öffnungen. Wähle die Apps, die dich reinziehen, und bestimme, wie oft am Tag du sie öffnen darfst und wie lange. Sind deine Öffnungen aufgebraucht, bleibt die App bis morgen zu.

SIEH, WAS ES WERT IST
Beantworte ein paar Fragen und sieh, wie viele Jahre deines Lebens dein Handy beim heutigen Tempo kostet – und wie viele du zurückbekommst, wenn du dein Ziel erreichst. Deine Übersicht zeigt dir jeden Tag, wie es läuft.

DAS BEKOMMST DU
• Öffnungen pro Tag für Apps, Kategorien und Websites begrenzen
• Festlegen, wie lange jede Öffnung dauert
• Bildschirmfreie Zeit: nachts oder beim Abendessen alles schließen
• Streaks für jedes Limit, das du einhältst
• Deine echte Bildschirmzeit, gezählt auf deinem iPhone
• Eine Abendbilanz um 21 Uhr und sonntags ein Wochenrückblick
• In 8 Sprachen

PRIVAT VON ANFANG AN
Intent basiert auf Apples Bildschirmzeit. Alles bleibt auf deinem iPhone: kein Konto, keine Werbung, kein Tracking, keine Datenerfassung."""),

"fr-FR": dict(
subtitle="Ouvrez moins. Vivez plus.",
promo="Choisissez les apps qui vous happent, décidez combien de fois par jour les ouvrir, et voyez les années de vie que vous récupérez.",
keywords="temps d'écran,bloqueur,concentration,détox digitale,limiter apps,réseaux sociaux,habitude,addiction",
description="""Intent vous aide à reprendre votre temps – une ouverture à la fois.

La plupart des apps de temps d'écran comptent les minutes. Intent compte les ouvertures. Choisissez les apps qui vous happent, décidez combien de fois par jour vous pouvez les ouvrir et pour combien de temps. Une fois vos ouvertures épuisées, l'app reste fermée jusqu'à demain.

VOYEZ CE QUE ÇA VAUT
Répondez à quelques questions et voyez combien d'années de votre vie votre téléphone prend au rythme actuel – et combien vous en récupérez en atteignant votre objectif. Votre tableau de bord vous montre chaque jour où vous en êtes.

CE QUE VOUS OBTENEZ
• Limitez les ouvertures par jour pour apps, catégories et sites web
• Choisissez la durée de chaque ouverture
• Temps sans écran : tout fermer la nuit ou pendant le dîner
• Des séries pour chaque limite respectée
• Votre vrai temps d'écran, compté sur votre iPhone
• Un bilan du soir à 21 h et un retour sur la semaine le dimanche
• Disponible en 8 langues

PRIVÉ PAR NATURE
Intent repose sur Temps d'écran d'Apple. Tout reste sur votre iPhone : pas de compte, pas de pub, pas de suivi, aucune donnée collectée."""),

"es-ES": dict(
subtitle="Abre menos. Recupera años.",
promo="Elige las apps que te atrapan, decide cuántas veces al día puedes abrirlas y descubre los años de vida que recuperas.",
keywords="tiempo de uso,bloqueador,concentración,detox digital,limitar apps,redes sociales,hábito,adicción",
description="""Intent te ayuda a recuperar tu tiempo, una apertura cada vez.

La mayoría de las apps de tiempo de uso cuentan minutos. Intent cuenta aperturas. Elige las apps que te atrapan y decide cuántas veces al día puedes abrirlas y durante cuánto tiempo. Cuando se acaben tus aperturas, la app queda cerrada hasta mañana.

DESCUBRE LO QUE VALE
Responde unas preguntas y descubre cuántos años de tu vida se lleva el móvil al ritmo actual, y cuántos recuperas al alcanzar tu objetivo. Tu panel te muestra cada día cómo vas.

LO QUE OBTIENES
• Limita las aperturas diarias de apps, categorías y webs
• Decide cuánto dura cada apertura
• Tiempo sin pantallas: cierra todo por la noche o durante la cena
• Rachas por cada límite que cumples
• Tu tiempo de uso real, contado en tu iPhone
• Un resumen a las 21:00 y un repaso de la semana los domingos
• Disponible en 8 idiomas

PRIVADO DESDE EL DISEÑO
Intent se basa en Tiempo de uso de Apple. Todo se queda en tu iPhone: sin cuenta, sin anuncios, sin rastreo, sin recopilar datos."""),

"pt-BR": dict(
subtitle="Abra menos. Recupere anos.",
promo="Escolha os apps que te prendem, decida quantas vezes por dia pode abri-los e veja os anos de vida que você recupera.",
keywords="tempo de tela,bloqueador,foco,detox digital,limitar apps,redes sociais,hábito,vício em celular",
description="""O Intent ajuda você a retomar seu tempo – uma abertura de cada vez.

A maioria dos apps de tempo de tela conta minutos. O Intent conta aberturas. Escolha os apps que te prendem e decida quantas vezes por dia você pode abri-los e por quanto tempo. Quando as aberturas acabam, o app fica fechado até amanhã.

VEJA O QUE ISSO VALE
Responda algumas perguntas e veja quantos anos da sua vida o celular leva no ritmo atual – e quantos você recupera ao atingir sua meta. Seu painel mostra todos os dias como você está indo.

O QUE VOCÊ GANHA
• Limite as aberturas por dia de apps, categorias e sites
• Defina quanto tempo dura cada abertura
• Tempo sem tela: feche tudo à noite ou no jantar
• Sequências para cada limite que você cumpre
• Seu tempo de tela real, contado no seu iPhone
• Uma mensagem às 21h e um resumo da semana aos domingos
• Disponível em 8 idiomas

PRIVADO DESDE O INÍCIO
O Intent usa o Tempo de Uso da Apple. Tudo fica no seu iPhone: sem conta, sem anúncios, sem rastreamento, sem coleta de dados."""),

"sv": dict(
subtitle="Färre öppningar. År tillbaka.",
promo="Välj apparna som drar i dig, bestäm hur många gånger om dagen du får öppna dem och se åren av ditt liv som du får tillbaka.",
keywords="skärmtid,appblockerare,fokus,digital detox,begränsa appar,sociala medier,vana,mobilberoende",
description="""Intent hjälper dig att ta tillbaka din tid – en öppning i taget.

De flesta skärmtidsappar räknar minuter. Intent räknar öppningar. Välj apparna som drar i dig och bestäm hur många gånger om dagen du får öppna dem och hur länge. När dina öppningar är slut är appen stängd till i morgon.

SE VAD DET ÄR VÄRT
Svara på några frågor och se hur många år av ditt liv telefonen tar i dagens takt – och hur många du får tillbaka när du når ditt mål. Översikten visar varje dag hur det går.

DET HÄR FÅR DU
• Begränsa öppningar per dag för appar, kategorier och webbplatser
• Bestäm hur länge varje öppning varar
• Skärmfri tid: stäng allt på natten eller under middagen
• Streaks för varje gräns du håller
• Din riktiga skärmtid, räknad på din iPhone
• Ett kvällsmeddelande kl. 21 och en tillbakablick på veckan på söndagar
• På 8 språk

PRIVAT FRÅN BÖRJAN
Intent bygger på Apples Skärmtid. Allt stannar på din iPhone: inget konto, ingen reklam, ingen spårning, ingen data samlas in."""),

"no": dict(
subtitle="Færre åpninger. År tilbake.",
promo="Velg appene som drar i deg, bestem hvor mange ganger om dagen du får åpne dem, og se årene av livet ditt du får tilbake.",
keywords="skjermtid,appblokkering,fokus,digital detox,begrens apper,sosiale medier,vane,mobilavhengighet",
description="""Intent hjelper deg å ta tilbake tiden din – én åpning om gangen.

De fleste skjermtidsapper teller minutter. Intent teller åpninger. Velg appene som drar i deg, og bestem hvor mange ganger om dagen du får åpne dem, og hvor lenge. Når åpningene er brukt opp, er appen stengt til i morgen.

SE HVA DET ER VERDT
Svar på noen spørsmål og se hvor mange år av livet ditt telefonen tar i dagens tempo – og hvor mange du får tilbake når du når målet ditt. Oversikten viser hver dag hvordan det går.

DETTE FÅR DU
• Begrens åpninger per dag for apper, kategorier og nettsteder
• Bestem hvor lenge hver åpning varer
• Skjermfri tid: steng alt om natten eller under middagen
• Streaks for hver grense du holder
• Din ekte skjermtid, talt på iPhonen din
• En kveldsmelding kl. 21 og et tilbakeblikk på uken på søndager
• På 8 språk

PRIVAT FRA STARTEN
Intent bygger på Apples Skjermtid. Alt blir på iPhonen din: ingen konto, ingen reklame, ingen sporing, ingen data samlet inn."""),
}

REVIEW_NOTES = """Intent is a self-control app for the person using the iPhone. It uses Screen Time with individual authorization (AuthorizationCenter .individual), not parental controls. Family Controls (Distribution) has been granted to our team.

How to test:
1. Answer the intro questions (age, screen time, goal) and tap "Get started". Allow Screen Time access.
2. Under "Set your app limits", tap "+ Add", choose one or more apps and set e.g. 1 opening per day of 1 minute.
3. Open the chosen app: Apple's shield appears with an "Open for 1 min" button. After 1 minute the app closes again. When no openings are left it stays closed until midnight.
4. Optional: on the dashboard, "Count your screen time" → choose all categories. The dashboard then shows real screen time (DeviceActivityReport) and an evening message is sent at 21:00.

No account or login is needed. No data leaves the device."""

out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "metadata")
def w(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w").write(text.strip() + "\n")

problems = []
for loc, d in T.items():
    for k, lim in [("subtitle", 30), ("promo", 170), ("keywords", 100), ("description", 4000)]:
        if len(d[k]) > lim: problems.append(f"{loc} {k}: {len(d[k])} > {lim}")
    base = os.path.join(out, loc)
    w(f"{base}/name.txt", NAME)
    w(f"{base}/subtitle.txt", d["subtitle"])
    w(f"{base}/promotional_text.txt", d["promo"])
    w(f"{base}/keywords.txt", d["keywords"])
    w(f"{base}/description.txt", d["description"])
    w(f"{base}/support_url.txt", SUPPORT)
    w(f"{base}/privacy_url.txt", PRIVACY)
w(f"{out}/copyright.txt", "2026 Magnus Lorenzen Held")
w(f"{out}/primary_category.txt", "PRODUCTIVITY")
w(f"{out}/secondary_category.txt", "LIFESTYLE")
w(f"{out}/review_information/notes.txt", REVIEW_NOTES)
w(f"{out}/review_information/demo_required.txt", "false")
print("\n".join(problems) or "all texts within Apple's limits")
for loc, d in T.items(): print(loc, len(d["subtitle"]), len(d["keywords"]), len(d["promo"]))
