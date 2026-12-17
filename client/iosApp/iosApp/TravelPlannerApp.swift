import SwiftUI
import Shared
import YandexMapsMobile

class AppDelegate: NSObject, UIApplicationDelegate {
    let services = IosServices()

    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        YMKMapKit.setLocale("ru_RU")
        YMKMapKit.setApiKey(Bundle.main.object(forInfoDictionaryKey: "MapKitApiKey") as? String ?? "")
        YMKMapKit.sharedInstance()
        services.resume()
        return true
    }

    func applicationDidBecomeActive(_ application: UIApplication) {
        services.resume()
    }

    func applicationWillResignActive(_ application: UIApplication) {
        services.pause()
    }
}

@main
struct TravelPlannerApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            ClientView(services: delegate.services)
                .ignoresSafeArea(.container, edges: .bottom)
                .background(Color(red: 244.0 / 255, green: 248.0 / 255, blue: 252.0 / 255).ignoresSafeArea(.container))
                .ignoresSafeArea(.keyboard)
                .preferredColorScheme(.light)
                .onChange(of: scenePhase) { phase in
                    if phase == .active { delegate.services.resume() } else { delegate.services.pause() }
                }
        }
    }
}

struct ClientView: UIViewControllerRepresentable {
    let services: IosServices

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(platform: services, mapFactory: { callback in
            YandexMap(onTap: callback)
        })
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
