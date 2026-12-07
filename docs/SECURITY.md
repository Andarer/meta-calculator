# Модель безопасности и технический аудит

## Реализованные меры

- minSdk 21.
- Только launcher Activity экспортируется наружу; FileProvider закрыт и выдаёт временный URI-доступ.
- Cleartext traffic запрещён; сетевые запросы идут по HTTPS.
- Android Auto Backup отключён до появления контролируемого экспорта/импорта.
- История хранится в приватных SharedPreferences.
- Updater проверяет GitHub Releases URL, размер APK, SHA-256 и передаёт APK системному установщику.
- Android Package Installer остаётся ответственным за проверку сертификата APK и подтверждение установки.
- Keystore и пароли исключены из Git.
- GitHub Actions actions закреплены по commit SHA; Dependabot отслеживает Gradle и GitHub Actions.
- Build jobs имеют contents:read; право contents:write выделено только publish jobs.

## Открытые риски

- SHA-256 из того же GitHub Release не защищает от полной компрометации GitHub-аккаунта или workflow. Основная гарантия происхождения APK — сохранность ключа подписи и проверка сертификата Android.
- Фактическая установка должна быть проверена на Android 5.0/API 21 и актуальном Android.
- Ветка development не защищена, repository rulesets отсутствуют. Настрой branch protection вручную.
- GitHub Actions Secrets, 2FA, recovery codes и права сторонних GitHub Apps нельзя проверить по публичному дереву.
- Debug и Release требуют отдельных постоянных ключей. Пока Debug keystore не настроен, CI не публикует Debug update release.
- Release keystore обязателен для первого стабильного выпуска.
- Переносимый backup/restore и автоматическая миграция данных при смене подписи ещё не реализованы.
- OCR, импорт документов, полная история, настройки и дополнительные калькуляторные режимы ещё не реализованы.

## Рекомендации владельцу

1. Включить 2FA GitHub и сохранить recovery codes офлайн.
2. Защитить main и development: обязательные CI checks, PR review, запрет force-push и удаления.
3. Хранить Release keystore и независимую резервную копию офлайн.
4. Проверять Security/Dependabot alerts и права подключённых приложений.
5. Не добавлять секреты, ключи и пароли в коммиты, issues или логи.
