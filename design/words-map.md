# Word and editing code map

| Entry point | Responsibility |
| --- | --- |
| [Typing.java](../app/src/kbd/ime/Typing.java) | Translates key names into text, Shift, cursor movement and editor actions. Applies replacements through Android's input connection and tracks selection callbacks. Password and raw-key fields bypass context reads. |
| [Editor.java](../engine/src/kbd/words/Editor.java) | Keeps per-editor state for pending spaces, reversible completions and corrections, grouped word deletion and Redo. It passes confirmed words from the current editing session to the predictor. |
| [LineSession.java](../engine/src/kbd/words/LineSession.java) | Tracks consecutive confirmed lines, skips external text and emits a reversible centre choice. [LineSessionTest](../engine/test/kbd/words/LineSessionTest.java) checks editing and privacy boundaries. |
| [LineContinuations.java](../engine/src/kbd/words/LineContinuations.java) | Indexes short next lines by app and prompt digest. [LineContinuationsTest](../engine/test/kbd/words/LineContinuationsTest.java) covers eligibility, confidence, storage limits and clearing. |
| [BoundaryTouches.java](../engine/src/kbd/words/BoundaryTouches.java) | Tracks a bounded run of typed letters and a possible period, plus evidence from the calibrated Space and Shift edges. |
| [BoundaryRanking.java](../engine/src/kbd/words/BoundaryRanking.java) | Compares possible word splits or a capitalised name with literal spellings and competing interpretations. |
| [BoundaryRankingTest](../engine/test/kbd/words/BoundaryRankingTest.java) and [BoundaryFlowTest](../engine/test/kbd/words/BoundaryFlowTest.java) | Check language evidence, protected fields, calibrated taps, centre and side choices, learning and undo. The optional pack run also measures 50 word pairs. |
| [JoinedToken.java](../engine/src/kbd/words/JoinedToken.java) | Finds address and identifier boundaries, ranks suffixes and specifies which segment to replace. [JoinedTokenTest](../engine/test/kbd/words/JoinedTokenTest.java) checks case, spacing and undo. |
| [AddressRecorder.java](../engine/src/kbd/words/AddressRecorder.java) | Tracks only successful current-session edits up to an address boundary. Skips URL paths and queries. |
| [AddressBook.java](../engine/src/kbd/words/AddressBook.java) | Validates, counts, saves and matches domains and mailboxes. [AddressBookTest](../engine/test/kbd/words/AddressBookTest.java) covers recording, filtering and persistence. |
| [Punctuation.java](../engine/src/kbd/words/Punctuation.java) | Recognises marks, closing quotes, numbers and address prefixes. [PunctuationTest](../engine/test/kbd/words/PunctuationTest.java) exercises the editor's removable separator and interaction with suggestions. |
| [Edit.java](../engine/src/kbd/words/Edit.java) | Represents a replacement as UTF-16 units to remove before the cursor and a string to insert. |
| [TypingStats.java](../engine/src/kbd/words/TypingStats.java) | Counts commit and undo events from successful edits without retaining their content. |
| [MessagingTerms.java](../engine/src/kbd/words/MessagingTerms.java) | Protects exact chat abbreviations and adds low-weight matches after two letters. |
| [Predictor.java](../engine/src/kbd/words/Predictor.java) | Ranks three slots using up to three preceding words. It combines the English and technical seeds with shared and app-specific counts. It serializes bounded personal counts for private storage. |
| [WordPace.java](../engine/src/kbd/words/WordPace.java) | Measures physical letter gaps for one word. Stages one observation for the exact edit the host can confirm. [WordPaceTest](../engine/test/kbd/words/WordPaceTest.java) checks editing, timing, privacy and counts. |
| [TypingPace.java](../engine/src/kbd/words/TypingPace.java) | Maintains the shared estimate, compares a word with the baseline and serialises the aggregate. [TypingPaceTest](../engine/test/kbd/words/TypingPaceTest.java) tests cold starts, adaptation, thresholds, reset and portability. |
| [TextTraining.java](../engine/src/kbd/words/TextTraining.java) | Streams bounded UTF-8 lines into independent word and context counts. [Integration tests](../engine/test/kbd/words/TrainingIntegrationTest.java) check ranking, isolation and persistence. |
| [TypoEdits.java](../engine/src/kbd/words/TypoEdits.java) | Recognises confirmed manual suffix and whole-word changes. [PersonalTypos](../engine/src/kbd/words/PersonalTypos.java) validates spelling pairs and counts consistent examples. [TypoReport](../engine/src/kbd/words/TypoReport.java) snapshots them for review and export. |
| [PersonalTypoBenchmark.java](../engine/cli/kbd/cli/PersonalTypoBenchmark.java) | Replays repeat errors with personal rules enabled and disabled on the same vocabulary. |
| [PersonalDictionary.java](../engine/src/kbd/words/PersonalDictionary.java) | Stores 512 explicit spellings independently of vocabulary eviction. Prefix completion preserves the saved case. |
| [CorrectionRejections.java](../engine/src/kbd/words/CorrectionRejections.java) | Tracks up to 512 recently rejected spelling pairs. The second rejection moves the repair to the side. [PersonalDictionaryTest](../engine/test/kbd/words/PersonalDictionaryTest.java) covers persistence, forgetting, capacity and ranking. |
| [LiteralWordTest.java](../engine/test/kbd/words/LiteralWordTest.java) | Checks literal boundaries, ownership of learned text, saved mixed-case prefixes and rejection feedback after a successful host edit. |
| [LanguageModel.java](../engine/src/kbd/words/LanguageModel.java) | Counts possible successors at each context length. |
| [LanguageSeed.java](../engine/src/kbd/words/LanguageSeed.java) | Holds the initial English words, technical vocabulary, example sequences and common spelling fixes. |
| [WordText.java](../engine/src/kbd/words/WordText.java) | Identifies word boundaries, case and learnable tokens. |
| [TouchWord.java](../engine/src/kbd/words/TouchWord.java) | Keeps only the active word’s physical taps, checks alignment with the editor and caches the decoder result. |
| [WordMarkov.java](../engine/src/kbd/words/WordMarkov.java) | Validates the packed model and finds continuations by suffix. |
| [NextWords.java](../engine/src/kbd/words/NextWords.java) | Combines conditional probabilities and ranks completions, competing repairs and ambiguous contractions. |
| [Suggestions.java](../engine/src/kbd/words/Suggestions.java) | Pairs the visible slots with the repair to dismiss on undo. |
| [LongWordRescue.java](../engine/src/kbd/words/LongWordRescue.java) | Chooses a clear candidate under a length-normalised cost budget. |
| [RescueIndex.java](../engine/src/kbd/words/RescueIndex.java) | Indexes dictionary terms by length and pairs of letters for bounded lookup. |
| [KeyboardEditDistance.java](../engine/src/kbd/words/KeyboardEditDistance.java) | Scores edits using calibrated edge margins or key centres when touches are unavailable. |
| [TypoRescue.java](../engine/src/kbd/words/TypoRescue.java) | Checks for compound mistakes only after ordinary predictions fail. |
| [MarkovEditorTest.java](../engine/test/kbd/words/MarkovEditorTest.java) | Checks context, personal history, acceptance, undo and protected inputs. |
| [WordLexicon.java](../engine/src/kbd/words/WordLexicon.java) | Packs and validates the corpus dictionary and looks up exact word counts. |
| [DictionaryCompletions.java](../engine/src/kbd/words/DictionaryCompletions.java) | Selects frequent completions within the sorted range of matching dictionary entries. |
| [Contractions.java](../engine/src/kbd/words/Contractions.java) | Restores apostrophes in typed words, spelling repairs and completions. Checks for nearby unambiguous forms and preserves ambiguous literal words. |
| [KeyNeighbors.java](../engine/src/kbd/words/KeyNeighbors.java) | Derives adjacent letters from the stock key layout. |
| [LetterEdits.java](../engine/src/kbd/words/LetterEdits.java) | Finds the two most frequent distinct spellings one insertion or deletion away, merging built-in and corpus words. |
| [NearbyWords.java](../engine/src/kbd/words/NearbyWords.java) | Searches for up to three neighbouring-key substitutions, pruning absent prefixes and discarding incomplete searches. |
| [DictionaryRepair.java](../engine/src/kbd/words/DictionaryRepair.java) | Compares length changes with nearby-key candidates and decides when Space can commit a repair. |
| [NumberRowRepair.java](../engine/src/kbd/words/NumberRowRepair.java) | Checks accidental number-row taps against a bounded subset of the dictionary. |
| [CorrectionFlowTest.java](../engine/test/kbd/words/CorrectionFlowTest.java) | Exercises suggestion slots, physical taps, acceptance, Space, undo and fallback settings with synthetic or packaged language assets. |
| [RepairRanking.java](../engine/src/kbd/words/RepairRanking.java) | Scores competing repairs and compares strong contextual words with completions on near-boundary taps. [RepairRankingTest](../engine/test/kbd/words/RepairRankingTest.java) covers evidence, ambiguity, input guards and budgets. |
| [DictationTest.java](../engine/test/kbd/words/DictationTest.java) | Checks spacing and separation of dictated text from typed training data. |
| [Spelling.java](../engine/src/kbd/words/Spelling.java) | Generates the initial spelling proposal and determines eligibility for automatic changes. The joint ranker can withhold an automatic change. |
| [WordsTest.java](../engine/test/kbd/words/WordsTest.java) | Exercises the portable engine on the JVM with synthetic editing and learning sequences. |

