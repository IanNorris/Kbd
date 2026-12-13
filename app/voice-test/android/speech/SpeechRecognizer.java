package android.speech;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SpeechRecognizer {
    public static final int ERROR_LANGUAGE_NOT_SUPPORTED = 12;
    public static final int ERROR_LANGUAGE_UNAVAILABLE = 13;
    public static final int ERROR_INSUFFICIENT_PERMISSIONS = 9;
    public static final int ERROR_AUDIO = 3;
    public static final int ERROR_NO_MATCH = 7;
    public static final int ERROR_SPEECH_TIMEOUT = 6;
    public static final String RESULTS_RECOGNITION = "results";

    public static final List<SpeechRecognizer> created = new ArrayList<>();
    public static boolean available;
    public static int availabilityChecks;
    public static boolean failStart;

    public RecognitionListener listener;
    public Intent startedWith;
    public int stops;
    public int cancels;
    public int destroys;
    public boolean failStop;
    public boolean callbackOnRelease;

    public static void reset() {
        created.clear();
        available = true;
        availabilityChecks = 0;
        failStart = false;
    }

    public static boolean isOnDeviceRecognitionAvailable(Context context) {
        availabilityChecks++;
        return available;
    }

    public static SpeechRecognizer createOnDeviceSpeechRecognizer(Context context) {
        if (!available || !context.microphone) {
            throw new AssertionError("Recognizer created without availability and permission");
        }
        SpeechRecognizer recognizer = new SpeechRecognizer();
        created.add(recognizer);
        return recognizer;
    }

    public void setRecognitionListener(RecognitionListener listener) {
        this.listener = listener;
    }

    public void startListening(Intent intent) {
        if (listener == null) {
            throw new AssertionError("Listener must be set before starting");
        }
        if (failStart) {
            throw new IllegalStateException("Cannot start recognizer");
        }
        startedWith = intent;
    }

    public void stopListening() {
        stops++;
        if (failStop) {
            throw new IllegalStateException("Cannot stop recognizer");
        }
    }

    public void cancel() {
        cancels++;
        if (callbackOnRelease) {
            listener.onResults(result("cancelled"));
        }
    }

    public void destroy() {
        destroys++;
        if (callbackOnRelease) {
            listener.onResults(result("destroyed"));
        }
    }

    public static Bundle result(String text) {
        Bundle bundle = new Bundle();
        bundle.putStringArrayList(RESULTS_RECOGNITION, new ArrayList<>(Collections.singletonList(text)));
        return bundle;
    }
}
