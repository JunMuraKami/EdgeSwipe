package local.edgeswipe;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/** 指を離すと何が起きるかを、丸いアイコンで見せる。何を見せるかは Tracker が決める。 */
final class HintView extends View {
    private static final int SHORT_COLOR = 0xFF202124;
    private static final int LONG_COLOR = 0xFF1A73E8;
    private static final int[] ICONS = {
            0, R.drawable.back, R.drawable.home, R.drawable.recents, R.drawable.notifications, R.drawable.quick_settings};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable[] icons = new Drawable[ICONS.length];
    private final float density;
    private final ValueAnimator pop = ValueAnimator.ofFloat(0.75f, 1f).setDuration(160);
    private final ValueAnimator fade = ValueAnimator.ofFloat(1f, 0f).setDuration(140);

    private Area area;
    private boolean needsPlacing;
    private boolean showing;
    private int action;
    private int depth;
    private boolean armed;
    private boolean longPull;

    HintView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        for (int i = 1; i < ICONS.length; i++) icons[i] = context.getDrawable(ICONS[i]);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(density);
        ring.setColor(0xFFFFFFFF);
        pop.setInterpolator(new OvershootInterpolator(3f));
        pop.addUpdateListener(a -> invalidate());
        fade.addUpdateListener(a -> {
            if (showing) return;
            if (a.getAnimatedFraction() >= 1f) setVisibility(GONE);
            else invalidate();
        });
    }

    /** 新しいスワイプの表示位置を決める。実際に移すのは、表示が必要になってから。 */
    void prepare(Area area) {
        showing = false;
        fade.cancel();
        setVisibility(GONE);
        this.area = area;
        action = 0;
        armed = false;
        needsPlacing = true;
    }

    boolean needsPlacing() { return needsPlacing; }

    Area area() { return area; }

    void show(int action, int depth, boolean armed, boolean longPull) {
        if (action <= 0 || action >= ICONS.length) return;
        if (armed && (!this.armed || action != this.action)) pop.start();
        needsPlacing = false;
        showing = true;
        fade.cancel();
        this.action = action;
        this.depth = depth;
        this.armed = armed;
        this.longPull = longPull;
        setVisibility(VISIBLE);
        invalidate();
    }

    void hide() {
        if (!showing) return;
        showing = false;
        fade.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (action == 0) return;
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        // 横長の領域は左右の端、縦長の領域は下端のもの
        if (getWidth() < getHeight()) y = getHeight() - depth;
        else if (area.x() == 0) x = depth;
        else x = getWidth() - depth;

        float strength = (armed ? 1f : 0.45f) * (showing ? 1f : (float) fade.getAnimatedValue());
        float scale = (armed ? 1f : 0.75f) * (pop.isRunning() ? (float) pop.getAnimatedValue() : 1f);
        float radius = 24 * density * scale;
        fill.setColor(longPull ? LONG_COLOR : SHORT_COLOR);
        fill.setAlpha(Math.round(235 * strength));
        ring.setAlpha(Math.round(110 * strength));
        canvas.drawCircle(x, y, radius, fill);
        canvas.drawCircle(x, y, radius, ring);

        int half = Math.round(13 * density * scale);
        int cx = Math.round(x);
        int cy = Math.round(y);
        Drawable icon = icons[action];
        icon.setBounds(cx - half, cy - half, cx + half, cy + half);
        icon.setAlpha(Math.round(255 * strength));
        icon.draw(canvas);
    }
}
