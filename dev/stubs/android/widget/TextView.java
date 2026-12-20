package android.widget;
public class TextView extends android.view.View {
    public TextView(android.content.Context context) { super(context); }
    public final void setText(CharSequence text) { throw new RuntimeException(); }
    public void setTextColor(int color) { throw new RuntimeException(); }
    public void setTextSize(int unit, float size) { throw new RuntimeException(); }
    public void setGravity(int gravity) { throw new RuntimeException(); }
    public void setMinHeight(int minPixels) { throw new RuntimeException(); }
    public void setMinWidth(int minPixels) { throw new RuntimeException(); }
    public void setMaxLines(int maxLines) { throw new RuntimeException(); }
    public void setEllipsize(android.text.TextUtils.TruncateAt where) { throw new RuntimeException(); }
}
