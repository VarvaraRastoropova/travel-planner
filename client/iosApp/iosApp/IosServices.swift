import UIKit
import CoreLocation
import Security
import Shared
import YandexMapsMobile

class IosServices: NSObject, PlatformServices, CLLocationManagerDelegate {
    var defaultServerUrl: String {
#if targetEnvironment(simulator)
        return "http://localhost:8080"
#else
        let host = Bundle.main.object(forInfoDictionaryKey: "BackendHost") as? String ?? ""
        return host.isEmpty ? "http://localhost:8080" : "http://\(host)"
#endif
    }
    private let manager = CLLocationManager()
    private var onLocation: ((RoutePoint) -> Void)?
    private var onError: ((String) -> Void)?
    private var tracking = false
    private var active = false

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 5
    }

    func requestLocationPermission() {
        if manager.authorizationStatus == .notDetermined {
            manager.requestWhenInUseAuthorization()
        }
    }

    func startLocationUpdates(onLocation: @escaping (RoutePoint) -> Void, onError: @escaping (String) -> Void) {
        self.onLocation = onLocation
        self.onError = onError
        tracking = true
        subscribe()
    }

    private func subscribe() {
        guard active && tracking else { return }
        switch manager.authorizationStatus {
        case .authorizedWhenInUse, .authorizedAlways:
            manager.startUpdatingLocation()
        case .notDetermined:
            requestLocationPermission()
        default:
            onError?("Нет доступа к геопозиции. Разрешите его в настройках или укажите город вручную.")
        }
    }

    func stopLocationUpdates() {
        tracking = false
        manager.stopUpdatingLocation()
        onLocation = nil
        onError = nil
    }

    func pause() {
        manager.stopUpdatingLocation()
        if active { YMKMapKit.sharedInstance().onStop() }
        active = false
    }

    func resume() {
        if !active { YMKMapKit.sharedInstance().onStart() }
        active = true
        subscribe()
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) { subscribe() }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last, location.horizontalAccuracy >= 0 else { return }
        onLocation?(RoutePoint(latitude: location.coordinate.latitude, longitude: location.coordinate.longitude, name: nil, address: nil))
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        if let locationError = error as? CLError, locationError.code == .locationUnknown { return }
        onError?("Не удалось определить местоположение. Проверьте геолокацию или укажите город вручную.")
    }

    func openSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        UIApplication.shared.open(url)
    }

    func read(key: String) -> String? {
        if key != "token" { return UserDefaults.standard.string(forKey: key) }
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: "ru.travelplanner.client",
            kSecAttrAccount as String: key,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess, let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func write(key: String, value: String?) {
        if key != "token" {
            UserDefaults.standard.set(value, forKey: key)
            return
        }
        var query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: "ru.travelplanner.client",
            kSecAttrAccount as String: key
        ]
        SecItemDelete(query as CFDictionary)
        guard let value else { return }
        query[kSecValueData as String] = Data(value.utf8)
        query[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        SecItemAdd(query as CFDictionary, nil)
    }
}
