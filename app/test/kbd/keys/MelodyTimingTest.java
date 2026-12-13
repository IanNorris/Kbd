package kbd.keys;

public final class MelodyTimingTest {
    private static final int BEAT = 2;

    public static void main(String[] args) {
        spacesOutBurstsWithinTapLatency();
        followsRelativeDurations();
        schedulesCompletionAtAverageLetterCadence();
        followsScoreDurationsDuringCompletions();
        interruptsCompletionsForRealInput();
        boundsAndClearsPendingNotes();
        forgetsOldCadenceAfterAPause();
    }

    private static void spacesOutBurstsWithinTapLatency() {
        MelodyTiming timing = new MelodyTiming();
        tapAndPlay(timing, 1000);
        tapAndPlay(timing, 1160);
        long last = tapAndPlay(timing, 1320);
        timing.tap(1340, true);
        long due = timing.nextAt(BEAT);
        assert due - last > 60 : "A 20 ms burst should sound less compressed";
        assert due - 1340 <= 76 : "A tap must stay within its audio delay budget";
        timing.consumed(due, true);
        assert timing.nextAt(BEAT) == MelodyTiming.NO_NOTE;
    }

    private static void followsRelativeDurations() {
        MelodyTiming timing = regularLetters();
        timing.tap(1250, true);
        long eighth = timing.nextAt(1);
        long quarter = timing.nextAt(BEAT);
        long half = timing.nextAt(4);
        assert eighth >= 1250 && eighth < quarter && quarter < half;
        assert half <= 1250 + 76;
    }

    private static void schedulesCompletionAtAverageLetterCadence() {
        MelodyTiming timing = new MelodyTiming();
        tapAndPlay(timing, 1000);
        tapAndPlay(timing, 1070);
        tapAndPlay(timing, 1200);
        timing.tap(1210, false);
        timing.consumed(timing.nextAt(BEAT), true);
        timing.complete(1210, 3);
        long first = timing.nextAt(BEAT);
        timing.consumed(first, true);
        for (long due = first + 100; due <= first + 200; due += 100) {
            assert timing.nextAt(BEAT) == due : "Use the mean of real letter intervals";
            timing.consumed(due, true);
        }
        assert timing.nextAt(BEAT) == MelodyTiming.NO_NOTE;
    }

    private static void followsScoreDurationsDuringCompletions() {
        MelodyTiming timing = new MelodyTiming();
        tapAndPlay(timing, 1000);
        tapAndPlay(timing, 1030);
        long last = tapAndPlay(timing, 1060);
        timing.complete(1065, 4);
        long eighth = timing.nextAt(1);
        assert eighth == last + 45 : "Very short notes retain a minimum onset interval";
        timing.consumed(eighth, true);
        long quarter = timing.nextAt(BEAT);
        assert quarter == eighth + 65;
        timing.consumed(quarter, true);
        long half = timing.nextAt(2 * BEAT);
        assert half == quarter + 130;
        timing.consumed(half, true);
        assert timing.nextAt(1) == half + 45 : "A long note does not hold back the following short notes";
    }

    private static void interruptsCompletionsForRealInput() {
        MelodyTiming timing = regularLetters();
        timing.complete(1204, 8);
        long first = timing.nextAt(BEAT);
        timing.consumed(first, true);
        timing.tap(1315, true);
        timing.tap(1330, true);
        long due = timing.nextAt(BEAT);
        assert due >= 1315 && due <= 1315 + 76;
        timing.consumed(due, true);
        due = timing.nextAt(BEAT);
        assert due >= 1330 && due <= 1330 + 76;
        timing.consumed(due, true);
        assert timing.nextAt(BEAT) == MelodyTiming.NO_NOTE;
    }

    private static void boundsAndClearsPendingNotes() {
        MelodyTiming timing = regularLetters();
        timing.complete(1204, Integer.MAX_VALUE);
        int notes = 0;
        for (long due = timing.nextAt(BEAT); due != MelodyTiming.NO_NOTE; due = timing.nextAt(BEAT)) {
            notes++;
            assert notes <= 12 : "An unusually long completion must have a finite playback budget";
            timing.consumed(due, true);
        }
        assert notes > 1;
        timing.tap(3000, true);
        timing.complete(3005, 4);
        timing.clear();
        assert timing.nextAt(BEAT) == MelodyTiming.NO_NOTE;
        assert tapAndPlay(timing, 3010) == 3022;
    }

    private static void forgetsOldCadenceAfterAPause() {
        MelodyTiming timing = regularLetters();
        long first = tapAndPlay(timing, 2000);
        timing.complete(2005, 2);
        assert timing.nextAt(BEAT) == first + 160;
    }

    private static MelodyTiming regularLetters() {
        MelodyTiming timing = new MelodyTiming();
        tapAndPlay(timing, 1000);
        tapAndPlay(timing, 1100);
        tapAndPlay(timing, 1200);
        return timing;
    }

    private static long tapAndPlay(MelodyTiming timing, long at) {
        timing.tap(at, true);
        long due = timing.nextAt(BEAT);
        assert due != MelodyTiming.NO_NOTE;
        timing.consumed(due, true);
        return due;
    }
}
