package android.content;
public class Intent {
    public static final String ACTION_SEND = "android.intent.action.SEND";
    public static final String EXTRA_TEXT = "android.intent.extra.TEXT";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public static final int FLAG_ACTIVITY_NO_ANIMATION = 0x00010000;
    public Intent() { }
    public Intent(String action) { }
    public static Intent createChooser(Intent target, CharSequence title) { throw new RuntimeException(); }
    public Intent setType(String type) { throw new RuntimeException(); }
    public Intent setClassName(String packageName, String className) { throw new RuntimeException(); }
    public Intent setAction(String action) { throw new RuntimeException(); }
    public Intent setPackage(String packageName) { throw new RuntimeException(); }
    public String getAction() { throw new RuntimeException(); }
    public Intent putExtra(String name, String value) { throw new RuntimeException(); }
    public Intent putExtra(String name, long value) { throw new RuntimeException(); }
    public Intent putExtra(String name, boolean value) { throw new RuntimeException(); }
    public long getLongExtra(String name, long defaultValue) { throw new RuntimeException(); }
    public Intent addFlags(int flags) { throw new RuntimeException(); }
}
