package kbd.keys;

/** Export the same score to the offline synthesizer and the listening preview. */
public final class PrintMelody {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--classics")) {
            for (int score = 0; score < ClassicMelodies.count(); score++) {
                for (int i = 0; i < ClassicMelodies.length(score); i++) {
                    System.out.print(ClassicMelodies.noteAt(score, i));
                    System.out.print(':');
                    System.out.println(ClassicMelodies.unitsAt(score, i));
                }
            }
            return;
        }
        for (int i = 0; i < TrailerMelody.length(); i++) {
            System.out.println(TrailerMelody.noteAt(i));
        }
    }
}
