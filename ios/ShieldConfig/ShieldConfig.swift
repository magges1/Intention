import ManagedSettings
import ManagedSettingsUI
import UIKit

/// The screen iOS shows instead of a limited app or site.
final class ShieldConfig: ShieldConfigurationDataSource {
    override func configuration(shielding application: Application) -> ShieldConfiguration {
        make { i in application.token.map { i.contains($0) } ?? false }
    }

    override func configuration(shielding application: Application, in category: ActivityCategory) -> ShieldConfiguration {
        make { i in
            (application.token.map { i.contains($0) } ?? false) || (category.token.map { i.contains($0) } ?? false)
        }
    }

    override func configuration(shielding webDomain: WebDomain) -> ShieldConfiguration {
        make { i in webDomain.token.map { i.contains($0) } ?? false }
    }

    override func configuration(shielding webDomain: WebDomain, in category: ActivityCategory) -> ShieldConfiguration {
        make { i in
            (webDomain.token.map { i.contains($0) } ?? false) || (category.token.map { i.contains($0) } ?? false)
        }
    }

    private let brand = UIColor(red: 0.04, green: 0.09, blue: 0.44, alpha: 1)

    private func make(_ matches: (Intention) -> Bool) -> ShieldConfiguration {
        let s = Store.load()
        let title = ShieldConfiguration.Label(text: "Intent", color: .white)

        if let w = s.activeWindow {
            return base(title, t("screen_free_until", timeAndDate(w.endDate())), primary: t("close"), secondary: nil)
        }
        guard let i = s.intentions.first(where: matches) else {
            return base(title, t("blocked_now"), primary: t("close"), secondary: nil)
        }
        var sub = i.left > 0
            ? t("use_opening", t("left_of", i.left, i.opensPerDay) + " " + t("per_day"))
            : t("none_left_until", timeAndDate(Calendar.current.startOfDay(for: Date()).addingTimeInterval(86_400)))
        if i.streak > 0 { sub = t("streak_hold", tp("days_n", i.streak)) + "\n\n" + sub }
        return i.left > 0
            ? base(title, sub, primary: t("open_for", i.sessionMinutes), secondary: t("no_thanks"))
            : base(title, sub, primary: t("close"), secondary: nil)
    }

    private func base(_ title: ShieldConfiguration.Label, _ subtitle: String, primary: String, secondary: String?) -> ShieldConfiguration {
        ShieldConfiguration(
            backgroundBlurStyle: .systemUltraThinMaterialDark,
            backgroundColor: brand,
            icon: UIImage(systemName: "hourglass"),
            title: title,
            subtitle: .init(text: subtitle, color: UIColor(white: 1, alpha: 0.85)),
            primaryButtonLabel: .init(text: primary, color: brand),
            primaryButtonBackgroundColor: .white,
            secondaryButtonLabel: secondary.map { .init(text: $0, color: .white) }
        )
    }
}
