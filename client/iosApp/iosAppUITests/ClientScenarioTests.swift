import XCTest

final class ClientScenarioTests: XCTestCase {
    private let app = XCUIApplication()

    func testTripsAndRoutes() {
        continueAfterFailure = false
        app.launch()
        XCTAssertTrue(app.staticTexts["С возвращением"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.textViews["Адрес сервера"].exists)
        shot("01-login")
        tap("Нет аккаунта? Зарегистрироваться")
        field("Почта", "ios-\(Int(Date().timeIntervalSince1970))@example.com")
        field("Пароль", "TravelPassword123")
        shot("02-registration")
        tap("Зарегистрироваться")
        XCTAssertTrue(app.staticTexts["Аккаунт создан. Войдите с вашим паролем."].waitForExistence(timeout: 30))
        field("Пароль", "TravelPassword123")
        tap("Войти")
        XCTAssertTrue(app.staticTexts["Мои поездки"].waitForExistence(timeout: 30))
        XCTAssertTrue(app.buttons["logout"].exists)
        XCTAssertFalse(app.buttons["Выйти"].exists)
        XCTAssertFalse(app.staticTexts["Ваши планы на прогулку"].exists)
        shot("03-empty-trips")
        tap("Создать поездку")
        field("Название", "Прогулка по центру")
        shot("04-create-trip")
        tap("Сохранить")
        XCTAssertTrue(app.buttons["Выбрать точки на карте"].waitForExistence(timeout: 30))
        tap("Назад")
        XCTAssertTrue(app.buttons["tripCard"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.buttons["Открыть поездку"].exists)
        XCTAssertFalse(app.buttons["Обновить список"].exists)
        shot("05-trips")
        tap("tripMenu")
        shot("trip-menu")
        tap("Переименовать")
        XCTAssertTrue(app.staticTexts["Название поездки"].waitForExistence(timeout: 10))
        tap("Отмена")
        app.terminate()
        app.launch()
        XCTAssertTrue(app.staticTexts["Мои поездки"].waitForExistence(timeout: 30))
        tap("tripCard")
        XCTAssertTrue(app.buttons["Выбрать точки на карте"].waitForExistence(timeout: 30))
        shot("06-trip")
        tap("Выбрать точки на карте")
        field("Название маршрута", "Маршрут на карте")
        let map = app.otherElements["map"]
        XCTAssertTrue(map.waitForExistence(timeout: 15))
        map.coordinate(withNormalizedOffset: CGVector(dx: 0.4, dy: 0.5)).press(forDuration: 1.5)
        XCTAssertTrue(app.textViews["Название места 1"].waitForExistence(timeout: 60))
        let handle = app.descendants(matching: .any)["mapHandle"].firstMatch
        let collapsedHandle = handle.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        collapsedHandle.press(forDuration: 0.1, thenDragTo: collapsedHandle.withOffset(CGVector(dx: 0, dy: 120)))
        XCTAssertFalse(app.textViews["Название маршрута"].exists)
        map.coordinate(withNormalizedOffset: CGVector(dx: 0.7, dy: 0.5)).press(forDuration: 1.5)
        shot("expanded-map-editor")
        let handleStart = handle.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        handleStart.press(forDuration: 0.1, thenDragTo: handleStart.withOffset(CGVector(dx: 0, dy: -120)))
        XCTAssertTrue(app.textViews["Название места 2"].waitForExistence(timeout: 60))
        XCTAssertTrue(app.staticTexts["Геопозиция недоступна"].waitForExistence(timeout: 30))
        XCTAssertTrue(app.buttons["locationSettings"].exists)
        XCTAssertTrue(app.buttons["locationRetry"].exists)
        XCTAssertFalse(app.buttons["Повторить определение"].exists)
        XCTAssertFalse(app.buttons["Моё местоположение"].exists)
        XCTAssertFalse(app.staticTexts["Места маршрута"].exists)
        shot("location-unavailable")
        tap("pointMenu")
        XCTAssertFalse(app.buttons["Выше"].exists)
        XCTAssertTrue(app.buttons["Ниже"].exists)
        shot("point-menu")
        tap("Ниже")
        shot("07-route-editor")
        tap("Назад")
        XCTAssertTrue(app.staticTexts["Выйти из редактора?"].waitForExistence(timeout: 10))
        shot("discard-confirmation")
        tap("Отмена")
        tap("Рассчитать и сохранить")
        XCTAssertTrue(app.staticTexts["routeTitle"].waitForExistence(timeout: 90))
        tap("routeMenu")
        tap("Переименовать маршрут")
        let routeName = app.textViews["Название"].firstMatch
        XCTAssertTrue(routeName.waitForExistence(timeout: 15))
        routeName.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.65)).tap()
        routeName.typeText(" — обновлённый\n")
        tap("Сохранить")
        XCTAssertTrue(app.staticTexts["routeTitle"].waitForExistence(timeout: 30))
        XCTAssertTrue(app.staticTexts["routeTitle"].label.contains("обновлённый"))
        tap("routeMenu")
        shot("route-menu")
        tap("Удалить маршрут")
        XCTAssertTrue(app.staticTexts["Удалить маршрут?"].waitForExistence(timeout: 10))
        tap("Отмена")
        XCTAssertFalse(app.staticTexts["Маршрут сохранён."].exists)
        let routeHandle = app.descendants(matching: .any)["mapHandle"].firstMatch
        XCTAssertTrue(routeHandle.waitForExistence(timeout: 10))
        let routeHandleStart = routeHandle.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        routeHandleStart.press(forDuration: 0.1, thenDragTo: routeHandleStart.withOffset(CGVector(dx: 0, dy: 120)))
        XCTAssertFalse(app.buttons["Изменить маршрут"].exists)
        shot("expanded-map-route")
        tap("Назад")
        XCTAssertTrue(app.staticTexts["routeTitle"].exists)
        shot("08-route")
        tap("Назад")
        XCTAssertTrue(app.buttons["routeCard"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.staticTexts["Открыть маршрут  →"].exists)
        shot("routes-list")
        tap("routeCard")
        XCTAssertTrue(app.staticTexts["routeTitle"].waitForExistence(timeout: 30))
        tap("Назад")
        tap("Подобрать по пожеланиям")
        field("Название маршрута", "Прогулка с кафе")
        let wishes = app.textViews["Ваши пожелания"].firstMatch
        wishes.tap()
        wishes.typeText("Хочу погулять в Санкт-Петербурге 3 часа, зайти в кальянную и перекусить, пройти до 5 км\n")
        shot("09-generation-form")
        tap("Построить и сохранить маршрут")
        XCTAssertTrue(app.staticTexts["Построение маршрута"].waitForExistence(timeout: 90))
        shot("10-generation")
        let result = NSPredicate { _, _ in
            self.app.staticTexts["routeTitle"].exists || self.app.staticTexts["Не удалось построить маршрут"].exists
        }
        expectation(for: result, evaluatedWith: app)
        waitForExpectations(timeout: 260)
        XCTAssertTrue(app.staticTexts["routeTitle"].exists)
        Thread.sleep(forTimeInterval: 8)
        shot("11-generation-result")
        tap("Назад")
        tap("Подобрать по пожеланиям")
        field("Название маршрута", "Уточнение ориентира")
        let ambiguousWishes = "Хочу погулять в Санкт-Петербурге рядом с НесуществующимОриентиромXYZ987654321 2 часа, посетить кафе и парк, пройти до 5 км"
        let retryWishes = app.textViews["Ваши пожелания"].firstMatch
        retryWishes.tap()
        retryWishes.typeText(ambiguousWishes + "\n")
        tap("Построить и сохранить маршрут")
        XCTAssertTrue(app.staticTexts["Ошибка построения маршрута"].waitForExistence(timeout: 260))
        shot("generation-error")
        tap("Закрыть")
        tap("Изменить пожелания")
        XCTAssertTrue(app.textViews["Ваши пожелания"].label.contains(ambiguousWishes))
        shot("preserved-wishes")
        tap("Назад")
        tap("Назад")
        tap("tripMenu")
        tap("Удалить")
        shot("12-delete-confirmation")
        tap("Подтвердить")
        XCTAssertTrue(app.staticTexts["Поездок пока нет"].waitForExistence(timeout: 30))
    }

    private func tap(_ text: String) {
        let button = app.buttons[text].firstMatch
        let element = button.exists ? button : app.staticTexts[text].firstMatch
        XCTAssertTrue(element.waitForExistence(timeout: 30), text)
        for _ in 0..<8 where !element.isHittable {
            app.swipeUp()
            Thread.sleep(forTimeInterval: 0.6)
        }
        Thread.sleep(forTimeInterval: 0.6)
        element.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
    }

    private func field(_ label: String, _ value: String) {
        let element = app.textViews[label].firstMatch
        XCTAssertTrue(element.waitForExistence(timeout: 15), label)
        let scroll = app.scrollViews.firstMatch
        for _ in 0..<5 where element.frame.minY < scroll.frame.minY || element.frame.maxY > scroll.frame.maxY {
            if element.frame.minY < scroll.frame.minY { scroll.swipeDown() } else { scroll.swipeUp() }
        }
        element.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.65)).tap()
        element.typeText(value + "\n")
    }

    private func shot(_ name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
