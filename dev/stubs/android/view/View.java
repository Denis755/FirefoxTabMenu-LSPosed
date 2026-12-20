package android.view;
public class View {
    public interface OnClickListener { void onClick(View v); }
    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0;
        public static final int EXACTLY = 0x40000000;
        public static int makeMeasureSpec(int size, int mode) { throw new RuntimeException(); }
    }
    public View(android.content.Context context) { }
    public void setBackground(android.graphics.drawable.Drawable background) { throw new RuntimeException(); }
    public void setBackgroundColor(int color) { throw new RuntimeException(); }
    public void setPadding(int left, int top, int right, int bottom) { throw new RuntimeException(); }
    public void setAlpha(float alpha) { throw new RuntimeException(); }
    public void setEnabled(boolean enabled) { throw new RuntimeException(); }
    public void setOnClickListener(OnClickListener l) { throw new RuntimeException(); }
    public final void measure(int widthMeasureSpec, int heightMeasureSpec) { throw new RuntimeException(); }
    public final int getMeasuredWidth() { throw new RuntimeException(); }
    public final int getMeasuredHeight() { throw new RuntimeException(); }
    public final int getWidth() { throw new RuntimeException(); }
    public final int getHeight() { throw new RuntimeException(); }
    public int getVisibility() { throw new RuntimeException(); }
    public void getLocationInWindow(int[] outLocation) { throw new RuntimeException(); }
}
