import Foundation
import FamilyControls
import ManagedSettings
import DeviceActivity

/// Shared between the app and its three extensions (they can't talk to each other any other way).
let appGroup = "group.dk.intention.app"

// MARK: - Texts

/// Text in the user's language. Without arguments the text is used as-is.
func t(_ key: String, _ args: CVarArg...) -> String {
    let format = NSLocalizedString(key, bundle: .main, comment: "")
    return args.isEmpty ? format : String(format: format, locale: .current, arguments: args)
}

/// Plural text, e.g. tp("days_n", 3) = "3 days".
func tp(_ key: String, _ n: Int) -> String {
    let format = NSLocalizedString(n == 1 ? "\(key)_one" : "\(key)_other", bundle: .main, comment: "")
    return format.contains("%") ? String(format: format, locale: .current, n) : format
}

/// One random text from a list (lists are stored joined by "|").
func pick(_ key: String) -> String {
    NSLocalizedString(key, bundle: .main, comment: "").split(separator: "|").map(String.init).randomElement() ?? ""
}

// MARK: - Data

/// One "intention": a set of apps/sites that may be opened N times a day for X minutes each.
struct Intention: Codable, Identifiable, Equatable {
    var id = UUID()
    var selection = FamilyActivitySelection()
    var opensPerDay = 2
    var sessionMinutes = 10
    var usedToday = 0
    /// When the current opening ends (nil = closed).
    var openUntil: Date?
    var streakSince = Calendar.current.startOfDay(for: Date())

    var itemCount: Int {
        selection.applicationTokens.count + selection.categoryTokens.count + selection.webDomainTokens.count
    }
    var left: Int { max(0, opensPerDay - usedToday) }
    var isOpen: Bool { (openUntil ?? .distantPast) > Date() }

    func contains(_ token: ApplicationToken) -> Bool { selection.applicationTokens.contains(token) }
    func contains(_ token: WebDomainToken) -> Bool { selection.webDomainTokens.contains(token) }
    func contains(_ token: ActivityCategoryToken) -> Bool { selection.categoryTokens.contains(token) }

    /// Days in a row kept (today counts once it's over; a loosened limit starts over).
    var streak: Int {
        Calendar.current.dateComponents([.day], from: streakSince, to: Calendar.current.startOfDay(for: Date())).day ?? 0
    }
    func isLooser(than old: Intention) -> Bool {
        opensPerDay > old.opensPerDay || sessionMinutes > old.sessionMinutes
    }
}

/// A daily screen-free period, e.g. 21:00–07:00. Minutes after midnight.
struct BlockWindow: Codable, Identifiable, Equatable {
    var id = UUID()
    var start = 21 * 60
    var end = 7 * 60

    var label: String { "\(hhmm(start))–\(hhmm(end))" }

    func isActive(_ date: Date = Date()) -> Bool {
        let c = Calendar.current.dateComponents([.hour, .minute], from: date)
        let m = (c.hour ?? 0) * 60 + (c.minute ?? 0)
        return start <= end ? (m >= start && m < end) : (m >= start || m < end)
    }

    /// When the period ends, as a date (today or tomorrow).
    func endDate(from date: Date = Date()) -> Date {
        let cal = Calendar.current
        var d = cal.date(bySettingHour: end / 60, minute: end % 60, second: 0, of: date) ?? date
        if d <= date { d = cal.date(byAdding: .day, value: 1, to: d) ?? d }
        return d
    }
}

func hhmm(_ minutes: Int) -> String { String(format: "%02d:%02d", minutes / 60, minutes % 60) }

struct Profile: Codable, Equatable {
    var age = 30
    var baselineMin = 240
    var goalMin = 120

