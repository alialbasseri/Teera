import ActivityKit
import SwiftUI
import WidgetKit

/// Item 22: Teera's Live Activity, drawn by Apple from this extension: the lock screen card and
/// the Dynamic Island (compact, minimal, and held open). The views are TeeraLiveShared.swift's.
@main
struct TeeraLiveBundle: WidgetBundle {
    var body: some Widget {
        TeeraLiveActivity()
        // Item 28: the home and lock screen widgets (TeeraHomeWidget.swift).
        TeeraHomeCafe()
        TeeraHomeFelt()
        TeeraHomeMedallion()
        TeeraFriendWidget()
        TeeraLockWidget()
    }
}

struct TeeraLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: TeeraLiveAttributes.self) { context in
            TeeraLiveLockScreen(state: context.state)
                .activityBackgroundTint(TeeraInk.rail)
                .activitySystemActionForegroundColor(TeeraInk.brass)
                .widgetURL(URL(string: "teera://join/\(context.attributes.room)"))
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    TeeraLiveMark(size: 30).padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    TeeraLiveClock(state: context.state, size: 20).padding(.trailing, 4)
                }
                DynamicIslandExpandedRegion(.center) {
                    Text(context.state.title).font(TeeraInk.messiri(16))
                        .foregroundColor(context.state.kind == "mine" ? TeeraInk.goldLit : TeeraInk.parchment)
                        .lineLimit(1)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(spacing: 6) {
                        if context.state.kind != "streak" { TeeraLiveBar(state: context.state) }
                        Text(context.state.line).font(TeeraInk.messiri(12, bold: false)).foregroundColor(TeeraInk.muted).lineLimit(1)
                    }
                    .environment(\.layoutDirection, .rightToLeft)
                }
            } compactLeading: {
                TeeraLiveMark(size: 22)
            } compactTrailing: {
                TeeraLiveClock(state: context.state, size: 14).frame(maxWidth: 48)
            } minimal: {
                if context.state.deadline != nil {
                    TeeraLiveClock(state: context.state, size: 12).frame(maxWidth: 36)
                } else {
                    TeeraLiveMark(size: 22)
                }
            }
            .widgetURL(URL(string: "teera://join/\(context.attributes.room)"))
            .keylineTint(TeeraInk.brass)
        }
    }
}
