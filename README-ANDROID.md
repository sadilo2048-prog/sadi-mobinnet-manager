# SADI Mobinnet Manager — Android prototype

This branch contains an Android APK prototype that reuses the Persian dashboard as bundled assets and routes router status reads through a small native Kotlin transport.

## Safety model

- The native transport accepts only the seven exact GET paths already documented in the web prototype.
- The HTTP method is fixed to GET in Kotlin; JavaScript cannot choose another method.
- No band-lock, configuration, reboot, save, or other write endpoint is implemented.
- Response bodies and session cookies are not written to logs or diagnostics.
- The router login dialog uses the Android WebView cookie store; credentials remain in the WebView and are not copied into app source or reports.

## Build

GitHub Actions workflow: `.github/workflows/build-android.yml`

It builds a debug APK and publishes it as a 14-day workflow artifact. This is a test build, not a production-signed release.

## Use

1. Install the APK on an Android phone connected to the Mobinnet router Wi-Fi.
2. If the router requires authentication, tap **ورود به مودم** and sign in inside the embedded router panel.
3. Return to the dashboard and tap refresh.
4. Only the allowlisted status endpoints are queried.

## Known limitations

- Router address is currently fixed to `http://192.168.1.1`, matching the existing prototype.
- The firmware response parser still needs validation against sanitized real responses.
- The app has not yet been tested on the target phone or router firmware.
