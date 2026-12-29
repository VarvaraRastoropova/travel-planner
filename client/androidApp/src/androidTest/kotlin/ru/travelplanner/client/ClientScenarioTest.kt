package ru.travelplanner.client

import android.Manifest
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import java.io.File

class ClientScenarioTest {
    @get:Rule(order = 0)
    val permissions = GrantPermissionRule.grant(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun registrationTripsManualRouteAndGeneration() {
        val email = "android-${System.currentTimeMillis()}@example.com"
        waitText("С возвращением")
        ui.onNodeWithTag("Адрес сервера").assertDoesNotExist()
        shot("01-login")
        click("Войти")
        waitText("Введите корректную почту.")
        shot("02-validation")
        click("Нет аккаунта? Зарегистрироваться")
        ui.onNodeWithTag("Почта").performClick()
        InstrumentationRegistry.getInstrumentation().sendStringSync(email)
        ui.onNodeWithTag("Почта").assertTextContains(email)
        field("Пароль", "TravelPassword123")
        shot("03-registration")
        click("Зарегистрироваться")
        waitText("Аккаунт создан. Войдите с вашим паролем.")
        field("Пароль", "TravelPassword123")
        click("Войти")
        waitText("Мои поездки")
        ui.onNodeWithTag("logout").assertExists()
        ui.onNodeWithText("Выйти").assertDoesNotExist()
        ui.onNodeWithText("Ваши планы на прогулку").assertDoesNotExist()
        ui.onNodeWithText(email).assertDoesNotExist()
        shot("04-empty-trips")
        click("Создать поездку")
        field("Название", "Прогулка по Петербургу")
        shot("05-create-trip")
        click("Сохранить")
        waitText("Выбрать точки на карте")
        click("Назад")
        waitTrips()
        tripMenu("Переименовать")
        field("Название", "Прогулка по центру")
        click("Сохранить")
        waitText("Прогулка по центру")
        ui.onNodeWithText("Обновить список").assertDoesNotExist()
        ui.onNodeWithText("Открыть поездку").assertDoesNotExist()
        waitTrips()
        shot("06-trips")
        ui.onAllNodesWithTag("tripCard").onFirst().performClick()
        waitText("Выбрать точки на карте")
        shot("07-trip")
        click("Выбрать точки на карте")
        waitText("Название маршрута")
        field("Название маршрута", "Маршрут на карте")
        longPressMap(0.4f)
        waitPoint(1)
        ui.onNodeWithTag("mapHandle").performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(0f, 200f), 500) }
        ui.onNodeWithTag("Название маршрута").assertDoesNotExist()
        longPressMap(0.7f)
        shot("expanded-map-editor")
        ui.onNodeWithTag("mapHandle").performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(0f, -200f), 500) }
        waitPoint(2)
        checkMapScroll()
        field("Название места 1", "Начало прогулки")
        ui.onNodeWithText("Места маршрута").assertDoesNotExist()
        ui.onAllNodesWithTag("pointMenu").onFirst().performScrollTo().performClick()
        ui.onNodeWithText("Выше").assertDoesNotExist()
        ui.onNodeWithText("Ниже").assertExists()
        shot("point-menu")
        click("Ниже")
        ui.onAllNodesWithTag("pointMenu").onLast().performScrollTo().performClick()
        ui.onNodeWithText("Ниже").assertDoesNotExist()
        click("Выше")
        shot("08-route-editor")
        click("Назад")
        waitText("Выйти из редактора?")
        shot("discard-confirmation")
        click("Отмена")
        waitPoint(2)
        click("Рассчитать и сохранить")
        waitRoute()
        waitText("Маршрут на карте")
        ui.onNodeWithTag("routeMenu").performClick()
        click("Переименовать маршрут")
        field("Название", "Новое название маршрута")
        click("Сохранить")
        waitText("Новое название маршрута")
        ui.onNodeWithTag("routeMenu").performClick()
        shot("route-menu")
        click("Удалить маршрут")
        waitText("Удалить маршрут?")
        click("Отмена")
        Thread.sleep(12_000)
        ui.onNodeWithText("Маршрут сохранён.").assertDoesNotExist()
        ui.onNodeWithTag("mapHandle").performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(0f, 200f), 500) }
        ui.onNodeWithText("Изменить маршрут").assertDoesNotExist()
        shot("expanded-map-route")
        click("Назад")
        ui.onNodeWithTag("routeTitle").assertExists()
        shot("09-route")
        click("Назад")
        waitRoutes()
        ui.onNodeWithText("Обновить маршруты").assertDoesNotExist()
        ui.onNodeWithText("Открыть маршрут  →").assertDoesNotExist()
        shot("routes-list")
        ui.onAllNodesWithTag("routeCard").onFirst().performClick()
        waitRoute()
        waitText("Новое название маршрута")
        click("Изменить маршрут")
        field("Название маршрута", "Обновлённый маршрут")
        click("Рассчитать и сохранить")
        waitRoute()
        waitText("Обновлённый маршрут")
        waitText("Обновлённый маршрут")
        shot("route-updated")
        click("Назад")
        waitText("Подобрать по пожеланиям")
        click("Подобрать по пожеланиям")
        field("Название маршрута", "Прогулка с кафе")
        field("Ваши пожелания", "Хочу в Питере поесть пышки и зайти в книжный, погулять 3 часа и пройти до 5 км")
        shot("10-generation-form")
        click("Построить и сохранить маршрут")
        waitText("Построение маршрута", 90_000)
        shot("11-generation")
        ui.waitUntil(260_000) {
            ui.onAllNodesWithTag("routeTitle").fetchSemanticsNodes().isNotEmpty() ||
                ui.onAllNodesWithText("Не удалось построить маршрут").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithTag("routeTitle").assertExists()
        Thread.sleep(12_000)
        ui.onNodeWithText("Маршрут построен и сохранён.").assertDoesNotExist()
        shot("12-generation-result")
        click("Назад")
        waitText("Подобрать по пожеланиям")
        click("Подобрать по пожеланиям")
        field("Название маршрута", "Уточнение ориентира")
        val ambiguousWishes = "Хочу погулять в Санкт-Петербурге рядом с НесуществующимОриентиромXYZ987654321 2 часа, посетить кафе и парк, пройти до 5 км"
        ui.onNodeWithTag("Ваши пожелания").performTextReplacement(ambiguousWishes)
        ui.activityRule.scenario.onActivity { activity ->
            val keyboard = activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            keyboard.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        click("Построить и сохранить маршрут")
        waitText("Ошибка построения маршрута", 260_000)
        shot("generation-error")
        click("Закрыть")
        click("Изменить пожелания")
        ui.onNodeWithTag("Ваши пожелания").assertTextContains(ambiguousWishes)
        shot("preserved-wishes")
        click("Назад")
        waitText("Подобрать по пожеланиям")
        click("Назад")
        waitText("Мои поездки")
        tripMenu("Удалить")
        waitText("Удалить поездку?")
        shot("13-delete-confirmation")
        click("Подтвердить")
        waitText("Поездок пока нет")
        ui.onNodeWithTag("logout").performClick()
        waitText("Выйти из аккаунта?")
        ui.onNodeWithText("Выйти").performClick()
        waitText("С возвращением")
    }

    private fun tripMenu(action: String) {
        ui.onAllNodesWithTag("tripMenu").onFirst().performClick()
        waitText(action)
        shot("trip-menu")
        ui.onNodeWithText(action).performClick()
    }

    private fun waitTrips() {
        ui.waitUntil(30_000) { ui.onAllNodesWithTag("tripCard").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitRoutes() {
        ui.waitUntil(30_000) { ui.onAllNodesWithTag("routeCard").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitPoint(number: Int) {
        ui.waitUntil(60_000) { ui.onAllNodesWithTag("Название места $number").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitRoute() {
        ui.waitUntil(90_000) { ui.onAllNodesWithTag("routeTitle").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun checkMapScroll() {
        ui.activityRule.scenario.onActivity { activity ->
            fun findMap(view: android.view.View): com.yandex.mapkit.mapview.MapView? {
                if (view is com.yandex.mapkit.mapview.MapView) return view
                if (view is android.view.ViewGroup) {
                    for (index in 0 until view.childCount) findMap(view.getChildAt(index))?.let { return it }
                }
                return null
            }
            val map = requireNotNull(findMap(activity.window.decorView))
            val before = map.mapWindow.map.cameraPosition.target.latitude
            val pointer = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
            val coordinates = MotionEvent.PointerCoords().apply {
                x = map.width / 2f
                y = map.height / 2f
                setAxisValue(MotionEvent.AXIS_VSCROLL, 1f)
            }
            val time = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(time, time, MotionEvent.ACTION_SCROLL, 1, arrayOf(pointer), arrayOf(coordinates),
                0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_MOUSE, 0)
            map.dispatchGenericMotionEvent(event)
            event.recycle()
            org.junit.Assert.assertNotEquals(before, map.mapWindow.map.cameraPosition.target.latitude)
        }
        ui.onNodeWithText("Выйти из редактора?").assertDoesNotExist()
    }

    private fun longPressMap(fraction: Float) {
        val bounds = ui.onNodeWithTag("map").fetchSemanticsNode().boundsInRoot
        val x = bounds.left + bounds.width * fraction
        val y = bounds.top + bounds.height * 0.5f
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val start = SystemClock.uptimeMillis()
        instrumentation.sendPointerSync(MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, x, y, 0))
        Thread.sleep(1500)
        instrumentation.sendPointerSync(MotionEvent.obtain(start, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0))
        ui.waitForIdle()
    }

    private fun click(text: String) {
        val node = if (text == "Назад") ui.onNodeWithContentDescription(text) else ui.onNodeWithText(text)
        runCatching { node.performScrollTo() }
        node.performClick()
        ui.waitForIdle()
    }

    private fun field(label: String, value: String) {
        val node = ui.onNodeWithTag(label)
        runCatching { node.performScrollTo() }
        node.performTextReplacement(value)
        node.performImeAction()
        ui.activityRule.scenario.onActivity { activity ->
            val keyboard = activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            keyboard.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        ui.waitForIdle()
    }

    private fun waitText(text: String, timeout: Long = 30_000) {
        ui.waitUntil(timeout) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun shot(name: String) {
        ui.waitForIdle()
        Thread.sleep(400)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "screens").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
