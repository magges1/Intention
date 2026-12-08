import SwiftUI
import FamilyControls

@main
struct IntentApp: App {
    @StateObject private var model = AppModel()
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .onChange(of: phase) { p in if p == .active { model.reload(); Blocker.sync() } }
        }
    }
}

@MainActor
final class AppModel: ObservableObject {
    @Published var state = Store.load()
    @Published var authorized = AuthorizationCenter.shared.authorizationStatus == .approved

    func reload() {
        state = Store.load()
        authorized = AuthorizationCenter.shared.authorizationStatus == .approved
    }

    func update(_ change: (inout AppState) -> Void) {
        state = Store.update(change)
        Blocker.sync()
    }

    func requestAuthorization() async {
        try? await AuthorizationCenter.shared.requestAuthorization(for: .individual)
        reload()
        Blocker.sync()
    }
}

struct RootView: View {
    @EnvironmentObject var model: AppModel
    var body: some View {
        if model.state.profile == nil || !model.authorized {
            OnboardingView(startAtAccess: model.state.profile != nil)
        } else {
            DashboardView()
        }
    }
}
