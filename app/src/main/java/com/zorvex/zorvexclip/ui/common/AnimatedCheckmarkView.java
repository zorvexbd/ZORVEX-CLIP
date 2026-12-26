package com.zorvex.zorvexclip.ui.common;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.zorvex.zorvexclip.R;

/**
 * Pure Java animated download-success checkmark view.
 * Combines an expanding ripple ring, bouncing emerald badge, and smooth PathMeasure stroke draw.
 */
public class AnimatedCheckmarkView extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path fullCheckPath = new Path();
    private final Path drawnCheckPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();

    private float badgeScale = 0f;
    private float ringProgress = 0f;
    private float checkProgress = 0f;
    private int accentColor;

    private ValueAnimator badgeAnimator;
    private ValueAnimator checkAnimator;
    private ValueAnimator ringAnimator;

    public AnimatedCheckmarkView(@NonNull Context context) {
        this(context, null);
    }

    public AnimatedCheckmarkView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AnimatedCheckmarkView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        accentColor = ContextCompat.getColor(context, R.color.zorvex_emerald);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(accentColor);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(accentColor);

        checkPaint.setStyle(Paint.Style.STROKE);
        checkPaint.setColor(ContextCompat.getColor(context, R.color.nexus_text_on_accent));
        checkPaint.setStrokeCap(Paint.Cap.ROUND);
        checkPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildCheckPath(w, h);
    }

    private void rebuildCheckPath(int w, int h) {
        float minDim = Math.min(w, h);
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float r = minDim * 0.36f;

        checkPaint.setStrokeWidth(Math.max(2f, minDim * 0.095f));
        ringPaint.setStrokeWidth(Math.max(1.5f, minDim * 0.06f));

        fullCheckPath.reset();
        fullCheckPath.moveTo(cx - r * 0.50f, cy + r * 0.04f);
        fullCheckPath.lineTo(cx - r * 0.14f, cy + r * 0.40f);
        fullCheckPath.lineTo(cx + r * 0.54f, cy - r * 0.36f);
        pathMeasure.setPath(fullCheckPath, false);
    }

    public void setCompletedImmediate() {
        cancelAnimators();
        badgeScale = 1f;
        ringProgress = 1f;
        checkProgress = 1f;
        invalidate();
    }

    public void playAnimation() {
        cancelAnimators();
        badgeScale = 0f;
        ringProgress = 0f;
        checkProgress = 0f;
        invalidate();

        badgeAnimator = ValueAnimator.ofFloat(0f, 1f);
        badgeAnimator.setDuration(300L);
        badgeAnimator.setInterpolator(new OvershootInterpolator(2.1f));
        badgeAnimator.addUpdateListener(anim -> {
            badgeScale = (float) anim.getAnimatedValue();
            invalidate();
        });
        badgeAnimator.start();

        ringAnimator = ValueAnimator.ofFloat(0f, 1f);
        ringAnimator.setStartDelay(70L);
        ringAnimator.setDuration(460L);
        ringAnimator.setInterpolator(new DecelerateInterpolator());
        ringAnimator.addUpdateListener(anim -> {
            ringProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        ringAnimator.start();

        checkAnimator = ValueAnimator.ofFloat(0f, 1f);
        checkAnimator.setStartDelay(160L);
        checkAnimator.setDuration(260L);
        checkAnimator.setInterpolator(new DecelerateInterpolator());
        checkAnimator.addUpdateListener(anim -> {
            checkProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        checkAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                checkProgress = 1f;
                invalidate();
            }
        });
        checkAnimator.start();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float minDim = Math.min(w, h);
        float baseRadius = minDim * 0.36f;

        // Expanding subtle ripple ring
        if (ringProgress > 0f && ringProgress < 1f) {
            float ringRadius = baseRadius * (1.0f + ringProgress * 0.38f);
            int alpha = Math.round((1f - ringProgress) * 145f);
            ringPaint.setAlpha(Math.max(0, Math.min(255, alpha)));
            canvas.drawCircle(cx, cy, ringRadius, ringPaint);
        }

        // Filled emerald circle popping in
        if (badgeScale > 0f) {
            canvas.save();
            canvas.scale(badgeScale, badgeScale, cx, cy);
            canvas.drawCircle(cx, cy, baseRadius, fillPaint);
            canvas.restore();
        }

        // White checkmark path drawn progressively
        if (checkProgress > 0f) {
            float length = pathMeasure.getLength();
            if (length > 0f) {
                drawnCheckPath.reset();
                pathMeasure.getSegment(0f, length * checkProgress, drawnCheckPath, true);
                canvas.drawPath(drawnCheckPath, checkPaint);
            }
        }
    }

    public void cancelAnimators() {
        if (badgeAnimator != null) {
            badgeAnimator.cancel();
            badgeAnimator = null;
        }
        if (ringAnimator != null) {
            ringAnimator.cancel();
            ringAnimator = null;
        }
        if (checkAnimator != null) {
            checkAnimator.cancel();
            checkAnimator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimators();
        super.onDetachedFromWindow();
    }
}
