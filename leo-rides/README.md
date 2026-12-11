# Sottu Rides

A 2D cycling game for Android. Sottu, an 8-year-old boy, learns to ride with Dad: first Dad holds the bike, then lets go now and then, then lets go for good. After that the world opens into an **endless ride** through six biomes. The biomes are Maple Street, Rainbow Park, Pine Forest, Snowy Peaks, Seaside Boardwalk and Night City.

## Get the APK
Every push that touches `leo-rides/` builds the APK with GitHub Actions. Download `LeoRides.apk` from the **leo-rides-latest** release on the Releases page, or from the artifact of the latest *Build Sottu Rides APK* run. Allow "install unknown apps" on your phone, then open the file.

## How it is built
- The game is a single offline HTML5 canvas page, `app/src/main/assets/index.html`. All music and sound effects are synthesized live with WebAudio, so there are no audio files.
- `MainActivity.kt` hosts it full screen in a WebView. It adds vibration, back-button handling, pause on app switch and notch-safe insets.
- Build locally with `gradle :app:assembleRelease` (Gradle 8.10+, JDK 17, Android SDK 35).

## Credits
Fonts: Fredoka and Nunito, both under the SIL Open Font License (see `app/src/main/assets/fonts/OFL-*.txt`).
