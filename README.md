# Mining puzzle

A pixel art mining puzzle game. It runs in a browser and as an Android app.

**Android:** [download the app](https://github.com/LordNiranth/mining-puzzle-game/releases/latest/download/mining-puzzle.apk)

- `game/` is the whole game: one page and its pictures. Open `game/index.html` in a browser to play.
- `android/` is the app: a full screen window that plays the game from files on the phone.
- `tests/` checks the game's rules (`node tests/check-rules.js`) and the app's updates (`tests/updater.sh`).

## Updating

- **The game:** change `game/`, run `python3 android/stamp.py`, and push to `main`. Phones with the app
  download the new version when they open it and show it the next time it starts. Progress stays.
- **The app itself:** raise `versionCode` in `android/AndroidManifest.xml`, run `stamp.py` and
  `android/build.sh`, and put `mining-puzzle.apk` on a new release first, then push. The app offers the download.

The key that signs the app is kept outside this repository.

The font is [Jersey 15](https://github.com/scfried/soft-type-jersey), under the SIL Open Font License.
