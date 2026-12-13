package kbd.keys;

/** Export the same score to the offline synthesizer and the listening preview. */
public final class PrintMelody {
    public static void main(String[] args) {
        if (args.length == 0) {
            for (int i = 0; i < TrailerMelody.length(); i++) System.out.println(TrailerMelody.noteAt(i));
        } else if (args[0].equals("--classics")) {
            for (int score = 0; score < ClassicMelodies.count(); score++) printScore(score);
        } else if (args[0].equals("--toccata")) {
            printScore(ClassicMelodies.TOCCATA);
        } else {
            throw new IllegalArgumentException("Unknown score");
        }
    }

    private static void printScore(int score) {
        for (int i = 0; i < ClassicMelodies.length(score); i++) {
            System.out.print(ClassicMelodies.noteAt(score, i));
            System.out.print(':');
            System.out.println(ClassicMelodies.unitsAt(score, i));
        }
    }
}
