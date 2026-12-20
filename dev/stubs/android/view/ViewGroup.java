package android.view;
public abstract class ViewGroup extends View {
    public static class LayoutParams { public LayoutParams(int width, int height) { } }
    public static class MarginLayoutParams extends LayoutParams {
        public int topMargin;
        public int bottomMargin;
        public MarginLayoutParams(int width, int height) { super(width, height); }
    }
    public ViewGroup(android.content.Context context) { super(context); }
    public void addView(View child, LayoutParams params) { throw new RuntimeException(); }
    public int getChildCount() { throw new RuntimeException(); }
    public View getChildAt(int index) { throw new RuntimeException(); }
}
