# Word and editing code map

| Entry point | Responsibility |
| --- | --- |
| [Typing.java](../app/src/kbd/ime/Typing.java) | Translates key names into text, Shift, cursor movement and editor actions. Applies replacements through Android's input connection and tracks selection callbacks. Password and raw-key fields bypass context reads. |
| [Editor.java](../engine/src/kbd/words/Editor.java) | Keeps per-editor state for pending spaces, reversible completions and corrections, grouped word deletion and Redo. It passes confirmed words from the current editing session to the predictor. |
| [Edit.java](../engine/src/kbd/words/Edit.java) | Represents a replacement as UTF-16 units to remove before the cursor and a string to insert. |
| [Predictor.java](../engine/src/kbd/words/Predictor.java) | Ranks three slots using up to three preceding words. It combines the English and technical seeds with shared and app-specific counts. It serializes bounded personal counts for private storage. |
| [LanguageModel.java](../engine/src/kbd/words/LanguageModel.java) | Counts possible successors at each context length. |
| [LanguageSeed.java](../engine/src/kbd/words/LanguageSeed.java) | Holds the initial English words, technical vocabulary, example sequences and common spelling fixes. |
| [WordText.java](../engine/src/kbd/words/WordText.java) | Identifies word boundaries, case and learnable tokens. |
| [TouchWord.java](../engine/src/kbd/words/TouchWord.java) | Keeps only the active word’s physical taps, checks alignment with the editor and caches the decoder result. |
| [WordLexicon.java](../engine/src/kbd/words/WordLexicon.java) | Packs and validates the corpus dictionary and looks up exact word counts. |
| [DictionaryCompletions.java](../engine/src/kbd/words/DictionaryCompletions.java) | Selects frequent completions within the sorted range of matching dictionary entries. |
| [Contractions.java](../engine/src/kbd/words/Contractions.java) | Restores apostrophes and identifies ambiguous forms that require a tap. |
| [KeyNeighbors.java](../engine/src/kbd/words/KeyNeighbors.java) | Derives adjacent letters from the stock key layout. |
| [NumberRowRepair.java](../engine/src/kbd/words/NumberRowRepair.java) | Checks accidental number-row taps against a bounded subset of the dictionary. |
| [CorrectionFlowTest.java](../engine/test/kbd/words/CorrectionFlowTest.java) | Exercises suggestion slots, physical taps, acceptance, Space, undo and fallback settings with synthetic or packaged language assets. |
| [Spelling.java](../engine/src/kbd/words/Spelling.java) | Ranks known swaps ahead of uncertain touch alternatives and decides which proposals can be automatic. |
| [WordsTest.java](../engine/test/kbd/words/WordsTest.java) | Exercises the portable engine on the JVM with synthetic editing and learning sequences. |

The editor adds up to three frequent prefix matches to the contextual and personalised predictions. The dictionary uses binary search to bound the prefix range. Exact words retain the middle slot unless a curated spelling rule applies. An unambiguous contraction such as `im` gets a central offer even if a previous version learned the unpunctuated form. Previously learned forms require a tap. Ambiguous contractions such as `well` keep their literal spelling in the middle with the contraction on the left.

**Auto-correct on Space** defaults to on. Turning it off keeps suggestions available. Mixed case and all caps bypass automatic correction. Mid-sentence capitals usually need a tap, with an exception for first-person contractions such as `Im`.

- The curated contraction and typo lists can correct short words.
- Adjacent swaps and touch-based letter changes require at least five letters and a target with 20 corpus occurrences or a built-in word for automatic correction. A swap requires exactly one dictionary alternative. Four-letter swaps can appear as suggestions.
- When physical evidence is inconclusive, a single adjacent-letter replacement can recover words like `alreasy`. This fallback skips live dictionary prefixes. An automatic change requires at least 100 occurrences and eight times the runner-up count.
- An interior number can represent the key directly below it in a token of at least six characters. Require two matching leading letters, at most two other adjacent letter misses and a clear frequency winner. A digit-only repair or a conventional digit substitution that forms a word requires a tap. The automatic rule requires at least 64 occurrences and five times the runner-up count. This heuristic may still misinterpret an unfamiliar identifier in a normal text field.

Immediate Backspace restores the original spelling and suppresses that correction for the current editor session. A learned phrase may occupy the center at a word boundary when each continuation has enough consistent observations.

The engine learns confirmed single words and transitions originating in the current editing session. Incognito and Android's no-personalized-learning flag use stock predictions. URL, email and literal fields use direct typing. This prototype models ordinary word sequences up to three offered words. Approved multiline snippets and correction history across editing sessions remain separate work.
