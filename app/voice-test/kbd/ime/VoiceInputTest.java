package kbd.ime;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import kbd.app.MicrophonePermission;

public class VoiceInputTest {
    public static void main(String[] arguments) {
        unavailable();
        permission();
        finalOnly();
        cancellation();
        stopping();
        timeouts();
        errors();
        System.out.println("VoiceInput smoke passed");
    }

    private static void unavailable() {
        Fixture older = new Fixture();
        Build.VERSION.SDK_INT = 30;
        assert !older.voice.available();
        older.voice.toggle();
        assert SpeechRecognizer.availabilityChecks == 0;
        older.expectNoCapture();

        Fixture unsupported = new Fixture();
        SpeechRecognizer.available = false;
        assert !unsupported.voice.available();
        unsupported.voice.toggle();
        assert SpeechRecognizer.availabilityChecks > 0;
        unsupported.expectNoCapture();
    }

    private static void permission() {
        Fixture fixture = new Fixture();
        fixture.context.microphone = false;
        fixture.voice.toggle();
        assert fixture.context.activities.size() == 1;
        Intent activity = fixture.context.activities.get(0);
        assert activity.target == MicrophonePermission.class;
        assert (activity.flags & Intent.FLAG_ACTIVITY_NEW_TASK) != 0;
        assert SpeechRecognizer.created.isEmpty() && !fixture.voice.active();

        MicrophonePermission temporaryDenial = new MicrophonePermission();
        temporaryDenial.create();
        assert temporaryDenial.permissionRequests == 1;
        temporaryDenial.rationale = true;
        respond(temporaryDenial, PackageManager.PERMISSION_DENIED);
        assert temporaryDenial.finished && temporaryDenial.toasts.get(0).contains("again");
        fixture.voice.toggle();
        assert fixture.context.activities.size() == 2;
        assert SpeechRecognizer.created.isEmpty();

        MicrophonePermission permanentDenial = new MicrophonePermission();
        permanentDenial.create();
        respond(permanentDenial, PackageManager.PERMISSION_DENIED);
        assert permanentDenial.finished && permanentDenial.toasts.get(0).contains("settings");

        MicrophonePermission grant = new MicrophonePermission();
        grant.create();
        grant.microphone = true;
        fixture.context.microphone = true;
        respond(grant, PackageManager.PERMISSION_GRANTED);
        assert grant.finished && grant.toasts.get(0).contains("again");
        assert SpeechRecognizer.created.isEmpty() && fixture.states.isEmpty();

        SpeechRecognizer started = fixture.tapMic();
        assert started.startedWith != null;
        fixture.voice.cancel();
        expectRelease(started, true);
    }

    private static void respond(MicrophonePermission activity, int value) {
        activity.onRequestPermissionsResult(activity.requestCode,
                new String[]{Manifest.permission.RECORD_AUDIO}, new int[]{value});
    }

    private static void finalOnly() {
        Fixture fixture = new Fixture();
        assert fixture.voice.available();
        fixture.expectNoCapture();
        SpeechRecognizer recognizer = fixture.tapMic();
        Intent request = recognizer.startedWith;
        assert RecognizerIntent.ACTION_RECOGNIZE_SPEECH.equals(request.action);
        assert Locale.getDefault().toLanguageTag().equals(request.extras.get(RecognizerIntent.EXTRA_LANGUAGE));
        assert Boolean.TRUE.equals(request.extras.get(RecognizerIntent.EXTRA_PREFER_OFFLINE));
        assert Boolean.FALSE.equals(request.extras.get(RecognizerIntent.EXTRA_PARTIAL_RESULTS));

        recognizer.listener.onPartialResults(SpeechRecognizer.result("partial"));
        assert fixture.finalTexts.isEmpty() && fixture.voice.active();
        recognizer.callbackOnRelease = true;
        recognizer.listener.onResults(SpeechRecognizer.result("  hello  "));
        recognizer.listener.onResults(SpeechRecognizer.result("duplicate"));
        assert fixture.finalTexts.equals(Collections.singletonList("hello"));
        assert fixture.states.equals(Arrays.asList("listening", "idle"));
        expectRelease(recognizer, false);
        assert Handler.pendingTasks() == 0;
    }

    private static void cancellation() {
        Fixture fixture = new Fixture();
        SpeechRecognizer old = fixture.tapMic();
        old.callbackOnRelease = true;
        fixture.voice.cancel();
        expectRelease(old, true);
        assert Handler.pendingTasks() == 0;
        old.listener.onResults(SpeechRecognizer.result("after focus change"));
        assert fixture.finalTexts.isEmpty();

        SpeechRecognizer current = fixture.tapMic();
        old.listener.onReadyForSpeech(new Bundle());
        old.listener.onEndOfSpeech();
        old.listener.onError(SpeechRecognizer.ERROR_AUDIO);
        old.listener.onResults(SpeechRecognizer.result("after restart"));
        assert fixture.finalTexts.isEmpty() && fixture.voice.active() && !fixture.voice.finishing();
        assert Handler.pendingTasks() == 1;
        current.listener.onResults(SpeechRecognizer.result("current"));
        assert fixture.finalTexts.equals(Collections.singletonList("current"));
        expectRelease(current, false);
    }

