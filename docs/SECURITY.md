# Модель безопасности и технический аудит

## Реализованные меры

- minSdk 21; проверка совместимости API в Android Lint.
- Только launcher Activity экспортируется наружу; FileProvider закрыт и выдаёт временный URI-доступ.
- Cleartext traffic запрещён; сеть работает по HTTPS.
- Android Auto Backup отключён до появления контролируемого backup/restore.
- История хранится в приватных SharedPreferences.
- Updater проверяет канал, package ID, versionCode, схему манифеста и URL GitHub Release.
- Updater ограничивает размер JSON/APK, проверяет конечный host после HTTPS redirect, скачивает во временный файл и сверяет SHA-256.
- APK передаётся системному установщику; Android проверяет сертификат APK и требует подтверждение пользователя.
- GitHub Actions actions закреплены по commit SHA.
- Build jobs имеют contents:read; право contents:write выделено только publish jobs.
- Gradle Wrapper фиксирует версию Gradle и SHA-256 дистрибутива.
- Dependabot проверяет Gradle и GitHub Actions; CodeQL добавлен для Kotlin и Actions.

## Открытые риски

- SHA-256 из того же GitHub Release не является независимой подписью издателя. Основная гарантия происхождения APK — сохранность signing key и проверка сертификата Android.
- GitHub branch protection / rulesets не включены: владелец должен настроить их в Settings.
- GitHub Secrets, 2FA, recovery codes и права сторонних GitHub Apps нельзя проверить по публичному дереву.
- Debug и Release требуют отдельных постоянных ключей. Debug prerelease не публикуется без Debug keystore; Release не выйдет без Release keystore.
- Реальная установка/обновление на Android 5.0/API 21 и актуальном Android ещё требует ручного теста.
- Разрешение REQUEST_INSTALL_PACKAGES ограничено политикой Google Play. Для распространения через Play Store нужно отдельно оценить соответствие policy; для прямой установки APK Android покажет пользователю системное подтверждение.
- Нет переносимого backup/restore, полного архива истории с закреплением/архивом, OCR, импорта документов, валютных/единичных конвертеров и календарных тем.

## Что должен сделать владелец репозитория

1. Включить 2FA GitHub и сохранить recovery codes офлайн.
2. Создать отдельные постоянные Debug и Release keystore, добавить их в GitHub Actions Secrets.
3. Защитить main и development: PR review, обязательные checks, запрет force-push и удаления.
4. Проверить Security/Dependabot alerts и доступ подключённых GitHub Apps.
5. Хранить Release keystore и резервную копию офлайн.
6. Перед первым стабильным выпуском проверить APK подписью, checksum и обновлением поверх предыдущей версии.
