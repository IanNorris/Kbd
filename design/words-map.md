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
| [WordsTest.java](../engine/test/kbd/words/WordsTest.java) | Exercises the portable engine on the JVM with synthetic editing and learning sequences. |

Space can correct a word from the common misspelling table. The first Backspace restores the original prefix and temporarily suppresses the same correction in the active editor. A candidate at the exact typed spelling stays in the center. A learned phrase may occupy the center at a word boundary when each continuation has enough consistent observations.

The engine learns confirmed single words and transitions originating in the current editing session. Incognito and Android's no-personalized-learning flag use stock predictions. URL, email and literal fields use direct typing. This prototype models ordinary word sequences up to three offered words. Approved multiline snippets, touch-driven corrections, and correction history across editing sessions remain separate work.
