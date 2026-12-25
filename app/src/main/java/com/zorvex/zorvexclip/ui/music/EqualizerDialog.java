package com.zorvex.zorvexclip.ui.music;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;

import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.databinding.DialogEqualizerBinding;
import com.zorvex.zorvexclip.player.EqualizerManager;

/**
 * In-app modal audio equalizer dialog for the music player with Flat, Bass Boost,
 * Pop, and Classical presets plus 5-band frequency and bass-boost intensity controls.
 */
public final class EqualizerDialog {

    private EqualizerDialog() {
    }

    public static void show(@NonNull FragmentActivity activity, @NonNull EqualizerManager eqManager) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        DialogEqualizerBinding binding = DialogEqualizerBinding.inflate(activity.getLayoutInflater());
        dialog.setContentView(binding.getRoot());

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.94f);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        final SeekBar[] bandSeekBars = new SeekBar[]{
                binding.seekBand0, binding.seekBand1, binding.seekBand2,
                binding.seekBand3, binding.seekBand4
        };
        final TextView[] bandDbTexts = new TextView[]{
                binding.tvBandDb0, binding.tvBandDb1, binding.tvBandDb2,
                binding.tvBandDb3, binding.tvBandDb4
        };
        final TextView[] bandFreqTexts = new TextView[]{
                binding.tvBandFreq0, binding.tvBandFreq1, binding.tvBandFreq2,
                binding.tvBandFreq3, binding.tvBandFreq4
        };

        String[] labels = eqManager.getFrequencyLabels();
        for (int i = 0; i < EqualizerManager.BAND_COUNT; i++) {
            bandFreqTexts[i].setText(labels[i]);
        }

        final boolean[] updatingUi = new boolean[]{false};

        Runnable syncUi = () -> {
            updatingUi[0] = true;
            boolean enabled = eqManager.isEnabled();
            String preset = eqManager.getCurrentPreset();

            binding.switchEqEnabled.setChecked(enabled);
            updateStatusText(activity, binding.tvEqStatus, enabled, preset);

            int chipId = getChipIdForPreset(preset);
            if (chipId != -1) {
                binding.chipGroupEqPresets.check(chipId);
            } else {
                binding.chipGroupEqPresets.clearCheck();
            }

            float bandAlpha = enabled ? 1f : 0.55f;
            binding.layoutEqBands.setAlpha(bandAlpha);
            binding.seekBassBoost.setAlpha(bandAlpha);

            for (int i = 0; i < EqualizerManager.BAND_COUNT; i++) {
                int db = eqManager.getBandLevelDb(i);
                bandSeekBars[i].setProgress(db - EqualizerManager.MIN_DB);
                bandDbTexts[i].setText(EqualizerManager.formatDb(db));
            }

            int bassPct = eqManager.getBassBoostStrengthPercent();
            binding.seekBassBoost.setProgress(bassPct);
            binding.tvBassBoostValue.setText(bassPct + "%");

            updatingUi[0] = false;
        };

        syncUi.run();

        binding.switchEqEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingUi[0]) {
                return;
            }
            eqManager.setEnabled(isChecked);
            syncUi.run();
        });

        binding.chipGroupEqPresets.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (updatingUi[0] || checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_eq_bass) {
                eqManager.applyPreset(EqualizerManager.PRESET_BASS_BOOST);
            } else if (checkedId == R.id.chip_eq_pop) {
                eqManager.applyPreset(EqualizerManager.PRESET_POP);
            } else if (checkedId == R.id.chip_eq_classical) {
                eqManager.applyPreset(EqualizerManager.PRESET_CLASSICAL);
            } else if (checkedId == R.id.chip_eq_flat) {
                eqManager.applyPreset(EqualizerManager.PRESET_FLAT);
            }
            syncUi.run();
        });

        for (int i = 0; i < EqualizerManager.BAND_COUNT; i++) {
            final int bandIndex = i;
            bandSeekBars[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (updatingUi[0] || !fromUser) {
                        return;
                    }
                    int db = progress + EqualizerManager.MIN_DB;
                    bandDbTexts[bandIndex].setText(EqualizerManager.formatDb(db));
                    eqManager.setBandLevelDb(bandIndex, db);
                    updatingUi[0] = true;
                    binding.switchEqEnabled.setChecked(true);
                    binding.chipGroupEqPresets.clearCheck();
                    binding.layoutEqBands.setAlpha(1f);
                    binding.seekBassBoost.setAlpha(1f);
                    updateStatusText(activity, binding.tvEqStatus, true, EqualizerManager.PRESET_CUSTOM);
                    updatingUi[0] = false;
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
        }

        binding.seekBassBoost.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (updatingUi[0] || !fromUser) {
                    return;
                }
                binding.tvBassBoostValue.setText(progress + "%");
                eqManager.setBassBoostPercent(progress);
                updatingUi[0] = true;
                binding.switchEqEnabled.setChecked(true);
                binding.chipGroupEqPresets.clearCheck();
                binding.layoutEqBands.setAlpha(1f);
                binding.seekBassBoost.setAlpha(1f);
                updateStatusText(activity, binding.tvEqStatus, true, EqualizerManager.PRESET_CUSTOM);
                updatingUi[0] = false;
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        binding.btnEqReset.setOnClickListener(v -> {
            eqManager.resetToFlat();
            syncUi.run();
        });

        binding.btnEqDone.setOnClickListener(v -> dialog.dismiss());
        binding.btnEqClose.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private static int getChipIdForPreset(String preset) {
        if (EqualizerManager.PRESET_BASS_BOOST.equals(preset)) {
            return R.id.chip_eq_bass;
        }
        if (EqualizerManager.PRESET_POP.equals(preset)) {
            return R.id.chip_eq_pop;
        }
        if (EqualizerManager.PRESET_CLASSICAL.equals(preset)) {
            return R.id.chip_eq_classical;
        }
        if (EqualizerManager.PRESET_FLAT.equals(preset)) {
            return R.id.chip_eq_flat;
        }
        return -1;
    }

    public static String getPresetDisplayName(@NonNull Context context, String preset) {
        if (EqualizerManager.PRESET_BASS_BOOST.equals(preset)) {
            return context.getString(R.string.eq_preset_bass_boost);
        }
        if (EqualizerManager.PRESET_POP.equals(preset)) {
            return context.getString(R.string.eq_preset_pop);
        }
        if (EqualizerManager.PRESET_CLASSICAL.equals(preset)) {
            return context.getString(R.string.eq_preset_classical);
        }
        if (EqualizerManager.PRESET_CUSTOM.equals(preset)) {
            return context.getString(R.string.eq_preset_custom);
        }
        return context.getString(R.string.eq_preset_flat);
    }

    private static void updateStatusText(Context context, TextView tv, boolean enabled, String preset) {
        if (!enabled) {
            tv.setText(R.string.eq_status_off);
        } else {
            String presetName = getPresetDisplayName(context, preset);
            tv.setText(context.getString(R.string.eq_status_active, presetName));
        }
    }
}
