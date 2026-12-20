package de.robv.android.xposed;
public final class XposedBridge {
    public static java.util.Set<?> hookAllMethods(Class<?> hookClass, String methodName, XC_MethodHook callback) { throw new RuntimeException(); }
    public static java.util.Set<?> hookAllConstructors(Class<?> hookClass, XC_MethodHook callback) { throw new RuntimeException(); }
    public static XC_MethodHook.Unhook hookMethod(java.lang.reflect.Member hookMethod, XC_MethodHook callback) { throw new RuntimeException(); }
    public static void log(String text) { throw new RuntimeException(); }
}
