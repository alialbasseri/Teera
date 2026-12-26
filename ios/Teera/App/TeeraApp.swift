import SwiftUI
import AVFoundation
import AuthenticationServices
import UserNotifications
import TeeraKit

/// Teera on the iPhone. The game itself is the same Kotlin code as on Android and Windows
/// (teera/iphone, built into TeeraKit); this only gives it the screen.
@main
struct TeeraApp: App {
    @Environment(\.scenePhase) private var phase
    // Apple hands the device token for notifications to an app delegate.
    @UIApplicationDelegateAdaptor(PushBridge.self) private var push

    init() {
        // Our sounds mix with the player's own music rather than stopping it.
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
        MainKt.useAppleSignIn(starter: AppleSignIn.shared)
        MainKt.useAds(bridge: Ads.shared)
        MainKt.usePush(starter: PushBridge.shared)
        // Item 22: the table on the lock screen and in the Dynamic Island (LiveActivities.swift).
        MainKt.useLiveActivity(bridge: LiveActivities.shared)
        // Item 28: the home-screen widget's pictures (WidgetKitBridge.swift).
        IosWidgetsKt.useWidgetKit(bridge: TeeraWidgets.shared)
    }

    var body: some Scene {
        WindowGroup {
            GameView()
                .ignoresSafeArea(.all)
                .preferredColorScheme(.dark)
                // A room's link: teera://join/CODE
                .onOpenURL { url in MainKt.openLink(link: url.absoluteString) }
                .task {
                    LiveActivities.shared.runChecksIfAsked()
                    TeeraWidgets.shared.runChecksIfAsked()
                }
        }
        .onChange(of: phase) { now in
            MainKt.appInBackground(background: now != .active)
            if now == .active { TeeraWidgets.shared.count() }
        }
    }
}

/// The Kotlin screen, full screen; it keeps clear of the notch and the home bar itself.
struct GameView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

/// Sign in with Apple: Apple's own sheet; its identity token goes to the Kotlin game, which
/// hands it to the server to check with Apple. Name and email come only the first time.
final class AppleSignIn: NSObject, AppleSignInStarter, ASAuthorizationControllerDelegate,
    ASAuthorizationControllerPresentationContextProviding {
    static let shared = AppleSignIn()

    func start() {
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.fullName, .email]
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    func authorizationController(controller: ASAuthorizationController,
                                 didCompleteWithAuthorization authorization: ASAuthorization) {
        guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
              let data = credential.identityToken,
              let token = String(data: data, encoding: .utf8) else {
            MainKt.appleSignInStopped()
            return
        }
        MainKt.appleSignedIn(token: token)
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        MainKt.appleSignInStopped()
    }

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        UIApplication.shared.connectedScenes
            .compactMap { ($0 as? UIWindowScene)?.windows.first { $0.isKeyWindow } }
            .first ?? ASPresentationAnchor()
    }
}

/// Notifications straight from Apple: the player is asked once (Apple's own question), the
/// iPhone registers, and the device token goes to the Kotlin game, which hands it to the
/// server ("apns:" and the hex). A tap opens the room the notification was about.
final class PushBridge: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, PushStarter {
    /// The one Kotlin asks to register; Apple's answers come to the delegate SwiftUI makes.
    static let shared = PushBridge()

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func register() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            guard granted else { return }
            DispatchQueue.main.async { UIApplication.shared.registerForRemoteNotifications() }
        }
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        MainKt.pushTokenArrived(token: deviceToken.map { String(format: "%02x", $0) }.joined())
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {}

    // In the game already: it hears invitations over its own connection, so nothing is shown.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([])
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let code = response.notification.request.content.userInfo["code"] as? String ?? ""
        MainKt.pushOpened(code: code)
        completionHandler()
    }
}
