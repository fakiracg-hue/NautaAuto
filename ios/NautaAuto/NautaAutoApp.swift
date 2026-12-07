import SwiftUI

@main
struct NautaAutoApp: App {
    var body: some Scene {
        WindowGroup { ContentView() }
    }
}

struct ContentView: View {
    @StateObject private var model = AppModel()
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
    }
}
