import SwiftUI
import WidgetKit

/// Item 28: Teera's home-screen and lock-screen widgets on the iPhone. The game draws each face's
/// picture itself (IosWidgets.kt: the same drawing as Android's widget) and leaves them, with
/// widget.json, in the app group's folder; this shows the right one at its time. The evening's
/// and the last hour's minutes tick live over the picture with the system's own timer. The three
/// looks are three widgets in the gallery (أ الكهوة، ب الطاولة، ج الوسام), so each widget on the
/// home screen keeps the look the player picked there.

enum TeeraWidgetFolder {
    static let group = "group.com.teera.ios"

    static var url: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?
            .appendingPathComponent("Widget", isDirectory: true)
    }
}

// MARK: - What the game wrote (WkManifest in IosWidgets.kt)

struct WkRect: Codable, Hashable {
    var l: CGFloat
    var t: CGFloat
    var w: CGFloat
    var h: CGFloat
    var centred: Bool? = false
}

struct WkPicture: Codable, Hashable {
    var file: String
    var w: CGFloat
    var h: CGFloat
    var line: WkRect? = nil
    var main: WkRect? = nil
    var people: WkRect? = nil
}

struct WkEntry: Codable, Hashable {
    var at: Double
    var face: String
    var countdownTo: Double? = 0
    var streak: Int
    var title: String
    var line: String
    var ring: Double
    var pictures: [String: WkPicture]
}

struct WkFriend: Codable, Hashable {
    var id: String
    var name: String
    var pictures: [String: WkPicture]
}

struct WkManifest: Codable {
    var written: Double
    var entries: [WkEntry]
    var friend: WkFriend? = nil
    var lookDefault: String

    static func read() -> WkManifest? {
        guard let url = TeeraWidgetFolder.url?.appendingPathComponent("widget.json"),
              let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(WkManifest.self, from: data)
    }
}

// MARK: - The timeline

struct TeeraWidgetEntry: TimelineEntry {
    let date: Date
    /// nil: the game has not drawn anything yet (never opened since installing, or no app group).
    let face: WkEntry?
    let friend: WkFriend?
}

struct TeeraWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> TeeraWidgetEntry {
        TeeraWidgetEntry(date: Date(), face: nil, friend: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (TeeraWidgetEntry) -> Void) {
        let manifest = WkManifest.read()
        let now = Date()
        let face = manifest?.entries.last(where: { Date(timeIntervalSince1970: $0.at) <= now }) ?? manifest?.entries.first
        completion(TeeraWidgetEntry(date: now, face: face, friend: manifest?.friend))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TeeraWidgetEntry>) -> Void) {
        let now = Date()
        guard let manifest = WkManifest.read(), !manifest.entries.isEmpty else {
            completion(Timeline(entries: [TeeraWidgetEntry(date: now, face: nil, friend: nil)], policy: .never))
            return
        }
        var entries: [TeeraWidgetEntry] = []
        for (i, e) in manifest.entries.enumerated() {
            let start = Date(timeIntervalSince1970: e.at)
            let next = i + 1 < manifest.entries.count ? Date(timeIntervalSince1970: manifest.entries[i + 1].at) : Date.distantFuture
            if next <= now { continue }
            entries.append(TeeraWidgetEntry(date: max(start, now), face: e, friend: manifest.friend))
        }
        if entries.isEmpty, let last = manifest.entries.last {
            entries.append(TeeraWidgetEntry(date: now, face: last, friend: manifest.friend))
        }
        // The game draws the next day when it is next opened or closed; WidgetKit keeps the last face till then.
        completion(Timeline(entries: entries, policy: .never))
    }
}

// MARK: - The views

/// The widget's picture over the whole widget, whatever its size on this iPhone; on iOS 17 and later
/// as the widget's background, so the system's margins do not shrink it.
private extension View {
    @ViewBuilder
    func teeraFill<Back: View>(_ back: Back) -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            self.containerBackground(for: .widget) { back }
        } else {
            self.background(back)
        }
    }
}

