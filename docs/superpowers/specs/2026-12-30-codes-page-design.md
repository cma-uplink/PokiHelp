# Codes page (0.64.0)

**Why:** Mystery Gift codes for Pokémon Champions are spread over websites and end quickly. Players should find the working ones in the
app, copy one and paste it into the game.

## What people see

- A fifth tab in Dex, **Codes**. Active codes on top, expired ones below, each with its reward and its dates.
- An active code has a **Copy** button and says how long it lasts ("Ends 31 Dec 2026 · 1 day left").
- An expired code moves down by itself on the phone, also offline. It has no Copy button.
- One line says where to enter a code: Submenu, Mystery Gift; the reward comes to the Mailbox.
- Settings, Alerts: **New codes**, off by default like the others.
- The sources are named with links, and the time of the last change.

## How the list stays current

An hourly GitHub job reads three public pages (Serebii, Gamertag Mythras, One More Catch), all of which allow it in robots.txt.

- A code appears only when **two pages** name it.
- Dates: only dates with a written year count when there are any; the earliest end wins. A date without a year fills a gap only.
- A code once published stays, so the expired list does not shrink when a page drops it.
- A page that can't be read, or gives no codes at all, is skipped with a warning. With fewer than two readable pages nothing changes.
- One check a day is strict: it ends red when a page could not be read, so the owner hears of it once a day and not every hour.
- The app reads the small file when the Codes tab opens, with its normal data check, and in the alert job.

## Approaches

1. **Our own checked file, read by the app (picked).** No server, works offline, a broken page never reaches a phone.
2. The app reads the websites itself: every phone would load them, and a changed page breaks the app until an update.
3. A list kept by hand: always late.

## Not in it

Single-use codes (they belong to one person), gifts without a code, entering a code for the player.
