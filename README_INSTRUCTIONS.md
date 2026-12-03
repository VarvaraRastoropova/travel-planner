# Реализованные возможности и инструкция по запуску

## Реализовано

- Регистрация, вход, выход и просмотр профиля. Доступ только к своим поездкам и маршрутам.
- Создание, просмотр, переименование и удаление поездок.
- Создание, сохранение, редактирование и удаление маршрутов, изменение порядка точек.
- Анализ пожеланий через Groq, определение города по координатам и поиск мест через Geoapify.
- Автоматический подбор маршрута по интересам с учётом времени, расстояния и обязательных мест из текста.
- Расчёт расстояния, времени ходьбы и линии пути, хранение данных в PostgreSQL.
- Три сервиса с взаимодействием через gRPC, фоновая генерация через Kafka и параллельный поиск мест с корутинами.
- Валидация запросов, обработка ошибок и контроль версии при изменении поездок и маршрутов.

## Запуск

Нужны запущенный Docker Desktop и ключи API Groq и Geoapify.

Создайте `.env` в корне проекта:

```dotenv
POSTGRES_DB=travel_planner
POSTGRES_USER=travel
POSTGRES_PASSWORD=your_password

GROQ_API_KEY=your_groq_key
GEOAPIFY_API_KEY=your_geoapify_key
```

Запустите из корня проекта. Сборка выполняется без BuildKit, по одному сервису:

```bash
DOCKER_BUILDKIT=0 COMPOSE_PARALLEL_LIMIT=1 docker compose up -d --build --wait
```

Swagger: http://localhost:8080/swagger-ui/index.html

Зарегистрируйтесь через `POST /api/auth/register`, затем войдите через `POST /api/auth/login`. Скопируйте `accessToken` из ответа и вставьте его в **Authorize** в Swagger.

Логи основного сервиса:

```bash
docker compose logs -f travel-service
```

Остановка:

```bash
docker compose down
```

## Проверка работы

После авторизации в Swagger:

1. Создайте поездку через `POST /api/trips`.
2. Сохраните маршрут через `POST /api/trips/{tripId}/routes`, затем откройте его через `GET /api/trips/{tripId}/routes/{routeId}`.
3. Для автоматического подбора отправьте название маршрута и пожелания через `POST /api/trips/{tripId}/generations`. Если город не указан, передайте `latitude` и `longitude`.
4. Проверяйте результат через `GET /api/generations/{id}`: при `COMPLETED` маршрут доступен по `routeId`, при `FAILED` причина указана в `error`.

## Тесты

Нужны Java 25 и запущенный Docker Desktop. Команды выполняются из папки `server`.

Тесты с временным PostgreSQL и проверка стиля, без внешних API:

```bash
./gradlew test ktlintCheck
```

Проверки с настоящими Geoapify и PostgreSQL:

```bash
./gradlew :travel-service:externalTest
```

Полный сценарий через несколько сервисов, включая ошибки:

```bash
./gradlew :travel-service:systemTest
```

Для двух последних команд нужны запущенный backend, интернет и действующие API-ключи в `.env`. `systemTest` временно останавливает и перезапускает сервисы.
