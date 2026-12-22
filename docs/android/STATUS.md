# 1Day Android: current status (2026-12-22)

Install: `cd android && ./gradlew installDebug` (an emulator or a phone with USB debugging enabled)

## Tested by tapping through on the emulator (screenshots in screens/)
- Rooms tab, signed out, in English and Chinese: 01, 12
- Camera: record 2s, review, keep: 02, 04, 13, 14, 15
- The kept clip appears on the rooms Mine card and in Mine: 16, 17
- Clip playback: 18
- Make a vlog: pick, generate, save to the gallery (3.2s mp4): 19, 20
- Settings, plus switching language to Chinese: 10, 11
- Create and Join while signed out route to the sign-in page: 06, 07
- The Google sign-in button opens Google's add-account flow: 09

## Not tested
- Anything after Google sign-in: room list, inside a room, chat, person page, upload, cross-device sync with iOS.
  This needs a Google account on the phone or emulator, and Cassie has to sign in herself.
- Dark mode, landscape recording.

## Known gaps compared with iOS
- Film: black bars instead of blurred background fill; hard cuts with no transitions.
- Camera-style metadata can't be written to the file (Media3 limitation), so an Android clip in an iOS film may get a second date stamp.
- No dual-camera recording, no landscape recording.
- Avatar: a round centre crop of the picked photo. iOS cuts the head out on device; Android would need ML Kit for that.
- Calendar view and chat grouping are simplified.
- Clip playback uses Media3's stock controls, not the iOS look.
- 12 strings still mention iCloud, iPhone, Apple, or Photos and need a decision.
