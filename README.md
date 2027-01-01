# WafuChess

A landscape Android chess game where every piece is a chibi waifu, and new ones come from wishes.

**[Download the latest build](https://github.com/Lexianne-lab/WafuChess-Mobile/releases)**

## How it plays

You lead a team of six, one waifu for each chess class: pawn, knight, bishop, rook, queen and king. All the normal rules of chess apply. On top of them:

- Each move earns 1 energy, or 2 if it captures. Energy stops at 10.
- Spend energy on a waifu's skill instead of making a normal move. A skill lets one piece of her class make a move that chess does not allow.
- A skill can never capture a king or leave your own king in check, but it can get you out of checkmate.

Win battles to earn moon gems, and spend 160 on a wish.

| | 5★ | 4★ |
|---|---|---|
| Base chance | 0.6% | 5.1% |
| Chance starts to rise at wish | 74 | 9 |
| Guaranteed by wish | 90 | 10 |
| Featured on the limited banner | 50%, then guaranteed | 50%, then guaranteed |

The limited banner changes every seven days. Duplicates ascend a waifu up to six times, which adds starting energy and makes her skill cheaper. Gems are only earned by playing.

## Code

- `core` is the whole game in plain Kotlin: chess rules and AI (`chess`), wishes, roster, campaign and saves (`gacha`), and every screen and character drawing (`ui`).
- `app` is a thin Android shell that supplies the canvas, touch, storage and threads.

```sh
./gradlew :app:assembleRelease          # APK in app/build/outputs/apk/release
./gradlew -PcoreOnly :core:test         # tests, no Android SDK needed
./gradlew -PcoreOnly :core:test -Pshots=/tmp/shots   # also writes a PNG of every screen
```

To release, raise `versionCode` and `versionName` in `app/build.gradle.kts` and add `docs/releases/<version>.md`. Merging that to `main` publishes the APK.

To add a waifu, add an entry to `Roster.kt`. To add a skill, add it to `Skill.kt`.
