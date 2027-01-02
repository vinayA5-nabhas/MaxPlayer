### What's New
- **Partial & Sequential MKV Playback Support:** When opening an `.mkv` video whose end-of-file index is missing (such as a partially downloaded file), Max Player now automatically retries in partial-file mode so playback can still start instead of failing at `00:00`.
- **Smart Error Handling & Clear Playback Error Card:** Replaced confusing raw error codes and dead black screens with a clean on-screen error card that identifies incomplete/pre-allocated downloads, corrupted files, missing files, or storage permission issues—complete with one-tap **Retry**, **Next**, and **Back** buttons.
- **Smarter Decoder Fallback:** Hardware-to-software (`HW+ → SW`) fallback now triggers only for actual decoder failures instead of container or file-reading errors.
