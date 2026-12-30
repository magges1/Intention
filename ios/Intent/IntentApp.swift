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
    @Published var state = Demo.on ? Demo.state() : Store.load()
    @Published var authorized = Demo.on || AuthorizationCenter.shared.authorizationStatus == .approved

    func reload() {
        if Demo.on { return }
        state = Store.load()
        authorized = AuthorizationCenter.shared.authorizationStatus == .approved
    }

    func update(_ change: (inout AppState) -> Void) {
        if Demo.on { change(&state); return }
        state = Store.update(change)
        Blocker.sync()
    }

    /// What counts as screen time; restarts the counting.
    func setTracking(_ selection: FamilyActivitySelection) {
        state = Store.update { s in
            if s.track != selection { s.trackSince = AppState.dayKey() }
            s.track = selection
        }
        Blocker.startTracking(state, restart: true)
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
        if let step = Demo.onboardingStep {
            OnboardingView(demoStep: step)
        } else if model.state.profile == nil || !model.authorized {
            OnboardingView(startAtAccess: model.state.profile != nil)
        } else {
            DashboardView()
        }
    }
}
