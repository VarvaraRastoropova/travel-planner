package ru.travelplanner.client.data

fun errorMessage(error: Throwable): String {
    if (error !is ApiException) return "Не удалось связаться с сервером. Проверьте интернет и попробуйте позже."
    return serverError(error.message.orEmpty(), error.status)
}

fun serverError(message: String, status: Int = 0): String = when {
    message.contains("Invalid email or password", true) -> "Неверная почта или пароль."
    message.contains("email", true) && (status == 409 || message.contains("already", true)) -> "Пользователь с такой почтой уже зарегистрирован."
    message.contains("City is ambiguous", true) -> "Уточните город: добавьте регион или страну."
    message.contains("Specify a city", true) -> "Укажите город в пожеланиях или разрешите определение геопозиции."
    message.startsWith("Error: Required place '") && message.contains("is ambiguous") -> "Уточните место «${message.substringAfter("'").substringBeforeLast("'")}»: укажите полное название или адрес."
    message.contains("No places found for the requested interests", true) -> "Рядом с началом маршрута не найдены места по вашим интересам. Уточните пожелания или выберите другой район."
    message.startsWith("Error: No places found for '") -> "Не найдены места по пожеланию «${message.substringAfter("'").substringBeforeLast("'")}». Измените район поиска или уточните пожелание."
    message.contains("Starting place is ambiguous", true) || message.contains("Required place is ambiguous", true) -> "Найдено несколько похожих мест. Уточните название или адрес."
    message.contains("specified distance limit", true) -> "Пеший маршрут длиннее указанного расстояния."
    message.contains("specified walking time", true) -> "Пеший маршрут займёт больше указанного времени."
    message.contains("park with known boundaries", true) -> "Не удалось найти границы парка. Уточните его название."
    message.contains("No walking stops", true) -> "Не удалось найти места для прогулки в центре."
    message.contains("No route fits", true) || message.contains("walking distance", true) -> "Маршрут не укладывается в ограничения. Увеличьте время или расстояние."
    message.contains("No walking route is close", true) -> "Не удалось подобрать прогулку нужной длительности. Измените место начала, время или расстояние."
    message.contains("Groq", true) -> "Сервис анализа пожеланий сейчас недоступен. Попробуйте позже или создайте маршрут вручную."
    message.contains("Overpass", true) -> "Сервис поиска мест сейчас недоступен. Попробуйте позже."
    message.contains("Geoapify", true) -> "Сервис карт и поиска мест сейчас недоступен. Попробуйте позже."
    message.contains("not found", true) -> "Не удалось найти поездку или указанное место. Обновите список или уточните запрос."
    message.contains("categories", true) -> "Не удалось подобрать места по пожеланиям. Попробуйте уточнить интересы."
    message.contains("timeout", true) || message.contains("timed out", true) -> "Построение заняло слишком много времени. Проверьте состояние заявки позже."
    status == 401 -> "Сессия истекла. Войдите снова."
    status == 409 -> "Данные уже изменились. Обновите экран перед повторным сохранением."
    status == 400 -> "Проверьте введённые данные и уточните запрос."
    status >= 500 -> "Сервис временно недоступен. Попробуйте позже."
    else -> "Не удалось выполнить действие. Уточните пожелания или повторите позже."
}
