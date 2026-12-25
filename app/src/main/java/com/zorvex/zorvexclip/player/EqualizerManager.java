package com.zorvex.zorvexclip.player;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.media3.common.C;

/**
 * Pure Java audio equalizer and bass-boost controller attached to ExoPlayer's audio session.
 * Persists user preference, preset profile, 5-band dB levels, and bass-boost intensity.
 */
public class EqualizerManager {

    public static final String PRESET_FLAT = "FLAT";
    public static final String PRESET_BASS_BOOST = "BASS_BOOST";
    public static final String PRESET_POP = "POP";
    public static final String PRESET_CLASSICAL = "CLASSICAL";
    public static final String PRESET_CUSTOM = "CUSTOM";

    public static final int BAND_COUNT = 5;
    public static final int MIN_DB = -12;
    public static final int MAX_DB = 12;

    private static final String PREFS_NAME = "zorvex_eq_prefs";
    private static final String KEY_ENABLED = "eq_enabled";
    private static final String KEY_PRESET = "eq_preset";
    private static final String KEY_BANDS = "eq_bands";
    private static final String KEY_BASS_STRENGTH = "eq_bass_strength";

    private static final String[] DEFAULT_FREQ_LABELS = new String[]{
            "60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz"
    };

    private static final int[] CURVE_FLAT = new int[]{0, 0, 0, 0, 0};
    private static final int[] CURVE_BASS_BOOST = new int[]{10, 7, 1, -1, 1};
    private static final int[] CURVE_POP = new int[]{-1, 3, 6, 4, 2};
    private static final int[] CURVE_CLASSICAL = new int[]{4, 2, -1, 3, 5};

    private final SharedPreferences prefs;

    private Equalizer equalizer;
    private BassBoost bassBoost;
    private int currentSessionId = C.AUDIO_SESSION_ID_UNSET;
    private boolean hardwareSupported = false;

    private boolean enabled;
    private String activePreset;
    private final int[] bandLevelsDb = new int[BAND_COUNT];
    private int bassBoostPercent; // 0..100
    private final String[] freqLabels = new String[BAND_COUNT];

    private final MutableLiveData<Boolean> enabledLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> presetLiveData = new MutableLiveData<>(PRESET_FLAT);
    private final MutableLiveData<int[]> bandLevelsLiveData = new MutableLiveData<>(new int[BAND_COUNT]);
    private final MutableLiveData<Integer> bassBoostLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> hardwareReadyLiveData = new MutableLiveData<>(false);

    public EqualizerManager(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        System.arraycopy(DEFAULT_FREQ_LABELS, 0, freqLabels, 0, BAND_COUNT);
        loadState();
        publishState();
    }

    private void loadState() {
        enabled = prefs.getBoolean(KEY_ENABLED, false);
        activePreset = prefs.getString(KEY_PRESET, PRESET_FLAT);
        bassBoostPercent = clampPercent(prefs.getInt(KEY_BASS_STRENGTH, 0));

        String savedBands = prefs.getString(KEY_BANDS, null);
        if (savedBands != null && !savedBands.isEmpty()) {
            String[] parts = savedBands.split(",");
            for (int i = 0; i < BAND_COUNT; i++) {
                int val = 0;
                if (i < parts.length) {
                    try {
                        val = Integer.parseInt(parts[i].trim());
                    } catch (NumberFormatException ignored) {
                    }
                }
                bandLevelsDb[i] = clampDb(val);
            }
        } else {
            applyCurveToArray(getCurveForPreset(activePreset));
        }
    }

