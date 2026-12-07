# Подпись Debug и Release

## Почему два ключа

Android разрешает обновлять приложение только при совпадении package ID и совместимой подписи. Поэтому MetaCalculator Debug и MetaCalculator Release используют разные application ID и разные постоянные ключи.

- Debug package: `com.meta.calculator.debug`
- Release package: `com.meta.calculator`

Не меняйте ключ соответствующего канала после публикации APK. Потеря Release keystore может сделать невозможным обновление установленной версии поверх.

## Создание ключей

Создайте два отдельных keystore-файла на доверенном компьютере. Пример для Debug:

```bash
keytool -genkeypair -v -keystore meta-debug.jks -alias meta-debug -keyalg RSA -keysize 4096 -validity 10000
```

Пример для Release:

```bash
keytool -genkeypair -v -keystore meta-release.jks -alias meta-release -keyalg RSA -keysize 4096 -validity 10000
```

Используйте разные пароли и алиасы. Сохраните резервную копию Release keystore и паролей в безопасном офлайн-хранилище. Никогда не добавляйте keystore, пароли или приватные ключи в Git.

## GitHub Actions Secrets

Откройте репозиторий → Settings → Secrets and variables → Actions → New repository secret.

Для Debug:
- `META_DEBUG_KEYSTORE_BASE64`
- `META_DEBUG_KEYSTORE_PASSWORD`
- `META_DEBUG_KEY_ALIAS`
- `META_DEBUG_KEY_PASSWORD`

Для Release:
- `META_RELEASE_KEYSTORE_BASE64`
- `META_RELEASE_KEYSTORE_PASSWORD`
- `META_RELEASE_KEY_ALIAS`
- `META_RELEASE_KEY_PASSWORD`

Чтобы получить Base64:
- Linux/Termux: `base64 -w 0 meta-debug.jks`
- PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("meta-debug.jks"))`

Для Release используйте отдельный файл `meta-release.jks`.

## Подпись для старых Android

Сборки должны включать APK Signature Scheme v1 для совместимости со старыми версиями Android, а также v2 для более новых устройств. Фактическую установку необходимо проверить на Android 5.0 (API 21).

## Важное предупреждение

Debug-сборка без настроенного `META_DEBUG_KEYSTORE_BASE64` использует временный ключ CI runner. Такой APK не гарантирует возможность обновления следующей CI-сборкой. Настройте постоянный Debug keystore до распространения тестовых APK.

Release workflow не публикует APK, если Release keystore не настроен.
