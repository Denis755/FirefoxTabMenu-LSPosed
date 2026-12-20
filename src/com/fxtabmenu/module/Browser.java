package com.fxtabmenu.module;

import android.app.Activity;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class Browser {
    static final String MUTED = "\uD83D\uDD07 ";
    static final String PLAYING = "\uD83D\uDD0A ";

    static ClassLoader classLoader;
    static Class<?> geckoSessionClass;
    static Class<?> sessionStateClass;

    static volatile List<?> lastTabs;
    static volatile Object onMove;
    static volatile Object onClose;
    static volatile Object onSelect;
    static volatile Object onAdd;
    static java.lang.ref.WeakReference<Activity> activity = new java.lang.ref.WeakReference<Activity>(null);

    static final Map<Object, Object> mediaBySession = Collections.synchronizedMap(new WeakHashMap<Object, Object>());
    static final Map<Object, Boolean> playing = Collections.synchronizedMap(new WeakHashMap<Object, Boolean>());
    static final Map<Object, Boolean> muted = Collections.synchronizedMap(new WeakHashMap<Object, Boolean>());

    private static List<Field> tabsPath;
    private static Field tabIdField;
    private static List<Field> geckoPath;
    private static List<Field> statePath;
    private static Object cachedStore;

    private Browser() {
    }

    static final class TabInfo {
        String id;
        String title;
        String url;
        boolean isPrivate;
        boolean selected;
    }

    static TabInfo info(Object item) {
        TabInfo t = new TabInfo();
        t.id = (String) Ref.field(item, "id");
        t.title = stripPrefix((String) Ref.field(item, "title"));
        t.url = (String) Ref.field(item, "url");
        Object p = Ref.field(item, "isPrivate");
        Object s = Ref.field(item, "isSelected");
        t.isPrivate = p instanceof Boolean && (Boolean) p;
        t.selected = s instanceof Boolean && (Boolean) s;
        return t;
    }

    static List<TabInfo> tabs() {
        List<TabInfo> out = new ArrayList<TabInfo>();
        List<?> items = lastTabs;
        if (items == null) {
            return out;
        }
        for (Object item : items) {
            try {
                out.add(info(item));
            } catch (RuntimeException ignored) {
            }
        }
        return out;
    }

    static String stripPrefix(String title) {
        if (title == null) {
            return null;
        }
        if (title.startsWith(MUTED)) {
            return title.substring(MUTED.length());
        }
        if (title.startsWith(PLAYING)) {
            return title.substring(PLAYING.length());
        }
        return title;
    }

    static Object application() throws Exception {
        return Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
    }

    static synchronized Object store() throws Exception {
        if (cachedStore == null) {
            Object components = Ref.call(application(), "getComponents");
            Object core = Ref.call(components, "getCore");
            cachedStore = Ref.call(core, "getStore");
        }
        return cachedStore;
    }

    private static Set<String> knownIds() {
        Set<String> ids = new HashSet<String>();
        for (TabInfo t : tabs()) {
            if (t.id != null) {
                ids.add(t.id);
            }
        }
        return ids;
    }

    static synchronized List<?> tabStates() {
        Object store;
        try {
            store = store();
        } catch (Exception e) {
            return null;
        }
        if (tabsPath != null) {
            Object list = Ref.follow(store, tabsPath);
            if (list instanceof List) {
                return (List<?>) list;
            }
        }
        Set<String> ids = knownIds();
        if (ids.isEmpty()) {
            return null;
        }
        List<Field> path = new ArrayList<Field>();
        if (searchList(store, ids, 3, path, Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>()))) {
            tabsPath = path;
            return (List<?>) Ref.follow(store, path);
        }
        return null;
    }

    private static boolean searchList(Object obj, Set<String> ids, int depth, List<Field> path, Set<Object> seen) {
        if (obj == null || depth < 0 || !seen.add(obj) || Ref.isLeafType(obj.getClass())) {
            return false;
        }
        for (Field f : Ref.instanceFields(obj.getClass())) {
            Object v;
            try {
                v = f.get(obj);
            } catch (Exception e) {
                continue;
            }
            if (v instanceof List) {
                Field idField = idFieldOf((List<?>) v, ids);
                if (idField != null) {
                    tabIdField = idField;
                    path.add(f);
                    return true;
                }
                continue;
            }
            if (v == null || v instanceof java.util.Collection || v instanceof Map) {
                continue;
            }
            path.add(f);
            if (searchList(v, ids, depth - 1, path, seen)) {
                return true;
            }
            path.remove(path.size() - 1);
        }
        return false;
    }

    private static Field idFieldOf(List<?> list, Set<String> ids) {
        int checked = 0;
        for (Object e : list) {
            if (e == null || checked++ > 3) {
                break;
            }
            for (Class<?> c = e.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() != String.class || java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                        continue;
                    }
                    try {
                        f.setAccessible(true);
                        if (ids.contains(f.get(e))) {
                            return f;
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return null;
    }

    static Object tabState(String id) {
        List<?> list = tabStates();
        if (list == null || tabIdField == null) {
            return null;
        }
        for (Object t : list) {
            try {
                if (id.equals(tabIdField.get(t))) {
                    return t;
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    static synchronized Object geckoSession(String tabId) {
        Object tab = tabState(tabId);
        if (tab == null || geckoSessionClass == null) {
            return null;
        }
        if (geckoPath != null) {
            Object s = Ref.follow(tab, geckoPath);
            if (geckoSessionClass.isInstance(s)) {
                return s;
            }
        }
        List<Field> path = Ref.findPath(tab, geckoSessionClass, 4);
        if (path != null && !path.isEmpty()) {
            geckoPath = path;
            return Ref.follow(tab, path);
        }
        return null;
    }

    static synchronized Object sessionState(String tabId) {
        Object tab = tabState(tabId);
        if (tab == null || sessionStateClass == null) {
            return null;
        }
        if (statePath != null) {
            Object s = Ref.follow(tab, statePath);
            if (sessionStateClass.isInstance(s)) {
                return s;
            }
        }
        List<Field> path = Ref.findPath(tab, sessionStateClass, 5);
        if (path != null && !path.isEmpty()) {
            statePath = path;
            return Ref.follow(tab, path);
        }
        return null;
    }

    static Object mediaSession(String tabId) {
        if (mediaBySession.isEmpty()) {
            return null;
        }
        Object gs = geckoSession(tabId);
        return gs == null ? null : mediaBySession.get(gs);
    }

    static boolean isMuted(Object media) {
        Boolean b = muted.get(media);
        return b != null && b;
    }

    static boolean isPlaying(Object media) {
        Boolean b = playing.get(media);
        return b != null && b;
    }

    static String soundPrefix(String tabId) {
        if (mediaBySession.isEmpty()) {
            return null;
        }
        Object media = mediaSession(tabId);
        if (media == null) {
            return null;
        }
        if (isMuted(media)) {
            return MUTED;
        }
        return isPlaying(media) ? PLAYING : null;
    }
}
