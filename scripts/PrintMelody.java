package kbd.keys;

/** Export the same score to the offline synthesizer and the listening preview. */
public final class PrintMelody {
    public static void main(String[] args) {
        for (int i = 0; i < TrailerMelody.length(); i++) {
            System.out.println(TrailerMelody.noteAt(i));
        }
    }
}
