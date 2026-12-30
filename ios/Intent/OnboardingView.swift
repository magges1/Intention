import SwiftUI

/// Four questions, the maths, then Screen Time access.
struct OnboardingView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    var startAtAccess = false
    var editing = false
    var demoStep: Int?

    @State private var step = 0
    @State private var age = 30.0
    @State private var baseline = 240.0
    @State private var goal = 120.0

    private var profile: Profile { Profile(age: Int(age), baselineMin: Int(baseline), goalMin: Int(goal)) }
    private var lastStep: Int { editing ? 5 : 6 }

    var body: some View {
        ZStack {
            heroGradient.ignoresSafeArea()
            VStack(alignment: .leading, spacing: 16) {
                Spacer()
                content
                Spacer()
                HStack {
                    if step > 0 && !(startAtAccess && step == 6) {
                        Button(t("back")) { withAnimation { step -= 1 } }.foregroundStyle(.white.opacity(0.8))
                    }
                    Spacer()
                    Button { next() } label: {
                        Text(buttonText).font(.headline).padding(.horizontal, 28).padding(.vertical, 14)
                    }
                    .background(.white, in: Capsule())
                    .foregroundStyle(Color.brandDeep)
                }
            }
            .padding(24)
            .foregroundStyle(.white)
        }
        .onAppear {
            if let p = model.state.profile {
                age = Double(p.age); baseline = Double(p.baselineMin); goal = Double(p.goalMin)
            }
            if startAtAccess { step = 6 }
            if let s = demoStep { step = s }
        }
    }

    private var buttonText: String {
        switch step {
        case 0: return t("start")
        case 3: return t("ob_whatnow")
        case 5: return editing ? t("save") : t("next")
        case 6: return t("ob_get_started")
        default: return t("next")
        }
    }

    private func next() {
        if step == 5 {
            model.update { $0.profile = profile }
            if editing { dismiss(); return }
        }
        if step == 6 {
            Task { await model.requestAuthorization() }
            return
        }
        withAnimation { step = min(step + 1, lastStep) }
    }

    @ViewBuilder private var content: some View {
        switch step {
        case 0:
            heading(t("ob_q0_title"))
            para(t("ob_q0_body"))
        case 1:
            heading(t("ob_age"))
            big(t("age_years", Int(age)))
            Slider(value: $age, in: 10...90, step: 1).tint(.white)
        case 2:
            heading(t("ob_time_q"))
            big(shortDuration(Int(baseline)))
            Slider(value: $baseline, in: 30...600, step: 15).tint(.white)
        case 3:
            para(t("ob_result_plain"))
            big(yearsText(profile.yearsBefore))
            para(t("ob_result_tail", Profile.percentOfAwake(Int(baseline))))
        case 4:
            heading(t("ob_goal_q"))
            para(t("ob_from", shortDuration(Int(baseline))))
            big(shortDuration(Int(goal)))
            Slider(value: $goal, in: 15...max(30, baseline), step: 15).tint(.white)
                .onAppear { goal = min(goal, max(30, baseline)) }
        case 5:
            para(t("ob_final_pre"))
            big(yearsText(profile.yearsBack))
            para(t("ob_final_post"))
        default:
            heading(t("ios_allow_title"))
            para(t("ios_allow_body"))
        }
    }

    private func heading(_ s: String) -> some View { Text(s).font(.largeTitle.bold()) }
    private func para(_ s: String) -> some View { Text(s).font(.title3).foregroundStyle(.white.opacity(0.85)) }
    private func big(_ s: String) -> some View { Text(s).font(.system(size: 56, weight: .bold, design: .rounded)) }
}
