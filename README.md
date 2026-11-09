# ChessStep — offline Stockfish 19 Android chess

An Android chess app designed for *manual-trigger engine play*. Android 10+ (ARM64).

## Key behavior

1. Choose engine side (Black by default) and keep **"Ход движка только по кнопке"** on.
2. Play `e2e4` as White. Nothing happens automatically.
3. On Black's turn, either tap **Ход Stockfish** to request the engine's move, **or** manually move one of Black's pieces. Both are legal, equal ways to advance the game.
4. Continue as White. On the engine's next turn, it again waits. If you later press **Ход Stockfish**, the engine searches the *full current move history*, including every manual substitution and repetition information. It will never try to replay or correct the move you made for it.

**No engine moves are computed in the background in manual mode.** Each engine request launches a separate process, searches for a configured `movetime`, applies exactly one legal move, and terminates. If you tap Back or start a new game, the search is cancelled.

You can optionally disable the manual checkbox to switch to auto-reply mode (then user moves for the engine side are disabled). Flipping the board never changes whose turn it is.

## Features

- Full chess rules using `chesslib` 1.3.7: legal moves, castling, en passant, promotion chooser, check/checkmate, stalemate, draw.
- Official Stockfish 19 ARM64 binary with embedded NNUE, *entirely offline during play*.
- Configurable Skill Level 0–20 or UCI_Elo 1320–3190, 0.1–10 s thinking time, 1–4 threads, 16–256 MB hash memory.
- Flip board anytime, take back one move, start a new game.
- Automatic game persistence and move history on app restart.
- No advertising, accounts, network permission, servers, or analytics.

## How to get an APK (Windows)

**Option A — Android Studio (recommended):**

1. Install [Android Studio](https://developer.android.com/studio) with Android SDK Platform 35 and JDK 17, and [Python 3](https://www.python.org/downloads/) (make sure the `py` launcher works).
2. Open this folder as a Gradle project. If the IDE asks for a Gradle distribution, choose **Gradle 8.9**. There is a `gradle-wrapper.properties` with the proper distribution URL; the wrapper jar is not included, so if Android Studio expects it you can instead use Option B or generate it with `gradle wrapper`.
3. Choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**. The `prepareStockfish` task downloads the official binary the first time.
4. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.

**Option B — one Windows script:** Install Android Studio (for the SDK) and Python 3. Double-click `BUILD_WINDOWS.bat`. Gradle 8.9 and Stockfish 19 download automatically. The resulting APK is at `app/build/outputs/apk/debug/app-debug.apk`. If Gradle cannot find the SDK, create `local.properties` in this folder with `sdk.dir=C:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk` (double backslashes) or set `ANDROID_HOME`.

**Option C — GitHub Actions, without local Android Studio:** Push this project to a GitHub repository, open the `Actions` tab, run `Build ChessStep APK`, then download the `ChessStep-Android-APK` build artifact. The workflow installs the SDK, fetches Stockfish, builds the APK and uploads it.

## Architecture

- `app/src/main/java/.../MainActivity.java` — interface + game state + manual/auto engine modes.
- `ChessBoardView.java` — canvas chessboard, taps, highlights, flip.
- `StockfishEngine.java` — UCI process adapter; engine is *never* run without a user button in manual mode.
- `tools/prepare_stockfish.py` — downloads the official pinned Stockfish 19 release and validates that the binary is ARM64 ELF.
- `app/src/main/jniLibs/arm64-v8a/libstockfish.so` — downloaded at build time, not in this source archive. It is an **executable** renamed to follow Android's native-library packaging rules, not a JNI shared object; do NOT call System.loadLibrary for it.

## Dependencies and licensing

- [Stockfish 19](https://github.com/official-stockfish/Stockfish/releases/tag/sf_19): GPL v3; [complete source](https://github.com/official-stockfish/Stockfish/tree/sf_19), [license](https://github.com/official-stockfish/Stockfish/blob/sf_19/Copying.txt). If you redistribute an APK that includes Stockfish, GPLv3 source-and-notice obligations apply. Preserve Stockfish copyright and license information and provide corresponding source as required.
- [Chesslib 1.3.7](https://github.com/bhlangonijr/chesslib) : Apache-2.0.
- The ChessStep application code in this archive is offered under GPL-3.0-or-later to be compatible with the bundled Stockfish engine.

## Build limitations

- The ZIP contains the *full project sources*, not a prebuilt APK; an Android SDK, an internet connection at build time, and the official engine download are required. During **play**, the APK needs no internet.
- ARM64 only in this version (works on most modern Android phones).
- A release APK for app-store publishing should be signed with a private keystore. The debug APK is installable for personal testing.

## How to verify the distinctive behavior

- Manual mode, Stockfish = Black: e2e4 → e7e5 **by hand** → g1f3 → press "Ход Stockfish". Black moves only at this last step.
- Flip the board and repeat; orientation must not change legality or who is to move.
- Set Stockfish = White, manual mode, then press "Ход Stockfish" in the initial position. It plays a single White move, then waits for Black.
- With auto mode enabled, Stockfish replies after each human move without pressing the button.
- During a long search, pressing Back cancels its result; a stale bestmove must never be applied to the current board.
