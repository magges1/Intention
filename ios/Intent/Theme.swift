import SwiftUI

extension Color {
    static let brand = Color(red: 0.10, green: 0.24, blue: 1.0)
    static let brandDeep = Color(red: 0.04, green: 0.09, blue: 0.44)
    static let brandViolet = Color(red: 0.48, green: 0.17, blue: 1.0)
    static let good = Color(red: 0.09, green: 0.70, blue: 0.42)
    static let flame = Color(red: 1.0, green: 0.48, blue: 0.10)
}

let heroGradient = LinearGradient(colors: [.brandDeep, .brand, .brandViolet], startPoint: .topLeading, endPoint: .bottomTrailing)

/// White rounded card, like on Android.
struct Card<Content: View>: View {
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 0) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(uiColor: .secondarySystemGroupedBackground))
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

struct SectionHeader: View {
    let title: String
    let hint: String?
    var action: String?
    var onAction: (() -> Void)?

    var body: some View {
        HStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.title3.bold())
                if let hint { Text(hint).font(.footnote).foregroundStyle(.secondary) }
            }
            Spacer()
            if let action, let onAction { Button(action, action: onAction).font(.subheadline.weight(.semibold)) }
        }
        .padding(.horizontal, 4)
    }
}
