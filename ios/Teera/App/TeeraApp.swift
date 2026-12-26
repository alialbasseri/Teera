import SwiftUI
import AVFoundation
import AuthenticationServices
import TeeraKit

/// Teera on the iPhone. The game itself is the same Kotlin code as on Android and Windows
/// (teera/iphone, built into TeeraKit); this only gives it the screen.
@main
struct TeeraApp: App {
    @Environment(\.scenePhase) private var phase
    /// Full screen as the player chose it in the game (item 17).
    @StateObject private var fullScreen = FullScreenState.shared

    init() {
        // Our sounds mix with the player's own music rather than stopping it.
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
        MainKt.useAppleSignIn(starter: AppleSignIn.shared)
        MainKt.useAds(bridge: Ads.shared)
        MainKt.useFullScreen(listener: FullScreenState.shared)
    }

    var body: some Scene {
        WindowGroup {
            GameView()
                .ignoresSafeArea(.all)
                .preferredColorScheme(.dark)
                // Full screen (item 17): no clock strip, and the home line hides until a swipe.
                .statusBarHidden(fullScreen.on)
                .persistentSystemOverlays(fullScreen.on ? .hidden : .automatic)
                // A room's link: teera://join/CODE
                .onOpenURL { url in MainKt.openLink(link: url.absoluteString) }
        }
        .onChange(of: phase) { now in
            MainKt.appInBackground(background: now != .active)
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

/// The game's full screen choice, for SwiftUI to follow (the game tells it on start and on each change).
final class FullScreenState: NSObject, ObservableObject, FullScreenListener {
    static let shared = FullScreenState()
    @Published var on = false

    func changed(on: Bool) {
        DispatchQueue.main.async { self.on = on }
    }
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
