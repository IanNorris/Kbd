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
| [Spelling.java](../engine/src/kbd/words/Spelling.java) | Ranks known swaps ahead of uncertain touch alternatives and decides which proposals can be automatic. |
| [WordsTest.java](../engine/test/kbd/words/WordsTest.java) | Exercises the portable engine on the JVM with synthetic editing and learning sequences. |

The editor checks familiar spelling errors, adjacent transpositions and touch-based alternatives. A known original spelling wins, except for the explicit misspelling table. Learned words are protected during personal prediction. When a correction is offered, the original stays available on the left.

**Auto-correct on Space** defaults to on. New automatic corrections require at least five letters and a target with at least 20 corpus uses or a built-in word. Swap corrections also require exactly one dictionary alternative. For suggestions, swaps need at least four letters and a target with five occurrences or built-in status. Capitalised mid-sentence words stay suggestion-only. Mixed case, all caps and identifiers bypass these spelling changes. The existing explicit typo table can still correct short errors such as `teh`. Disabling the setting leaves suggestions available.

Immediate Backspace restores the original spelling and suppresses that correction for the current editor session. A candidate at the exact typed spelling stays in the center. A learned phrase may occupy the center at a word boundary when each continuation has enough consistent observations.

The engine learns confirmed single words and transitions originating in the current editing session. Incognito and Android's no-personalized-learning flag use stock predictions. URL, email and literal fields use direct typing. This prototype models ordinary word sequences up to three offered words. Approved multiline snippets and correction history across editing sessions remain separate work.