/// One drawn picture, with the live timer and the tap places laid where the game drew them.
struct TeeraPictureView: View {
    let picture: WkPicture
    let entry: WkEntry?
    let date: Date
    let linkButtons: Bool

    var body: some View {
        GeometryReader { geo in
            let k = max(geo.size.width / picture.w, geo.size.height / picture.h)
            let dx = (geo.size.width - picture.w * k) / 2
            let dy = (geo.size.height - picture.h * k) / 2
            ZStack(alignment: .topLeading) {
                if let image = load(picture.file) {
                    Image(uiImage: image).resizable().interpolation(.high)
                        .frame(width: picture.w * k, height: picture.h * k)
                        .offset(x: dx, y: dy)
                } else {
                    TeeraWidgetEmpty()
                }
                if let entry, let line = picture.line, let until = entry.countdownTo, until > date.timeIntervalSince1970 {
                    countdown(entry: entry, until: Date(timeIntervalSince1970: until), k: k)
                        .frame(width: line.w * k, height: line.h * k, alignment: line.centred == true ? .center : .trailing)
                        .offset(x: dx + line.l * k, y: dy + line.t * k)
                }
                if linkButtons, let entry {
                    if let main = picture.main {
                        Link(destination: URL(string: entry.face == "friends" ? "teera://people" : "teera://widget/\(entry.face)-button")!) {
                            Color.clear.contentShape(Rectangle())
                        }
                        .frame(width: main.w * k, height: main.h * k)
                        .offset(x: dx + main.l * k, y: dy + main.t * k)
                    }
                    if let people = picture.people {
                        Link(destination: URL(string: "teera://people")!) { Color.clear.contentShape(Rectangle()) }
                            .frame(width: people.w * k, height: people.h * k)
                            .offset(x: dx + people.l * k, y: dy + people.t * k)
                    }
                }
            }
        }
    }

    /// «باقي 23:41 على 12 يوم», ticking by itself (Text with a timer is redrawn by iOS, not by us).
    private func countdown(entry: WkEntry, until: Date, k: CGFloat) -> some View {
        let tint = entry.face == "last_hour" ? Color(red: 0xFF / 255, green: 0xE9 / 255, blue: 0xD6 / 255) : TeeraInk.parchment
        return (Text("باقي ") + Text(timerInterval: date...max(date, until), countsDown: true) + Text(" على \(entry.streak) يوم"))
            .font(TeeraInk.messiri(13 * k, bold: false))
            .foregroundColor(tint)
            .monospacedDigit()
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .environment(\.layoutDirection, .rightToLeft)
    }

    private func load(_ file: String) -> UIImage? {
        guard let url = TeeraWidgetFolder.url?.appendingPathComponent(file) else { return nil }
        return UIImage(contentsOfFile: url.path)
    }
}

/// Before the game has drawn anything: the game's mark and a word to open it.
struct TeeraWidgetEmpty: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: [TeeraInk.railTop, TeeraInk.railFoot], startPoint: .top, endPoint: .bottom)
            VStack(spacing: 8) {
                Image("TeeraMark").resizable().scaledToFit().frame(width: 44, height: 44)
                Text("افتح طيرة مرة وحدة").font(TeeraInk.messiri(13, bold: false)).foregroundColor(TeeraInk.goldLit)
            }
        }
    }
}

struct TeeraHomeView: View {
    let entry: TeeraWidgetEntry
    let look: String
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let size = family == .systemSmall ? "small" : "medium"
        let picture = entry.face?.pictures["\(look)-\(size)"]
        Color.clear
            .teeraFill(Group {
                if let picture {
                    TeeraPictureView(picture: picture, entry: entry.face, date: entry.date, linkButtons: family != .systemSmall)
                } else {
                    TeeraWidgetEmpty()
                }
            })
            .widgetURL(URL(string: "teera://widget/\(entry.face?.face ?? "open")"))
            .accessibilityLabel(Text(entry.face.map { "\($0.title). \($0.line)" } ?? "طيرة"))
    }
}