    static let lifeExpectancy = 81
    var remainingYears: Double { Double(max(1, Profile.lifeExpectancy - age)) }
    func yearsOnScreen(_ minPerDay: Double) -> Double { remainingYears * minPerDay / 1440 }
    var yearsBefore: Double { yearsOnScreen(Double(baselineMin)) }
    var yearsBack: Double { yearsOnScreen(Double(baselineMin)) - yearsOnScreen(Double(goalMin)) }
    var daysFreedPerYear: Int { Int((Double(baselineMin - goalMin) * 365 / 1440).rounded()) }
    static func percentOfAwake(_ minPerDay: Int) -> Int { Int((Double(minPerDay) / (16 * 60) * 100).rounded()) }
}

struct DayStats: Codable, Equatable {
    var opened = 0
    var stopped = 0
}

struct AppState: Codable, Equatable {
    var intentions: [Intention] = []
    var windows: [BlockWindow] = []
    var profile: Profile?
    var day = AppState.dayKey()
    var stats: [String: DayStats] = [:]

    static func dayKey(_ date: Date = Date()) -> String {
        let c = Calendar.current.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    var activeWindow: BlockWindow? { windows.first { $0.isActive() } }

    /// New day: openings reset, old stats are trimmed to two weeks.
    mutating func rollOver() {
        let today = AppState.dayKey()
        guard day != today else { return }
        day = today
        for i in intentions.indices { intentions[i].usedToday = 0 }
        let keep = Set((0..<14).compactMap { Calendar.current.date(byAdding: .day, value: -$0, to: Date()) }.map { AppState.dayKey($0) })
        stats = stats.filter { keep.contains($0.key) }
    }

    mutating func count(opened: Int = 0, stopped: Int = 0) {
        var s = stats[day] ?? DayStats()
        s.opened += opened
        s.stopped += stopped
        stats[day] = s
    }
}

// MARK: - Storage

enum Store {
    private static let key = "state"
    private static var defaults: UserDefaults { UserDefaults(suiteName: appGroup) ?? .standard }

    static func load() -> AppState {
        guard let data = defaults.data(forKey: key),
              var s = try? JSONDecoder().decode(AppState.self, from: data) else { return AppState() }
        s.rollOver()
        return s
    }

    static func save(_ s: AppState) {
        if let data = try? JSONEncoder().encode(s) { defaults.set(data, forKey: key) }
    }

    @discardableResult
    static func update(_ change: (inout AppState) -> Void) -> AppState {
        var s = load()
        change(&s)
        save(s)
        return s
    }
}

// MARK: - Blocking

/// Applies the shields. Each intention and each screen-free period has its own named store,
/// so they can be locked and unlocked independently.
enum Blocker {
    static let dailyActivity = DeviceActivityName("daily")
    static let sessionEnd = DeviceActivityEvent.Name("end")

    private static func store(_ i: Intention) -> ManagedSettingsStore {
        ManagedSettingsStore(named: .init("i-\(i.id.uuidString)"))
    }
    private static func store(_ w: BlockWindow) -> ManagedSettingsStore {
        ManagedSettingsStore(named: .init("w-\(w.id.uuidString)"))
    }
    static func sessionName(_ i: Intention) -> DeviceActivityName { .init("s-\(i.id.uuidString)") }
    static func windowName(_ w: BlockWindow) -> DeviceActivityName { .init("w-\(w.id.uuidString)") }

    static func lock(_ i: Intention) {
        let s = store(i)
        let sel = i.selection
        s.shield.applications = sel.applicationTokens.isEmpty ? nil : sel.applicationTokens
        s.shield.applicationCategories = sel.categoryTokens.isEmpty ? nil : .specific(sel.categoryTokens)
        s.shield.webDomains = sel.webDomainTokens.isEmpty ? nil : sel.webDomainTokens
        s.shield.webDomainCategories = sel.categoryTokens.isEmpty ? nil : .specific(sel.categoryTokens)
    }

    static func unlock(_ i: Intention) { store(i).clearAllSettings() }

    static func lock(_ w: BlockWindow) {
        let s = store(w)
        s.shield.applicationCategories = .all()
        s.shield.webDomainCategories = .all()
    }

