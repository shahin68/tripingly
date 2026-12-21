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
            crashReports: AppNativeCrashReports.shared
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}