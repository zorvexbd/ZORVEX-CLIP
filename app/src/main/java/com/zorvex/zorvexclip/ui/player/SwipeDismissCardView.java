package com.zorvex.zorvexclip.ui.player;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;

/**
 * MaterialCardView supporting left and right swipe-to-dismiss gestures (including drags
 * that begin over child controls) with smooth translation, fade, fling detection, and snap-back.
 */
public class SwipeDismissCardView extends MaterialCardView {

    public interface OnSwipeDismissListener {
        void onSwipeDismiss();
    }

    private static final float DISMISS_DISTANCE_FRACTION = 0.32f;
    private static final float DIRECTION_BIAS = 1.15f;
    private static final float MAX_ALPHA_REDUCTION = 0.78f;
    private static final long DISMISS_DURATION_MS = 200L;
    private static final long SNAP_BACK_DURATION_MS = 180L;

    private final int touchSlop;
    private final float dismissFlingVelocity;

    private float downRawX;
    private float downRawY;
    private boolean dragging;
    private boolean dismissing;
    private VelocityTracker velocityTracker;
    private OnSwipeDismissListener onSwipeDismissListener;

    public SwipeDismissCardView(@NonNull Context context) {
        this(context, null);
    }

    public SwipeDismissCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
    }

    public SwipeDismissCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        ViewConfiguration vc = ViewConfiguration.get(context);
        this.touchSlop = vc.getScaledTouchSlop();
        float density = context.getResources().getDisplayMetrics().density;
        this.dismissFlingVelocity = Math.max(vc.getScaledMinimumFlingVelocity() * 4f, 650f * density);
    }

    public void setOnSwipeDismissListener(@Nullable OnSwipeDismissListener listener) {
        this.onSwipeDismissListener = listener;
    }

    public boolean isDismissing() {
        return dismissing;
    }

    public void resetPosition() {
        dismissing = false;
        dragging = false;
        animate().cancel();
        setTranslationX(0f);
        setAlpha(1f);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (dismissing) {
            return true;
        }
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downRawX = ev.getRawX();
                downRawY = ev.getRawY();
                dragging = false;
                animate().cancel();
                resetVelocityTracker();
                trackRawMovement(ev);
                return false;

            case MotionEvent.ACTION_MOVE:
                trackRawMovement(ev);
                float dx = ev.getRawX() - downRawX;
                float dy = ev.getRawY() - downRawY;
                if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * DIRECTION_BIAS) {
                    beginDragging();
                    return true;
                }
                return false;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                recycleVelocityTracker();
                return false;

            default:
                return super.onInterceptTouchEvent(ev);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (dismissing) {
            return true;
        }
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downRawX = ev.getRawX();
                downRawY = ev.getRawY();
                dragging = false;
                animate().cancel();
                resetVelocityTracker();
                trackRawMovement(ev);
                super.onTouchEvent(ev);
                return true;

            case MotionEvent.ACTION_MOVE:
                trackRawMovement(ev);
                float dx = ev.getRawX() - downRawX;
                float dy = ev.getRawY() - downRawY;
                if (!dragging && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * DIRECTION_BIAS) {
                    beginDragging();
                    setPressed(false);
                    cancelPendingInputEvents();
                }
                if (dragging) {
                    setTranslationX(dx);
                    float width = Math.max(1f, getWidth());
                    float progress = Math.min(1f, Math.abs(dx) / width);
                    setAlpha(1f - progress * MAX_ALPHA_REDUCTION);
                    return true;
                }
                return super.onTouchEvent(ev);

            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    float finalDx = ev.getRawX() - downRawX;
                    float velocityX = computeVelocityX(ev);
                    recycleVelocityTracker();

                    float width = Math.max(1f, getWidth());
                    boolean farEnough = Math.abs(finalDx) > width * DISMISS_DISTANCE_FRACTION;
                    boolean fastEnough = Math.abs(velocityX) > dismissFlingVelocity
                            && Math.abs(finalDx) > touchSlop * 2f
                            && (finalDx * velocityX > 0f);

                    if (farEnough || fastEnough) {
                        animateDismiss(finalDx >= 0f ? 1f : -1f);
                    } else {
                        animateSnapBack();
                    }
                    return true;
                }
                recycleVelocityTracker();
                return super.onTouchEvent(ev);

            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    recycleVelocityTracker();
                    animateSnapBack();
                    return true;
                }
                recycleVelocityTracker();
                return super.onTouchEvent(ev);

            default:
                return super.onTouchEvent(ev);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        animate().cancel();
        recycleVelocityTracker();
        super.onDetachedFromWindow();
    }

    private void beginDragging() {
        dragging = true;
        ViewParent parent = getParent();
        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(true);
        }
    }

    private void animateDismiss(float direction) {
        dismissing = true;
        float distance = Math.max(getWidth(), 1) * 1.2f;
        animate()
                .translationX(direction * distance)
                .alpha(0f)
                .setDuration(DISMISS_DURATION_MS)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!dismissing) {
                        return;
                    }
                    dismissing = false;
                    setVisibility(View.GONE);
                    setTranslationX(0f);
                    setAlpha(1f);
                    if (onSwipeDismissListener != null) {
                        onSwipeDismissListener.onSwipeDismiss();
                    }
                })
                .start();
    }

    private void animateSnapBack() {
        animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(SNAP_BACK_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void resetVelocityTracker() {
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
        } else {
            velocityTracker.clear();
        }
    }

    private void trackRawMovement(MotionEvent ev) {
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
        }
        MotionEvent raw = MotionEvent.obtain(ev);
        raw.setLocation(ev.getRawX(), ev.getRawY());
        velocityTracker.addMovement(raw);
        raw.recycle();
    }

    private float computeVelocityX(MotionEvent ev) {
        if (velocityTracker == null) {
            return 0f;
        }
        trackRawMovement(ev);
        velocityTracker.computeCurrentVelocity(1000);
        return velocityTracker.getXVelocity();
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }
}
