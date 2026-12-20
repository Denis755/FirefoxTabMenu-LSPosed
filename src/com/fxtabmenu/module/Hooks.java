package com.fxtabmenu.module;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Hooks implements IXposedHookLoadPackage {
    private static final String TAG = "FxTabMenu: ";
    private static final String[] MEDIA_CALLBACKS = {"onActivated", "onDeactivated", "onPlay", "onPause", "onStop"};
    private static final Set<Class<?>> hookedDelegates = Collections.synchronizedSet(new HashSet<Class<?>>());

    private static float downX;
    private static float downY;
    private static int touchSlop = -1;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam.processName != null && !lpparam.processName.equals(lpparam.packageName)) {
            return;
        }
        final ClassLoader cl = lpparam.classLoader;
        Class<?> itemCls = XposedHelpers.findClassIfExists("org.mozilla.fenix.browser.tabstrip.TabStripItem", cl);
        if (itemCls == null) {
            return;
        }
        Browser.classLoader = cl;
        Browser.geckoSessionClass = XposedHelpers.findClassIfExists("org.mozilla.geckoview.GeckoSession", cl);
        Browser.sessionStateClass = XposedHelpers.findClassIfExists("org.mozilla.geckoview.GeckoSession$SessionState", cl);

        hookTabStripItem(itemCls);
        hookTabStripState(cl);
        hookTabStripComposables(cl);
        hookReorderState(cl);
        hookTouches();
        hookMedia(cl);
        XposedBridge.log(TAG + "loaded in " + lpparam.packageName);
    }

    private static void hookTabStripItem(Class<?> itemCls) {
        XposedBridge.hookAllConstructors(itemCls, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    Object[] a = param.args;
                    if (a.length < 2 || !(a[0] instanceof String) || !(a[1] instanceof String)) {
                        return;
                    }
                    String prefix = Browser.soundPrefix((String) a[0]);
                    if (prefix != null) {
                        a[1] = prefix + a[1];
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "item: " + t);
                }
            }
        });
    }

    private static void hookTabStripState(ClassLoader cl) {
        Class<?> stateCls = XposedHelpers.findClassIfExists("org.mozilla.fenix.browser.tabstrip.TabStripState", cl);
        if (stateCls == null) {
            XposedBridge.log(TAG + "TabStripState not found");
            return;
        }
        XposedBridge.hookAllConstructors(stateCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object tabs = Ref.field(param.thisObject, "tabs");
                if (tabs instanceof List && !((List<?>) tabs).isEmpty()) {
                    Browser.lastTabs = (List<?>) tabs;
                }
            }
        });
    }

    private static void hookTabStripComposables(ClassLoader cl) {
        Class<?> kt = XposedHelpers.findClassIfExists("org.mozilla.fenix.browser.tabstrip.TabStripKt", cl);
        if (kt == null) {
            XposedBridge.log(TAG + "TabStripKt not found");
            return;
        }
        XposedBridge.hookAllMethods(kt, "TabsList", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object close = null;
                Object select = null;
                for (Object a : param.args) {
                    int arity = Ref.functionArity(a);
                    if (arity == 3) {
                        Browser.onMove = a;
                    } else if (arity == 2) {
                        if (hasIntField(a)) {
                            close = a;
                        } else {
                            select = a;
                        }
                    }
                }
                if (close != null) {
                    Browser.onClose = close;
                }
                if (select != null) {
                    Browser.onSelect = select;
                }
            }
        });
        XposedBridge.hookAllMethods(kt, "TabStripContent", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                for (Object a : param.args) {
                    if (Ref.functionArity(a) == 0) {
                        Browser.onAdd = a;
                        return;
                    }
                }
            }
        });
    }

    private static void hookReorderState(ClassLoader cl) {
        Class<?> rs = XposedHelpers.findClassIfExists("org.mozilla.fenix.tabstray.browser.compose.ListReorderState", cl);
        if (rs == null) {
            XposedBridge.log(TAG + "ListReorderState not found");
            return;
        }
        Method slop = Ref.findMethodStartingWith(rs, "onTouchSlopPassed", -1);
        if (slop == null) {
            XposedBridge.log(TAG + "onTouchSlopPassed not found");
            return;
        }
        XposedBridge.hookMethod(slop, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object result = param.getResult();
                    if (result instanceof Boolean && !((Boolean) result)) {
                        return;
                    }
                    if (param.args.length > 1 && Boolean.FALSE.equals(param.args[1])) {
                        return;
                    }
                    Method orientation = Ref.findMethodStartingWith(param.thisObject.getClass(), "getOrientation", 0);
                    if (orientation != null) {
                        Object o = orientation.invoke(param.thisObject);
                        if (!(o instanceof Enum) || !"Horizontal".equals(((Enum<?>) o).name())) {
                            return;
                        }
                    }
                    Object key = Ref.call(param.thisObject, "getDraggingItemKey");
                    Activity act = Browser.activity.get();
                    if (key instanceof String && act != null) {
                        float tabLeft = Float.NaN;
                        if (param.args.length > 0 && param.args[0] instanceof Float) {
                            float initial = floatState(param.thisObject, "draggingItemInitialOffset$delegate");
                            if (!Float.isNaN(initial)) {
                                tabLeft = downX - (Float) param.args[0] + initial;
                            }
                        }
                        TabMenu.show(act, (String) key, downX, downY, tabLeft);
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "long press: " + t);
                }
            }
        });
    }

    private static void hookTouches() {
        XposedBridge.hookAllMethods(Activity.class, "dispatchTouchEvent", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    Activity act = (Activity) param.thisObject;
                    MotionEvent e = (MotionEvent) param.args[0];
                    if (Browser.activity.get() != act) {
                        Browser.activity = new java.lang.ref.WeakReference<Activity>(act);
                    }
                    switch (e.getActionMasked()) {
                        case 0:
                            downX = e.getX();
                            downY = e.getY();
                            break;
                        case 2:
                            if (TabMenu.openedInGesture && TabMenu.isShowing()) {
                                if (touchSlop < 0) {
                                    touchSlop = ViewConfiguration.get(act).getScaledTouchSlop();
                                }
                                float dx = e.getX() - downX;
                                float dy = e.getY() - downY;
                                if (dx * dx + dy * dy > (float) touchSlop * touchSlop) {
                                    TabMenu.dismiss();
                                }
                            }
                            break;
                        case 1:
                        case 3:
                            TabMenu.openedInGesture = false;
                            break;
                        default:
                            break;
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "touch: " + t);
                }
            }
        });
    }

    private static void hookMedia(ClassLoader cl) {
        Class<?> media = XposedHelpers.findClassIfExists("org.mozilla.geckoview.MediaSession", cl);
        if (media == null || Browser.geckoSessionClass == null) {
            XposedBridge.log(TAG + "GeckoView MediaSession not found");
            return;
        }
        XposedBridge.hookAllConstructors(media, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args.length > 0 && param.args[0] != null) {
                    Browser.mediaBySession.put(param.args[0], param.thisObject);
                }
            }
        });
        XposedBridge.hookAllMethods(media, "muteAudio", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args.length > 0 && param.args[0] instanceof Boolean) {
                    Browser.muted.put(param.thisObject, (Boolean) param.args[0]);
                }
            }
        });
        XposedBridge.hookAllMethods(Browser.geckoSessionClass, "setMediaSessionDelegate", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args.length > 0 && param.args[0] != null) {
                    hookDelegate(param.args[0].getClass());
                }
            }
        });
    }

    private static void hookDelegate(Class<?> cls) {
        if (!hookedDelegates.add(cls)) {
            return;
        }
        for (final String name : MEDIA_CALLBACKS) {
            XposedBridge.hookAllMethods(cls, name, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Object[] a = param.args;
                    if (a.length < 2 || a[0] == null || a[1] == null) {
                        return;
                    }
                    Browser.mediaBySession.put(a[0], a[1]);
                    if ("onPlay".equals(name)) {
                        Browser.playing.put(a[1], Boolean.TRUE);
                    } else if (!"onActivated".equals(name)) {
                        Browser.playing.put(a[1], Boolean.FALSE);
                    }
                }
            });
        }
    }

    private static boolean hasIntField(Object fn) {
        for (java.lang.reflect.Field f : fn.getClass().getDeclaredFields()) {
            if (f.getType() == int.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                return true;
            }
        }
        return false;
    }

    private static float floatState(Object owner, String field) {
        Object state = Ref.field(owner, field);
        if (state == null) {
            return Float.NaN;
        }
        for (Class<?> c = state.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getReturnType() == float.class && m.getParameterTypes().length == 0
                        && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                    try {
                        m.setAccessible(true);
                        return (Float) m.invoke(state);
                    } catch (Throwable ignored) {
                        return Float.NaN;
                    }
                }
            }
        }
        return Float.NaN;
    }

    static void refreshStrip() {
    }
}
