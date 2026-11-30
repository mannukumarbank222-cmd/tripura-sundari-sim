# त्रिपुरा सुंदरी एक्सप्रेस — Train Pilot (14619)

Hindi driver-cab train simulator for Android: drive **14619 Tripura Sundari Express** from **Agartala (AGTL) to Firozpur Cantt (FZR)** — 2918 km, all 34 halts, with a WDG4G diesel and 23 LHB coaches.

* First-person cab view drawn with Android Canvas (pseudo-3D broad-gauge track, signals, platforms with yellow Hindi/English name boards, km posts, OHE masts, level crossings with whistle boards, bridges over Brahmaputra/Teesta/Kosi/Ganga/Son/Yamuna, tunnels of the Lumding–Badarpur hill section, day/night by rail clock).
* Real timetable (erail.in / confirmtkt.com) + 151 real passing stations (railjournal.in) embedded offline.
* Physics: 1324 t train, 4500 hp, notch 0–8, air brake with lag, emergency brake, gradients, sectional speed limits, overspeed & vigilance (VCD) penalty brake.
* 4-aspect colour-light signals (red / yellow / double-yellow / green), home & starter signals, SPAD detection, automatic-signal stop-and-proceed rule, preceding trains.
* Stations: stop at the "24" stop board, passengers alight/board, station master red → green flag, guard whistle, throttle locked until the green flag.
* Hindi voice (Android TTS hi-IN): Indian Railways style announcements, crew signal call-outs, next-station info. All UI in Hindi.
* Procedurally synthesised sounds (EMD 2-stroke diesel, turbo, horn, rail joints, brake hiss, whistle, chime) — no recorded assets.
* Time/distance scale 1:1, 1:10, 1:30; choose start/end station; progress saved at every halt; Hindi report card.
* Pure Java, minSdk 24, targetSdk 34, no internet, no ads, only the VIBRATE permission.

Build: `gradle testReleaseUnitTest assembleRelease` (CI: `.github/workflows/build-apk.yml`, plus an emulator smoke test).
