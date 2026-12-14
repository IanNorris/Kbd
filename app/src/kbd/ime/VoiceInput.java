package kbd.ime;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;
import kbd.app.MicrophonePermission;

/** Main-thread controller for a single user-initiated on-device dictation session. */
public final class VoiceInput {
    private static final long RESPONSE_TIMEOUT_MS = 10_000;
    private static final long LISTEN_TIMEOUT_MS = 60_000;
    private static final String NO_SPEECH = "No speech recognized. Try again.";
    private static final String UNAVAILABLE = "No on-device recogniser. Check Voice typing in Kbd settings.";

    private final Context context;
    private final Runnable onStateChanged;
    private final Consumer<String> onFinalText;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Session session;

    public VoiceInput(Context context, Runnable onStateChanged, Consumer<String> onFinalText) {
        this.context = context;
        this.onStateChanged = onStateChanged;
        this.onFinalText = onFinalText;
    }

    public boolean available() {
        return available(context);
    }

    public static boolean available(Context context) {
        try {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
        } catch (RuntimeException error) {
            return false;
        }
    }

    public boolean active() {
        return session != null;
    }

    public boolean finishing() {
        return session != null && session.finishing;
    }

    public void toggle() {
        if (!active()) {
            start();
        } else if (finishing()) {
            cancel();
        } else {
            stop(session);
        }
    }

    public void cancel() {
        if (active()) {
            finish(session, true);
        }
    }

    private void start() {
        try {
            if (!available()) {
                show(Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                        ? "On-device voice typing requires Android 12 or later." : UNAVAILABLE);
                return;
            }
            if (!MicrophonePermission.granted(context)) {
                MicrophonePermission.open(context);
                return;
            }
            startListening();
        } catch (RuntimeException error) {
            cancel();
            show("Couldn't start on-device voice typing. Try again.");
            return;
        }
        onStateChanged.run();
    }

    private void startListening() {
        Session started = new Session(SpeechRecognizer.createOnDeviceSpeechRecognizer(context));
        session = started;
        started.recognizer.setRecognitionListener(started);
        started.armTimeout(RESPONSE_TIMEOUT_MS);
        started.recognizer.startListening(recognitionRequest());
    }

    // Language availability and downloads must use the same request as dictation.
    public static Intent recognitionRequest() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
    }

    private void stop(Session current) {
        beginFinishing(current);
        try {
            current.recognizer.stopListening();
        } catch (RuntimeException error) {
            fail(current, "Couldn't finish voice typing. Try again.", true);
            return;
        }
        onStateChanged.run();
    }

    private void beginFinishing(Session current) {
        current.finishing = true;
        current.armTimeout(RESPONSE_TIMEOUT_MS);
    }

    private boolean finish(Session current, boolean cancel) {
        if (session != current) {
            return false;
        }
        // Detach first so callbacks from release cannot reach a later editor or session.
        session = null;
        handler.removeCallbacks(current.timeout);
        if (cancel) {
            try {
                current.recognizer.cancel();
            } catch (RuntimeException ignored) {
                // Still release the recognizer if the service rejected cancellation.
            }
        }
        try {
            current.recognizer.destroy();
        } catch (RuntimeException ignored) {
            // The recognizer can disappear when its service exits.
        }
        onStateChanged.run();
        return true;
    }

    private void fail(Session current, String message, boolean cancel) {
        if (finish(current, cancel)) {
            show(message);
        }
    }

    private void show(String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    private static String messageFor(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:
                return "On-device voice typing doesn't support your device language.";
            case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE:
                return "Download offline speech for your device language, then try again.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "Allow microphone access for Kbd in Android settings to use voice typing.";
            case SpeechRecognizer.ERROR_AUDIO:
                return "Couldn't use the microphone. Check microphone access and try again.";
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return NO_SPEECH;
            default:
                return "On-device voice typing stopped. Try again.";
        }
    }

    private final class Session implements RecognitionListener {
        final SpeechRecognizer recognizer;
        final Runnable timeout = () -> fail(this, "Voice typing timed out. Try again.", true);
        boolean finishing;

        Session(SpeechRecognizer recognizer) {
            this.recognizer = recognizer;
        }

        void armTimeout(long delay) {
            handler.removeCallbacks(timeout);
            handler.postDelayed(timeout, delay);
        }

        @Override
        public void onReadyForSpeech(Bundle params) {
            if (session == this && !finishing) {
                armTimeout(LISTEN_TIMEOUT_MS);
            }
        }

        @Override
        public void onEndOfSpeech() {
            if (session == this && !finishing) {
                beginFinishing(this);
                onStateChanged.run();
            }
        }

        @Override
        public void onResults(Bundle results) {
            if (!finish(this, false)) {
                return;
            }
            ArrayList<String> candidates = results == null ? null
                    : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (candidates != null && !candidates.isEmpty() && candidates.get(0) != null) {
                String text = candidates.get(0).trim();
                if (!text.isEmpty()) {
                    onFinalText.accept(text);
                    return;
                }
            }
            show(NO_SPEECH);
        }

        @Override
        public void onError(int error) {
            fail(this, messageFor(error), false);
        }

        @Override public void onBeginningOfSpeech() {}
        @Override public void onRmsChanged(float rmsdB) {}
        @Override public void onBufferReceived(byte[] buffer) {}
        @Override public void onPartialResults(Bundle partialResults) {}
        @Override public void onEvent(int eventType, Bundle params) {}
    }
}
