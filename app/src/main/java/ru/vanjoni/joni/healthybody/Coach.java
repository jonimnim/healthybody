package ru.vanjoni.joni.healthybody;

import android.os.Build;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;
import java.util.Locale;

final class Coach {
    private final Screen context;
    private TextToSpeech engine;
    private boolean ready;
    private int generation;
    private String pending;

    Coach(Screen context) { this.context = context; }

    void say(String words) {
        if (!context.getSharedPreferences("workouts", 0).getBoolean("voice", false)) return;
        pending = words;
        if (engine == null) {
            int request = ++generation;
            engine = new TextToSpeech(context.getApplicationContext(), status -> {
                if (engine == null || request != generation) return;
                if (status != TextToSpeech.SUCCESS || !russian()) {
                    context.getSharedPreferences("workouts", 0).edit().putBoolean("voice", false).apply();
                    context.supportInvalidateOptionsMenu();
                    Toast.makeText(context, "Установите русский голос в настройках синтеза речи Android", Toast.LENGTH_LONG).show();
                    close();
                    return;
                }
                ready = true;
                speak();
            });
        } else if (ready) speak();
    }

    private boolean russian() {
        if (engine.setLanguage(new Locale("ru", "RU")) < 0) return false;
        if (Build.VERSION.SDK_INT >= 21) {
            var voices = engine.getVoices();
            if (voices == null) return false;
            for (var voice : voices) {
                if ("ru".equals(voice.getLocale().getLanguage()) && !voice.isNetworkConnectionRequired()
                        && (voice.getFeatures() == null || !voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                        && engine.setVoice(voice) == TextToSpeech.SUCCESS) return true;
            }
            return false;
        }
        return true;
    }

    private void speak() {
        if (engine.speak(pending, TextToSpeech.QUEUE_FLUSH, null) == TextToSpeech.ERROR)
            Toast.makeText(context, "Не удалось воспроизвести подсказку", Toast.LENGTH_SHORT).show();
    }

    void close() {
        if (engine != null) {
            engine.stop();
            engine.shutdown();
            engine = null;
        }
        ready = false;
    }
}
