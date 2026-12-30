import SwiftUI
import FamilyControls
import ManagedSettings
import DeviceActivity
import UserNotifications

extension DeviceActivityReport.Context {
    static let today = Self("today")
}

struct DashboardView: View {
    @EnvironmentObject var model: AppModel
    @State private var editing: Intention?
    @State private var editingWindow: BlockWindow?
    @State private var showSettings = false
    @State private var now = Date()
    @State private var picking = false
    @State private var trackDraft = FamilyActivitySelection()
    private let timer = Timer.publish(every: 20, on: .main, in: .common).autoconnect()

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                hero
                if !model.state.isTracking && !Demo.on { trackCard.padding(.horizontal, 16) }
                apps.padding(.horizontal, 16)
                windows.padding(.horizontal, 16)
            }
            .padding(.bottom, 32)
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .ignoresSafeArea(edges: .top)
        .onReceive(timer) { now = $0; model.reload() }
        .sheet(item: $editing) { i in
            IntentionEditor(initial: i, isNew: !model.state.intentions.contains { $0.id == i.id })
        }
        .sheet(item: $editingWindow) { w in
            WindowEditor(initial: w, isNew: !model.state.windows.contains { $0.id == w.id })
        }
        .sheet(isPresented: $showSettings) { SettingsView() }
        .familyActivityPicker(isPresented: $picking, selection: $trackDraft)
        .onChange(of: picking) { open in if !open { model.setTracking(trackDraft) } }
        .task {
            if Demo.on {
                if Demo.screen == "editor" { editing = model.state.intentions.first }
                return
            }
            // Ask once for the evening message
            if model.state.recapOn {
                _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
            }
        }
    }

    // MARK: Count screen time

    private var trackCard: some View {
        Card {
            VStack(alignment: .leading, spacing: 8) {
                Text(t("ios_track_title")).font(.headline)
                Text(t("ios_track_body")).font(.subheadline).foregroundStyle(.secondary)
                Button(t("ios_track_choose")) {
                    trackDraft = model.state.track ?? FamilyActivitySelection()
                    picking = true
                }
                .font(.subheadline.weight(.semibold))
                .padding(.top, 4)
            }
            .padding(16)
        }
    }

    // MARK: Hero

    private var hero: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .center) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Intent").font(.title.bold())
                    Text(now.formatted(.dateTime.weekday(.wide).day().month(.wide))).font(.subheadline).opacity(0.75)
                }
                Spacer()
                Button { showSettings = true } label: {
                    Image(systemName: "gearshape.fill").font(.title2).padding(8)
                }
                .accessibilityLabel(t("settings"))
            }
            if let p = model.state.profile {
                life(p).padding(.top, 22)
            }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 20)
        .padding(.top, 64)
        .padding(.bottom, 24)
        .background(heroGradient)
        .clipShape(UnevenRoundedRectangle(bottomLeadingRadius: 32, bottomTrailingRadius: 32, style: .continuous))
    }

    /// Like Android: the bar is your old habit in years, green is what you're taking back now,
    /// the white line is the goal. Without counting it falls back to the goal.
    private func life(_ p: Profile) -> some View {
        let tracking = model.state.isTracking || Demo.on
        let avg = tracking ? ScreenLog.average(since: model.state.trackSince) : nil
        let todayMin = ScreenLog.minutes()
        let before = max(p.yearsBefore, 0.01)
        let back = tracking ? min(max(avg.map { p.yearsBack(at: Double($0)) } ?? 0, 0), before) : min(max(p.yearsBack, 0), before)
        let goalFrac = min(max(p.yearsBack / before, 0), 1)
        let scale = max(p.baselineMin, avg ?? 0, todayMin)
        let daysFreed: Int? = tracking ? avg.map { Int((Double(p.baselineMin - $0) * 365 / 1440).rounded()) } : p.daysFreedPerYear
        let stats = model.state.stats[model.state.day] ?? DayStats()

        return VStack(alignment: .leading, spacing: 10) {
            Text(t("your_life_caps")).font(.caption.weight(.bold)).opacity(0.7)
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading) {
                    Text(tracking && avg == nil ? "–" : yearsText(back)).font(.title2.bold()).foregroundStyle(Color.good)
                    Text(tracking && avg == nil ? t("taken_back_tomorrow") : t("taken_back")).font(.caption).opacity(0.75)
                }
                Spacer()
                VStack(alignment: .trailing) {
                    Text(yearsText(p.yearsBefore)).font(.title2.bold())
                    Text(t("behind_screen_before")).font(.caption).opacity(0.75)
                }
            }
            GeometryReader { g in
                ZStack(alignment: .topLeading) {
                    Capsule().fill(.white.opacity(0.25)).frame(height: 14)
                    Capsule().fill(Color.good).frame(width: g.size.width * back / before, height: 14)
                    if tracking {
                        RoundedRectangle(cornerRadius: 2).fill(.white)
                            .frame(width: 4, height: 22)
                            .offset(x: min(max(g.size.width * goalFrac - 2, 0), g.size.width - 4), y: -4)
                        Text(t("goal_x", yearsText(p.yearsBack))).font(.caption.weight(.bold)).lineLimit(1)
                            .offset(x: min(max(g.size.width * goalFrac - 36, 0), g.size.width - 90), y: 22)
                    }
                }
            }
            .frame(height: tracking ? 40 : 14)
            Divider().overlay(.white.opacity(0.3)).padding(.vertical, 4)
            Text(t("per_day_caps")).font(.caption.weight(.bold)).opacity(0.7)
            bar(t("before"), p.baselineMin, of: scale, color: Color(red: 1, green: 0.71, blue: 0.66))
            if tracking { bar(t("now"), avg, of: scale, color: .white) }
            bar(t("goal"), p.goalMin, of: scale, color: .good)
            if Demo.on {
                bar(t("today"), todayMin, of: scale, color: .white.opacity(0.6))
            } else if tracking {
                // Exact number, drawn by the Report extension (falls back to nothing if Apple has no data yet)
                DeviceActivityReport(.today, filter: DeviceActivityFilter(
                    segment: .daily(during: DateInterval(start: Calendar.current.startOfDay(for: now), end: max(now, Calendar.current.startOfDay(for: now).addingTimeInterval(60)))),
                    users: .all,
                    devices: .init([.iPhone])
                ))
                .frame(height: 22)
                .task(id: scale) { UserDefaults(suiteName: appGroup)?.set(scale, forKey: "heroMax") }
            }
            HStack {
                if let d = daysFreed, d > 0 { Text(t("days_freed", d)).font(.subheadline.weight(.semibold)) }
                Spacer()
                if stats.stopped > 0 { Text("✋ \(stats.stopped) \(t("stopped"))").font(.subheadline).opacity(0.85) }
            }
            .padding(.top, 4)
        }
    }

    private func bar(_ label: String, _ minutes: Int?, of total: Int, color: Color) -> some View {
        HStack(spacing: 10) {
            Text(label).font(.subheadline).frame(width: 64, alignment: .leading)
            GeometryReader { g in
                if let minutes {
                    Capsule().fill(color).frame(width: max(8, g.size.width * Double(minutes) / Double(max(total, 1))))
                }
            }
            .frame(height: 10)
            Text(minutes.map(shortDuration) ?? "–").font(.subheadline.weight(.semibold)).frame(width: 70, alignment: .trailing)
        }
    }

    // MARK: Apps

    private var apps: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(title: t("your_apps"), hint: t("your_apps_hint"), action: t("add")) {
                editing = Intention()
            }
            Card {
                if model.state.intentions.isEmpty {
                    Text(t("choose_apps_empty")).foregroundStyle(.secondary).padding(16)
                }
                ForEach(Array(model.state.intentions.enumerated()), id: \.element.id) { idx, i in
                    if idx > 0 { Divider().padding(.leading, 16) }
                    Button { editing = i } label: { row(i) }.buttonStyle(.plain)
                }
            }
        }
    }

    private func row(_ i: Intention) -> some View {
        HStack(spacing: 12) {
            HStack(spacing: -6) {
                ForEach(Array(i.selection.applicationTokens.prefix(3)), id: \.self) { token in
                    Label(token).labelStyle(.iconOnly).frame(width: 32, height: 32)
                }
                if let demo = Demo.title(i) {
                    Image(systemName: demo.1).font(.title2).foregroundStyle(Color.brand).frame(width: 32, height: 32)
                } else if i.selection.applicationTokens.isEmpty {
                    Image(systemName: "square.grid.2x2.fill").font(.title2).foregroundStyle(Color.brand)
                }
            }
            VStack(alignment: .leading, spacing: 2) {
                if let demo = Demo.title(i) {
                    Text(demo.0).font(.body.weight(.semibold))
                } else if let first = i.selection.applicationTokens.first, i.itemCount == 1 {
                    Label(first).labelStyle(.titleOnly).font(.body.weight(.semibold))
                } else {
                    Text(t("ios_apps_count", i.itemCount)).font(.body.weight(.semibold))
                }
                Text(status(i)).font(.footnote).foregroundStyle(.secondary)
            }
            Spacer()
            if i.streak > 0 {
                Text("🔥 \(i.streak)").font(.subheadline.weight(.semibold)).foregroundStyle(Color.flame)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .contentShape(Rectangle())
    }

    private func status(_ i: Intention) -> String {
        if !Demo.on, let w = model.state.activeWindow { return t("closed_until", timeAndDate(w.endDate())) }
        if i.isOpen, let until = i.openUntil { return t("open_until", clock(until)) }
        if i.left > 0 { return t("left_of", i.left, i.opensPerDay) + " " + t("per_day") }
        return t("closed_until", timeAndDate(Calendar.current.startOfDay(for: Date()).addingTimeInterval(86_400)))
    }

    // MARK: Screen-free time

    private var windows: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(title: t("screen_free"), hint: t("screen_free_hint"), action: t("add")) {
                editingWindow = BlockWindow()
            }
            Card {
                if model.state.windows.isEmpty {
                    Text(t("screen_free_empty")).foregroundStyle(.secondary).padding(16)
                }
                ForEach(Array(model.state.windows.enumerated()), id: \.element.id) { idx, w in
                    if idx > 0 { Divider().padding(.leading, 16) }
                    Button { editingWindow = w } label: {
                        HStack {
                            Image(systemName: "moon.fill").foregroundStyle(Color.brandViolet)
                            Text(w.label).font(.body.weight(.semibold))
                            Spacer()
                            if w.isActive(now) && !Demo.on { Text(t("in_progress")).font(.footnote.weight(.semibold)).foregroundStyle(Color.good) }
                        }
                        .padding(16)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}
