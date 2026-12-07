# Технический аудит MetaCalculator

Дата: 2026-12-07  
Рабочая ветка: development  
Основная ветка: main (не изменялась)

## Реализовано в development

- Базовый калькулятор с локальными вычислениями.
- Рекурсивный парсер: приоритет операций, скобки, унарные знаки, степени, константы pi/e, научные функции.
- Контекстный процент для простых сложений/вычитаний.
- Unit-тесты для парсера, степеней, процентов, функций, скобок и форматирования.
- История последних 50 расчётов с раскрытием списка и очисткой.
- Инженерный режим; тригонометрия работает в радианах.
- Светлая, тёмная и системная темы с сохранением выбора.
- Встроенный updater GitHub Releases: разделение каналов, package ID/versionCode, schema version, release URL, HTTPS redirect allowlist, лимиты размера, SHA-256, временный файл и системный Android Installer.
- Android Manifest: закрытый FileProvider, запрет cleartext, Auto Backup отключён, минимальные необходимые permissions.
- Gradle Wrapper 8.2.1 с официальной SHA-256 дистрибутива.
- Dependabot и CodeQL для Kotlin и GitHub Actions.
- Actions закреплены по commit SHA; build jobs read-only, право contents:write выделено publish jobs.

## Подтверждённые проверки

### Debug CI run #42
Commit: `ae36f7ffb2ea02a28d1a47487cadbbf75266ed2c`

- Gradle Wrapper validation — success; wrapper JAR checksum совпала с официальным Gradle release checksum.
- Unit tests — success.
- Android Lint — success.
- Debug APK build — success.
- SHA-256 generation — success.
- Actions artifact upload — success.
- Artifact: `debug-release-files`, ID `16059566948`.
- Debug manifest generation — skipped, потому что постоянный Debug keystore не настроен.
- Publish job — skipped по той же причине.

Run: https://github.com/Andarer/meta-calculator/actions/runs/47819837799

### CodeQL run #3
Commit: `ae36f7ffb2ea02a28d1a47487cadbbf75266ed2c`

- GitHub Actions analysis — success.
- Kotlin build for CodeQL — success.
- CodeQL analysis — success.

Run: https://github.com/Andarer/meta-calculator/actions/runs/47819837910

CodeQL workflow success означает, что анализ выполнился; сами findings необходимо просматривать в GitHub Security → Code scanning.

## Открытые риски и действия владельца

### Подписи и публикация
- Debug keystore не настроен в GitHub Actions Secrets; поэтому APK доступен как Actions artifact, но не публикуется как Debug update prerelease.
- Release keystore и секреты Release нужно добавить до первого стабильного выпуска.
- Смена/потеря ключа подписи блокирует обычное обновление поверх установленного приложения.
- SHA-256 не является независимой подписью издателя; Android проверяет сертификат APK при установке.
- Старые Debug Releases без update.json существуют; updater их пропускает.

### GitHub
- Branch protection отсутствует для main и development; обе ветки пока не защищены.
- Ветка development опережает main на 54 коммита; main не изменялась.
- 2FA, recovery codes, GitHub Secrets и сторонние GitHub App permissions нельзя подтвердить по публичному дереву.
- Лицензия проекта не выбрана. Это юридическое решение оставлено владельцу.

### Android и продукт
- Android 5.0/API 21 runtime install пока не проверен на эмуляторе или устройстве.
- Release workflow ещё не проверен реальным тегом и постоянным Release keystore.
- Updater запускается вручную; фоновой периодической проверки пока нет.
- REQUEST_INSTALL_PACKAGES требует учёта политики распространения Google Play; при прямой установке APK Android показывает системное подтверждение.
- Нет переносимого backup/restore, закрепления/архива/поиска/экспорта истории, конвертеров, валютного кэша, уравнений, OCR, импорта документов и 12 календарных тем.
- Научный режим пока без DEG/RAD переключателя.
- Double не обеспечивает точность финансового Decimal engine.

## Перед слиянием в main

1. Настроить постоянные Debug/Release keystore и проверить обновление каждого канала.
2. Включить branch protection на main и development.
3. Проверить Android 5.0/API 21 и актуальную версию Android.
4. Проверить CodeQL findings и GitHub Security alerts.
5. Проверить Release workflow реальным тегом.
6. Подготовить Pull Request; main не менять напрямую.
