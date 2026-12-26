import ActivityKit
import SwiftUI

/// Item 22: the table on the iPhone's lock screen and in the Dynamic Island (Live Activity).
/// Shared by the app (which starts it, and draws its pictures for the checks) and the widget
/// extension TeeraLive (which Apple asks to draw it). The state's names are the ones the server
/// sends in a Live Activity push (ApnsSender.sendLive) and the Kotlin game hands over
/// (LiveActivityBridge in Main.kt).
@available(iOS 16.1, *)
struct TeeraLiveAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        /// "mine", "wait", "between", "over" or "lobby" (LiveState.kt).
        var kind: String
        var us: Int
        var them: Int
        var target: Int
        /// Whose turn it is, or the room's name in the lobby.
        var name: String
        /// This player's turn: when its time runs out, in seconds since 1970 (0: no clock).
        var endsAt: Double
        /// The lobby: chairs taken, out of four.
        var seated: Int
        var won: Bool
        /// The cup's final (kinds "watch" and "watched"): the cup and round, and the two pairs.
        var label: String? = nil
        var teamA: String? = nil
        var teamB: String? = nil
    }

    /// The room's code, so a tap opens that table.
    var room: String
}

/// Teera's own colours (DESIGN-RULES.md section 2).
enum TeeraInk {
    static let railTop = Color(red: 0x55 / 255, green: 0x37 / 255, blue: 0x1F / 255)
    static let rail = Color(red: 0x3A / 255, green: 0x26 / 255, blue: 0x16 / 255)
    static let railFoot = Color(red: 0x1E / 255, green: 0x13 / 255, blue: 0x09 / 255)
    static let brass = Color(red: 0xD9 / 255, green: 0xB1 / 255, blue: 0x66 / 255)
    static let brassDim = Color(red: 0x8A / 255, green: 0x6A / 255, blue: 0x2A / 255)
    static let goldLit = Color(red: 0xF0 / 255, green: 0xD7 / 255, blue: 0x9A / 255)
    static let parchment = Color(red: 0xFB / 255, green: 0xF7 / 255, blue: 0xEF / 255)
    static let muted = Color(red: 0xA7 / 255, green: 0x92 / 255, blue: 0x74 / 255)
    static let behind = Color(red: 0xE8 / 255, green: 0x90 / 255, blue: 0x7F / 255)
    static let playable = Color(red: 0x8D / 255, green: 0xE8 / 255, blue: 0xA8 / 255)
    static let goldTop = Color(red: 0xFF / 255, green: 0xF0 / 255, blue: 0xC2 / 255)
    static let goldMid = Color(red: 0xE8 / 255, green: 0xC0 / 255, blue: 0x6A / 255)
    static let goldDeep = Color(red: 0xA6 / 255, green: 0x7C / 255, blue: 0x2E / 255)
    static let goldShadow = Color(red: 0x4A / 255, green: 0x2E / 255, blue: 0x16 / 255)

    static func messiri(_ size: CGFloat, bold: Bool = true) -> Font {
        .custom(bold ? "TeeraMessiri-Bold" : "TeeraMessiri-Medium", size: size)
    }
}

/// The words, as LiveState.kt says them on Android.
@available(iOS 16.1, *)
extension TeeraLiveAttributes.ContentState {
    var title: String {
        switch kind {
        case "mine": return "دورك هسه!"
        case "wait": return name.isEmpty ? "دور اللاعب" : "دور \(name)"
        case "between": return "بين اللعبات"
        case "over": return won ? "فزنا! مبروك" : "خلصت اللعبة"
        case "lobby": return "ننتظر اللاعبين · \(seated) من 4"
        case "streak": return "سلسلتك \(us) يوم بخطر 🔥"
        case "watch": return ((label ?? "").isEmpty ? "النهائي" : label!) + " · لايف"
        case "watched": return ((won ? teamA : teamB) ?? "الفائزين") + " فازوا بالنهائي 🏆"
        default: return "طيرة"
        }
    }

    var line: String {
        switch kind {
        case "lobby": return "أول ما تكمل الطاولة تبدي اللعبة"
        case "over": return "إحنا \(us) · هم \(them)"
        case "streak": return "ادخل قبل نص الليل حتى ما تنقطع"
        case "watch": return "\(teamA ?? "الأولى") \(us) · \(teamB ?? "الثانية") \(them) · لـ \(target)"
        case "watched": return "\(teamA ?? "الأولى") \(us) · \(teamB ?? "الثانية") \(them)"
        default: return "إحنا \(us) · هم \(them) · لـ \(target)"
        }
    }

    var chip: String {
        switch kind {
        case "mine": return "دورك"
        case "over": return won ? "فزنا" : "خلصت"
        case "lobby": return "\(seated)/4"
        case "watched": return "🏆"
        default: return "\(us)-\(them)"
        }
    }

    /// This player's turn with a clock running: the time it runs out.
    var deadline: Date? {
        guard kind == "mine" || kind == "streak", endsAt > 0 else { return nil }
        let end = Date(timeIntervalSince1970: endsAt)
        return end > Date() ? end : nil
    }
}

