# Dream Shards · AppLovin MAX (Android)

Set both Gradle properties locally in `~/.gradle/gradle.properties` or pass them
through CI as `ORG_GRADLE_PROJECT_DREAM_MAX_SDK_KEY` and
`ORG_GRADLE_PROJECT_DREAM_MAX_INTERSTITIAL_ID`. Rebuild after changes.

- `DREAM_MAX_SDK_KEY` — AppLovin SDK key.
- `DREAM_MAX_INTERSTITIAL_ID` — MAX Android interstitial unit for com.hmkteam.dreamshards.

If either value is missing, debug shows a local fullscreen preview and release skips ads.
With both values set, both builds use MAX. Register the QA device in MAX test mode
before testing with credentials. Verify consent requirements before enabling live ads.

Change `INTERSTITIAL_INTERVAL_SECONDS` in `game/js/interstitial.js` and run
`npm run cap:sync` before rebuilding. The 30-second pilot interval counts visible
gameplay across levels. Airborne movement, umbrella boosts, active parrots and
chases defer the break. Unavailable ads skip the interval.

Both AppLovin fullscreen activities inherit the underlying game's orientation
(`behind`). Keep the game activity's own orientation when porting. Check each
network's creative settings and test actual video and end cards in both landscape
rotations. Activity orientation does not filter video aspect ratios.

Run `node --test tests/interstitial.test.cjs`. For manual QA, start the first
level, wait on the starting platform, dismiss the preview, jump and check the
next break after another 30 seconds. Repeat with MAX test ads once configured.
