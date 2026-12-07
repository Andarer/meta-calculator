# Установка и сборка

## Требования

- Android Studio с Android SDK 34 для локальной разработки.
- JDK 17.
- Gradle Wrapper в репозитории фиксирует Gradle 8.2.1 и проверяет SHA-256 дистрибутива.

## Сборка

Linux/macOS/Termux с подходящим JDK и Android SDK:

```sh
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:assembleDebug
```

Windows:

```bat
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:lintDebug
gradlew.bat :app:assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

Release-сборка требует постоянного Release keystore. Не создавай новый ключ для каждого выпуска и никогда не добавляй его в Git.
