# PT7 plan: match log, match stats, season goals, reminders

Branch `pt7-ranked`. Spec sections 4.3 (P8), 4.5, 5.6, 6.10, 8.9, 9, 10, 11 and 14.

1. `feature/ranked/MatchStats.kt` (pure): `WinLoss` (ties leave the rate alone), rate and header text, groups (team, team
   version, their preview, their brought, my lead pair, their lead pair), worst matchups (5+ games, rate up, games down,
   top 5, small-sample flag under 10), version labels from the brain's history by `teamHash`. Tests: `MatchStatsTest`.
2. `feature/ranked/SeasonStore.kt`: `Season`, `Goal`, `GoalKind`, `RatingPoint`; DataStore `seasons`, key `seasons_json`,
   TeamsStore pattern. `feature/ranked/Seasons.kt` (pure): season window, current season, goal progress per kind, days-left
   text, default season, date check, reminder text, next Sunday 18:00 across DST. Tests: `SeasonStoreTest`, `SeasonsTest`.
3. `feature/ranked/SeasonReminderReceiver.kt`: channel `season_goals`, inexact `setAndAllowWhileIdle`, receiver posts and
   re-arms (also on boot and app update). Manifest: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, one `<receiver>`.
4. UI: `MatchLogScreen.kt` (log + edit), `MatchStatsScreen.kt`, `SeasonsScreen.kt`. House components, HelpButton per screen.
5. Merge origin/main, full build and tests, flip `RANKED_READY`, CHANGELOG line.