    private void saveState() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < BAND_COUNT; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(bandLevelsDb[i]);
        }
        prefs.edit()
                .putBoolean(KEY_ENABLED, enabled)
                .putString(KEY_PRESET, activePreset)
                .putString(KEY_BANDS, sb.toString())
                .putInt(KEY_BASS_STRENGTH, bassBoostPercent)
                .apply();
    }

    private void publishState() {
        enabledLiveData.setValue(enabled);
        presetLiveData.setValue(activePreset);
        bandLevelsLiveData.setValue(bandLevelsDb.clone());
        bassBoostLiveData.setValue(bassBoostPercent);
        hardwareReadyLiveData.setValue(hardwareSupported);
    }

    public LiveData<Boolean> getEnabled() {
        return enabledLiveData;
    }

    public LiveData<String> getActivePreset() {
        return presetLiveData;
    }

    public LiveData<int[]> getBandLevelsDb() {
        return bandLevelsLiveData;
    }

    public LiveData<Integer> getBassBoostPercent() {
        return bassBoostLiveData;
    }

    public LiveData<Boolean> getHardwareReady() {
        return hardwareReadyLiveData;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getCurrentPreset() {
        return activePreset;
    }

    public String[] getFrequencyLabels() {
        return freqLabels.clone();
    }

    public int getBandLevelDb(int index) {
        if (index < 0 || index >= BAND_COUNT) {
            return 0;
        }
        return bandLevelsDb[index];
    }

    public int getBassBoostStrengthPercent() {
        return bassBoostPercent;
    }

    public void attachAudioSession(int audioSessionId) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) {
            return;
        }
        if (audioSessionId == currentSessionId && equalizer != null) {
            applyEffectsToHardware();
            return;
        }
        releaseEffects();
        currentSessionId = audioSessionId;
        hardwareSupported = false;

        try {
            equalizer = new Equalizer(0, audioSessionId);
            updateFrequencyLabelsFromHardware();
            hardwareSupported = true;
        } catch (Throwable ignored) {
            equalizer = null;
        }

        try {
            bassBoost = new BassBoost(0, audioSessionId);
        } catch (Throwable ignored) {
            bassBoost = null;
        }

        applyEffectsToHardware();
        hardwareReadyLiveData.postValue(hardwareSupported);
    }

    private void updateFrequencyLabelsFromHardware() {
        if (equalizer == null) {
            System.arraycopy(DEFAULT_FREQ_LABELS, 0, freqLabels, 0, BAND_COUNT);
            return;
        }
        try {
            short hwBands = equalizer.getNumberOfBands();
            if (hwBands <= 0) {
                return;
            }
            for (int i = 0; i < BAND_COUNT; i++) {
                int hwIndex = Math.round((i / (float) (BAND_COUNT - 1)) * (hwBands - 1));
                hwIndex = Math.max(0, Math.min(hwBands - 1, hwIndex));
                int milliHz = equalizer.getCenterFreq((short) hwIndex);
                int hz = milliHz / 1000;
                if (hz >= 1000) {
                    float khz = hz / 1000f;
                    freqLabels[i] = (khz % 1f == 0f)
                            ? ((int) khz) + " kHz"
                            : String.format(java.util.Locale.US, "%.1f kHz", khz);
                } else {
                    freqLabels[i] = hz + " Hz";
                }
            }
        } catch (Throwable ignored) {
            System.arraycopy(DEFAULT_FREQ_LABELS, 0, freqLabels, 0, BAND_COUNT);
        }
    }

    public void setEnabled(boolean enable) {
        this.enabled = enable;
        saveState();
        applyEffectsToHardware();
        publishState();
    }

    public void applyPreset(@NonNull String preset) {
        this.activePreset = preset;
        this.enabled = !PRESET_FLAT.equals(preset) || this.enabled;
        applyCurveToArray(getCurveForPreset(preset));
        this.bassBoostPercent = getBassPercentForPreset(preset);
        saveState();
        applyEffectsToHardware();
        publishState();
    }

    public void setBandLevelDb(int index, int dbValue) {
        if (index < 0 || index >= BAND_COUNT) {
            return;
        }
        this.bandLevelsDb[index] = clampDb(dbValue);
        this.activePreset = PRESET_CUSTOM;
        this.enabled = true;
        saveState();
        applyEffectsToHardware();
        publishState();
    }

    public void setBassBoostPercent(int percent) {
        this.bassBoostPercent = clampPercent(percent);
        this.activePreset = PRESET_CUSTOM;
        this.enabled = true;
        saveState();
        applyEffectsToHardware();
        publishState();
    }

    public void resetToFlat() {
        this.activePreset = PRESET_FLAT;
        this.enabled = false;
        applyCurveToArray(CURVE_FLAT);
        this.bassBoostPercent = 0;
        saveState();
        applyEffectsToHardware();
        publishState();
    }

    private void applyEffectsToHardware() {
        if (equalizer != null) {
            try {
                equalizer.setEnabled(enabled);
                short[] range = equalizer.getBandLevelRange();
                short minMb = range[0];
                short maxMb = range[1];
                short hwBands = equalizer.getNumberOfBands();

                for (short b = 0; b < hwBands; b++) {
                    float normalizedPos = (hwBands <= 1) ? 0f : (b / (float) (hwBands - 1)) * (BAND_COUNT - 1);
                    int lowIdx = (int) Math.floor(normalizedPos);
                    int highIdx = Math.min(BAND_COUNT - 1, lowIdx + 1);
                    float frac = normalizedPos - lowIdx;
                    float interpolatedDb = bandLevelsDb[lowIdx] * (1f - frac) + bandLevelsDb[highIdx] * frac;

                    float ratio = (interpolatedDb - MIN_DB) / (float) (MAX_DB - MIN_DB);
                    ratio = Math.max(0f, Math.min(1f, ratio));
                    short targetMb = (short) Math.round(minMb + ratio * (maxMb - minMb));
                    equalizer.setBandLevel(b, targetMb);
                }
            } catch (Throwable ignored) {
            }
        }

        if (bassBoost != null) {
            try {
                bassBoost.setEnabled(enabled && bassBoostPercent > 0);
                if (bassBoost.getStrengthSupported()) {
                    short strength = (short) Math.round((bassBoostPercent / 100f) * 1000f);
                    bassBoost.setStrength(strength);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public void releaseEffects() {
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Throwable ignored) {
            }
            equalizer = null;
        }
        if (bassBoost != null) {
            try {
                bassBoost.release();
            } catch (Throwable ignored) {
            }
            bassBoost = null;
        }
        hardwareSupported = false;
    }

    private void applyCurveToArray(int[] curve) {
        for (int i = 0; i < BAND_COUNT; i++) {
            bandLevelsDb[i] = clampDb(curve[i]);
        }
    }

    private int[] getCurveForPreset(String preset) {
        if (PRESET_BASS_BOOST.equals(preset)) {
            return CURVE_BASS_BOOST;
        }
        if (PRESET_POP.equals(preset)) {
            return CURVE_POP;
        }
        if (PRESET_CLASSICAL.equals(preset)) {
            return CURVE_CLASSICAL;
        }
        return CURVE_FLAT;
    }

    private int getBassPercentForPreset(String preset) {
        if (PRESET_BASS_BOOST.equals(preset)) {
            return 75;
        }
        if (PRESET_POP.equals(preset)) {
            return 25;
        }
        if (PRESET_CLASSICAL.equals(preset)) {
            return 15;
        }
        return 0;
    }

    private int clampDb(int db) {
        return Math.max(MIN_DB, Math.min(MAX_DB, db));
    }

    private int clampPercent(int pct) {
        return Math.max(0, Math.min(100, pct));
    }

    public static String formatDb(int db) {
        if (db > 0) {
            return "+" + db + " dB";
        }
        return db + " dB";
    }
}
