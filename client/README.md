# Travel Planner — клиент

Приложение на Kotlin Multiplatform и Compose Multiplatform для Android и iOS. Общие экраны, состояние и REST-запросы находятся в `composeApp/src/commonMain`. Яндекс Карта, геолокация и хранение токена реализованы отдельно для платформ.

## Подготовка

Нужны Android Studio с Android SDK, Xcode с iOS Simulator, CocoaPods и JDK 21. Сервер использует свою Java 25, менять его настройки не нужно.

Из корня репозитория запустите backend:

```bash
docker compose up -d
```

В `client/local.properties` укажите путь к Android SDK и ключ MapKit:

```properties
sdk.dir=/path/to/Android/sdk
MAPKIT_API_KEY=your_mapkit_key
```

В `client/iosApp/Local.xcconfig` укажите:

```text
MAPKIT_API_KEY = your_mapkit_key
```

Оба локальных файла исключены из Git. Ключи Groq, Geoapify и Tavily остаются на сервере.

## Android

Откройте папку `client` в Android Studio, дождитесь синхронизации, выберите `androidApp` и эмулятор, нажмите Run.

Сборка из `client`:

```bash
./gradlew :androidApp:assembleDebug
```

Для русского ввода добавьте «Русский» в настройках Gboard и переключайте язык кнопкой 🌐. 

Адрес backend в эмуляторе: `http://10.0.2.2:8080`.

## iOS

```bash
cd client/iosApp
pod install
open iosApp.xcworkspace
```

Выберите схему `iosApp`, симулятор iPhone и нажмите Run. Xcode сам соберёт общий Kotlin-модуль. Для физического iPhone выберите свою команду в Signing & Capabilities.

В Simulator экранная клавиатура показывается сочетанием ⌘K; русский язык выбирается кнопкой 🌐.

Адрес backend в симуляторе: `http://localhost:8080`. Для проверки геопозиции задайте координаты через Features → Location в Simulator; на Android — через Location в дополнительных настройках эмулятора.

Для физического телефона задайте `http://IP_вашего_Mac:8080` в свойстве `defaultServerUrl` в `AndroidServices.kt`. На физическом iPhone укажите `BACKEND_HOST = IP_вашего_Mac:8080` в `client/iosApp/Local.xcconfig`. В симуляторах адрес уже настроен и в интерфейсе не отображается. Телефон и Mac должны быть в одной сети; порт backend в корневом `compose.yaml` должен быть доступен через сетевой интерфейс, а не только через `127.0.0.1`.

## Проверка работы

Зарегистрируйтесь прямо в приложении, затем войдите. Готовый тестовый аккаунт не требуется. Сценарии описаны в `USE_CASES.md`, снимки экранов находятся в `screens/`.

При первом запуске приложение запрашивает доступ к геопозиции. Координаты обновляются на экране карты и в форме пожеланий, пока приложение активно. При отказе можно указать город в тексте и пользоваться картой без своей позиции.

## Тесты

Из папки `client`:

```bash
./gradlew :composeApp:testDebugUnitTest
./gradlew :androidApp:connectedDebugAndroidTest
```

Android UI-тесты могут переустановить приложение: после них потребуется войти заново. Поездки сохраняются на сервере.

Для второго запуска нужны работающий backend, действующие серверные ключи и Android-эмулятор с интернетом. Перед тестом выйдите из аккаунта клиента. Сценарий создаёт отдельный аккаунт и удаляет свои поездки в конце.

iOS-сценарий запускается через Product → Test в Xcode с работающим backend. Перед запуском выйдите из аккаунта клиента. Оба UI-сценария работают с настоящим сервером.
