import DeviceActivity
import SwiftUI

/// Shows the exact screen time for today (Apple only lets this extension see the number,
/// and it can't hand it back to the app – so it draws the "Today" line in the hero itself).
@main
struct ReportExtension: DeviceActivityReportExtension {
    var body: some DeviceActivityReportScene {
        TodayReport { minutes in TodayLine(minutes: minutes) }
    }
}

extension DeviceActivityReport.Context {
    static let today = Self("today")
}

struct TodayReport: DeviceActivityReportScene {
    let context: DeviceActivityReport.Context = .today
    let content: (Int) -> TodayLine

    func makeConfiguration(representing data: DeviceActivityResults<DeviceActivityData>) async -> Int {
        var seconds: TimeInterval = 0
        for await d in data {
            for await segment in d.activitySegments { seconds += segment.totalActivityDuration }
        }
        return Int(seconds / 60)
    }
}

/// Same look as the other lines under "PER DAY" in the app.
struct TodayLine: View {
    let minutes: Int

    var body: some View {
        let shared = UserDefaults(suiteName: appGroup)
        let goal = Store.load().profile?.goalMin ?? .max
        let scale = max(shared?.integer(forKey: "heroMax") ?? 0, minutes, 1)
        let over = minutes > goal
        HStack(spacing: 10) {
            Text(t("today")).font(.subheadline).frame(width: 64, alignment: .leading)
            GeometryReader { g in
                Capsule()
                    .fill(over ? Color(red: 1, green: 0.71, blue: 0.66) : Color.white.opacity(0.6))
                    .frame(width: max(8, g.size.width * Double(minutes) / Double(scale)))
            }
            .frame(height: 10)
            Text(shortDuration(minutes)).font(.subheadline.weight(.semibold)).frame(width: 70, alignment: .trailing)
        }
        .foregroundStyle(.white)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
