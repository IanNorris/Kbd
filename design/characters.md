# Character prediction experiment

The Android keyboard combines the saved spatial map and word engine with an optional local language pack. These commands train and evaluate the character model on Linux. No Android SDK is needed. A JDK 17, Python 3, a C++17 compiler, pkg-config, libzim and libxml2 are required for training.

## Local workflow

Run from the checkout root. The training script requires a new output directory. All temporary material stays under `build/tmp`. The normal exit path removes the extracted articles.

```sh
nix-shell training/shell.nix
./test.sh
./training/test.sh
./train-characters.sh /path/to/zim private/characters
./replay-characters.sh private/characters/mixed.kch private/replays/*.kbd
```

Each run creates a pooled word frequency table, `mixed.kwd`, a [word Markov model](word-prediction.md), `mixed.kwm`, and three character models, `english.kch`, `technical.kch` and `mixed.kch`. The mixed model pools training counts from both subsets. To compare them on the same recordings, run the replay command once per file. Replays have no role in building the character model. The trainer writes a source manifest and a text benchmark report alongside the binaries. The checkout ignores local model files, calibration exports and the entire `private/` directory. Keep derived models and APKs containing them local pending a review of the selected sources before redistribution.

## Corpus

The English sample includes Wikipedia introductions, Wikibooks prose and cooking discussions. The technical sample covers electronics, Arduino, Raspberry Pi and developer references. This is a reference and discussion corpus. Casual chat, personal names, technical identifiers and switching languages need separate evaluation.

The sampler uses the newest matching filename per source, skips unavailable archives, and requires usable training and evaluation text in both groups. See [sample.py](../training/sample.py) for limits. The reader visits batches across 32 bands of the title index and filters HTML to prose paragraphs. It discards redirects, navigation, code blocks and other markup. Each retained article contributes its first 800 whitespace-separated tokens at most. The sampler discards very short documents, deduplicates case-folded article text and uses a hash to hold out roughly 5% of documents. This split allows common words and repeated passages to appear in both sets. Related titles may be overrepresented.

## How decoding works

Each word starts with an empty context. The model scores a letter or word end from up to three previous letters. Rare contexts borrow probability from shorter suffixes. The first two character positions have their own contexts. The on-disk format stores one byte per quantized log probability, a versioned header and a checksum. Loading re-normalizes each row. Every model occupies 493,546 bytes on disk, independent of vocabulary size.

The decoder compares up to 12 candidate spellings at each step. Alternatives must land close to the best key's learned edge score, and each substitution incurs a penalty that grows with the spatial deficit. A spelling must beat the unmodified run by a further margin. Limits on length and changes bound the search. These initial thresholds are heuristics. The result is a candidate for evaluation, with no dictionary, auto-commit, speed adjustment or personal history in the search.

## Reading the results

- **Bits per symbol** measures held-out letter and word-end surprise. Lower is better. Only ordinary ASCII word spans are included.
- **Synthetic noise** adds repeatable Gaussian offsets of 0.24 key widths and 0.18 row heights to every letter in every twentieth held-out word. It excludes runs containing nonletter hits. Compare fixed letters against newly introduced errors on identical simulated taps across models. These figures do not predict device accuracy.
- **Letter edits** exercises the editor without personal data or touch coordinates. For each word length from 5 to 12, the benchmark samples up to 64 distinct words with at least 20 training occurrences. It removes, inserts and doubles a letter at the start, inside and at the end. It reports exact centre and any-slot matches separately from Space changes. Up to 32 additional words per length are left untouched and absent from the dictionary. Any change to these controls counts as an error, even if the original text contains a typo. These checks run after word training and appear in `benchmarks.txt`.
- **Replay** applies the saved Backspace actions, then groups consecutive recognized letters according to the fitted map. Shift, punctuation and other nonletters end a run. Predictions get touch coordinates and the fitted map. The prompt enters scoring after decoding. Scoring uses the original alignment across all variants. The decoder can substitute letters only. It cannot insert a missed space, repair an accidental deletion, change punctuation or reorder taps. Changes with no aligned intended letter are reported separately. The total includes omissions and extra taps, so it is an edit count.

Compare the general and technical models with identical calibration files, including unusual names, deliberate nonwords and acronyms. Compare the live editor’s automatic changes with its suggestion-only setting, checking that correct words survive. Keep future evaluation rounds separate from any tuning data.

## Android language pack

`build.sh` looks for `mixed.kch` and `mixed.kwd` under `private/characters` or a directory specified by `KBD_LANGUAGE_DIR`. The word table keeps ASCII terms of 3–32 letters seen at least three times in the same training documents. A sorted byte array with offsets supports exact lookups. Frequencies saturate at 65,535. If the pair is present the build also looks for `mixed.kwm`. All three assets load once in the background. A missing or corrupt file leaves that feature disabled.

The desktop replay isolates letter decoding. [Live spelling](words-map.md) also checks the dictionary, casing and user decisions. The live keyboard collects at most 32 physical letter taps for the current word in memory. It discards them on a word boundary, acceptance, edit or reset. No calibration export or language history enters the stock assets.
