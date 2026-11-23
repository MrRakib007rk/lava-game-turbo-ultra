# Game Turbo Ultra device review

21 November 2026 · LAVA LXX521 · Android 16

## Telemetry and gaming test

Call of Duty: Mobile was tested in its practice range at the in-game Low graphics setting. Across 61 seconds, all 30 sampled readings had valid presented FPS. The mean of the sampled FPS readings was 87.6, with a range of 73–89. Total device CPU use ranged from 55% to 79%. The Android thermal service reported CPU and GPU temperatures from 52.6 to 54.6 °C. GPU utilization was unavailable with shell access on this firmware.

The game settings/menu run produced 48–60 FPS across 25 readings. In a separate practice-range spot check, 91 SurfaceFlinger timestamps gave 90.88 FPS, and a neighboring HUD collector interval gave 88 FPS. The intervals were sampled separately. The display also reported 120 Hz during the test.

The HUD measures frames presented on an identifiable game surface. Driver sensor precision, shared temperature channels and short sample windows limit interpretation. These tests establish coverage for one device and one practice scene. An optimization gain requires the same workload before and after enabling a profile.

## Activation and interface

- The USB launcher checks that the dashboard acknowledges the new collector process. A stopped collector expired to an empty sample after six seconds. The Windows helper can restart sampling without reinstalling the APK.
- The compact HUD groups labels with their readings and honors the optional temperature selections. Tapping the HUD opens the detailed view with separate game FPS and display refresh rate.
- The dashboard hides the gaming overlay over its own controls. The connection dialog and setup page track the same fresh samples. Unsupported GPU load displays as unavailable.
- On the LAVA at 105% and 130% font scale, the tuner header cleared the status bar and all four performance buttons occupied distinct rectangles across two rows. The original 105% font scale was restored. Existing Shizuku and root paths require separate testing. Wireless setup now describes Android platform-tools pairing.

## Profiles on the tested firmware

| Installed app | Modes reported by Android | Available adjustment |
| --- | --- | --- |
| Call of Duty: Mobile | Standard, Custom | Standard for the measured baseline. The optional 90% render scale trades sharpness for less rendering work. Restart the game and measure again. |
| Delta Force | Standard, Custom | Try the custom scale on the same training route if frame pacing limits play. |
| Mobile Legends | Android rejected Game Mode requests for this package | Use the game's own frame-rate and quality settings. |
| Moonlight | Standard, Custom | Tune the stream frame-rate, resolution and bitrate in Moonlight. Presented FPS measures the phone side of the stream. |

Thermal protection remained enabled. No sustained frame-rate gain, GPU clock change, or online-match benchmark was established.

## Assessment and development roadmap

**Developer assessment: 7/10 for a single-device gamer beta.** The compact HUD now answers the main question during play, and the architecture can distinguish missing data from a real measurement. The largest gaps are sustained-load validation, GPU usage on this firmware, and a verified release process.

1. **Benchmark sustained play.** Repeat the same route with the overlay off and on to measure its cost. Compare Standard and Custom over a longer session using matching graphics settings and starting temperatures.
2. **Validate more games and access methods.** Check Delta Force, Mobile Legends, multiple simultaneous game surfaces, and a second Android device. Test reboot, wireless ADB and Shizuku. Label per-device GPU support from measurements.
3. **Finish release QA.** Test navigation and text at large font scales, complete crash and lifecycle tests, sign the release bundle with the owner's upload key, and validate the signed build in the Play internal test track.

The installable APK is a debug build. The release bundle is unsigned.