struct TeeraFriendView: View {
    let entry: TeeraWidgetEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let picture = entry.friend?.pictures[family == .systemSmall ? "small" : "medium"]
        Color.clear
            .teeraFill(Group {
                if let picture {
                    TeeraPictureView(picture: picture, entry: nil, date: entry.date, linkButtons: false)
                } else {
                    TeeraWidgetEmpty()
                }
            })
            .widgetURL(URL(string: "teera://friend/\(entry.friend?.id ?? "")"))
    }
}

/// The lock screen: the run of days in a ring that empties as midnight comes, and a line of words,
/// in the system's own colours (the lock screen tints every widget).
struct TeeraLockView: View {
    let entry: TeeraWidgetEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let e = entry.face
        Group {
            switch family {
            case .accessoryCircular:
                ZStack {
                    Circle().stroke(Color.white.opacity(0.25), lineWidth: 5)
                    Circle().trim(from: 0, to: CGFloat(e?.ring ?? 1))
                        .stroke(Color.white, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    Text("🔥\(e?.streak ?? 0)").font(TeeraInk.messiri(15)).minimumScaleFactor(0.6)
                }
                .padding(2)
            case .accessoryInline:
                Text("🔥 \(e?.streak ?? 0) · \(e?.title ?? "طيرة")")
            default:
                VStack(alignment: .leading, spacing: 2) {
                    Text("طيرة · \(e?.title ?? "")").font(TeeraInk.messiri(14)).lineLimit(1)
                    if let until = e?.countdownTo, until > entry.date.timeIntervalSince1970 {
                        (Text("باقي ") + Text(timerInterval: entry.date...Date(timeIntervalSince1970: until), countsDown: true))
                            .font(TeeraInk.messiri(13, bold: false)).monospacedDigit().lineLimit(1)
                    } else {
                        Text(e?.line ?? "افتح طيرة").font(TeeraInk.messiri(13, bold: false)).lineLimit(1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .environment(\.layoutDirection, .rightToLeft)
        .teeraFill(Color.clear)
        .widgetURL(URL(string: "teera://widget/\(e?.face ?? "open")"))
    }
}

// MARK: - The widgets in the gallery

struct TeeraHomeCafe: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TeeraHomeCafe", provider: TeeraWidgetProvider()) { TeeraHomeView(entry: $0, look: "cafe") }
            .configurationDisplayName("طيرة · الكهوة")
            .description("سلسلتك وأصحابك ودورك، بلمحة، على خشب الكهوة.")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct TeeraHomeFelt: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TeeraHomeFelt", provider: TeeraWidgetProvider()) { TeeraHomeView(entry: $0, look: "felt") }
            .configurationDisplayName("طيرة · الطاولة")
            .description("سلسلتك وأصحابك ودورك، بلمحة، على جوخ الطاولة.")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct TeeraHomeMedallion: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TeeraHomeMedallion", provider: TeeraWidgetProvider()) { TeeraHomeView(entry: $0, look: "medallion") }
            .configurationDisplayName("طيرة · الوسام")
            .description("سلسلتك وأصحابك ودورك، بلمحة، حول وسام طيرة.")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct TeeraFriendWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TeeraFriend", provider: TeeraWidgetProvider()) { TeeraFriendView(entry: $0) }
            .configurationDisplayName("طيرة · صديقك")
            .description("صديقك: سلسلته وإذا هو أونلاين، وتحداه بلمسة.")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct TeeraLockWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TeeraLock", provider: TeeraWidgetProvider()) { TeeraLockView(entry: $0) }
            .configurationDisplayName("طيرة · شاشة القفل")
            .description("سلسلتك والوقت الباقي لنص الليل.")
            .supportedFamilies([.accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}