    private static void stopping() {
        Fixture fixture = new Fixture();
        SpeechRecognizer recognizer = fixture.tapMic();
        fixture.voice.toggle();
        assert recognizer.stops == 1 && fixture.voice.active() && fixture.voice.finishing();
        recognizer.listener.onReadyForSpeech(new Bundle());
        recognizer.listener.onEndOfSpeech();
        assert fixture.states.equals(Arrays.asList("listening", "finishing"));
        fixture.voice.toggle();
        expectRelease(recognizer, true);
        assert !fixture.voice.active() && !fixture.voice.finishing();
        recognizer.listener.onResults(SpeechRecognizer.result("cancelled after stopping"));
        assert fixture.finalTexts.isEmpty();

        SpeechRecognizer automatic = fixture.tapMic();
        automatic.listener.onEndOfSpeech();
        assert fixture.voice.active() && fixture.voice.finishing() && automatic.stops == 0;
        automatic.listener.onResults(SpeechRecognizer.result("finished"));
        assert fixture.finalTexts.equals(Collections.singletonList("finished"));
        expectRelease(automatic, false);
    }

    private static void timeouts() {
        Fixture startup = new Fixture();
        SpeechRecognizer hungStarting = startup.tapMic();
        advanceToExpiry(startup, 10_000);
        expectRelease(hungStarting, true);

        Fixture listening = new Fixture();
        SpeechRecognizer hungListening = listening.tapMic();
        Handler.advanceBy(9_000);
        hungListening.listener.onReadyForSpeech(new Bundle());
        advanceToExpiry(listening, 60_000);
        expectRelease(hungListening, true);

        Fixture finishing = new Fixture();
        SpeechRecognizer hungFinishing = finishing.tapMic();
        hungFinishing.listener.onReadyForSpeech(new Bundle());
        finishing.voice.toggle();
        hungFinishing.listener.onReadyForSpeech(new Bundle());
        advanceToExpiry(finishing, 10_000);
        expectRelease(hungFinishing, true);
    }

    private static void advanceToExpiry(Fixture fixture, long duration) {
        Handler.advanceBy(duration - 1);
        assert fixture.voice.active();
        Handler.advanceBy(1);
        assert !fixture.voice.active() && fixture.finalTexts.isEmpty();
        assert Handler.pendingTasks() == 0;
        assert fixture.context.toasts.get(0).contains("timed out");
    }

    private static void errors() {
        Fixture fixture = new Fixture();
        SpeechRecognizer unavailableLanguage = fixture.tapMic();
        unavailableLanguage.listener.onError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE);
        expectRelease(unavailableLanguage, false);
        assert fixture.context.toasts.get(0).contains("language");
        assert !fixture.voice.active() && Handler.pendingTasks() == 0;

        SpeechRecognizer brokenStop = fixture.tapMic();
        brokenStop.failStop = true;
        fixture.voice.toggle();
        expectRelease(brokenStop, true);
        assert !fixture.voice.active() && Handler.pendingTasks() == 0;

        SpeechRecognizer.failStart = true;
        fixture.voice.toggle();
        expectRelease(SpeechRecognizer.created.get(2), true);
        assert !fixture.voice.active() && Handler.pendingTasks() == 0;
        assert fixture.finalTexts.isEmpty();
    }

    private static void expectRelease(SpeechRecognizer recognizer, boolean cancelled) {
        assert recognizer.destroys == 1;
        assert recognizer.cancels == (cancelled ? 1 : 0);
    }

    private static class Fixture {
        final Context context = new Context();
        final List<String> states = new ArrayList<>();
        final List<String> finalTexts = new ArrayList<>();
        final VoiceInput voice = new VoiceInput(context, this::recordState, finalTexts::add);

        Fixture() {
            Build.VERSION.SDK_INT = 35;
            SpeechRecognizer.reset();
            Handler.reset();
            context.microphone = true;
        }

        void recordState() {
            states.add(voice.finishing() ? "finishing" : voice.active() ? "listening" : "idle");
        }

        void expectNoCapture() {
            assert SpeechRecognizer.created.isEmpty();
            assert context.activities.isEmpty() && !voice.active();
            assert Handler.pendingTasks() == 0;
        }

        SpeechRecognizer tapMic() {
            int before = SpeechRecognizer.created.size();
            voice.toggle();
            assert voice.active() && SpeechRecognizer.created.size() == before + 1;
            return SpeechRecognizer.created.get(before);
        }
    }
}
