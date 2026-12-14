# Offline word prediction in Kbd 0.1.8

## How the keyboard uses context

The stock model counts which word follows one or two preceding words. Training keeps internal apostrophes and breaks sequences at punctuation, unsupported tokens and document boundaries. Two passes assign word IDs and count transitions. The vocabulary requires three observations. An individual transition requires two. The packed table retains up to 12 successors per context, together with the total observations before pruning. The local mixed pack has 75,000 contexts and 50,846 terms from 8,838,128 tokens. It occupies 3,233,209 bytes before APK compression.

At each suffix, the model gives each retained follower its count divided by the context total plus eight. The remaining backoff weight, eight divided by that same denominator, passes to the shorter suffix. Pruning leaves some probability unassigned. This keeps sparse evidence from looking certain. A logarithmic score combines this evidence with prefix frequency, seed examples and personal and app-specific counts. Seed examples carry less weight when the model knows the context. Personal counts are stored separately. Older language packs still use the seed examples and personal history.

Context can promote one of two manual repairs when its estimated probability reaches 2.5% and it leads by at least four times. An ambiguous contraction needs 15% and the same lead. These changes affect suggestions only.

## When ordinary suggestions run out

Preserve exact matches, live completions, dismissed offers and real dictionary alternatives. A rare spelling with fewer than 20 corpus observations can yield to a stronger result and remain on the right. Check up to eight expected words with a probability of at least 6%, plus up to 2,048 dictionary entries sharing the first two letters. Look for neighbouring taps, swaps, missing letters and extra taps. Prefer two edits to three. A winning score must be at least three times the runner-up.

Three mixed errors need strong context and a shared run of letters, or a frequent word of at least ten letters with matching ends. A separate search for three neighbouring substitutions can recover mistakes anywhere in a word of at least eight letters. It requires at least 100 corpus observations and discards incomplete searches at 2,048 probes. A tap accepts the repair. Space keeps the typed spelling and immediate Backspace after acceptance restores it.

## Reference and technical prose

[Local training](characters.md) separates 2,404 held-out documents from 47,043 training documents. The paired benchmark compares the editor with and without the word model. It tests every 64th transition without personal history or touch data. The first sample informed the seed weighting. A second check began 32 transitions later in the same documents.

| Second sample | Cases | Centre without model | Centre with model | Any slot with model |
| --- | ---: | ---: | ---: | ---: |
| Next word | 5,860 | 6.67% | 20.70% | 33.00% |
| After two characters, target longer than two | 4,613 | 24.67% | 36.14% | 56.06% |

The separate synthetic typo test samples 64 common words per length from 7 through 12. On a second sample using the opposite end of the hash ordering, the centre recovered 317 of 384 three-neighbour errors and 167 of 384 omissions combined with a neighbouring miss. The 0.1.7 editor recovered 0 and 2 respectively. Both versions made 12 incorrect automatic Space edits on the latter set. The new search made no additional automatic edits. These synthetic rates depend on word frequency and the chosen error types.

## Instant messages

For an independent check we used Mai Hoang Dao, Catherine Lai and Peter Bell's [MaiChat v1 dataset](https://doi.org/10.7488/ds/8083) and [LREC 2026 paper](https://aclanthology.org/2026.lrec-1.123/). The [dataset README](https://datashare.ed.ac.uk/server/api/core/bitstreams/1fa2c7f0-d3e1-45da-a264-446b49206e8f/content) specifies CC BY-SA 4.0. We used final message text for evaluation only, grouped by device and flattened internal line breaks. No conversation data or typing logs are included in the app or repository.

The mobile subset contains 2,618 messages and 17,629 eligible word occurrences. The benchmark checks exact, case-insensitive suggestions from zero to three characters, stopping before the entire word has been typed. A hit counts once. The figures exclude the tap needed to accept a suggestion. They assume correct prefixes, no personal learning and no physical touch input.

