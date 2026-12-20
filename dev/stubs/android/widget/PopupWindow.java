package android.widget;
public class PopupWindow {
    public interface OnDismissListener { void onDismiss(); }
    public PopupWindow(android.view.View contentView, int width, int height, boolean focusable) { }
    public void setBackgroundDrawable(android.graphics.drawable.Drawable background) { throw new RuntimeException(); }
    public void setOutsideTouchable(boolean touchable) { throw new RuntimeException(); }
    public void setElevation(float elevation) { throw new RuntimeException(); }
    public void setOnDismissListener(OnDismissListener onDismissListener) { throw new RuntimeException(); }
    public void showAtLocation(android.view.View parent, int gravity, int x, int y) { throw new RuntimeException(); }
    public void dismiss() { throw new RuntimeException(); }
    public boolean isShowing() { throw new RuntimeException(); }
}
