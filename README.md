# SADI Mobinnet Manager

A Persian, Android-first web dashboard prototype for the Mobinnet MN-6200D router.

## Current prototype

- RTL Persian interface with dark / gold glass styling.
- Responsive layout designed for phone screens.
- Installable PWA shell and basic offline caching.
- Read-only discovery of the router status endpoints used by its Overview page.
- Displays signal, LTE cell, network, throughput and supported-band fields when the router returns recognizable XML.

## Safety boundary

This prototype sends **GET requests only** to known status endpoints. It contains no band-lock, configuration, reboot, save, or other write operation. The B3/B7 preference is not applied to the router.

Do not add write operations until the exact MN-6200D firmware API has been verified and the user explicitly approves that separate capability.

## Important browser limitation

When this site is hosted over HTTPS (for example GitHub Pages), browsers may block requests to the router's local HTTP address because of mixed-content, CORS, or Private Network Access rules. A failed browser fetch does not prove that the router API is unavailable. If blocked, keep this HTML/CSS/JS interface and use a small Android WebView/native networking bridge or another explicitly approved local relay.

## Local router API paths currently probed

- `/cgi-bin/topicons.cgi?Command=getTopIcons`
- `/cgi-bin/systeminfo.cgi?Command=GetSetting`
- `/cgi-bin/wirelessstatus.cgi?Command=GetWireless`
- `/cgi-bin/laninfo.cgi?Command=getLocalNetworkStatusASP`
- `/cgi-bin/laninfo.cgi?Command=getLocalNetworkLinkStatus`
- `/cgi-bin/pdn_info.cgi?Command=getPDNInfo`
- `/cgi-bin/throughput.cgi?Command=getThroughput`

The parser is intentionally conservative and may need adjustment after inspecting real, non-sensitive responses from the target firmware.

## Development

Current work is isolated on `test/read-only-pwa`. The initial repository state is preserved on `backup/initial-2026-12-27`. The `main` branch is not changed.

## Privacy

Never commit router passwords, session cookies/tokens, IMEI, serial numbers, MAC addresses, Wi-Fi keys, or personal network identifiers. Use sanitized sample responses only.