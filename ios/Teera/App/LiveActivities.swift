import ActivityKit
import SwiftUI
import UIKit
import TeeraKit

/// Item 22: the Kotlin game hands the table's state over here while the app goes out of sight
/// at a table (LiveActivityBridge in Main.kt); this starts, updates and ends Teera's Live
/// Activity. Its push address goes to the server ("apnsla:"), so the score and the turn keep
/// coming once iOS has put the app to sleep (ApnsSender.sendLive).
final class LiveActivities: NSObject, LiveActivityBridge {
    static let shared = LiveActivities()

    func enabled() -> Bool {
        guard #available(iOS 16.2, *) else { return false }
        return ActivityAuthorizationInfo().areActivitiesEnabled
    }

    func show(kind: String, us: Int32, them: Int32, target: Int32, name: String, endsAt: Double,
              seated: Int32, won: Bool, room: String, label: String, teamA: String, teamB: String) {
        guard #available(iOS 16.2, *) else { return }
        let state = TeeraLiveAttributes.ContentState(
            kind: kind, us: Int(us), them: Int(them), target: Int(target), name: name,
            endsAt: endsAt, seated: Int(seated), won: won,
            label: label.isEmpty ? nil : label, teamA: teamA.isEmpty ? nil : teamA, teamB: teamB.isEmpty ? nil : teamB)
        let content = ActivityContent(state: state, staleDate: Date().addingTimeInterval(15 * 60))
        Task {
            if let current = Activity<TeeraLiveAttributes>.activities.first(where: { $0.attributes.room == room }) {
                if kind == "over" || kind == "watched" {
                    await current.end(content, dismissalPolicy: .after(Date().addingTimeInterval(10 * 60)))
                } else {
                    await current.update(content)
                }
                return
            }
            // Another table's, left over: gone at once.
            for old in Activity<TeeraLiveAttributes>.activities {
                await old.end(nil, dismissalPolicy: .immediate)
            }
            guard kind != "over", kind != "watched", ActivityAuthorizationInfo().areActivitiesEnabled else { return }
            do {
                let activity = try Activity.request(
                    attributes: TeeraLiveAttributes(room: room), content: content, pushType: .token)
                Task {
                    for await token in activity.pushTokenUpdates {
                        let hex = token.map { String(format: "%02x", $0) }.joined()
                        await MainActor.run { MainKt.liveActivityTokenArrived(token: hex) }
                    }
                }
            } catch {
                // Switched off for Teera, or too many at once: the table stays in the app only.
                LiveActivities.note("request failed: \(error)")
            }
        }
    }

    /** For the checks (-teeraLiveCheck): what happened, in the app's Documents as live-debug.txt. */
    static func note(_ line: String) {
        guard ProcessInfo.processInfo.arguments.contains("-teeraLiveCheck") else { return }
        let file = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("live-debug.txt")
        let old = (try? String(contentsOf: file, encoding: .utf8)) ?? ""
        try? (old + line + "\n").write(to: file, atomically: true, encoding: .utf8)
    }

    func clear() {
        guard #available(iOS 16.2, *) else { return }
        Task {
            for activity in Activity<TeeraLiveAttributes>.activities {
                await activity.end(nil, dismissalPolicy: .immediate)
            }
        }
    }

    func openSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
    }

    /// For the checks on GitHub's Mac (ios-build.yml): the cards as Apple would draw them,
    /// saved as pictures in the app's Documents, and one Live Activity started to be seen
    /// in the simulator's Dynamic Island. Only with the launch argument -teeraLiveCheck.
    @MainActor
    func runChecksIfAsked() {
        guard #available(iOS 16.2, *) else { return }
        runChecks()
    }

    @available(iOS 16.2, *)
    @MainActor
    private func runChecks() {
        guard ProcessInfo.processInfo.arguments.contains("-teeraLiveCheck") else { return }
        let samples: [(String, TeeraLiveAttributes.ContentState)] = [
            ("mine", .init(kind: "mine", us: 87, them: 60, target: 151, name: "", endsAt: Date().addingTimeInterval(25).timeIntervalSince1970, seated: 0, won: false)),
            ("wait", .init(kind: "wait", us: 87, them: 60, target: 151, name: "سارة", endsAt: 0, seated: 0, won: false)),
            ("lobby", .init(kind: "lobby", us: 0, them: 0, target: 0, name: "", endsAt: 0, seated: 3, won: false)),
            ("over", .init(kind: "over", us: 151, them: 120, target: 151, name: "", endsAt: 0, seated: 0, won: true)),
            ("streak", .init(kind: "streak", us: 12, them: 0, target: 0, name: "", endsAt: Date().addingTimeInterval(3 * 3600 + 1200).timeIntervalSince1970, seated: 0, won: false)),
            ("watch", .init(kind: "watch", us: 96, them: 74, target: 151, name: "", endsAt: 0, seated: 0, won: false,
                            label: "بطولة الأسبوع · النهائي", teamA: "علي وسارة", teamB: "عمر ونور")),
        ]
        let folder = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        for (name, state) in samples {
            for (part, view) in [("lock", AnyView(TeeraLiveLockScreen(state: state).frame(width: 360))),
                                 ("island", AnyView(TeeraLiveExpanded(state: state).padding(16).frame(width: 370).background(Color.black)))] {
                let renderer = ImageRenderer(content: view)
                renderer.scale = 3
                if let data = renderer.uiImage?.pngData() {
                    try? data.write(to: folder.appendingPathComponent("live-\(part)-\(name).png"))
                }
            }
        }
        if #available(iOS 16.2, *) {
            LiveActivities.note("enabled=\(ActivityAuthorizationInfo().areActivitiesEnabled) frequentPushes=\(ActivityAuthorizationInfo().frequentPushesEnabled)")
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 8) {
            LiveActivities.note("activities after 8s: \(Activity<TeeraLiveAttributes>.activities.count)")
        }
        let wait = samples[1].1
        show(kind: wait.kind, us: Int32(wait.us), them: Int32(wait.them), target: Int32(wait.target), name: wait.name,
             endsAt: 0, seated: 0, won: false, room: "KHAN", label: "", teamA: "", teamB: "")
    }
}
