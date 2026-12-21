import Shared
#if canImport(FirebaseCrashlytics)
import FirebaseCrashlytics
#endif

/// Firebase Crashlytics for the shared code. It starts with Firebase (`AppNativePush.start`), and the SDK
/// keeps the Settings switch.
final class AppNativeCrashReports: NativeCrashReports {

    static let shared = AppNativeCrashReports()

    var isEnabled: Bool {
        #if canImport(FirebaseCrashlytics)
        return Crashlytics.crashlytics().isCrashlyticsCollectionEnabled()
        #else
        return false
        #endif
    }

    func setEnabled(enabled: Bool) {
        #if canImport(FirebaseCrashlytics)
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(enabled)
        #endif
    }

    /// Saved now and sent on the next launch, next to the crash report itself.
    func recordKotlinCrash(name: String, message: String, addresses: [KotlinLong]) {
        #if canImport(FirebaseCrashlytics)
        let model = ExceptionModel(name: name, reason: message)
        model.stackTrace = addresses.map { StackFrame(address: UInt(bitPattern: Int($0.int64Value))) }
        Crashlytics.crashlytics().record(exceptionModel: model)
        #endif
    }
}
