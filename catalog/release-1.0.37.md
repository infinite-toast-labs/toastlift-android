# ToastLift 1.0.37

- Replaced cryptic `UP`/`LO` abbreviations on the Weekly Muscle Targets Recent Weeks cards in By Muscle mode with clear `Upper 0/6` and `Lower 0/6` labels showing exact region totals.
- Fixed muddy gray double-bezel card colors on Recent Weeks cards (in both By Muscle and Push/Pull/Legs views) by using a clean opaque composited surface tint without translucent shadow bleed-through.
- Marking any set complete while a workout is paused now automatically unpauses the workout timer (preserving the paused duration), while unchecking a set keeps the workout paused.

Device testing on the dedicated Zstore emulator (`emulator-5580`) was skipped because that emulator was offline; verified with full unit tests (`testDebugUnitTest`, `testZstoreUnitTest`) and lint (`lintDebug`, `lintZstore`).
