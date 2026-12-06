import Shared
import SwiftUI

/// The status bar and the home indicator for the shared code: SwiftUI owns them, so `ContentView` hides them
/// while `hidden` (the full-screen photo viewer is open).
final class AppSystemBars: ObservableObject, NativeSystemBars {

    static let shared = AppSystemBars()

    @Published private(set) var hidden = false

    func setHidden(hidden: Bool) {
        DispatchQueue.main.async { self.hidden = hidden }
    }
}
