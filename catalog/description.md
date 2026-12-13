# ToastLift

ToastLift is a workout generator for focused lifting sessions. Build a
workout from the muscles and equipment available today, adjust it before you
start, log the session, and use local history to keep training balanced.

## Local by design

- Workout generation, history, favorites, weekly targets, and token balances stay
  on the device.
- The Zstore build contains no embedded AI credentials, analytics SDK, billing SDK,
  crash reporter, or AppReveal server.
- Optional Gemini search sends the search text and exercise catalog to Google.
  It requires a Gemini API key entered on the device and internet access.

This package has its own long-lived Zstore signing identity, distinct from local
development and any future Google Play release.
