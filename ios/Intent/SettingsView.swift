import SwiftUI
import FamilyControls

struct SettingsView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var editAnswers = false
    @State private var picking = false
    @State private var trackDraft = FamilyActivitySelection()

    private var version: String {
        let v = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0"
        let b = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "1"
        return "\(v) (\(b))"
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Button { openSettings() } label: {
                        row(t("language"), Locale.current.localizedString(forLanguageCode: Locale.current.language.languageCode?.identifier ?? "")?.capitalized,
                            hint: t("ios_lang_hint"))
                    }
                    Button { editAnswers = true } label: { row(t("your_answers"), nil, hint: t("your_answers_hint")) }
                }
                Section {
                    Toggle(isOn: Binding(
                        get: { model.state.recapOn },
                        set: { on in model.update { $0.recapOff = on ? nil : true } }
                    )) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(t("evening_recap"))
                            Text(t("evening_recap_hint")).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    Button {
                        trackDraft = model.state.track ?? FamilyActivitySelection()
                        picking = true
                    } label: {
                        row(t("ios_track_setting"), model.state.isTracking ? t("state_on") : t("state_off"), hint: t("ios_track_choose"))
                    }
                }
                Section(t("permissions")) {
                    Button { openSettings() } label: {
                        row(t("ios_st_access"), model.authorized ? t("state_on") : t("state_off"), hint: nil)
                    }
                }
                Section(t("about")) {
                    Link(destination: URL(string: "https://github.com/magges1/Intention/blob/main/PRIVACY.md")!) {
                        row(t("privacy"), nil, hint: nil)
                    }
                    HStack { Text("Intent"); Spacer(); Text(version).foregroundStyle(.secondary) }
                }
            }
            .navigationTitle(t("settings"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t("close")) { dismiss() } } }
            .familyActivityPicker(isPresented: $picking, selection: $trackDraft)
            .onChange(of: picking) { open in if !open { model.setTracking(trackDraft) } }
            .fullScreenCover(isPresented: $editAnswers) {
                OnboardingView(editing: true).environmentObject(model)
            }
        }
    }

    private func row(_ title: String, _ value: String?, hint: String?) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).foregroundStyle(.primary)
                if let hint { Text(hint).font(.footnote).foregroundStyle(.secondary) }
            }
            Spacer()
            if let value { Text(value).foregroundStyle(.secondary) }
            Image(systemName: "chevron.right").font(.footnote).foregroundStyle(.tertiary)
        }
    }

    private func openSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
    }
}
