import DeviceActivity
import Foundation

/// Runs in the background when schedules start/end and when an opening's time is used up.
final class Monitor: DeviceActivityMonitor {
    override func intervalDidStart(for activity: DeviceActivityName) {
        super.intervalDidStart(for: activity)
        if activity == Blocker.dailyActivity {
            // New day: openings reset (Store.load rolls over), everything closed again
            Blocker.sync()
        } else if activity == Blocker.recapActivity {
            Recap.send()
        } else if let w = window(activity) {
            Blocker.lock(w)
        }
    }

    override func intervalDidEnd(for activity: DeviceActivityName) {
        super.intervalDidEnd(for: activity)
        if let w = window(activity) {
            Blocker.unlock(w)
        } else if let id = session(activity) {
            Blocker.close(id)
        }
    }

    override func eventDidReachThreshold(_ event: DeviceActivityEvent.Name, activity: DeviceActivityName) {
        super.eventDidReachThreshold(event, activity: activity)
        if event == Blocker.sessionEnd, let id = session(activity) {
            Blocker.close(id)
        } else if activity == Blocker.trackActivity, event.rawValue.hasPrefix("t-"),
                  let minutes = Int(event.rawValue.dropFirst(2)) {
            // Screen time passed another 10 minutes today
            ScreenLog.record(minutes)
        }
    }

    private func window(_ a: DeviceActivityName) -> BlockWindow? {
        guard a.rawValue.hasPrefix("w-") else { return nil }
        let id = String(a.rawValue.dropFirst(2))
        return Store.load().windows.first { $0.id.uuidString == id }
    }

    private func session(_ a: DeviceActivityName) -> UUID? {
        guard a.rawValue.hasPrefix("s-") else { return nil }
        return UUID(uuidString: String(a.rawValue.dropFirst(2)))
    }
}
