import Foundation

/// "9.8 years", "5 months", "12 days" in the user's language.
func yearsText(_ years: Double) -> String {
    if years >= 1 {
        let f = NumberFormatter()
        f.locale = .current
        f.minimumFractionDigits = 1
        f.maximumFractionDigits = 1
        return t("years_fmt", f.string(from: NSNumber(value: years)) ?? String(format: "%.1f", years))
    }
    if years * 12 >= 1 { return tp("months_n", Int((years * 12).rounded())) }
    return tp("days_n", Int((years * 365).rounded()))
}

/// "2 h 10 m" / "45 m"
func shortDuration(_ minutes: Int) -> String {
    let h = t("unit_h"), m = t("unit_m")
    if minutes < 60 { return "\(minutes) \(m)" }
    if minutes % 60 == 0 { return "\(minutes / 60) \(h)" }
    return "\(minutes / 60) \(h) \(minutes % 60) \(m)"
}

/// "11:12 · Mon 7 Dec" in the user's language.
func timeAndDate(_ date: Date) -> String {
    let f = DateFormatter()
    f.locale = .current
    f.setLocalizedDateFormatFromTemplate("HHmmEEEdMMM")
    return f.string(from: date)
}

func clock(_ date: Date) -> String {
    let f = DateFormatter()
    f.locale = .current
    f.setLocalizedDateFormatFromTemplate("HHmm")
    return f.string(from: date)
}
