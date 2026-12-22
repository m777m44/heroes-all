# HEROESGPT source build notes

This source tree targets Android SDK 34 and Gradle 8.7. Set `sdk.dir` in
`local.properties` to an installed Android SDK, then run `gradle assembleRelease`.
The in-app project panel can also package generated web/Android files into a new
workspace project and build an installable debug APK. Its local builder runs in
the Debian sandbox because the Android SDK and current Android Gradle Plugin need
a glibc environment; install Debian and the Android SDK once from Build Tools.

The launcher and bubble mascot use the MAHDI M/laptop artwork. Bubble attachments
include an in-app recent-photo grid; Android requests image access only after the
user opens the photo panel, and supports limited photo access on Android 14.

The source distribution intentionally omits this machine's signing key and
`local.properties`. Configure your own release signing key with
`HEROES_KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`;
`app/build.gradle` reads those environment variables. An APK signed with a new
key cannot update an installation signed by the original key. The separately
provided release APK is already signed and ready to install.

Upstream source snapshots and their notices are listed in
`THIRD_PARTY_NOTICES.md`. Five AntiGem repositories without declared
redistribution terms are linked in the in-app source library instead of copied
into the package.

Large externalized project vaults are not copied into the source ZIP; the app
downloads those archives on demand through `VaultStore` when a user opens them.
