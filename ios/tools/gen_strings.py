"""Builds ios/Shared/<lang>.lproj/Localizable.strings from the shared translation table.

Run from the repo root:  python3 ios/tools/gen_strings.py
"""
import os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
from table import LANGS, T, P, A  # noqa: E402

LPROJ = {"en": "en", "da": "da", "de": "de", "fr": "fr", "es": "es", "pt": "pt", "sv": "sv", "nb": "nb"}

IOS = {
"ios_choose_apps": ["Choose apps","Vælg apps","Apps wählen","Choisir des applis","Elegir apps","Escolher apps","Välj appar","Velg apper"],
"ios_apps_count": ["%1$d apps and sites","%1$d apps og sider","%1$d Apps und Seiten","%1$d applis et sites","%1$d apps y webs","%1$d apps e sites","%1$d appar och sidor","%1$d apper og sider"],
"ios_allow_title": ["Allow Screen Time","Tillad Skærmtid","Bildschirmzeit erlauben","Autoriser Temps d'écran","Permitir Tiempo de uso","Permitir Tempo de Uso","Tillåt Skärmtid","Tillat Skjermtid"],
"ios_allow_body": ["Intent uses Apple's Screen Time to stop the apps you choose. Nothing leaves your phone.","Intent bruger Apples Skærmtid til at stoppe de apps, du vælger. Intet forlader din telefon.","Intent nutzt Apples Bildschirmzeit, um die gewählten Apps zu stoppen. Nichts verlässt dein iPhone.","Intent utilise Temps d'écran d'Apple pour bloquer les applis choisies. Rien ne quitte votre téléphone.","Intent usa Tiempo de uso de Apple para frenar las apps que elijas. Nada sale de tu móvil.","O Intent usa o Tempo de Uso da Apple para barrar os apps que você escolher. Nada sai do seu celular.","Intent använder Apples Skärmtid för att stoppa apparna du väljer. Inget lämnar din telefon.","Intent bruker Apples Skjermtid til å stoppe appene du velger. Ingenting forlater telefonen din."],
"ios_open_settings": ["Open Settings","Åbn Indstillinger","Einstellungen öffnen","Ouvrir Réglages","Abrir Ajustes","Abrir Ajustes","Öppna Inställningar","Åpne Innstillinger"],
"ios_lang_hint": ["Changed in the iPhone's Settings for Intent","Skiftes i iPhonens Indstillinger for Intent","Wird in den iPhone-Einstellungen für Intent geändert","Se change dans Réglages de l'iPhone pour Intent","Se cambia en Ajustes del iPhone para Intent","Altere nos Ajustes do iPhone para o Intent","Ändras i iPhonens Inställningar för Intent","Endres i iPhonens Innstillinger for Intent"],
"ios_st_access": ["Screen Time access","Adgang til Skærmtid","Zugriff auf Bildschirmzeit","Accès à Temps d'écran","Acceso a Tiempo de uso","Acesso ao Tempo de Uso","Åtkomst till Skärmtid","Tilgang til Skjermtid"],
"ios_demo_social": ["Social media","Sociale medier","Soziale Medien","Réseaux sociaux","Redes sociales","Redes sociais","Sociala medier","Sosiale medier"],
"ios_demo_video": ["Video","Video","Videos","Vidéos","Vídeos","Vídeos","Video","Video"],
"ios_demo_news": ["News","Nyheder","Nachrichten","Actualités","Noticias","Notícias","Nyheter","Nyheter"],
"ios_track_title": ["Count your screen time","Tæl din skærmtid","Zähle deine Bildschirmzeit","Comptez votre temps d'écran","Cuenta tu tiempo de uso","Conte seu tempo de tela","Räkna din skärmtid","Tell skjermtiden din"],
"ios_track_body": ["Choose all categories so Intent can follow your screen time. Your life bar and the evening message are built on it. Nothing leaves your phone.","Vælg alle kategorier, så Intent kan følge din skærmtid. Din livsbjælke og aftenbeskeden bygger på den. Intet forlader din telefon.","Wähle alle Kategorien, damit Intent deine Bildschirmzeit verfolgen kann. Dein Lebensbalken und die Abendbilanz bauen darauf auf. Nichts verlässt dein iPhone.","Choisissez toutes les catégories pour qu'Intent suive votre temps d'écran. Votre barre de vie et le bilan du soir en dépendent. Rien ne quitte votre téléphone.","Elige todas las categorías para que Intent siga tu tiempo de uso. Tu barra de vida y el resumen nocturno se basan en ello. Nada sale de tu móvil.","Escolha todas as categorias para o Intent acompanhar seu tempo de tela. Sua barra da vida e o resumo da noite dependem disso. Nada sai do seu celular.","Välj alla kategorier så att Intent kan följa din skärmtid. Din livsstapel och kvällsmeddelandet bygger på den. Inget lämnar din telefon.","Velg alle kategorier så Intent kan følge skjermtiden din. Livsstolpen og kveldsmeldingen bygger på den. Ingenting forlater telefonen din."],
"ios_track_choose": ["Choose all categories","Vælg alle kategorier","Alle Kategorien wählen","Choisir toutes les catégories","Elegir todas las categorías","Escolher todas as categorias","Välj alla kategorier","Velg alle kategorier"],
"ios_track_setting": ["Screen time counting","Optælling af skærmtid","Bildschirmzeit zählen","Suivi du temps d'écran","Contar el tiempo de uso","Contagem do tempo de tela","Räkning av skärmtid","Telling av skjermtid"],
}

def ios_fmt(s: str) -> str:
    return re.sub(r"%(\d)\$s", r"%\1$@", s)

def esc(s: str) -> str:
    return s.replace('"', '\\"')

def ren(s: str) -> str:
    return s.replace("Intention", "Intent")

root = os.path.join(os.path.dirname(__file__), "..", "Shared")
for i, lang in enumerate(LANGS):
    d = os.path.join(root, LPROJ[lang] + ".lproj")
    os.makedirs(d, exist_ok=True)
    out = ["/* Generated by ios/tools/gen_strings.py – edit the table, not this file. */"]
    for k, v in {**T, **IOS}.items():
        out.append(f'"{k}" = "{esc(ios_fmt(ren(v[i])))}";')
    for k, v in P.items():
        one, other = v[i]
        out.append(f'"{k}_one" = "{esc(one)}";')
        out.append(f'"{k}_other" = "{esc(other)}";')
    for k, v in A.items():
        out.append(f'"{k}" = "{esc(ren("|".join(v[i])))}";')
    with open(os.path.join(d, "Localizable.strings"), "w") as f:
        f.write("\n".join(out) + "\n")
print("ok")
