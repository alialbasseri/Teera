# Teera item 2: analytics tab + player strategy (research, Dec 23 2026)

## What Teera already has (teera-2.0-staging 1aba82c)
- Admin stats (room/AdminStats.kt, AdminInsights.kt): DAU/WAU/MAU, D1/week/month retention, newcomer funnel,
  hour + weekday heat, platforms, devices, builds, game ends (X/TEERA/BLOCKED), streaks, top players, solo runs,
  pushes, rating asks, invites, house ads, in-game ad; daily summary with tips. CSV export of players only.
- Raw data on server: matches, match_seats, games.steps (every move: Opened, Played, Gave, PlayedFor, Stuck,
  TeeraCalled, AlertUpheld, GameEnded), tallies (day x what x dim x player), solo_runs, purchases, wallets, ad_events.
- Emotes: 30 (voices + stickers) in core Protocol.kt Emote enum. Not yet counted per use (to add as a tally).
- Bot games run on the phone; only summaries reach the server (solo_runs). Move-level strategy for bot games
  would need the phone to send a game summary.

## References studied
- GameAnalytics (Explore tool, query builder, cohorts, funnels, raw export, scheduled email reports).
- Mixpanel / Amplitude (segmentation, funnels, retention cohorts, flows, user profile timeline, cohort compare).
- Power BI pattern: slicers that filter every visual, drill-down hierarchies, click a bar to cross-filter, export.
- Chess.com Insights / Advanced Stats (Diamond tier = paid): personal breakdowns of own games; Lichess Insights.
- Mobalytics GPI: 8 skill areas scored 0-100 vs ranked players; consistency vs own history.
- HSReplay premium: personal win rate by card, mulligan data, filters by rank/experience.
- Dota Plus (paid): per-hero analytics, in-game suggestions.
- Poker trackers (VPIP, PFR, aggression -> player type labels): style labels from a few ratios.
- Google Play Data safety: App activity -> "App interactions" and "Other actions (gameplay info)"; App info and
  performance if crashes/diagnostics. Apple App Privacy: Gameplay Content + Product Interaction (+ Other Usage
  Data), linked to user, purposes Analytics + App Functionality; not "tracking" unless shared with ad networks /
  brokers. Ongoing collection is never in the optional-disclosure exemption.
  Sources: developer.apple.com/support/app-privacy-on-the-app-store ; developer.android.com/security-and-privacy/data/declare-data-use

## Proposed list (sent to Ali for picking)
A1 clickable cards with drill-down; A2 filter bar for all charts; A3 every-action counter; A4 player page with timeline;
A5 retention cohort table + funnel drop points; A6 dinars economy; A7 Excel (.xlsx) export with filters.
B1 skill radar 0-100 vs average; B2 play-style label; B3 tiles/seat/partner/time breakdowns; B4 3 tips;
B5 unlock rule (price from admin, admin shows avg daily dinars so 4-5 days is exact).
C rules: store labels, privacy page, account deletion removes analytics, data stays on own server.
D extras: cheat/collusion signals, weekly admin report, compare players/periods, A/B tests from admin,
free monthly "your Teera year/month" share card as teaser, bot-game summaries from phones.
