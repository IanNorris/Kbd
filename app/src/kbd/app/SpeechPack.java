package kbd.app;

import android.annotation.TargetApi;
import android.os.Build;
import android.speech.RecognitionSupport;
import android.speech.RecognitionSupportCallback;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import kbd.ime.VoiceInput;

/** These APIs ask the on-device recogniser about the language without starting a listening session. */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
final class SpeechPack {
    private static final int CHECK_TIMEOUT_MS = 10_000;
    private final Setup activity;
    private final Ui ui;
    private final TextView status;
    private final Button check;
    private final Button download;
    private SpeechRecognizer recogniser;
    private Runnable timeout;

    SpeechPack(Setup activity, Ui ui) {
        this.activity = activity;
        this.ui = ui;
        status = ui.label("", 14, Ui.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        check = ui.button("Check offline language", false, this::check);
        download = ui.button("Request language download", false, this::download);
    }

    void attach(LinearLayout body) {
        ui.add(body, check, 12);
        ui.add(body, status, 6);
        ui.add(body, download, 6);
        status.setVisibility(View.GONE);
        download.setVisibility(View.GONE);
        body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { release(); }
        });
    }

    private void check() {
        release();
        check.setEnabled(false);
        update("Checking offline speech…", false);
        try {
            SpeechRecognizer current = SpeechRecognizer.createOnDeviceSpeechRecognizer(activity);
            recogniser = current;
            timeout = () -> failed(current);
            status.postDelayed(timeout, CHECK_TIMEOUT_MS);
            current.checkRecognitionSupport(VoiceInput.recognitionRequest(), activity.getMainExecutor(),
                new RecognitionSupportCallback() {
                    @Override public void onSupportResult(RecognitionSupport result) {
                        if (recogniser != current) return;
                        release();
                        SpeechLanguage state = SpeechLanguage.find(Locale.getDefault(),
                            result.getInstalledOnDeviceLanguages(), result.getPendingOnDeviceLanguages(),
                            result.getSupportedOnDeviceLanguages());
                        update(state.message, state == SpeechLanguage.AVAILABLE);
                    }

                    @Override public void onError(int error) { failed(current); }
                });
        } catch (RuntimeException unavailable) {
            failed(recogniser);
        }
    }

    private void failed(SpeechRecognizer current) {
        if (current != recogniser) return;
        release();
        update("The service couldn’t confirm the offline language. Try dictation to check it.", false);
    }

    private void update(String message, boolean offerDownload) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
        download.setVisibility(offerDownload ? View.VISIBLE : View.GONE);
    }

    private void download() {
        try {
            recogniser = SpeechRecognizer.createOnDeviceSpeechRecognizer(activity);
            recogniser.triggerModelDownload(VoiceInput.recognitionRequest());
            // The provider may connect asynchronously. Keep it alive until the next check or page exit.
            update("Download requested. Check again later to see whether the language is ready.", false);
        } catch (RuntimeException unavailable) {
            release();
            update("The service couldn’t request this download. Please try again.", true);
        }
    }

    private void release() {
        if (timeout != null) status.removeCallbacks(timeout);
        timeout = null;
        check.setEnabled(true);
        SpeechRecognizer old = recogniser;
        recogniser = null;
        if (old != null) {
            try {
                old.destroy();
            } catch (RuntimeException ignored) {
                // The speech service can disappear between the request and closing this page.
            }
        }
    }
}
