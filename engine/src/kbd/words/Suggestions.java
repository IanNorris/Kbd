package kbd.words;

/** Keep the chosen repair with its slots so undo dismisses exactly what was accepted. */
final class Suggestions {
    final String[] slots = {"", "", ""};
    final Spelling repair;

    Suggestions(Spelling repair) {
        this.repair = repair;
    }
}