| Characters typed at most | Centre 0.1.7 | Centre 0.1.8 | Any slot 0.1.8 |
| --- | ---: | ---: | ---: |
| 0 | 3.5% | 8.3% | 15.8% |
| 1 | 13.2% | 21.4% | 35.1% |
| 2 | 23.0% | 31.3% | 49.9% |
| 3 | 27.6% | 35.7% | 63.1% |

Of the 9,630 mobile words with at least four characters, 32.7% appeared in the centre and 64.8% anywhere by the third character. The same check works with any local UTF-8 file containing one message per line. It prints only aggregates and file names.

```sh
source scripts/env.sh
work=$(mktemp -d "$TMPDIR/evaluate.XXXXXX")
bash scripts/compile-engine.sh "$work"
java -cp "$work/classes" kbd.cli.KeystrokeBenchmark private/characters/mixed.kwd private/characters/mixed.kwm /path/to/messages.txt
```

## Additional conversational checks

These three samples were excluded from training. Each contains 2,000 messages. Only the SMS source is specifically mobile. The other two cover human dialogue collected for research.

| Source | Eligible words | Any slot by 1 | Centre by 3 in 0.1.7 | Centre by 3 in 0.1.8 | Any slot by 3 |
| --- | ---: | ---: | ---: | ---: | ---: |
| [NUS SMS](https://github.com/kite1988/nus-sms-corpus), English XML, March 2015 | 20,585 | 21.5% | 21.9% | 26.0% | 47.2% |
| [EmpatheticDialogues](https://github.com/facebookresearch/EmpatheticDialogues), test split | 30,774 | 36.9% | 26.3% | 37.1% | 65.0% |
| [Topical-Chat](https://github.com/alexa/Topical-Chat), frequent-topic test split | 38,695 | 37.5% | 26.9% | 36.8% | 66.6% |
| Pooled by word | 90,054 | 33.7% | 25.5% | 34.4% | 61.6% |

Use the text of each SMS, the utterance column of the empathy test CSV with literal commas restored, and each message in the Topical-Chat conversation content. Drop messages with no ASCII letters. Collapse whitespace and form comparison keys by case-folding and converting curly apostrophes to straight ones. Keep the first occurrence per key. Remove keys shared by any two sources, including MaiChat, from the three new samples. Sort remaining keys per source by SHA-256 of UTF-8 bytes, then take the first 2,000. Evaluate each message in isolation using the same settings as the MaiChat check. These checks remove exact message overlap. Shared topics, phrases and writing styles can still affect results.

The SMS collection is described by [Chen and Kan](https://arxiv.org/abs/1112.2468). The empathy corpus is described by [Rashkin et al.](https://aclanthology.org/P19-1534/). If a conversation source enters future training, reserve entire conversations and speakers for testing and retire any scores based on training examples.

## Personal ranking in 0.1.9

Earlier versions always discarded contextual entries before vocabulary. A full dictionary could therefore prevent the next phrase from surviving even one keystroke. Shared history now allows 3,072 vocabulary entries and 3,072 continuations. Each app allows 768 of each. Observing a word refreshes its place in the eviction order. Looking up a term leaves that order intact. The existing storage format accepts an additional context key, `^`, for words learned with an empty context.

Shared history and app history contain overlapping observations. The centre now gives less weight to their combined word frequencies, especially before the second letter. Repeated continuations gain a bonus after three observations. A single initial outside the seed vocabulary no longer blocks longer completions on its own. The side slots give more weight to personal frequency when a prefix is present. Exact matches, spelling choices and the immediate undo path take precedence over this ranking. The engine selects the best candidates in linear time without sorting the whole vocabulary.

Use the [local personal benchmark](personal-samples.md) to compare predictions on later messages with and without earlier history. Keep model selection within the training period. The Android build includes only the stock language assets. Its own history develops through typing on the device.

## Weighted long-word fallback in 0.1.10

When earlier searches return no viable offer for at least ten typed letters, look up dictionary words sharing at least two distinct ordered letter pairs. A pair can span one intervening character. The index groups pairs by word length and includes terms at least nine letters long with at least 20 stock occurrences. This allows a damaged prefix. A winner needs 60 occurrences. The search abstains if it would exceed 16,384 index matches or 120,000 alignment cells.

Use a banded alignment with a cost of 105 for gaps and 75 for an adjacent swap. A substitution starts at 22, adds 44 per key unit of lost edge margin and another 38 per unit beyond the first. Substitutions cap at the cost of two gaps. Use the actual tap coordinates and the active map when all letters still align. Otherwise use the centres of the recognised keys on the stock layout. Divide total cost by the longer length. Offer a candidate only at or below 28 with a lead of at least four over the runner-up. These values are heuristics. They allow more slips on long words and give close boundary taps more leeway. Users must tap to accept.

In the stock dictionary test, 64 frequent targets per length from 10 through 12 were corrupted at four or five distinct positions with adjacent-key substitutions. Kbd 0.1.9 recovered zero in each set. The new centre suggestion recovered 141/192 with four misses and 29/192 with five. Neither group triggered Space changes. All 384 synthetic unknown controls stayed intact. The separate deletion-plus-neighbour set still had 13 incorrect Space changes in both versions. These tests use geometry without live taps and measure a specific synthetic error distribution. Use `kbd.cli.RescueBenchmark` with a stock `.kwd` to reproduce them.

## Joint scoring in 0.2.0

The editor uses the same ranking for suggestions and Space. Exact spellings, deliberate casing, curated corrections, contractions, protected fields and previously dismissed choices retain their safeguards. For an unknown word without a live completion, the ranker compares earlier spelling and rescue proposals, the character decoder, nearby spellings, common words sharing the first two letters and likely continuations. A mistake in the first letter does not exclude a contextual candidate.

A candidate earns six times the natural log of one plus its dictionary count, capped at 500 observations. A matching character prediction adds ten points. The initial repair gets three. The stock Markov model and learned shared and per-app continuations contribute up to twelve. Subtract the keyboard alignment cost divided by the longer word length. The search allows up to 29 cost units per letter for inputs through five letters and 35 for longer inputs. Prefix ranges above 2,048 entries are skipped. Each ranking uses at most 120,000 alignment cells. An incomplete search cannot approve an automatic change. Only an already eligible automatic proposal can retain that status, with a lead of at least five points.

When a completion is available, a competing contextual word must have the same length as the input, a strong language score and a recorded tap close to a key boundary. It must beat the best completion after the alignment penalty. This choice requires a tap. A clear strike at the key centre keeps ordinary completion.

### Stock dictionary comparison

Run `kbd.cli.RescueBenchmark mixed.kwd 256` on each checkout with the same dictionary. These are synthetic errors on common words. The expanded sample overlaps the smaller sample used to tune the weights. It measures the algorithms on these cases and does not estimate an individual's accuracy.

| Error | Cases | 0.1.11 centre | 0.2.0 centre | 0.2.0 any slot |
| --- | ---: | ---: | ---: | ---: |
| Two neighbouring substitutions | 1,378 | 1,362 | 1,358 | 1,371 |
| Three neighbouring substitutions | 1,378 | 1,100 | 1,137 | 1,154 |
| Four neighbouring substitutions on long words | 610 | 421 | 463 | 472 |
| Five neighbouring substitutions on long words | 610 | 50 | 90 | 93 |
| Missing letter and neighbouring substitution | 1,378 | 681 | 801 | 876 |
| Unchanged unknown control | 1,536 | 1,536 | 1,535 | 1,536 |

Each build made 52 incorrect Space changes across the typo groups, including 48 in the missing-letter group. Neither changed an unknown control on Space. The test uses stock geometry without physical taps or preceding context. The packaged-model regression tests separately exercise physical taps, near-boundary contextual choices, Space and undo.

## Missed Space and Shift in 0.2.5

A repair occupies the centre for one active run of text entered through Kbd. The left slot keeps the whole original. The right slot retains an ordinary alternative when available, scoped to the last word after a period. Space keeps the displayed original when a boundary repair leads. Backspace immediately after acceptance restores the exact input and cancels pending learning. Existing typing stats count a centre acceptance as a tapped repair.

- **Space near another key.** Compare the selected key with Space on the active map. The tap must still predict the character entered, lie within 0.24 key units of Space and have a margin difference of at most 0.48. Keep the closest candidate. A period can include a generated gap and a capitalised next letter. Explicit Space ends the run.
- **Missing Space.** Try a split between letters with at least two letters on each side and five overall. Require stronger language support than for a physical miss. Preserve known words, available completions and close contests. No touch is inferred for an omitted Space.
- **Missed left Shift.** An initial A near Shift can be removed when the remaining letters form a name supported by case and context. A name must beat the literal by 36 points. This can distinguish `call atom` from `split the atom`. Folded Markov predictions alone cannot establish a name's capitalisation.

The language score uses the strongest evidence from seeded transitions, enabled shared and app history, or the local Markov pack. Separate boundary examples keep name hints out of ordinary prefix completions. Cursor changes, edits and map changes invalidate stale tap evidence. The trial excludes address and literal fields and respects joined identifiers.

### Repeatable checks

Run `./test.sh` for the built-in cases. To exercise the optional local pack, run the following from the repository root in the build shell. The argument is the common file stem for the three pack files.

```sh
mkdir -p build/boundary-check
find engine/src -name '*.java' >build/boundary-check/sources
javac --release 8 -encoding UTF-8 -d build/boundary-check @build/boundary-check/sources engine/test/kbd/words/BoundaryFlowTest.java
java -ea -cp build/boundary-check kbd.words.BoundaryFlowTest private/characters/mixed
```

The 0.2.5 local pack produced these centre suggestions for the same 50 hand-selected English pairs using synthetic taps on the stock layout. Each row starts with a fresh editor and personal history disabled.

| Input between words | Intended pair offered | Other two-word suggestion |
| --- | ---: | ---: |
| Bottom edge of N | 36/50 | 0 |
| Left edge of period | 36/50 | 0 |
| No separator | 30/50 | 0 |
| Centre of N, a control where the letter should stay | 0/50 | 0 |

These checks include familiar phrases and some valid joined spellings. They measure behaviour on these examples only. Use diagnostic replays to assess real tap distributions and unwanted suggestions before changing automatic correction.

## Typing pace in 0.2.11

Kbd applies a final check to changes that Space would otherwise make automatically. It leaves suggestion order, explicit taps, undo, saved spellings and the existing tap-only repairs alone. If pace protects a word, the editor records a `PACE_PROTECTED` commit. It skips vocabulary training on the possible typo and starts a fresh learning context. Slowing down alone does not count as rejecting a correction.

Android supplies the release time for each physical letter, matching the order in which two overlapping thumbs commit keys. The editor requires an uninterrupted prefix typed in the active field in ordinary English casing. It ignores gaps outside 30–900 ms and requires at least two valid gaps. The lower median prevents a single hesitation from deciding a three-letter word. Neither a wait before the first key nor the delay before committing a word counts. A tapped completion contributes only timing from its physical prefix. The editor discards timing when a cursor move, correction gesture or panel change breaks the sequence.

The first 12 eligible commits build an estimate. The early updates move quickly, then converge more slowly. Once ready, the running estimate changes by one eighth of the difference from the latest word, with that difference limited to half the estimate in either direction. A word gets protection when its median gap is both at least 1.65 times the usual gap and at least 75 ms longer. For a 120 ms baseline the cutoff is 198 ms. These are initial tuning choices. Compare outcomes on a physical device before tuning further.

The predictor stores only the capped count and aggregate gap. The shared model updates after the host confirms an edit. **Try keyboard**, the free typing test and the dedicated diagnostic test can read an existing baseline without modifying it. The diagnostic test still records its own touch timeline with explicit consent.

## App weighting and prediction insights in 0.2.13

Once an app has local history, a candidate with fewer than three observations in that app receives half its usual shared word frequency score for the centre. App evidence, openings and contextual transitions keep their normal weights. The sides retain the full shared score. The comparison leaves exact spellings, saved words, correction logic and cold starts alone. [AppRankingTest](../engine/test/kbd/words/AppRankingTest.java) exercises competition between a dictionary word and a related personal spelling.

[Prediction insights](../README.md#prediction-insights) estimates offer availability on the same manually typed words using a separate predictor loaded from the saved history at input view start. Space must succeed before a word can be sampled. The input thread tracks lengths and passes at most three recent eligible words and a target to a single background worker without a queue. Each offer is compared case-insensitively and counted at most once. A gain requires a personal centre match with no stock centre match. A loss reverses those roles.

The unit of analysis is a sampled word. Accepting suggestions changes which words a user types manually, so counts cannot establish a causal speed improvement. The dashboard records no text, touch positions or timestamps. A change to the opt-in or a reset invalidates outstanding results. The oldest app is evicted when a 33rd app contributes a sample. Each app starts a fresh count after a million samples.

## Text import, recurring typos and net keystrokes in 0.2.14

[Import training text](../README.md#import-training-text) learns word frequencies, openings and up to three words of context. One newline keeps the current context. A blank or skipped line breaks it. The importer folds case, skips identifiers and rejects malformed files before applying any changes. The import shares the ordinary personal ranking weights and has its own storage budget. Later manual observations, including words committed from suggestions, stay in normal history when the user removes an import.

[Personal typos](../README.md#personal-typos) tracks recent hand-typed words changed through Backspace or whole-word deletion. A confirmed Space after the corrected spelling records a qualifying pair. An undo, a suggestion, an unexpected context or moving the cursor interrupts the example. Kbd keeps up to 256 pairs with a maximum count of 10,000 each. A conflicting target suppresses the personal rule. Known words and saved prefixes retain their normal ranking. A matching ordinary automatic repair can still work on Space.

### Repeat-error experiment

[PersonalTypoBenchmark](../engine/cli/kbd/cli/PersonalTypoBenchmark.java) uses three internal edits per target, a missing letter, a doubled letter and a swap. It demonstrates each exact pair three times through the editor. Both comparisons use the same ordinary vocabulary history. The test supplies no touch positions. With the local mixed lexicon and Markov model, the centre slot gave these results.

| Synthetic input | Rules disabled | Rules enabled |
| --- | ---: | ---: |
| Repeated errors on everyday and technical words | 70/72 | 71/72 |
| Repeated errors on invented project names | 0/24 | 24/24 |
| Correct spellings retained | 32/32 | 32/32 |

This tests recall of rehearsed errors. It cannot estimate how often those errors recur in everyday typing, whether the intended target changes, or the effect on unseen mistakes.

```sh
mkdir -p build/typo-benchmark
bash scripts/compile-engine.sh build/typo-benchmark
java -cp build/typo-benchmark/classes kbd.cli.PersonalTypoBenchmark private/characters/mixed.kwd private/characters/mixed.kwm
```

### Net keystrokes

The [savings estimator](../engine/src/kbd/words/KeystrokeSavings.java) compares confirmed edits against one tap per Unicode code point. A completion earns the number inserted less the prefix replaced and the tap taken. A pending automatic gap earns credit when used. An immediate undo cancels the original estimate and costs the original action and Backspace, for a net of −2. When retyping begins, the estimate charges the discarded manual taps and deletion gestures from the latest word. Deleting and retyping four letters with four individual Backspaces costs eight taps. A single hold to delete a four-letter word followed by retyping costs five.

These are estimates. A change of mind can count as a typo. A cursor move or revision beyond the last word ends tracking. The device total is independent of the optional app breakdown and the sampled prediction comparison. Incognito and protected fields pause all three. The keystroke meter retains lengths and costs in memory and persists signed counts. The optional breakdown also saves app identifiers.
