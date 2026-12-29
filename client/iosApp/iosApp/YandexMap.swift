import UIKit
import Shared
import YandexMapsMobile

class YandexMap: NSObject, IosMap, YMKMapInputListener, YMKMapLoadedListener, YMKMapSizeChangedListener {
    private let mapView = YMKMapView(frame: .zero, vulkanPreferred: true, transparencySupport: false)!
    var view: UIView { mapView }
    private let onTap: (RoutePoint) -> KotlinUnit
    private var editable = false
    private var signature = ""
    private var framed = false
    private var pendingBounds: YMKBoundingBox?
    private var lastFocus: Int32 = 0
    private var loaded = false
    private var onLoaded: (() -> Void)?
    private var locationMarker: YMKPlacemarkMapObject?

    init(onTap: @escaping (RoutePoint) -> KotlinUnit) {
        self.onTap = onTap
        super.init()
        mapView.mapWindow.addSizeChangedListener(with: self)
        mapView.mapWindow.map.addInputListener(with: self)
        mapView.mapWindow.map.setMapLoadedListenerWith(self)
        move(latitude: 59.9387, longitude: 30.3162, zoom: 13)
    }

    func update(points: [RoutePoint], paths: [[RoutePoint]], location: RoutePoint?, focus: Int32, editable: Bool) {
        self.editable = editable
        let next = points.map { "\($0.latitude),\($0.longitude)" }.joined(separator: "|") + paths.flatMap { $0 }.map { "\($0.latitude),\($0.longitude)" }.joined(separator: "|")
        let map = mapView.mapWindow.map
        if signature != next {
            signature = next
            map.mapObjects.clear()
            locationMarker = nil
            for path in paths where path.count >= 2 {
                let line = map.mapObjects.addPolyline(with: YMKPolyline(points: path.map { YMKPoint(latitude: $0.latitude, longitude: $0.longitude) }))
                line.setStrokeColorWith(UIColor(red: 0, green: 0.514, blue: 0.533, alpha: 1))
                line.strokeWidth = 5
            }
            for (index, point) in points.enumerated() {
                let pin = map.mapObjects.addPlacemark()
                pin.geometry = YMKPoint(latitude: point.latitude, longitude: point.longitude)
                pin.setIconWith(marker(text: "\(index + 1)", color: UIColor(red: 0, green: 0.514, blue: 0.533, alpha: 1)))
            }
            let all = paths.isEmpty ? points : paths.flatMap { $0 }
            if let south = all.map({ $0.latitude }).min(), let north = all.map({ $0.latitude }).max(), let west = all.map({ $0.longitude }).min(), let east = all.map({ $0.longitude }).max() {
                let box = YMKBoundingBox(southWest: YMKPoint(latitude: south - 0.001, longitude: west - 0.001), northEast: YMKPoint(latitude: north + 0.001, longitude: east + 0.001))
                pendingBounds = box
                fitRoute()
            }
        }
        if let location {
            if locationMarker == nil {
                locationMarker = map.mapObjects.addPlacemark()
                locationMarker?.setIconWith(marker(text: "", color: .systemBlue))
            }
            locationMarker?.geometry = YMKPoint(latitude: location.latitude, longitude: location.longitude)
            if focus != lastFocus || !framed && points.isEmpty {
                move(latitude: location.latitude, longitude: location.longitude, zoom: 16)
                framed = true
                lastFocus = focus
            }
        }
    }

    func onMapTap(with map: YMKMap, point: YMKPoint) {}

    func onMapLongTap(with map: YMKMap, point: YMKPoint) {
        if editable { _ = onTap(RoutePoint(latitude: point.latitude, longitude: point.longitude, name: nil, address: nil)) }
    }

    private func fitRoute() {
        guard let box = pendingBounds, mapView.mapWindow.width() > 0, mapView.mapWindow.height() > 0 else { return }
        pendingBounds = nil
        let map = mapView.mapWindow.map
        let camera = map.cameraPosition(with: YMKGeometry(boundingBox: box))
        map.move(with: YMKCameraPosition(target: camera.target, zoom: max(1, camera.zoom - 0.4), azimuth: 0, tilt: 0))
        framed = true
    }

    func onMapWindowSizeChanged(with mapWindow: YMKMapWindow, newWidth: Int, newHeight: Int) { fitRoute() }

    func setOnLoaded(onLoaded: @escaping () -> Void) {
        self.onLoaded = onLoaded
        if loaded { onLoaded() }
    }

    func onMapLoaded(with statistics: YMKMapLoadStatistics) {
        loaded = true
        onLoaded?()
    }

    func close() {
        onLoaded = nil
        mapView.mapWindow.removeSizeChangedListener(with: self)
        mapView.mapWindow.map.setMapLoadedListenerWith(nil)
        mapView.mapWindow.map.removeInputListener(with: self)
    }

    private func move(latitude: Double, longitude: Double, zoom: Float) {
        mapView.mapWindow.map.move(with: YMKCameraPosition(target: YMKPoint(latitude: latitude, longitude: longitude), zoom: zoom, azimuth: 0, tilt: 0))
    }

    private func marker(text: String, color: UIColor) -> UIImage {
        UIGraphicsImageRenderer(size: CGSize(width: 36, height: 36)).image { context in
            UIColor.white.setFill()
            context.cgContext.fillEllipse(in: CGRect(x: 2, y: 2, width: 32, height: 32))
            color.setFill()
            let inset: CGFloat = text.isEmpty ? 10 : 5
            context.cgContext.fillEllipse(in: CGRect(x: inset, y: inset, width: 36 - inset * 2, height: 36 - inset * 2))
            let attributes: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 16), .foregroundColor: UIColor.white]
            let size = text.size(withAttributes: attributes)
            text.draw(at: CGPoint(x: (36 - size.width) / 2, y: (36 - size.height) / 2), withAttributes: attributes)
        }
    }
}
