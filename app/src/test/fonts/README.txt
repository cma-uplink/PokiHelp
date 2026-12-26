Test-only fonts, used to measure text widths. They are not shipped in the app.
Roboto: googlefonts/roboto-2 src/hinted (Apache License 2.0). No SemiBold file exists there: Bold stands in as the wider (safe) measure.
DroidSansMono.ttf: AOSP frameworks/base data/fonts (Apache License 2.0).
Kept outside src/test/resources on purpose: a "fonts/" folder on the test classpath hides Robolectric's own system fonts (the screenshot tests then fail with "Could not load font").
