"""Checks the App Store Connect API key and that the app exists. Run on CI before uploading."""
import json, os, sys, time, urllib.request
import jwt  # pyjwt

key_id, issuer = os.environ["ASC_KEY_ID"].strip(), os.environ["ASC_ISSUER_ID"].strip()
token = jwt.encode(
    {"iss": issuer, "iat": int(time.time()), "exp": int(time.time()) + 600, "aud": "appstoreconnect-v1"},
    os.environ["ASC_KEY_P8"], algorithm="ES256", headers={"kid": key_id, "typ": "JWT"},
)
req = urllib.request.Request(
    "https://api.appstoreconnect.apple.com/v1/apps?filter[bundleId]=dk.intention.app",
    headers={"Authorization": f"Bearer {token}"},
)
try:
    apps = json.load(urllib.request.urlopen(req))["data"]
except urllib.error.HTTPError as e:
    sys.exit(f"::error::The API key was refused ({e.code}). Check ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_P8.")
if not apps:
    print("::warning::No app with bundle ID dk.intention.app in App Store Connect yet – the build can't be uploaded "
          "until it's created (Apps → + → New App).")
else:
    a = apps[0]["attributes"]
    print(f"API key OK. App: {a['name']} ({a['bundleId']}), Apple ID {apps[0]['id']}")
