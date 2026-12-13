# Testing a personal language model locally

These desktop tools compare the stock predictor with the same predictor after learning from older outgoing messages. Run each app separately. The comparison keeps the learned counts in memory. It does not modify the phone, the APK or the stock language pack.

## Import

Run from the checkout root. Each command creates a fresh directory under the Git-ignored `private/samples/` and prints its generated name and counts. Both files in that directory contain **plain text**. Keep them private. The filters can miss sensitive content, including text pasted or forwarded by the account holder.

### WhatsApp on Android

Use [Export chat without media](https://faq.whatsapp.com/1180414079177245/?cms_platform=android&locale=en_US). Place the extracted UTF-8 text files in one folder. The importer ignores ZIP files. Keep just one copy of each chat in that folder. Supply the exact sender name shown in the export.

```sh
python3 -B training/import_messages.py whatsapp private/imports/WhatsApp --sender 'Your display name'
```

Supported headers look like `23/07/2025, 00:07 - Display Name: text`. Names containing a colon followed by a space are ambiguous. A media marker anywhere in a message drops the entire record. A line beginning with a numeric date can end a record even when its format is unsupported. Text exports rely on labels and cannot authenticate authorship.

### Signal Desktop on Linux

Finish syncing and quit Signal Desktop first. Choose the directory containing the active profile's `config.json` and `sql/db.sqlite`. For a Flatpak installation use the following command.

```sh
nix-shell -p signalbackup-tools --run 'python3 -B training/import_messages.py signal "$HOME/.var/app/org.signal.Signal/config/Signal"'
```

For a native install the profile is usually `$HOME/.config/Signal`. If both profiles exist, check which one is active. A stale profile can fail the account identity check.

The importer uses the [Signal Desktop query option in signalbackup-tools](https://github.com/bepaald/signalbackup-tools#operations-for-signal-desktop) from the logged-in desktop session. It selects outgoing text directly, bypassing Android recipient conversion and its possible duplicate account identifier errors. It skips records marked as disappearing, deleted, erased or view-once. The tool needs local keyring access. Do not print keys or paste tool logs into tickets. The query depends on Signal Desktop's schema. The importer rejects incomplete row counts and an open write-ahead log.

## Evaluate

The most recent 30 days relative to the latest selected message go to `test.txt`. Earlier messages go to `train.txt`. The split uses local time. Messages matching common URL, email, long number or credential patterns are dropped from both files. This can also remove ordinary text. Repeated phrases can appear on both sides when sent at different times. Check that both counts are nonzero before drawing conclusions.

Set `sample` to the directory from one run. The Java command requires JDK 17 and the local [stock pack](characters.md).

```sh
sample=private/samples/REPLACE_WITH_DIRECTORY_NAME
source scripts/env.sh
work=$(mktemp -d "$TMPDIR/personal.XXXXXX")
bash scripts/compile-engine.sh "$work"
java -cp "$work/classes" kbd.cli.PersonalBenchmark \
  private/characters/mixed.kwd private/characters/mixed.kwm \
  "$sample/train.txt" "$sample/test.txt"
```

Training replays submitted text through the editor with autocorrection off. Each line starts fresh, so a multi-line message stays together in the split but its lines contribute separately. The benchmark freezes learning before scoring. It tests a single app in isolation, without real touches, typos during entry or cross-app history. See [word prediction](word-prediction.md) for the cumulative centre and any-slot metrics. Use a separate development split when tuning parameters to keep the latest messages independent.
