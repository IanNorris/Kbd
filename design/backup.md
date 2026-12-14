# Local backups

The Android document picker supplies the file destination. Export and import are manual. The user can choose local storage or any provider they have enabled. Kbd requests no network access.

## Format

The version 1 file starts with `KBDBAK`, CRLF, version and protection bytes. The payload contains a big-endian entry count and UTF-8 names paired with typed strings, booleans, 32-bit integers or 64-bit integers. Files are capped at 24 MiB. The [codec](../engine/src/kbd/backup/BackupFile.java) rejects duplicate keys, malformed UTF-8, invalid types, oversized fields and trailing bytes.

Password protection uses a fresh 16-byte salt, PBKDF2-HMAC-SHA256 with 600,000 iterations, and AES-256-GCM with a fresh 12-byte nonce and 16-byte tag. The header is authenticated. See the OWASP guidance on [PBKDF2](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#pbkdf2) and [authenticated encryption](https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html#cipher-modes). Plain files use SHA-256 to detect accidental damage. Anyone with access can read or rewrite a plain file. Restore only files you trust.

## Restore

Kbd 0.2.14 adds the personal typo switch to settings. It defaults to off when absent. Training may contain `!typo` rows with both spellings and a count and `!training` rows with words, contexts and counts from a text import. Restore those files with 0.2.14 or newer. The source document, its location, dashboard totals and dashboard opt-in stay outside backups. Removing pairs or an import leaves older backups and exported files intact.

Kbd 0.2.12 adds the long-press delay and the line learning switch to settings. Older settings default to Android timing and line learning off. Training can contain `!line` rows with a digest of the app and prompt, a recoverable next line and occurrence counts. Use 0.2.12 or newer to restore these files. Clearing the device history leaves previous exports intact.

The app checks the envelope, decodes the file and validates all fields before showing the replacement choices. The settings section carries the keyboard switches, selected classic melodies, tone volume and Soft piano preference. Backups without tone controls default to 100% and Soft piano on. Older settings backups without a playlist start with Toccata selected. The playback position lives only in memory. Training carries up to 1,000 dated layout revisions including the selected revision, touch maps, personal language counts, saved spellings, correction feedback, addresses and emoji counts. The language payload uses tagged rows for saved words, rejected pairs and the typing pace estimate. The pace record holds the capped word count and a running estimate in microseconds. The adaptive switch belongs to settings and defaults to on in older backups. Older histories without these rows load with empty lists. Restore training backups containing pace data with Kbd 0.2.11 or newer. Validation replays are tied to their original layout indices. Replacing the training section removes those old replays. Export them separately first.

The selected sections are written in one preference edit. A generation counter prevents a cached editor from saving stale language history after a restore. The next input session reloads the profile. Earlier installations can still read the old language and emoji stores until a new save or restore supersedes them.

## Verification

Run `./test.sh`. [BackupFileTest](../engine/test/kbd/backup/BackupFileTest.java) exercises encryption, wrong passwords, damage and size limits. [BackupDataTest](../app/test/kbd/app/BackupDataTest.java) checks the transferable fields, history and strict restore validation.

On a test device, save a layout, teach a phrase, select a melody and export both sections. Change the melody, check a wrong password, then restore only settings. Check that training survives. Restore both on a clean profile and compare the dated layouts, touch count, learned suggestions and chosen melody. Test a plain export separately with synthetic data only.
