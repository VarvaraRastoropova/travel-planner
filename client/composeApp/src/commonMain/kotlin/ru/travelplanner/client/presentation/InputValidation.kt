package ru.travelplanner.client.presentation

fun emailError(value: String): String? = if (value.trim().length <= 254 && Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+").matches(value.trim())) null else "Введите корректную почту."

fun passwordError(value: String): String? = when {
    value.length < 8 -> "Пароль должен содержать не менее 8 символов."
    value.encodeToByteArray().size > 72 -> "Пароль слишком длинный. Используйте более короткий пароль."
    else -> null
}

fun nameError(value: String): String? = if (value.trim().length in 1..120) null else "Название должно содержать от 1 до 120 символов."

fun wishesError(value: String): String? = if (value.trim().length in 1..2000) null else "Опишите пожелания: от 1 до 2000 символов."
