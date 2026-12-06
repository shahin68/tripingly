import UIKit
import SwiftUI
import Shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController(
            nativeSignIn: AppNativeSignIn.shared,
            googleMaps: AppGoogleMapsSdk.shared,
            push: AppNativePush.shared,
            purchases: AppNativePurchases.shared,
            systemBars: AppSystemBars.shared
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    @ObservedObject private var systemBars = AppSystemBars.shared

    var body: some View {
        ComposeView()
            .ignoresSafeArea()
            // The full-screen photo viewer shows the photo alone.
            .statusBarHidden(systemBars.hidden)
            .persistentSystemOverlays(systemBars.hidden ? .hidden : .automatic)
    }
}