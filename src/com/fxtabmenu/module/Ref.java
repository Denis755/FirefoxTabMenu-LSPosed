package com.fxtabmenu.module;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class Ref {
    private Ref() {
    }

    static Object invokeFunction(Object fn, Object... args) throws Exception {
        for (Class<?> c = fn.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if ("invoke".equals(m.getName()) && m.getParameterTypes().length == args.length
                        && !Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    return m.invoke(fn, args);
                }
            }
        }
        throw new NoSuchMethodException("invoke/" + args.length + " in " + fn.getClass().getName());
    }

    static int functionArity(Object fn) {
        if (fn == null) {
            return -1;
        }
        for (Class<?> c = fn.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if ("invoke".equals(m.getName()) && !Modifier.isStatic(m.getModifiers()) && !m.isBridge()) {
                    return m.getParameterTypes().length;
                }
            }
        }
        return -1;
    }

    static Object field(Object obj, String name) {
        for (Class<?> c = obj.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(obj);
            } catch (NoSuchFieldException ignored) {
            } catch (IllegalAccessException e) {
                return null;
            }
        }
        return null;
    }

    static Object call(Object obj, String name) throws Exception {
        for (Class<?> c = obj.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterTypes().length == 0) {
                    m.setAccessible(true);
                    return m.invoke(obj);
                }
            }
        }
        throw new NoSuchMethodException(name);
    }

    static Method findMethodStartingWith(Class<?> cls, String prefix, int params) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().startsWith(prefix) && (params < 0 || m.getParameterTypes().length == params)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }

    static List<Field> instanceFields(Class<?> cls) {
        List<Field> out = new ArrayList<Field>();
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) {
                    continue;
                }
                f.setAccessible(true);
                out.add(f);
            }
        }
        return out;
    }

    static boolean isLeafType(Class<?> c) {
        String n = c.getName();
        return c.isPrimitive() || n.startsWith("java.lang.") && !n.equals("java.lang.Object")
                || n.startsWith("android.graphics.") || n.startsWith("kotlin.jvm.functions.")
                || n.startsWith("android.content.Context") || n.startsWith("android.app.");
    }

    static List<Field> findPath(Object root, Class<?> target, int maxDepth) {
        List<Field> path = new ArrayList<Field>();
        Map<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
        return dfs(root, target, maxDepth, path, seen) ? path : null;
    }

    private static boolean dfs(Object obj, Class<?> target, int depth, List<Field> path, Map<Object, Boolean> seen) {
        if (obj == null || depth < 0 || seen.containsKey(obj)) {
            return false;
        }
        seen.put(obj, Boolean.TRUE);
        if (target.isInstance(obj)) {
            return true;
        }
        if (isLeafType(obj.getClass()) || obj.getClass().isArray() || obj instanceof java.util.Collection
                || obj instanceof java.util.Map) {
            return false;
        }
        for (Field f : instanceFields(obj.getClass())) {
            Object v;
            try {
                v = f.get(obj);
            } catch (Exception e) {
                continue;
            }
            if (v == null) {
                continue;
            }
            path.add(f);
            if (dfs(v, target, depth - 1, path, seen)) {
                return true;
            }
            path.remove(path.size() - 1);
        }
        return false;
    }

    static Object follow(Object root, List<Field> path) {
        Object cur = root;
        for (Field f : path) {
            if (cur == null) {
                return null;
            }
            try {
                cur = f.get(cur);
            } catch (Exception e) {
                return null;
            }
        }
        return cur;
    }
}