/// «طيرة» in the game's gold, with its brown shadow (Home3.kt GoldLogo).
struct TeeraLiveName: View {
    var size: CGFloat
    var body: some View {
        ZStack {
            Text("طيرة").font(.custom("ArefRuqaa-Bold", size: size)).foregroundColor(TeeraInk.goldShadow)
                .offset(y: max(1, size / 20))
            Text("طيرة").font(.custom("ArefRuqaa-Bold", size: size))
                .foregroundStyle(LinearGradient(colors: [TeeraInk.goldTop, TeeraInk.goldMid, TeeraInk.goldDeep], startPoint: .top, endPoint: .bottom))
        }
    }
}

/// The game's icon (the six-six on the rosette), small.
struct TeeraLiveMark: View {
    var size: CGFloat
    var body: some View {
        Image("TeeraMark").resizable().scaledToFit().frame(width: size, height: size)
            .clipShape(RoundedRectangle(cornerRadius: size * 0.22, style: .continuous))
    }
}

/// Our score's way to the target, with a mark where the other team is; in the lobby, four chairs.
@available(iOS 16.1, *)
struct TeeraLiveBar: View {
    var state: TeeraLiveAttributes.ContentState
    var body: some View {
        if state.kind == "lobby" {
            HStack(spacing: 6) {
                ForEach(0..<4, id: \.self) { i in
                    Capsule().fill(i < state.seated ? TeeraInk.brass : TeeraInk.brassDim.opacity(0.45)).frame(height: 6)
                }
            }
        } else {
            // Drawn from the right, as the table reads: our gold grows leftwards, their mark sits at their score.
            GeometryReader { box in
                let target = CGFloat(max(state.target, 1))
                let ours = min(CGFloat(state.us) / target, 1)
                let theirs = min(CGFloat(state.them) / target, 1)
                let w = box.size.width
                ZStack {
                    Capsule().fill(TeeraInk.brassDim.opacity(0.45)).frame(width: w, height: 6)
                        .position(x: w / 2, y: 5)
                    Capsule().fill(TeeraInk.brass).frame(width: max(6, w * ours), height: 6)
                        .position(x: w - max(6, w * ours) / 2, y: 5)
                    if state.them > 0 {
                        Circle().fill(TeeraInk.behind).frame(width: 10, height: 10)
                            .position(x: min(max(5, w - w * theirs), w - 5), y: 5)
                    }
                }
            }
            .frame(height: 10)
            .environment(\.layoutDirection, .leftToRight)
        }
    }
}

/// What it says on the right: the turn's clock, or the few letters.
@available(iOS 16.1, *)
struct TeeraLiveClock: View {
    var state: TeeraLiveAttributes.ContentState
    var size: CGFloat
    var body: some View {
        if let end = state.deadline {
            Text(timerInterval: Date()...end, countsDown: true)
                .font(TeeraInk.messiri(size)).monospacedDigit()
                .foregroundColor(TeeraInk.goldLit)
                .multilineTextAlignment(.trailing)
        } else {
            Text(state.chip).font(TeeraInk.messiri(size)).foregroundColor(state.kind == "mine" ? TeeraInk.goldLit : TeeraInk.brass)
        }
    }
}

/// The lock screen's card (and the banner on an iPhone without the Dynamic Island).
@available(iOS 16.1, *)
struct TeeraLiveLockScreen: View {
    var state: TeeraLiveAttributes.ContentState
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                TeeraLiveMark(size: 34)
                VStack(alignment: .leading, spacing: 0) {
                    Text(state.title).font(TeeraInk.messiri(18)).foregroundColor(state.kind == "mine" ? TeeraInk.goldLit : TeeraInk.parchment)
                        .lineLimit(1)
                    Text(state.line).font(TeeraInk.messiri(13, bold: false)).foregroundColor(TeeraInk.muted).lineLimit(1)
                }
                Spacer(minLength: 8)
                TeeraLiveClock(state: state, size: 22)
            }
            if state.kind != "streak" { TeeraLiveBar(state: state) }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 14)
        .background(LinearGradient(colors: [TeeraInk.railTop, TeeraInk.rail, TeeraInk.railFoot], startPoint: .top, endPoint: .bottom))
        .environment(\.layoutDirection, .rightToLeft)
    }
}

/// The Dynamic Island held open (a long press): name and scores either side, the bar under them.
@available(iOS 16.1, *)
struct TeeraLiveExpanded: View {
    var state: TeeraLiveAttributes.ContentState
    var body: some View {
        VStack(spacing: 8) {
            HStack {
                TeeraLiveMark(size: 26)
                Text(state.title).font(TeeraInk.messiri(16)).foregroundColor(state.kind == "mine" ? TeeraInk.goldLit : TeeraInk.parchment).lineLimit(1)
                Spacer(minLength: 6)
                TeeraLiveClock(state: state, size: 18)
            }
            if state.kind != "streak" { TeeraLiveBar(state: state) }
            Text(state.line).font(TeeraInk.messiri(12, bold: false)).foregroundColor(TeeraInk.muted).lineLimit(1)
        }
        .environment(\.layoutDirection, .rightToLeft)
    }
}
