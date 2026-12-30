# Privacy

Effective 23 December 2026

This is a plain-language description of what OneO does with your data. It is a draft, not legal advice.

## The short version

- No accounts, no analytics, no ads and no tracking.
- Your teams, notes, owned Pokémon, settings and battle logs stay on your device.
- Backups are files you save yourself. The app never uploads them.
- If the app crashes, it keeps a crash log on your device. It stays there unless you send it yourself as a GitHub issue.

## Network requests

OneO talks to the hosts below and to no others. It sends no personal data, no account and no device identifier. Each host sees your phone's IP address, as any web request does.

- github.com, raw.githubusercontent.com and api.github.com: the app's data and update host, for game data and update checks.
- play.pokemonshowdown.com: sprites and item icons.
- championsbattledata.com (Pokémon Champions Battle Data): ladder usage. The app fetches it and keeps a copy on your device.
- play.limitlesstcg.com (Limitless): tournament data reaches the app only through our own data files, never straight from your phone. The app opens a Limitless page only when you tap a link to it.
- www.serebii.net, gamertagmythras.com and www.onemorecatch.site: the gift codes are checked against these sites by our own data job, never straight from your phone. The app opens one of them only when you tap a link to it.
- www.smogon.com (Smogon): usage statistics also reach the app through our data files. The app opens a Smogon page only when you tap a link to it.
- www.serebii.net, www.pikalytics.com and victoryroad.pro: sources for the Rules guide. The app opens one of these pages only when you tap a source link.
- pokepast.es: only when you open a paste link.

## Camera and QR codes

The QR scanner uses Google Play services' on-device code scanner. OneO needs no camera permission. Google Play services may download the scanner the first time you use it.

## Notifications

OneO can show season reminders. They are scheduled on your device and use no server.

Alerts are off by default. When an alert is on, or a Meta now widget is placed, OneO checks about every 12 hours. It fetches the public update.json from GitHub releases and the public rankings and regulation files, the same files the app already downloads. No account is needed, no personal data is sent, and there is no server of ours.

## Public tournament data

Tournament pages show player display names as published by tournament organizers. To ask for a correction or removal, use the contact below.

## Children

OneO is not directed at children under 13. It collects nothing from anyone.

## Changes

We date every change to this policy. The effective date is at the top of this page and on the screen.

## Contact

Questions and removal requests: https://github.com/cma-uplink/PokiHelp/issues/new
