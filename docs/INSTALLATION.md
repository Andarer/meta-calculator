# Установка и сборка

Руководство по ключам подписи: [SIGNING.md](SIGNING.md).

## Каналы
- Release APK: package ID `com.meta.calculator`.
- Debug APK: package ID `com.meta.calculator.debug`.

Обе редакции могут находиться на устройстве одновременно. Debug-сборка предназначена для тестирования.

## Установка APK
1. Откройте https://github.com/Andarer/meta-calculator/releases.
2. Выберите нужный канал и загрузите APK из Assets.
3. Откройте файл и подтвердите установку системным установщиком Android.

На некоторых версиях Android потребуется разрешить установку из выбранного источника.

## Сборка
Проект использует Gradle, Android Gradle Plugin, Kotlin и JDK 17. CI использует Gradle 8.2.1. В репозитории пока нет Gradle Wrapper, поэтому локальная сборка требует установленного Gradle совместимой версии.

## Подписи
Для стабильных обновлений Debug и Release нужны постоянные разные keystore-файлы. Они не должны попадать в Git. Для GitHub Actions предусмотрены secrets:
- `META_DEBUG_KEYSTORE_BASE64`, `META_DEBUG_KEYSTORE_PASSWORD`, `META_DEBUG_KEY_ALIAS`, `META_DEBUG_KEY_PASSWORD`
- `META_RELEASE_KEYSTORE_BASE64`, `META_RELEASE_KEYSTORE_PASSWORD`, `META_RELEASE_KEY_ALIAS`, `META_RELEASE_KEY_PASSWORD`

Release workflow отказывается публиковать неподписанный APK. До настройки секретов стабильная установка и обновление Release не готовы.
