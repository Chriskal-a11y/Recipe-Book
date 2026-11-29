# Our Time widgets

Two home-screen widgets that show each other's local time and availability.

- `android/` – Chris's Android app + widget ("Her time"). Built by GitHub Actions
  (`.github/workflows/widget-apk.yml`) and published as the `our-time` release.
- `iphone/her_widget.js` – short loader for her Scriptable widget ("Chris"); it downloads `iphone/main.js` (the real widget) on each run, so widget fixes need no re-paste. The Android app's
  "Send her the widget script" button sends it with the pair code filled in.
- `supabase.sql` – run once in the Supabase SQL editor.

Easy to change in the Android app's settings screen: contract end date, Chris's sleep
hours and her schedule (one line per block, e.g. `Mon-Fri 13:00-17:00 work`).
