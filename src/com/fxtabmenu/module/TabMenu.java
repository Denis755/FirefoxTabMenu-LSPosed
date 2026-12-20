package com.fxtabmenu.module;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import de.robv.android.xposed.XposedBridge;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TabMenu {
    private static final String TAG = "FxTabMenu: ";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static PopupWindow popup;
    static boolean openedInGesture;

    private TabMenu() {
    }

    interface Action {
        void run() throws Exception;
    }

    static boolean isShowing() {
        return popup != null && popup.isShowing();
    }

    static void dismiss() {
        PopupWindow p = popup;
        popup = null;
        openedInGesture = false;
        if (p != null) {
            try {
                p.dismiss();
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static int indexOf(List<Browser.TabInfo> tabs, String id) {
        for (int i = 0; i < tabs.size(); i++) {
            if (id.equals(tabs.get(i).id)) {
                return i;
            }
        }
        return -1;
    }

    private static float tabBottom(Activity act, View decor, float x, float y, float d) {
        float fallback = y + 24 * d;
        try {
            Resources res = act.getResources();
            int id = res.getIdentifier("tab_strip_height", "dimen", act.getPackageName());
            if (id == 0) {
                return fallback;
            }
            int stripH = res.getDimensionPixelSize(id);
            View host = deepestAt(decor, x, y);
            if (host == null || stripH <= 0) {
                return fallback;
            }
            int[] loc = new int[2];
            host.getLocationInWindow(loc);
            if (y < loc[1] || y > loc[1] + stripH) {
                return fallback;
            }
            return loc[1] + (stripH + 40 * d) / 2f;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static View deepestAt(View v, float x, float y) {
        if (v == null || v.getVisibility() != 0 || v.getWidth() == 0 || v.getHeight() == 0) {
            return null;
        }
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        if (x < loc[0] || y < loc[1] || x >= loc[0] + v.getWidth() || y >= loc[1] + v.getHeight()) {
            return null;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View hit = deepestAt(g.getChildAt(i), x, y);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return v;
    }

    static void show(final Activity act, final String tabId, float x, float y, float tabLeft) {
        dismiss();
        final List<Browser.TabInfo> tabs = Browser.tabs();
        final int index = indexOf(tabs, tabId);
        if (index < 0) {
            return;
        }
        final Browser.TabInfo tab = tabs.get(index);
        Resources res = act.getResources();
        DisplayMetrics dm = res.getDisplayMetrics();
        float d = dm.density;
        boolean dark = (res.getConfiguration().uiMode & 0x30) == 0x20;
        int bg = dark ? 0xFF2B2A33 : 0xFFFFFFFF;
        int fg = dark ? 0xFFFBFBFE : 0xFF15141A;
        int divider = dark ? 0xFF52525E : 0xFFE0E0E6;
        int ripple = dark ? 0x33FFFFFF : 0x1F000000;

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, (int) (8 * d), 0, (int) (8 * d));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(16 * d);
        list.setBackground(shape);

        final Object media = Browser.mediaSession(tabId);
        final boolean mutedNow = media != null && Browser.isMuted(media);

        addItem(list, act, "Новая вкладка справа", true, fg, ripple, d, new Action() {
            public void run() throws Exception {
                newTabRight(tab);
            }
        });
        addDivider(list, act, divider, d);
        addItem(list, act, "Дублировать", tab.url != null, fg, ripple, d, new Action() {
            public void run() throws Exception {
                duplicate(act, tab);
            }
        });
        addItem(list, act, mutedNow ? "Включить звук на вкладке" : "Отключить звук на вкладке", media != null,
                fg, ripple, d, new Action() {
                    public void run() throws Exception {
                        setMuted(media, !mutedNow);
                    }
                });
        addDivider(list, act, divider, d);
        addItem(list, act, "Отправить на своё устройство", tab.url != null, fg, ripple, d, new Action() {
            public void run() throws Exception {
                share(act, tab);
            }
        });
        addDivider(list, act, divider, d);
        addItem(list, act, "Закрыть", true, fg, ripple, d, new Action() {
            public void run() throws Exception {
                close(tabs.subList(index, index + 1));
            }
        });
        addItem(list, act, "Закрыть другие вкладки", tabs.size() > 1, fg, ripple, d, new Action() {
            public void run() throws Exception {
                List<Browser.TabInfo> others = new ArrayList<Browser.TabInfo>(tabs);
                others.remove(index);
                close(others);
            }
        });
        addItem(list, act, "Закрыть вкладки слева", index > 0, fg, ripple, d, new Action() {
            public void run() throws Exception {
                close(tabs.subList(0, index));
            }
        });
        addItem(list, act, "Закрыть вкладки справа", index < tabs.size() - 1, fg, ripple, d, new Action() {
            public void run() throws Exception {
                close(tabs.subList(index + 1, tabs.size()));
            }
        });

        View decor = act.getWindow().getDecorView();
        int screenW = decor.getWidth() > 0 ? decor.getWidth() : dm.widthPixels;
        int screenH = decor.getHeight() > 0 ? decor.getHeight() : dm.heightPixels;
        int margin = (int) (8 * d);
        int unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        int textW = 0;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            if (child instanceof TextView) {
                child.measure(unspecified, unspecified);
                textW = Math.max(textW, child.getMeasuredWidth());
            }
        }
        int w = Math.max(textW, (int) (280 * d));
        w = Math.min(w, Math.min((int) (400 * d), screenW - 2 * margin));
        list.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), unspecified);
        int h = list.getMeasuredHeight();
        int px = Float.isNaN(tabLeft) ? (int) (x - 24 * d) : (int) tabLeft;
        int py = (int) (tabBottom(act, decor, x, y, d) + 4 * d);
        if (px + w > screenW - margin) {
            px = screenW - w - margin;
        }
        if (px < margin) {
            px = margin;
        }
        if (py + h > screenH - margin) {
            py = Math.max(margin, screenH - h - margin);
        }

        PopupWindow p = new PopupWindow(list, w, -2, true);
        p.setBackgroundDrawable(new ColorDrawable(0));
        p.setOutsideTouchable(true);
        p.setElevation(8 * d);
        p.setOnDismissListener(new PopupWindow.OnDismissListener() {
            public void onDismiss() {
                openedInGesture = false;
            }
        });
        popup = p;
        openedInGesture = true;
        p.showAtLocation(decor, Gravity.TOP | Gravity.LEFT, px, py);
    }

    private static void addItem(LinearLayout list, final Activity act, String text, boolean enabled, int fg,
            int ripple, float d, final Action action) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(2, 16f);
        tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        tv.setPadding((int) (16 * d), 0, (int) (24 * d), 0);
        tv.setMaxLines(1);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tv.setMinHeight((int) (48 * d));
        if (enabled) {
            tv.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), null, new ColorDrawable(0xFFFFFFFF)));
            tv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    dismiss();
                    MAIN.post(new Runnable() {
                        public void run() {
                            try {
                                action.run();
                            } catch (Throwable t) {
                                fail(act, t);
                            }
                        }
                    });
                }
            });
        } else {
            tv.setAlpha(0.38f);
            tv.setEnabled(false);
        }
        list.addView(tv, new LinearLayout.LayoutParams(-1, -2));
    }

    private static void addDivider(LinearLayout list, Activity act, int color, float d) {
        View v = new View(act);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, (int) d));
        lp.topMargin = (int) (8 * d);
        lp.bottomMargin = (int) (8 * d);
        list.addView(v, lp);
    }

    static void fail(Activity act, Throwable t) {
        Throwable root = t;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        XposedBridge.log(TAG + android.util.Log.getStackTraceString(t));
        try {
            Toast.makeText(act, "Меню вкладки: " + root, Toast.LENGTH_LONG).show();
        } catch (RuntimeException ignored) {
        }
    }

    private static void close(List<Browser.TabInfo> targets) throws Exception {
        Object fn = Browser.onClose;
        if (fn == null) {
            throw new IllegalStateException("close handler not captured");
        }
        List<Browser.TabInfo> copy = new ArrayList<Browser.TabInfo>(targets);
        for (int i = copy.size() - 1; i >= 0; i--) {
            Browser.TabInfo t = copy.get(i);
            Ref.invokeFunction(fn, t.id, Boolean.valueOf(t.isPrivate));
        }
    }

    private static Set<String> ids() {
        Set<String> s = new HashSet<String>();
        for (Browser.TabInfo t : Browser.tabs()) {
            s.add(t.id);
        }
        return s;
    }

    interface NewTabCallback {
        void onNewTab(String id) throws Exception;
    }

    private static void waitForNewTab(final Set<String> before, final int attempt, final NewTabCallback cb) {
        MAIN.postDelayed(new Runnable() {
            public void run() {
                for (Browser.TabInfo t : Browser.tabs()) {
                    if (!before.contains(t.id)) {
                        try {
                            cb.onNewTab(t.id);
                        } catch (Throwable e) {
                            XposedBridge.log(TAG + android.util.Log.getStackTraceString(e));
                        }
                        return;
                    }
                }
                if (attempt < 50) {
                    waitForNewTab(before, attempt + 1, cb);
                }
            }
        }, 100);
    }

    private static void moveAfter(String movedId, String targetId) throws Exception {
        Object fn = Browser.onMove;
        if (fn == null || movedId.equals(targetId)) {
            return;
        }
        Ref.invokeFunction(fn, movedId, targetId, Boolean.TRUE);
    }

    private static void newTabRight(final Browser.TabInfo pressed) throws Exception {
        Object add = Browser.onAdd;
        if (add == null) {
            throw new IllegalStateException("add handler not captured");
        }
        Set<String> before = ids();
        Ref.invokeFunction(add);
        waitForNewTab(before, 0, new NewTabCallback() {
            public void onNewTab(String id) throws Exception {
                moveAfter(id, pressed.id);
            }
        });
    }

    private static void duplicate(Activity act, final Browser.TabInfo pressed) throws Exception {
        final Object state = Browser.sessionState(pressed.id);
        Set<String> before = ids();
        try {
            Class<?> dir = Class.forName("org.mozilla.fenix.BrowserDirection", false, act.getClassLoader());
            Object fromGlobal = dir.getMethod("valueOf", String.class).invoke(null, "FromGlobal");
            Method open = act.getClass().getMethod("openToBrowser", dir, String.class);
            open.invoke(act, fromGlobal, null);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "openToBrowser: " + t);
        }
        Object useCases = Ref.call(Ref.call(Ref.call(Browser.application(), "getComponents"), "getUseCases"),
                "getFenixBrowserUseCases");
        Method load = null;
        for (Method m : useCases.getClass().getMethods()) {
            if ("loadUrlOrSearch".equals(m.getName()) && (load == null
                    || m.getParameterTypes().length > load.getParameterTypes().length)) {
                load = m;
            }
        }
        if (load == null) {
            throw new NoSuchMethodException("loadUrlOrSearch");
        }
        Class<?>[] types = load.getParameterTypes();
        Object[] args = new Object[types.length];
        boolean[] bools = {true, pressed.isPrivate, false};
        int b = 0;
        boolean firstString = true;
        for (int i = 0; i < types.length; i++) {
            Class<?> t = types[i];
            if (t == String.class) {
                args[i] = firstString ? pressed.url : "default";
                firstString = false;
            } else if (t == boolean.class) {
                args[i] = b < bools.length ? bools[b++] : false;
            } else if (t == int.class) {
                args[i] = 0;
            } else {
                args[i] = intConstructed(t);
            }
        }
        load.invoke(useCases, args);
        waitForNewTab(before, 0, new NewTabCallback() {
            public void onNewTab(final String id) throws Exception {
                moveAfter(id, pressed.id);
                if (state != null) {
                    restoreWhenReady(id, state, 0);
                }
            }
        });
    }

    private static Object intConstructed(Class<?> t) {
        try {
            Constructor<?> c = t.getDeclaredConstructor(int.class);
            c.setAccessible(true);
            return c.newInstance(0);
        } catch (Throwable e) {
            return null;
        }
    }

    private static void restoreWhenReady(final String tabId, final Object state, final int attempt) {
        MAIN.postDelayed(new Runnable() {
            public void run() {
                Object gs = Browser.geckoSession(tabId);
                if (gs == null) {
                    if (attempt < 30) {
                        restoreWhenReady(tabId, state, attempt + 1);
                    }
                    return;
                }
                try {
                    Method restore = gs.getClass().getMethod("restoreState", Browser.sessionStateClass);
                    restore.invoke(gs, state);
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "restoreState: " + t);
                }
            }
        }, 150);
    }

    private static void setMuted(Object media, boolean mute) throws Exception {
        if (media == null) {
            return;
        }
        media.getClass().getMethod("muteAudio", boolean.class).invoke(media, mute);
        Browser.muted.put(media, mute);
        Hooks.refreshStrip();
    }

    private static void share(Activity act, Browser.TabInfo tab) throws Exception {
        try {
            ClassLoader cl = act.getClassLoader();
            Class<?> shareData = Class.forName("mozilla.components.concept.engine.prompt.ShareData", false, cl);
            Object data = shareData.getConstructor(String.class, String.class, String.class, boolean.class)
                    .newInstance(tab.title, null, tab.url, tab.isPrivate);
            Object arr = Array.newInstance(shareData, 1);
            Array.set(arr, 0, data);
            Class<?> dirCls = Class.forName("org.mozilla.fenix.NavGraphDirections$ActionGlobalShareFragment", false, cl);
            Object directions = null;
            for (Constructor<?> c : dirCls.getDeclaredConstructors()) {
                Class<?>[] t = c.getParameterTypes();
                if (t.length == 6 && t[0].isArray() && t[1] == boolean.class) {
                    c.setAccessible(true);
                    directions = c.newInstance(arr, true, tab.id, tab.title, null, 0);
                }
            }
            if (directions == null) {
                throw new NoSuchMethodException("ActionGlobalShareFragment");
            }
            Object navHost = Ref.call(act, "getNavHost");
            navigate(navHost, directions);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "share sheet: " + t);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, tab.url);
            act.startActivity(Intent.createChooser(send, null));
        }
    }

    private static void navigate(Object navHost, Object directions) throws Exception {
        for (Class<?> c = navHost.getClass(); c != null; c = c.getSuperclass()) {
            for (Method getter : c.getDeclaredMethods()) {
                if (getter.getParameterTypes().length != 0 || getter.getReturnType().isPrimitive()) {
                    continue;
                }
                Method nav = navigateMethod(getter.getReturnType(), directions);
                if (nav == null) {
                    continue;
                }
                getter.setAccessible(true);
                Object controller = getter.invoke(navHost);
                if (controller != null) {
                    nav.invoke(controller, directions);
                    return;
                }
            }
        }
        throw new NoSuchMethodException("NavController.navigate");
    }

    private static Method navigateMethod(Class<?> controllerCls, Object directions) {
        for (Class<?> c = controllerCls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (t.length == 1 && t[0].isInterface() && t[0].isInstance(directions)
                        && m.getReturnType() == void.class) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }
}
