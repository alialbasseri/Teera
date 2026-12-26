// A one-screen app that only carries an icon option, so the iPhone simulator's home
// screen shows each option at its real size. Built by .github/workflows/icon-preview.yml.
import SwiftUI

@main
struct PreviewApp: App {
    var body: some Scene {
        WindowGroup { Text("طيرة").font(.largeTitle) }
    }
}
