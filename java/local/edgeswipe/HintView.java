package local.edgeswipe;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * 指を離すと何が起きるかを見せる。左右は端から伸びる波、下端は丸いアイコン。
 * 何を見せるかは Tracker が決める。
 */
final class HintView extends View {
    private static final int DARK = 0xFF202124;
    private static final int BLUE = 0xFF1A73E8;
    private static final float WAVE_WIDTH_DP = 28;
    private static final float WAVE_LONG_SCALE = 1.17f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave = new Path();
    private final Path chevron = new Path();
    private final Drawable home;
    private final Drawable recents;
    private final Drawable notifications;
    private final Drawable quickSettings;
    private final Drawable previousApp;
    private final float density;
    /** 表示する動作が変わったときに0から1へ進む。 */
    private final ValueAnimator change = ValueAnimator.ofFloat(0f, 1f);
    /** 離したときに1から0へ進む。 */
    private final ValueAnimator leave = ValueAnimator.ofFloat(1f, 0f).setDuration(110);
    private final OvershootInterpolator overshoot = new OvershootInterpolator(3f);

    private Zone zone = Zone.BOTTOM;
    private Area area;
    private float center;
    private boolean needsPlacing;
    private boolean showing;
    private int action;
    private int depth;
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
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(density);
        ring.setColor(0xFFFFFFFF);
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
            // 画面の角でも丸が切れないようにする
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
        if (tracker.armed() && (!armed || tracker.hintAction != action)) {
            change.setDuration(zone == Zone.BOTTOM ? 160 : 100);
            change.start();
        }
        needsPlacing = false;
        showing = true;
        leave.cancel();
        action = tracker.hintAction;
        depth = tracker.hintDepth;
        scale = tracker.waveScale;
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
        float changed = change.isRunning() ? (float) change.getAnimatedValue() : 1f;
        float remaining = showing ? 1f : (float) leave.getAnimatedValue();
        if (zone == Zone.BOTTOM) drawBubble(canvas, changed, remaining);
        else drawWave(canvas, changed, remaining);
    }

    private void drawWave(Canvas canvas, float changed, float remaining) {
        float size = longPull ? scale + (WAVE_LONG_SCALE - scale) * changed : scale;
        float width = WAVE_WIDTH_DP * density * size * remaining;
        float half = Area.WAVE_HEIGHT_DP * density / 2;

        canvas.save();
        // 左端用に描き、右端では左右を反転する
        if (zone == Zone.RIGHT) canvas.scale(-1, 1, getWidth() / 2f, 0);
        wave.rewind();
        wave.moveTo(0, center - half);
        wave.cubicTo(0, center - half * 0.55f, width, center - half * 0.45f, width, center);
        wave.cubicTo(width, center + half * 0.45f, 0, center + half * 0.55f, 0, center + half);
        wave.close();
        fill.setColor(DARK);
        fill.setAlpha(215);
        canvas.drawPath(wave, fill);
        canvas.restore();

        // 矢印やアイコンは、離すと実行される間だけ出す
        if (!armed) return;
        int alpha = Math.round(255 * changed * remaining * remaining);
        float x = zone == Zone.LEFT ? width / 2 : getWidth() - width / 2;
        if (longPull) {
            drawIcon(canvas, icon(), x, center, 9 * density * (0.6f + 0.4f * changed), alpha);
        } else {
            float w = 3 * density;
            float h = 6 * density;
            chevron.rewind();
            chevron.moveTo(x + w, center - h);
            chevron.lineTo(x - w, center);
            chevron.lineTo(x + w, center + h);
            arrow.setAlpha(alpha);
            canvas.drawPath(chevron, arrow);
        }
    }

    private void drawBubble(Canvas canvas, float changed, float remaining) {
        float y = getHeight() - depth;
        float strength = (armed ? 1f : 0.45f) * remaining;
        float size = armed ? 0.75f + 0.25f * overshoot.getInterpolation(changed) : 0.75f;
        float radius = 24 * density * size;
        fill.setColor(longPull ? BLUE : DARK);
        fill.setAlpha(Math.round(235 * strength));
        ring.setAlpha(Math.round(110 * strength));
        canvas.drawCircle(center, y, radius, fill);
        canvas.drawCircle(center, y, radius, ring);
        drawIcon(canvas, icon(), center, y, 13 * density * size, Math.round(255 * strength));
    }

    private Drawable icon() {
        return switch (action) {
            case Zone.Action.RECENTS -> recents;
            case Zone.Action.NOTIFICATIONS -> notifications;
            case Zone.Action.QUICK_SETTINGS -> quickSettings;
            case Zone.Action.PREVIOUS_APP -> previousApp;
            default -> home;
        };
    }

    private static void drawIcon(Canvas canvas, Drawable icon, float x, float y, float half, int alpha) {
        icon.setBounds(Math.round(x - half), Math.round(y - half), Math.round(x + half), Math.round(y + half));
        icon.setAlpha(alpha);
        icon.draw(canvas);
    }
}
