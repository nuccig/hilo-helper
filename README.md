# HiLo Helper

**Higher or Lower in MADFUT 27, answered at a glance.** HiLo Helper reads the round from your mirrored phone, checks the
three clues against more than 21,000 cards and shows a color: green for higher, blue for lower, yellow for skip.

[![HiLo Helper showing Higher beside a phone with a made-up round](site/previa.png)](https://nuccig.github.io/hilo-helper/)

### [Download for Windows](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper-Setup.exe)

[![Buy me a coffee](https://img.shields.io/badge/Buy%20me%20a%20coffee-FFDD00?style=for-the-badge&logo=buymeacoffee&logoColor=black)](https://buymeacoffee.com/nuccig)

Free, no ads, no account. Windows 10 or 11, 64-bit, about 90 MB.
[Illustrated instructions](https://nuccig.github.io/hilo-helper/) in English, Português, Español, Deutsch and Русский.

### [Download for macOS](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper-macOS.zip)

![experimental](https://img.shields.io/badge/experimental-FFC23C?style=for-the-badge)

Apple Silicon (M1 or later), macOS 15 or later, about 110 MB. Nobody on the project has a Mac, so the app was not tried
on a real one. Reports are what gets it fixed.

### [Download for Android](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper.apk)

![experimental](https://img.shields.io/badge/experimental-FFC23C?style=for-the-badge)

Android 11 or later, 64-bit ARM processor, about 75 MB. The app runs on the same phone as the game, with no PC. It was
only tried on an emulator, never on a real phone. Reports are what gets it fixed.

## What it does

- Says Higher or Lower only when every possible card is on that side.
- When the cards are split, tells you to skip and gives you the best guess with its percentage.
- Counts your skips and tells you when to use one.
- Sums up each run when it ends and keeps your stats: points, streaks and averages.
- Waits for all the clues before answering, usually about a second, so the answer doesn't change on you.
- Works in English, Portuguese, Spanish, German and Russian.
- Downloads new cards by itself and updates in one click.
- Only looks at the picture of your phone on the PC. You make every tap: it doesn't touch the game or your phone.

## Install

1. [Download the installer](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper-Setup.exe) and open it.
2. Windows will probably show a blue warning, because the app isn't signed with a paid certificate. Click **More info**,
   then **Run anyway**. Only do this if you downloaded it from this page or from the site.
3. Follow the short guide that opens. There's also a demo with made-up rounds, so you can try it without a phone.

No "Run anyway" button? Your PC has Smart App Control turned on, which blocks every unsigned app. We don't recommend
turning it off just for HiLo Helper.

### On a Mac (experimental)

1. [Download HiLo-Helper-macOS.zip](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper-macOS.zip).
   If it is still zipped, double-click it. Drag HiLo Helper to the Applications folder and open it.
2. macOS will probably say it couldn't check the app. Close the warning without moving the app to the Trash. Open System
   Settings, Privacy & Security, scroll down to Security and click **Open Anyway**. The button stays there for about an
   hour after you try to open the app, and macOS asks for your Mac password. Only do this if you downloaded the file from
   this page or from the site.
3. In step 2 of the app's guide, click **Open settings** and turn on HiLo Helper for screen recording. Then quit the app
   and open it again.

The app doesn't update itself on a Mac: click **New version**, download the new file and replace the one in Applications.
To uninstall, drag it to the Trash. The cards and records stay in `~/Library/Application Support/HiLo Helper`.
[Full Mac instructions](https://nuccig.github.io/hilo-helper/#mac).

### On an Android phone (experimental)

1. On the phone, [download HiLo-Helper.apk](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper.apk)
   and open it.
2. Android says your browser can't install unknown apps. Tap **Settings**, turn on **Allow from this source** and go back.
   Play Protect may show a warning or ask to scan the app, because it doesn't come from the Play Store. Only continue if
   you downloaded the file from this page or from the site.
3. Allow what the app asks: display over other apps, notifications and screen capture, which Android asks for every time.
4. Tap **Start reading** and open Higher or Lower. The panel floats over the game.

To update, tap **Update to version…** in the app's menu and confirm. The first time, Android asks you to let HiLo Helper
install apps. Your numbers and settings stay. Uninstalling deletes the cards and your numbers.
[Full Android instructions](https://nuccig.github.io/hilo-helper/#android).

## Connect your phone

| | How |
|---|---|
| **iPhone** | Open [AirMirror Pro](https://apps.microsoft.com/detail/9PNB5DCZS125) on the PC. On the iPhone, on the same Wi-Fi, open Control Center, tap Screen Mirroring and choose the PC. |
| **Android** (experimental) | Turn on USB debugging, connect the cable and open [scrcpy](https://github.com/Genymobile/scrcpy/blob/master/doc/windows.md). Not tested with the game yet. |
| **Mac** (experimental) | iPhone: open iPhone Mirroring, which comes with macOS, and keep the iPhone locked and near the Mac. It needs iOS 18 or later and isn't available in the European Union. Android: turn on USB debugging, connect the cable and run [scrcpy](https://github.com/Genymobile/scrcpy/blob/master/doc/macos.md). |

Keep the phone window open. Other windows can cover it, but don't minimize it.

## Good to know

- **Unofficial.** Not affiliated with or endorsed by MADFUT, EA or any club or league.
- **Your call.** Outside help may go against the game's rules, so the decision to use it is yours.
- **Private.** The reading happens on your PC, or on the phone with the Android app, and no picture of your phone is
  saved. The app only goes online to look for new cards and new versions on GitHub.
- **Not magic.** A new card may be missing from the data, and a 90% guess still misses one time in ten.

## Help and support

- What changed in each version: [CHANGELOG.md](CHANGELOG.md).
- Something went wrong? [Send your bug](https://github.com/nuccig/hilo-helper/issues/new/choose), or use Menu → Send your
  bug in the app, which fills in your version and system.
  On a Mac the menu item is called "Tell me what broke".
- Did it help you? A coffee pays for the time spent keeping the cards up to date.

[![Buy me a coffee](https://img.shields.io/badge/Buy%20me%20a%20coffee-FFDD00?style=for-the-badge&logo=buymeacoffee&logoColor=black)](https://buymeacoffee.com/nuccig)

## How it decides

- The next card never ties, is never a goalkeeper and is never from a women's league.
- Among the cards that match the three clues, it adds up how many are above and below the current stat. Cards the game
  draws more often weigh more (`pesos` in `config.json`).
- All of them on one side: Higher or Lower. Split, or a clue had to be ignored: Skip, with the heavier side as the guess.
- With few matching cards the percentage is pulled toward the overall rate, and it never goes above 99%, because a new
  card may be missing from the data.

Card data and images come from the fan site [madfutdata.com](https://madfutdata.com) and the public addresses it uses.
The rules come from the community helper at madfuthigherlower.netlify.app. The weights were fitted on real rounds.

## Development

Needs Windows and Python 3.14.

```bat
instalar.bat                 creates .venv, installs the libraries, downloads the cards (about 50 MB)
iniciar.bat                  runs the app
iniciar.bat --imagem x.png   reads a saved screenshot and prints the result
iniciar.bat --listar-janelas lists window titles
iniciar.bat --gravar         development only: also saves screens and readings to debug/
atualizar_dados.bat          downloads new promos (--tudo: everything)
.venv\Scripts\python -m hol.testes
```

| Path | What it is |
|---|---|
| `projeto.json` | repository, site, Buy Me a Coffee and bug form links |
| `hol/idiomas/`, `site/idiomas/` | every text of the app and of the site, one file per language |
| `hol/referencias/` | crests the card data gets wrong, cropped from the game. They ship with the app |
| `hol/` | the app: `visao` reads the screen, `motor` does the math, `painel` draws the window, `rede` updates |
| `empacotar/` | PyInstaller and Inno Setup files, and the macOS and Android signing scripts |
| `android/` | the Android port, experimental |
| `testes/dicas/` | clue circles cropped from real rounds, used by `hol.testes` (never full screenshots) |
| `site/` | the landing page, plain HTML, CSS and JS |

The installed app keeps cards, settings, your run history (`registros\runs.csv`) and a text log in `%LOCALAPPDATA%\HiLo Helper`. It saves no screenshots.

To preview the site: `copy projeto.json site\` and `python -m http.server -d site`.

### Android (experimental)

`android/` is an app for Android 11 or newer that reads the game on the phone itself and shows the answer in a floating
panel on top of it. The release has a signed APK for 64-bit ARM phones. Today it:

- asks to display over other apps and for notifications, and downloads the cards on the first run;
- reads the screen after you accept Android's capture prompt, which comes every time, and stops from the panel or the
  notification;
- has a demo with three made-up rounds (Higher, Lower and Skip), read through the real capture, so you can try it without
  the game;
- speaks the same five languages as the PC app.

It never taps the game and never saves your screen. End of run, stats, the setup guide and what's new work there too,
and it gets new cards when you open it or tap "Update cards". It updates itself from the menu ("Check for app updates",
then "Update to version…"): it downloads the APK of the latest release, checks its sha256 and opens Android's installer.

The PC app is the reference for the reading and the math: `android/preparar.py`
runs it and writes the models, the card package and the expected results to `android/gerado/` (not in git), and the tests
on an emulator compare. A change in `hol/` that is not ported turns the Android job red. It never blocks the Windows release.

You need JDK 17 (`JAVA_HOME`), the Android SDK with platform 35 (`ANDROID_HOME`), a running API 35 emulator and the cards
in `dados/`. From the repository root, in Git Bash:

```bash
.venv/Scripts/python -m android.preparar                               # prepare: rewrites android/gerado
cd android && ./gradlew assembleDebug --console=plain                  # build
cd android && ./gradlew connectedDebugAndroidTest --console=plain      # test on the emulator
```

To try the app on the emulator, run `cd android && ./gradlew installDebug`, open HiLo Helper, allow what it asks and tap
**Demo**. The tests that tap Android's own capture prompt are skipped unless you add
`-Pandroid.testInstrumentationRunnerArguments.pedidoReal=true`. Run the emulator tests on a Pixel 7 profile
(1080 x 2400), the size the screens were drawn for.

### Links (`projeto.json`)

- `BMC_URL`: the Buy Me a Coffee page, also linked in this README and in
  `.github/FUNDING.yml` (the Sponsor button). `hol.testes` fails if they differ. Releases and the site refuse to publish while it
  says `CHANGE_ME`.
- `BUG_FORM_URL`: optional anonymous form. `{version}`, `{os}` and `{language}` are replaced in the link, so a Google
  Forms prefilled link works. While it is empty, the button is hidden.
- `CONTACT_KEY`: optional [Web3Forms](https://web3forms.com) access key. The site's "Write to me" form sends the message
  to the email that key belongs to. The key is meant to be public. While it is empty, the form is hidden.

### New cards

Actions → **Cards** → Run workflow. Installed apps notice the new package the next time they open.
It takes about a minute. The source site sometimes ignores GitHub's servers: if the run fails, run it again.

### New version

1. Change `VERSAO` in `hol/__init__.py`, add the version to `CHANGELOG.md` and to the site (`novidades` in `site/`), and merge it.
2. `git tag v1.0.1 && git push <remote> v1.0.1` (the tag must match `VERSAO`).
3. The Build workflow tests, builds the installer, the macOS app and the Android APK and creates a **draft** release with
   `HiLo-Helper-Setup.exe`, `HiLo-Helper-macOS.zip` and `HiLo-Helper.apk`. Review it and click Publish. If the macOS or
   the Android build failed, the draft goes without that file and its notes say it is missing. The APK also stays out
   when the two [Android signing](#android-signing) Secrets don't exist.

The Cards workflow must run once before the first release. The download link always points to the latest published release.

A change for one system only starts with that system's name, in `CHANGELOG.md` and in the `novidades`. A line with no
name is for every system.

When the draft has the APK or the macOS file, its notes start with a paragraph for that system. Keep those paragraphs when
you rewrite the notes.

### macOS signing

macOS ties the screen recording permission to the app's signature. The project has no Apple developer account, so the app
is signed with its own self-signed certificate: the identity stays the same from one version to the next, and so does the
permission. It does not notarize the app.

Create the certificate once, in Git Bash on Windows, in a folder outside the repository:

```bash
mkdir ~/hilo-macos-cert && cd ~/hilo-macos-cert
MSYS_NO_PATHCONV=1 openssl req -x509 -newkey rsa:2048 -nodes -days 7300 -subj "/CN=HiLo Helper" -addext "basicConstraints=critical,CA:false" -addext "keyUsage=critical,digitalSignature" -addext "extendedKeyUsage=critical,codeSigning" -keyout key.pem -out cert.pem
openssl pkcs12 -export -inkey key.pem -in cert.pem -name "HiLo Helper" -keypbe PBE-SHA1-3DES -certpbe PBE-SHA1-3DES -macalg sha1 -out hilo-macos.p12
```

The second command asks for a password. The old algorithms are on purpose: macOS cannot import the default `.p12` of
OpenSSL 3. Then store both Secrets (the second command asks for the same password):

```bash
base64 -w0 hilo-macos.p12 | gh secret set MACOS_CERT_P12 -R nuccig/hilo-helper
gh secret set MACOS_CERT_PASSWORD -R nuccig/hilo-helper
rm key.pem cert.pem
```

**Keep a copy of `hilo-macos.p12` and its password.** GitHub never gives a Secret back, and a new certificate makes every
Mac user grant the permission again.

Without the two Secrets, as in a fork, the build still works but the app gets an ad-hoc signature, and the permission is
lost on the next version.

### Android signing

Android only installs a new version over the old one when both are signed with the same key. The key is yours and must
never change after the first release.

Create it once, in Git Bash, in a folder outside the repository. `keytool` comes with JDK 17:

```bash
mkdir ~/hilo-android-cert && cd ~/hilo-android-cert
keytool -genkeypair -storetype PKCS12 -keystore hilo-android.p12 -alias hilo -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=HiLo Helper"
```

It asks for a password. Then store both Secrets (the second command asks for the same password):

```bash
base64 -w0 hilo-android.p12 | gh secret set ANDROID_CERT_P12 -R nuccig/hilo-helper
gh secret set ANDROID_CERT_PASSWORD -R nuccig/hilo-helper
```

**Keep `hilo-android.p12` and its password in two places.** GitHub never gives a Secret back. Without the file and the
password, nobody can update without uninstalling the app and losing their numbers.

Without the two Secrets, as in a fork, the build still passes, with a debug signature, and the APK does not go into the
release.

## License

[MIT](LICENSE) for the code. The fonts in `site/fontes` use the SIL Open Font License. Card data, names and images belong
to their owners.
