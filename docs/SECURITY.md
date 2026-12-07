# Модель безопасности и технический аудит

## Реализованные меры

- Минимальная целевая версия Android — API 21; совместимость должна подтверждаться runtime-тестом.
- Наружу экспортируется только launcher Activity.
- FileProvider имеет динамический authority на основе application ID, закрыт через `exported=false` и выдаёт временный URI-доступ.
- Cleartext traffic запрещён; сетевые запросы используют HTTPS.
- Android Auto Backup отключён до появления контролируемого backup/restore.
- История хранится в приватном хранилище приложения (SharedPreferences).
- Updater разделяет каналы по package ID, проверяет channel, package name, versionCode, schema и соответствие APK URL выбранному GitHub Release tag.
- Updater ограничивает размеры JSON и APK, скачивает APK во временный файл и сверяет SHA-256.
- Redirects обрабатываются вручную: каждый переход проверяется на HTTPS и точное вхождение host в allowlist до следующего соединения. Автоматическое следование redirect отключено.
- APK передаётся системному Android Package Installer. Android проверяет подпись и требует подтверждение пользователя.
- Версия приложения считывается через AndroidX PackageInfoCompat для совместимости с разными API.
- GitHub Actions actions закреплены по commit SHA.
- Build jobs имеют `contents:read`; `contents:write` доступен только publish job.
- Checkout в Debug и Release build jobs использует `persist-credentials: false`.
- Gradle Wrapper фиксирует версию Gradle и SHA-256 дистрибутива.
- Dependabot и CodeQL настроены для Gradle/Kotlin и GitHub Actions.
- Launcher icon подключена через Android vector resources; legacy fallback поддерживает API 21+, adaptive icon — API 26+.

## Открытые риски и ограничения

- SHA-256 из того же GitHub Release не является независимой подписью издателя. Основная гарантия происхождения APK — сохранность signing key и проверка сертификата Android.
- Постоянные Debug и Release keystore пока не настроены в GitHub Actions Secrets. Поэтому Debug сборка доступна как Actions artifact, но не публикуется как update prerelease; стабильный Release также пока не готов к публикации.
- Branch protection / rulesets для `main` и `development` не подтверждены как включённые.
- 2FA, recovery codes, GitHub Secrets и разрешения сторонних GitHub Apps нельзя подтвердить по публичному дереву.
- Реальная установка и обновление на Android 5.0/API 21 и актуальном Android требуют ручного тестирования.
- Разрешение REQUEST_INSTALL_PACKAGES требует отдельной оценки политики Google Play. Для прямого распространения APK пользователь подтверждает установку системным установщиком.
- Базовые операции используют BigDecimal; деление ограничено DECIMAL128 (34 значащие цифры). Научные функции и степени используют Double.
- Оба математических парсера ограничивают длину выражения и глубину вложенности. DecimalEngine ограничивает точность и масштаб промежуточных результатов.
- Конвертер 13 групп физических единиц работает локально; внешние данные и разрешения для него не требуются.
- Ввод конвертера ограничен обычной десятичной записью, точностью/масштабом и длиной результата; экспоненциальная запись запрещена для предотвращения чрезмерного выделения памяти.
- Пока отсутствуют валютный конвертер, OCR и импорт документов, решение уравнений и календарные темы. Резервная копия истории поддерживает JSON-экспорт и импорт.

## Действия владельца

1. Создать отдельные постоянные Debug и Release keystore и добавить их в GitHub Actions Secrets.
2. Сохранить резервную копию Release keystore офлайн.
3. Включить 2FA GitHub и сохранить recovery codes отдельно.
4. Защитить `main` и `development`: запрет force-push/удаления, обязательные CI checks, PR для main.
5. Проверить Security/Dependabot alerts и разрешения подключённых GitHub Apps.
6. Перед первым стабильным выпуском проверить подпись APK и обновление поверх предыдущей версии.
7. Просмотреть CodeQL findings в GitHub Security → Code scanning: успешное выполнение workflow само по себе не доказывает отсутствие findings.
