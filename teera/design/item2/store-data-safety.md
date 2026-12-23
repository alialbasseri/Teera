# Teera: store privacy answers for the analytics (item 2)

Ali fills these himself in Play Console and App Store Connect. Nothing is sent to a third party for analytics: all of it is Teera's own server.

## Google Play, Data safety
- App activity > App interactions: collected, not shared. Purpose: Analytics, App functionality.
- App activity > Other actions (gameplay info): collected, not shared. Purpose: Analytics, App functionality, Personalization (the player's own analysis).
- Both: processed with the player's id (linked), not optional, users can ask for deletion (in-app "حذف الحساب").
- App info and performance: only if crash reporting is on (not added by item 2).

## Apple App Store, App privacy
- Gameplay Content: collected, linked to the user, NOT used for tracking. Purposes: App Functionality, Analytics, Product Personalization.
- Product Interaction: collected, linked to the user, not tracking. Purposes: Analytics, App Functionality.
- "Tracking" stays No for these, as long as no analytics data goes to ad networks or data brokers.

## Privacy page
- teera privacy page has a new line «تحليل لعبك» / "Your play analysis" (AR + EN), on branch item2-analytics.
- Account deletion deletes the phone-sent bot-game counts (solo_insights) with everything else.

Sources: developer.apple.com/support/app-privacy-on-the-app-store ; developer.android.com/security-and-privacy/data/declare-data-use
