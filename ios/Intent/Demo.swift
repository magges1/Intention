import SwiftUI

/// Demo data for App Store screenshots, taken in the simulator on CI.
/// Only active when the app is launched with `-demo` (never in normal use).
/// `-screen <name>` picks what to show: ob3, ob5, dashboard, editor.
enum Demo {
    static let on = ProcessInfo.processInfo.arguments.contains("-demo")

    static var screen: String {
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-screen"), i + 1 < args.count else { return "dashboard" }
        return args[i + 1]
    }

    /// The onboarding step to open on, if the screen is one of them.
    static var onboardingStep: Int? {
        guard on, screen.hasPrefix("ob") else { return nil }
        return Int(screen.dropFirst(2))
    }

    private static let ids = (0..<3).map { _ in UUID() }

    /// Generic groups instead of real app names (no other companies' apps in our screenshots).
    static func title(_ i: Intention) -> (String, String)? {
        guard on, let n = ids.firstIndex(of: i.id) else { return nil }
        return [
            (t("ios_demo_social"), "bubble.left.and.bubble.right.fill"),
            (t("ios_demo_video"), "play.rectangle.fill"),
            (t("ios_demo_news"), "newspaper.fill"),
        ][n]
    }

    static func state() -> AppState {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        func daysAgo(_ n: Int) -> Date { cal.date(byAdding: .day, value: -n, to: today)! }

        var s = AppState()
        s.profile = Profile(age: 34, baselineMin: 270, goalMin: 120)
        s.intentions = [
            Intention(id: ids[0], opensPerDay: 3, sessionMinutes: 10, usedToday: 1, streakSince: daysAgo(12)),
            Intention(id: ids[1], opensPerDay: 2, sessionMinutes: 15, usedToday: 0, streakSince: daysAgo(5)),
            Intention(id: ids[2], opensPerDay: 2, sessionMinutes: 5, usedToday: 2, streakSince: daysAgo(9)),
        ]
        s.windows = [BlockWindow(start: 22 * 60, end: 7 * 60)]
        s.stats[s.day] = DayStats(opened: 3, stopped: 4)
        s.trackSince = AppState.dayKey(daysAgo(8))

        // A week of counted screen time, trending down
        let week = [150, 140, 165, 130, 125, 135, 110]
        var log: [String: Int] = [AppState.dayKey(): 95]
        for (n, m) in week.enumerated() { log[AppState.dayKey(daysAgo(n + 1))] = m }
        ScreenLog.replace(log)
        return s
    }
}
