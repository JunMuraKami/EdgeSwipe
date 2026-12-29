package org.edgeswipe;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * 指を離すと何が起きるかを、端から伸びる波とアイコンで見せる。
 * 何を見せるかは Tracker が決める。
 */
final class HintView extends View {
    private static final int DARK = 0xFF202124;
    private static final int BLUE = 0xFF1A73E8;
    private static final float SIDE_DEPTH_DP = 28;
    private static final float BOTTOM_DEPTH_DP = 32;
    private static final float WAVE_LONG_SCALE = 1.17f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave = new Path();
    private final Path chevron = new Path();
    private final Drawable home;
    private final Drawable recents;
    private final Drawable notifications;
    private final Drawable quickSettings;
    private final Drawable previousApp;
    private final Drawable lockScreen;
    private final float density;
    /** 表示する動作が変わったときに0から1へ進む。 */
    private final ValueAnimator change = ValueAnimator.ofFloat(0f, 1f).setDuration(100);
    /** 離したときに1から0へ進む。 */
    private final ValueAnimator leave = ValueAnimator.ofFloat(1f, 0f).setDuration(110);

    private Zone zone = Zone.BOTTOM;
    private Area area;
    private float center;
    private boolean needsPlacing;
    private boolean showing;
    private int action;
    private float scale;
    private boolean armed;
    private boolean longPull;

    HintView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        home = context.getDrawable(R.drawable.home);
        recents = context.getDrawable(R.drawable.recents);
        notifications = context.getDrawable(R.drawable.notifications);
        quickSettings = context.getDrawable(R.drawable.quick_settings);
        previousApp = context.getDrawable(R.drawable.previous_app);
        lockScreen = context.getDrawable(R.drawable.lock_screen);
        arrow.setStyle(Paint.Style.STROKE);
        arrow.setStrokeWidth(2.5f * density);
        arrow.setStrokeCap(Paint.Cap.ROUND);
        arrow.setStrokeJoin(Paint.Join.ROUND);
        arrow.setColor(0xFFFFFFFF);
        change.setInterpolator(new DecelerateInterpolator());
        change.addUpdateListener(a -> invalidate());
        leave.setInterpolator(new DecelerateInterpolator());
        leave.addUpdateListener(a -> {
            if (showing) return;
            if (a.getAnimatedFraction() >= 1f) setVisibility(GONE);
            else invalidate();
        });
    }

    /** 新しいスワイプの表示位置を決める。実際に移すのは、表示が必要になってから。 */
    void prepare(Zone zone, Area area, float x, float y) {
        showing = false;
        leave.cancel();
        change.cancel();
        setVisibility(GONE);
        this.zone = zone;
        this.area = area;
        if (zone == Zone.BOTTOM) {
            // 画面の角でもアイコンが切れないようにする
            float margin = 32 * density;
            center = Math.max(margin, Math.min(area.w() - margin, x - area.x()));
        } else {
            center = y - area.y();
        }
        action = Zone.Action.NONE;
        armed = false;
        longPull = false;
        needsPlacing = true;
    }

    boolean needsPlacing() { return needsPlacing; }

    Area area() { return area; }

    void show(Tracker tracker) {
        if (tracker.armed() && (!armed || tracker.hintAction != action || tracker.longPull() != longPull)) {
            change.start();
        }
        needsPlacing = false;
        showing = true;
        leave.cancel();
        action = tracker.hintAction;
        // 下端の波は低いので、早めに伸ばしてアイコンが入る高さにする
        scale = zone == Zone.BOTTOM ? (float) Math.sqrt(tracker.waveScale) : tracker.waveScale;
        armed = tracker.armed();
        longPull = tracker.longPull();
        setVisibility(VISIBLE);
        invalidate();
    }

    void hide() {
        if (!showing) return;
        showing = false;
        leave.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (action == Zone.Action.NONE) return;
        boolean bottom = zone == Zone.BOTTOM;
        float changed = change.isRunning() ? (float) change.getAnimatedValue() : 1f;
        float remaining = showing ? 1f : (float) leave.getAnimatedValue();
        float size = longPull ? scale + (WAVE_LONG_SCALE - scale) * changed : scale;
        float depth = (bottom ? BOTTOM_DEPTH_DP : SIDE_DEPTH_DP) * density * size * remaining;
        float reach = (bottom ? Area.BOTTOM_WAVE_LENGTH_DP : Area.WAVE_LENGTH_DP) * density / 2;

        canvas.save();
        // 左端用に描き、右端では反転、下端では回転する
        if (zone == Zone.RIGHT) canvas.scale(-1, 1, getWidth() / 2f, 0);
        if (bottom) {
            canvas.translate(0, getHeight());
            canvas.rotate(-90);
        }
        wave.rewind();
        wave.moveTo(0, center - reach);
        wave.cubicTo(0, center - reach * 0.55f, depth, center - reach * 0.45f, depth, center);
        wave.cubicTo(depth, center + reach * 0.45f, 0, center + reach * 0.55f, 0, center + reach);
        wave.close();
        // 下端では、指を止める動作に切り替わったことを色でも示す
        fill.setColor(bottom && longPull ? BLUE : DARK);
        fill.setAlpha(215);
        canvas.drawPath(wave, fill);
        canvas.restore();

        // 矢印やアイコンは、離すと実行される間だけ出す
        if (!armed) return;
        int alpha = Math.round(255 * changed * remaining * remaining);
        float x = bottom ? center : zone == Zone.LEFT ? depth / 2 : getWidth() - depth / 2;
        float y = bottom ? getHeight() - depth / 2 : center;
        if (action != Zone.Action.BACK) {
            // 波からはみ出さない大きさにする
            float half = bottom ? Math.min(11 * density, depth * 0.36f) : Math.min(9 * density, depth * 0.42f);
            drawIcon(canvas, icon(), x, y, half * (0.6f + 0.4f * changed), alpha);
        } else {
            float w = 3 * density;
            float h = 6 * density;
            chevron.rewind();
            chevron.moveTo(x + w, y - h);
            chevron.lineTo(x - w, y);
            chevron.lineTo(x + w, y + h);
            arrow.setAlpha(alpha);
            canvas.drawPath(chevron, arrow);
        }
    }

    private Drawable icon() {
        return switch (action) {
            case Zone.Action.RECENTS -> recents;
            case Zone.Action.NOTIFICATIONS -> notifications;
            case Zone.Action.QUICK_SETTINGS -> quickSettings;
            case Zone.Action.PREVIOUS_APP -> previousApp;
            case Zone.Action.LOCK_SCREEN -> lockScreen;
            default -> home;
        };
    }

    private static void drawIcon(Canvas canvas, Drawable icon, float x, float y, float half, int alpha) {
        icon.setBounds(Math.round(x - half), Math.round(y - half), Math.round(x + half), Math.round(y + half));
        icon.setAlpha(alpha);
        icon.draw(canvas);
    }
}