The editor adds up to three frequent prefix matches to the contextual and personalised predictions. The dictionary uses binary search to bound the prefix range. Exact words retain the middle slot unless a curated spelling rule applies. An unambiguous contraction such as `im` gets a central offer even if a previous version learned the unpunctuated form. Previously learned forms require a tap. Ambiguous contractions such as `well` normally keep the original in the middle. [Strong contextual evidence](word-prediction.md) can move the contraction into the centre. Space preserves the original either way.

**Auto-correct on Space** defaults to on. Turning it off keeps suggestions available. Mixed case and all caps bypass automatic correction. Mid-sentence capitals usually need a tap, with an exception for first-person contractions such as `Im`.

- The curated contraction and typo lists can correct short words.
- Dictionary spellings and completed repairs share the same apostrophe rules. For a weak or absent dictionary match, a neighbouring key and a swap can suggest a contraction such as `Ijst` → `Isn't`. This combined guess requires a tap. The original stays on the left.
- Adjacent swaps and touch-based letter changes require at least five letters and a target with 20 corpus occurrences or a built-in word for automatic correction. A swap requires exactly one dictionary alternative. Four-letter swaps can appear as suggestions.
- When physical evidence is inconclusive, the dictionary fallback preserves live prefixes and searches for an omitted or stray letter from three characters onward. A missed double gets preference over a similarly frequent alternative. A second plausible repair can occupy the right slot. Space needs at least five typed characters, unchanged first and last letters, no rival with 20 occurrences, and an eightfold lead. The target must have 500 occurrences, reduced to 100 for a built-in word or a repeated-letter repair.
- At five letters, the fallback also checks a single neighbouring key, then two if neither single edits nor single substitutions have a common match. A single substitution needs 100 occurrences for Space, two need 1,000. Both require an eightfold lead and no common length-changing alternative. The neighbour search stops at 2,048 dictionary probes.
- An interior number can represent the key directly below it in a token of at least six characters. Require two matching leading letters, at most two other adjacent letter misses and a clear frequency winner. A digit-only repair or a conventional digit substitution that forms a word requires a tap. The automatic rule requires at least 64 occurrences and five times the runner-up count. This heuristic may still misinterpret an unfamiliar identifier in a normal text field.

Immediate Backspace restores the original spelling and suppresses that correction for the current editor session. The Android host calls `Editor.confirmEdit` after a successful edit. Two explicit rejections of the same ordinary spelling pair also affect future sessions. The predictor can only learn a rejection for text owned by this editor. One-word literal mode excludes the token from subsequent training contexts. A learned phrase may occupy the center at a word boundary when each continuation has enough consistent observations.

The engine learns confirmed single words and transitions originating in the current editing session. Incognito and Android's no-personalized-learning flag use stock predictions. URL and email fields offer tap-only completions with independent history. Literal fields use direct typing. This prototype models ordinary word sequences up to three offered words. Approved multiline snippets and correction history across editing sessions remain separate work.
