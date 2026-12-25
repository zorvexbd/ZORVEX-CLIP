package com.zorvex.zorvexclip.ui.player;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewParent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

/**
 * Pure Java ImageView supporting fit-center display, pinch-to-zoom, double-tap zoom,
 * pan clamping, and clean handoff to a horizontal RecyclerView pager when at 1x scale or edge.
 */
public class ZoomableImageView extends AppCompatImageView {

    public interface OnTapListener {
        void onSingleTap();
    }

    private static final float MIN_SCALE = 1f;
    private static final float DOUBLE_TAP_SCALE = 2.5f;
    private static final float MAX_SCALE = 4f;

    private final Matrix drawMatrix = new Matrix();
    private final float[] matrixValues = new float[9];
    private final RectF drawableBounds = new RectF();

    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;

    private float baseScale = 1f;
    private float currentScaleFactor = 1f;
    private float lastTouchX;
    private float lastTouchY;
    private boolean isDragging;
    private boolean baseMatrixReady;
    private OnTapListener onTapListener;

    public ZoomableImageView(@NonNull Context context) {
        this(context, null);
    }

    public ZoomableImageView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ZoomableImageView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setScaleType(ScaleType.MATRIX);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                float factor = detector.getScaleFactor();
                float targetFactor = currentScaleFactor * factor;
                float clamped = Math.max(MIN_SCALE, Math.min(MAX_SCALE, targetFactor));
                float applied = clamped / currentScaleFactor;
                if (applied != 1f && baseMatrixReady) {
                    currentScaleFactor = clamped;
                    drawMatrix.postScale(applied, applied, detector.getFocusX(), detector.getFocusY());
                    fixTranslation();
                    setImageMatrix(drawMatrix);
                }
                return true;
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                if (onTapListener != null) {
                    onTapListener.onSingleTap();
                    return true;
                }
                return false;
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (!baseMatrixReady) {
                    return false;
                }
                if (currentScaleFactor > 1.05f) {
                    resetZoom();
                } else {
                    float target = DOUBLE_TAP_SCALE;
                    float applied = target / currentScaleFactor;
                    currentScaleFactor = target;
                    drawMatrix.postScale(applied, applied, e.getX(), e.getY());
                    fixTranslation();
                    setImageMatrix(drawMatrix);
                }
                return true;
            }
        });
    }

    public void setOnTapListener(@Nullable OnTapListener listener) {
        this.onTapListener = listener;
    }

    public boolean isZoomed() {
        return currentScaleFactor > 1.02f;
    }

    public void resetZoom() {
        currentScaleFactor = MIN_SCALE;
        fitDrawableToView();
    }

    @Override
    public void setImageDrawable(@Nullable Drawable drawable) {
        super.setImageDrawable(drawable);
        currentScaleFactor = MIN_SCALE;
        fitDrawableToView();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w != oldw || h != oldh) {
            currentScaleFactor = MIN_SCALE;
            fitDrawableToView();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        int action = event.getActionMasked();
        ViewParent parent = getParent();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                isDragging = true;
                if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(isZoomed() || event.getPointerCount() > 1);
                }
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(true);
                }
                break;

            case MotionEvent.ACTION_MOVE:
                if (scaleDetector.isInProgress() || event.getPointerCount() > 1) {
                    if (parent != null) {
                        parent.requestDisallowInterceptTouchEvent(true);
                    }
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                    break;
                }
                if (isDragging && isZoomed() && baseMatrixReady) {
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    boolean hitHorizontalEdge = isAtHorizontalEdge(dx);
                    if (parent != null) {
                        parent.requestDisallowInterceptTouchEvent(!hitHorizontalEdge);
                    }
                    if (!hitHorizontalEdge) {
                        drawMatrix.postTranslate(dx, dy);
                        fixTranslation();
                        setImageMatrix(drawMatrix);
                    }
                } else if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(false);
                }
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(false);
                }
                if (action == MotionEvent.ACTION_UP) {
                    performClick();
                }
                break;

            default:
                break;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void fitDrawableToView() {
        Drawable drawable = getDrawable();
        int viewW = getWidth() - getPaddingLeft() - getPaddingRight();
        int viewH = getHeight() - getPaddingTop() - getPaddingBottom();
        if (drawable == null || viewW <= 0 || viewH <= 0) {
            baseMatrixReady = false;
            return;
        }
        int dw = drawable.getIntrinsicWidth();
        int dh = drawable.getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) {
            baseMatrixReady = false;
            return;
        }

        drawMatrix.reset();
        float scaleX = (float) viewW / dw;
        float scaleY = (float) viewH / dh;
        baseScale = Math.min(scaleX, scaleY);

        float offsetX = getPaddingLeft() + (viewW - dw * baseScale) * 0.5f;
        float offsetY = getPaddingTop() + (viewH - dh * baseScale) * 0.5f;

        drawMatrix.postScale(baseScale, baseScale);
        drawMatrix.postTranslate(offsetX, offsetY);
        setImageMatrix(drawMatrix);
        baseMatrixReady = true;
    }

    private RectF getMappedDrawableRect() {
        Drawable drawable = getDrawable();
        if (drawable == null) {
            drawableBounds.setEmpty();
            return drawableBounds;
        }
        drawableBounds.set(0f, 0f, drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight());
        drawMatrix.mapRect(drawableBounds);
        return drawableBounds;
    }

    private boolean isAtHorizontalEdge(float dx) {
        RectF rect = getMappedDrawableRect();
        float viewW = getWidth();
        if (rect.width() <= viewW + 2f) {
            return true;
        }
        float tolerance = 2f;
        return (dx > 0f && rect.left >= -tolerance)
                || (dx < 0f && rect.right <= viewW + tolerance);
    }

    private void fixTranslation() {
        RectF rect = getMappedDrawableRect();
        float viewW = getWidth();
        float viewH = getHeight();
        float deltaX = 0f;
        float deltaY = 0f;

        if (rect.width() <= viewW) {
            deltaX = (viewW - rect.width()) * 0.5f - rect.left;
        } else if (rect.left > 0f) {
            deltaX = -rect.left;
        } else if (rect.right < viewW) {
            deltaX = viewW - rect.right;
        }

        if (rect.height() <= viewH) {
            deltaY = (viewH - rect.height()) * 0.5f - rect.top;
        } else if (rect.top > 0f) {
            deltaY = -rect.top;
        } else if (rect.bottom < viewH) {
            deltaY = viewH - rect.bottom;
        }

        if (deltaX != 0f || deltaY != 0f) {
            drawMatrix.postTranslate(deltaX, deltaY);
        }

        drawMatrix.getValues(matrixValues);
        if (Float.isNaN(matrixValues[Matrix.MSCALE_X]) || matrixValues[Matrix.MSCALE_X] <= 0f) {
            resetZoom();
        }
    }
}
