<div align="center">
<img src="docs/logo.svg" width="128" alt="Prohori logo">

# Prohori · প্রহরী

**Your phone stands guard. Touch it, move it or try to unlock it, and it calls out.**

Android 8.0+ &nbsp;|&nbsp; Works offline &nbsp;|&nbsp; No ads, no tracking
</div>

## Guard (main feature)

| Trigger | Response |
|---|---|
| Phone moved or picked up | 10 second PIN window, then alarm |
| Screen woken or unlocked | 10 second PIN window, then alarm |
| Proximity sensor covered | 10 second PIN window, then alarm |
| Wrong lock-screen password (opt in) | Alarm at once |

The alarm is a siren, SOS beeps or your own audio file, with SOS flashlight and vibration.

## Finder (secondary)
Clap or whistle 2 to 4 short bursts and the phone rings.

## Install
Download `release.apk` from **Releases**. Allow microphone and notifications, and set battery use to Unrestricted.

## Built with
| Part | Language |
|---|---|
| Sensors, service, alarm | Java |
| Movement strength | Rust |
| SOS sound generator | Python |
| Interface | HTML, CSS, JavaScript |

## Limits
It cannot tell who is holding the phone; only the PIN does. Powering off or force-stopping defeats it, and it does not resume after a restart. Keep this repository private because it holds the signing key.
