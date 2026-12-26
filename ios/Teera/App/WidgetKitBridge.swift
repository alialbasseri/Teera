import Foundation
import WidgetKit
import TeeraKit

/// Item 28: the app's side of Teera's home-screen widget. The Kotlin game draws the widget's
/// pictures (IosWidgets.kt) into the app group's folder, which the widget extension also reads
/// (TeeraHomeWidget.swift); this hands it that folder, asks WidgetKit to read again, and counts
/// the Teera widgets on the home and lock screens, for the dinars given once for adding one.
final class TeeraWidgets: NSObject, WidgetKitBridge {
    static let shared = TeeraWidgets()
    static let group = "group.com.teera.ios"
    static let kinds: Set<String> = ["TeeraHomeCafe", "TeeraHomeFelt", "TeeraHomeMedallion", "TeeraFriend", "TeeraLock"]

    func folder() -> String {
        if let url = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: TeeraWidgets.group) {
            return url.appendingPathComponent("Widget", isDirectory: true).path
        }
        // An unsigned build has no app group. The build machine's checks draw into Documents instead.
        if ProcessInfo.processInfo.arguments.contains("-teeraWidgetCheck") {
            return FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
                .appendingPathComponent("widget-check", isDirectory: true).path
        }
        return ""
    }

    func reload() {
        WidgetCenter.shared.reloadAllTimelines()
    }

    /// Asked each time the app comes to the front: the player may have just added one.
    func count() {
        WidgetCenter.shared.getCurrentConfigurations { result in
            guard case .success(let widgets) = result else { return }
            let n = widgets.filter { TeeraWidgets.kinds.contains($0.kind) }.count
            DispatchQueue.main.async { IosWidgetsKt.widgetsChanged(count: Int32(n)) }
        }
    }

    /// The checks (-teeraWidgetCheck): a set day drawn at once.
    func runChecksIfAsked() {
        guard ProcessInfo.processInfo.arguments.contains("-teeraWidgetCheck") else { return }
        IosWidgetsKt.widgetCheck()
    }
}
