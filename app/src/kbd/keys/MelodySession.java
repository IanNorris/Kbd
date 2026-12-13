package kbd.keys;

/** Keeps score positions when a keyboard view or its audio player is recreated. */
public final class MelodySession {
    final MelodySequence classics = new MelodySequence(true);
    final MelodySequence trailer = new MelodySequence(false);
}