    static func unlock(_ w: BlockWindow) { store(w).clearAllSettings() }

    /// Uses one opening: the apps open now and close again after [sessionMinutes] of use.
    static func open(_ id: UUID) -> Bool {
        var opened: Intention?
        Store.update { s in
            guard s.activeWindow == nil,
                  let idx = s.intentions.firstIndex(where: { $0.id == id }),
                  s.intentions[idx].left > 0 else { return }
            s.intentions[idx].usedToday += 1
            s.intentions[idx].openUntil = Date().addingTimeInterval(Double(s.intentions[idx].sessionMinutes * 60))
            s.count(opened: 1)
            opened = s.intentions[idx]
        }
        guard let i = opened else { return false }
        unlock(i)
        watchSession(i)
        return true
    }

    /// Closes the apps again when the time is used (counted as time in the apps, like on Android).
    private static func watchSession(_ i: Intention) {
        let center = DeviceActivityCenter()
        let name = sessionName(i)
        center.stopMonitoring([name])
        let now = Calendar.current.dateComponents([.hour, .minute, .second], from: Date())
        let schedule = DeviceActivitySchedule(
            intervalStart: now,
            intervalEnd: DateComponents(hour: 23, minute: 59, second: 59),
            repeats: false
        )
        let sel = i.selection
        let event = DeviceActivityEvent(
            applications: sel.applicationTokens,
            categories: sel.categoryTokens,
            webDomains: sel.webDomainTokens,
            threshold: DateComponents(minute: i.sessionMinutes)
        )
        do {
            try center.startMonitoring(name, during: schedule, events: [sessionEnd: event])
        } catch {
            // Too close to midnight for a schedule (Apple needs 15 minutes): the daily reset closes it.
        }
    }

    /// Ends an opening: locks the apps again.
    static func close(_ id: UUID) {
        DeviceActivityCenter().stopMonitoring([sessionName(Intention(id: id))])
        let s = Store.update { s in
            if let idx = s.intentions.firstIndex(where: { $0.id == id }) { s.intentions[idx].openUntil = nil }
        }
        if let i = s.intentions.first(where: { $0.id == id }) { lock(i) }
    }

    /// Re-applies everything from the saved state: shields and schedules. Safe to call often.
    static func sync() {
        let s = Store.update { s in
            for idx in s.intentions.indices where !s.intentions[idx].isOpen { s.intentions[idx].openUntil = nil }
        }
        for i in s.intentions where !i.isOpen { lock(i) }
        for w in s.windows { if w.isActive() { lock(w) } else { unlock(w) } }

        let center = DeviceActivityCenter()
        // Midnight reset of openings
        try? center.startMonitoring(
            dailyActivity,
            during: DeviceActivitySchedule(
                intervalStart: DateComponents(hour: 0, minute: 0),
                intervalEnd: DateComponents(hour: 23, minute: 59),
                repeats: true
            )
        )
        // Screen-free periods start and end on their own
        let wanted = Set(s.windows.map { windowName($0) })
        let stale = center.activities.filter { $0.rawValue.hasPrefix("w-") && !wanted.contains($0) }
        center.stopMonitoring(stale)
        for w in s.windows {
            try? center.startMonitoring(
                windowName(w),
                during: DeviceActivitySchedule(
                    intervalStart: DateComponents(hour: w.start / 60, minute: w.start % 60),
                    intervalEnd: DateComponents(hour: w.end / 60, minute: w.end % 60),
                    repeats: true
                )
            )
        }
    }

    /// Removes everything belonging to an intention or a period.
    static func forget(_ i: Intention) {
        DeviceActivityCenter().stopMonitoring([sessionName(i)])
        unlock(i)
    }

    static func forget(_ w: BlockWindow) {
        DeviceActivityCenter().stopMonitoring([windowName(w)])
        unlock(w)
    }
}
