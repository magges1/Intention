import ManagedSettings

/// Handles the buttons on the block screen.
final class ActionHandler: ShieldActionDelegate {
    override func handle(action: ShieldAction, for application: ApplicationToken, completionHandler: @escaping (ShieldActionResponse) -> Void) {
        completionHandler(respond(action) { $0.contains(application) })
    }

    override func handle(action: ShieldAction, for webDomain: WebDomainToken, completionHandler: @escaping (ShieldActionResponse) -> Void) {
        completionHandler(respond(action) { $0.contains(webDomain) })
    }

    override func handle(action: ShieldAction, for category: ActivityCategoryToken, completionHandler: @escaping (ShieldActionResponse) -> Void) {
        completionHandler(respond(action) { $0.contains(category) })
    }

    private func respond(_ action: ShieldAction, _ matches: (Intention) -> Bool) -> ShieldActionResponse {
        let s = Store.load()
        guard s.activeWindow == nil, let i = s.intentions.first(where: matches) else { return .close }
        switch action {
        case .primaryButtonPressed:
            // "Open for X min" if there are openings left; otherwise the button just closes
            return i.left > 0 && Blocker.open(i.id) ? .defer : .close
        case .secondaryButtonPressed:
            Store.update { $0.count(stopped: 1) }
            return .close
        @unknown default:
            return .close
        }
    }
}
