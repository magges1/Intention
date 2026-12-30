import SwiftUI
import FamilyControls

let minuteOptions = [1, 2, 5, 10, 15, 20, 30, 45, 60]

struct IntentionEditor: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    let initial: Intention
    let isNew: Bool
    @State private var draft: Intention
    @State private var picking = false
    @State private var confirmRemove = false

    init(initial: Intention, isNew: Bool) {
        self.initial = initial
        self.isNew = isNew
        _draft = State(initialValue: initial)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Button { picking = true } label: {
                        HStack {
                            Text(t("ios_choose_apps"))
                            Spacer()
                            Text(Demo.title(draft)?.0 ?? (draft.itemCount == 0 ? "" : t("ios_apps_count", draft.itemCount))).foregroundStyle(.secondary)
                        }
                    }
                }
                Section {
                    Stepper(value: $draft.opensPerDay, in: 1...20) {
                        HStack { Text(t("num_opens")); Spacer(); Text("\(draft.opensPerDay) \(t("per_day"))").foregroundStyle(.secondary) }
                    }
                    Picker(t("duration_per_open"), selection: $draft.sessionMinutes) {
                        ForEach(minuteOptions, id: \.self) { Text(t("minutes_n", $0)).tag($0) }
                    }
                }
                if !isNew && initial.streak > 0 && draft.isLooser(than: initial) {
                    Section { Text(t("loosen_warning", initial.streak)).foregroundStyle(Color.flame) }
                }
                if !isNew {
                    Section {
                        Button(t("remove"), role: .destructive) { confirmRemove = true }
                    }
                }
            }
            .navigationTitle(t("ios_choose_apps"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(t("cancel")) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button(t("save")) { save() }.disabled(draft.itemCount == 0)
                }
            }
            .familyActivityPicker(isPresented: $picking, selection: $draft.selection)
            .alert(t("remove_app_q", t("ios_apps_count", draft.itemCount)), isPresented: $confirmRemove) {
                Button(t("remove"), role: .destructive) { remove() }
                Button(t("cancel"), role: .cancel) {}
            } message: { Text(t("remove_app_body")) }
        }
    }

    private func save() {
        var d = draft
        if !isNew && d.isLooser(than: initial) { d.streakSince = Calendar.current.startOfDay(for: Date()) }
        if !isNew { Blocker.forget(initial) } // selection may have changed
        model.update { s in
            if let idx = s.intentions.firstIndex(where: { $0.id == d.id }) { s.intentions[idx] = d } else { s.intentions.append(d) }
        }
        dismiss()
    }

    private func remove() {
        Blocker.forget(initial)
        model.update { $0.intentions.removeAll { $0.id == initial.id } }
        dismiss()
    }
}

struct WindowEditor: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    let initial: BlockWindow
    let isNew: Bool
    @State private var start: Date
    @State private var end: Date
    @State private var confirmDelete = false

    init(initial: BlockWindow, isNew: Bool) {
        self.initial = initial
        self.isNew = isNew
        _start = State(initialValue: WindowEditor.date(initial.start))
        _end = State(initialValue: WindowEditor.date(initial.end))
    }

    static func date(_ minutes: Int) -> Date {
        Calendar.current.date(bySettingHour: minutes / 60, minute: minutes % 60, second: 0, of: Date()) ?? Date()
    }

    static func minutes(_ d: Date) -> Int {
        let c = Calendar.current.dateComponents([.hour, .minute], from: d)
        return (c.hour ?? 0) * 60 + (c.minute ?? 0)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    DatePicker(t("start"), selection: $start, displayedComponents: .hourAndMinute)
                    DatePicker(t("end"), selection: $end, displayedComponents: .hourAndMinute)
                } footer: { Text(t("screen_free_hint")) }
                if !isNew {
                    Section { Button(t("delete"), role: .destructive) { confirmDelete = true } }
                }
            }
            .navigationTitle(t("screen_free"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(t("cancel")) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button(t("save")) { save() } }
            }
            .alert(t("delete_block_q", initial.label), isPresented: $confirmDelete) {
                Button(t("delete"), role: .destructive) { delete() }
                Button(t("cancel"), role: .cancel) {}
            } message: { Text(t("delete_block_body")) }
        }
    }

    private func save() {
        var w = initial
        w.start = WindowEditor.minutes(start)
        w.end = WindowEditor.minutes(end)
        guard w.start != w.end else { return }
        model.update { s in
            if let idx = s.windows.firstIndex(where: { $0.id == w.id }) { s.windows[idx] = w } else { s.windows.append(w) }
        }
        dismiss()
    }

    private func delete() {
        Blocker.forget(initial)
        model.update { s in
            s.windows.removeAll { $0.id == initial.id }
            // Loosening: all streaks start over, like on Android
            for i in s.intentions.indices { s.intentions[i].streakSince = Calendar.current.startOfDay(for: Date()) }
        }
        dismiss()
    }
}
