import SwiftUI

/// Acciones rápidas (atajos al mantener pulsado el icono) pendientes de ejecutar.
final class QuickActionCenter: ObservableObject {
    static let shared = QuickActionCenter()
    @Published var pending: String?

    func handle(_ type: String) {
        DispatchQueue.main.async { self.pending = type }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, configurationForConnecting connectingSceneSession: UISceneSession,
                     options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        if let item = options.shortcutItem { QuickActionCenter.shared.handle(item.type) }
        let config = UISceneConfiguration(name: nil, sessionRole: connectingSceneSession.role)
        config.delegateClass = SceneDelegate.self
        return config
    }
}

final class SceneDelegate: NSObject, UIWindowSceneDelegate {
    func windowScene(_ windowScene: UIWindowScene, performActionFor shortcutItem: UIApplicationShortcutItem,
                     completionHandler: @escaping (Bool) -> Void) {
        QuickActionCenter.shared.handle(shortcutItem.type)
        completionHandler(true)
    }
}

@main
struct NautaAutoApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup { ContentView() }
    }
}

struct ContentView: View {
    @StateObject private var model = AppModel()
    @ObservedObject private var quick = QuickActionCenter.shared
    @Environment(\.scenePhase) private var phase

    var body: some View {
        Group {
            if model.activated { HomeView(model: model) } else { ActivationView(model: model) }
        }
        .preferredColorScheme(.dark)
        .onAppear { model.start() }
        .onChange(of: phase) { newPhase in
            if newPhase == .active { model.refresh() }
        }
        .onReceive(quick.$pending) { type in
            guard let type = type else { return }
            model.handleQuick(type)
            quick.pending = nil
        }
        .onOpenURL { model.handleURL($0) }
    }
}
