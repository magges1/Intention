import Foundation
import UserNotifications

/// Evening message every day at 21:00; on Sundays a look back at the whole week.
/// Sent from the Monitor extension, built on the screen time counted by ScreenLog. Same words as Android.
enum Recap {
    private static var defaults: UserDefaults { UserDefaults(suiteName: appGroup) ?? .standard }

    static func send() {
        let s = Store.load()
        guard s.recapOn, s.isTracking, let p = s.profile else { return }
        let today = AppState.dayKey()
        guard defaults.string(forKey: "recapDay") != today else { return }

        let sunday = Calendar(identifier: .gregorian).component(.weekday, from: Date()) == 1
        guard let message = sunday ? weekly(s, p) : daily(s, p, today) else { return }

        let content = UNMutableNotificationContent()
        content.title = message.0
        content.body = message.1
        content.sound = .default
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "recap", content: content, trigger: nil))
        defaults.set(today, forKey: "recapDay")
    }

    private static func daily(_ s: AppState, _ p: Profile, _ day: String) -> (String, String)? {
        let screen = ScreenLog.minutes(day)
        if screen == 0 { return nil } // nothing counted
        let saved = p.baselineMin - screen
        let stopped = s.stats[day]?.stopped ?? 0
        let streak = s.intentions.map(\.streak).max() ?? 0
        let streakLine = streak >= 2 ? t("recap_streak", streak) : ""
        let stoppedLine = stopped > 0 ? tp("recap_stopped", stopped) : ""

        if screen <= p.goalMin {
            return (pick("recap_good_titles"), t("recap_good_body", long(saved), activity(saved), stoppedLine, streakLine))
        } else if saved > 0 {
            return (pick("recap_mid_titles"), t("recap_mid_body", long(saved), long(screen - p.goalMin), stoppedLine))
        } else {
            return (pick("recap_bad_titles"), t("recap_bad_body", long(screen), long(abs(saved))))
        }
    }

    private static func weekly(_ s: AppState, _ p: Profile) -> (String, String)? {
        let log = ScreenLog.all()
        let days = ScreenLog.days(7, includingToday: true).filter { (log[$0] ?? 0) > 0 }
        if days.isEmpty { return nil }
        let minutes = days.map { log[$0] ?? 0 }
        let total = minutes.reduce(0, +)
        let saved = minutes.map { p.baselineMin - $0 }.reduce(0, +)
        let onGoal = minutes.filter { $0 <= p.goalMin }.count
        let stopped = days.map { s.stats[$0]?.stopped ?? 0 }.reduce(0, +)
        let years = p.yearsBack(at: Double(total) / Double(days.count))

        if saved > 0 {
            return (pick("recap_week_good_titles"),
                    t("recap_week_good", long(saved), activity(saved), onGoal, days.count, stopped, yearsText(years)))
        }
        return (pick("recap_week_bad_titles"), t("recap_week_bad", long(total), onGoal, days.count))
    }

    /// "45 minutes", "1 hour", "2 hours and 10 minutes"
    private static func long(_ minutes: Int) -> String {
        let h = minutes / 60, m = minutes % 60
        if h == 0 { return tp("minutes_long", m) }
        if m == 0 { return tp("hours_n", h) }
        return t("and_join", tp("hours_n", h), tp("minutes_long", m))
    }

    /// Something real you could do with that time.
    private static func activity(_ minutes: Int) -> String {
        switch minutes {
        case ..<20: return pick("act_20")
        case ..<45: return pick("act_45")
        case ..<90: return pick("act_90")
        case ..<150: return pick("act_150")
        case ..<300: return pick("act_300")
        case ..<600: return pick("act_600")
        default: return pick("act_more")
        }
    }
}
