package local.edgeswipe;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** 前面に出たアプリの順番。メモリ上だけに持ち、保存しない。Androidには依存しない。 */
final class AppHistory {
    private static final int LIMIT = 8;

    private final ArrayDeque<String> recent = new ArrayDeque<>();
    private boolean atHome;

    void onApp(String name) {
        atHome = false;
        recent.remove(name);
        recent.addFirst(name);
        if (recent.size() > LIMIT) recent.removeLast();
    }

    void onHome() { atHome = true; }

    void forget(String name) { recent.remove(name); }

    /** 切り替え先の候補。先頭が直前のアプリ。ホーム画面では、最後に使っていたアプリから始まる。 */
    List<String> candidates() {
        List<String> list = new ArrayList<>(recent);
        if (!atHome && !list.isEmpty()) list.remove(0);
        return list;
    }
}
