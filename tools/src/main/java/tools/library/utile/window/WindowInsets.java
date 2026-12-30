package tools.library.utile.window;

import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Insets {
 * left;   // 从窗口左边向内占用多少
 * top;    // 从窗口上边向内占用多少
 * right;  // 从窗口右边向内占用多少
 * bottom; // 从窗口下边向内占用多少
 * }
 * Insets 这四个方向，都是以整个窗口的边缘为参照
 * ┌────────────────────┐
 * │ 状态栏             │ ← Type.statusBars()   从窗口部向内占用：top
 * ├────────────────────┤
 * │                    │
 * │ 页面内容           │
 * │                    │
 * ├────────────────────┤
 * │ 导航栏             │ ← Type.navigationBars() 从窗口底部向内占用：bottom
 * └────────────────────┘
 * getInsets(Type.statusBars()).top：① 到 ② 的距离。
 * getInsets(Type.navigationBars()).bottom：③ 到 ④ 的距离
 */
public class WindowInsets {
    private static WindowInsets WindowInsets;

    public static WindowInsets getInstance() {
        if (WindowInsets == null) {
            WindowInsets = new WindowInsets();
        }
        return WindowInsets;
    }

    private HashMap<View, ArrayList<OnApplyWindowInsetsListener>> tagMap = new HashMap<>();

    //添加监听
    public void setListenerAdd(@NonNull View view, @NonNull OnApplyWindowInsetsListener listener) {
        ArrayList<OnApplyWindowInsetsListener> listeners = tagMap.get(view);
        boolean isAdd = false;
        if (listeners == null) {
            isAdd = true;
            listeners = new ArrayList<>();
        }
        if (listeners.contains(listener)) {
            WindowInsetsCompat wic1 = getRootWindowInsets(view);
            if (wic1 != null) {
                listener.onApplyWindowInsets(view, wic1);
            }
            return;
        }
        listeners.add(listener);
        tagMap.put(view, listeners);
        if (isAdd) {
            //监听窗口信息
            //状态栏显隐：隐藏、显示、沉浸式下通过手势临时呼出。(包括沉浸式)
            //导航栏显隐：隐藏、显示、沉浸式下通过手势临时呼出。
            //软键盘显隐：键盘弹出或收起。
            //键盘高度变化：切换输入法、展开候选栏或表情面板。
            //横竖屏切换：导航栏可能从底部移到侧边，刘海避让区域也会改变。
            //导航方式切换：手势导航与三键导航的占用区域不同。
            //窗口变化：进入分屏、调整自由窗口大小，可能改变 Insets。
            //窗口标题栏变化：例如桌面窗口模式下的标题栏显示或隐藏。
            //首次布局或重新附着窗口：可能分发当前的 Insets。
            //主动请求重新分发：调用 ViewCompat.requestApplyInsets(view)。
            ViewCompat.setOnApplyWindowInsetsListener(view, new OnWindowListener());
        }
        WindowInsetsCompat wic2 = getRootWindowInsets(view);
        if (wic2 != null) {
            listener.onApplyWindowInsets(view, wic2);
        }
    }

    //删除监听
    public void setListenerDelete(@NonNull View view, @NonNull OnApplyWindowInsetsListener listener) {
        ArrayList<OnApplyWindowInsetsListener> listeners = tagMap.get(view);
        if (listeners == null) {
            listeners = new ArrayList<>();
        }
        listeners.remove(listener);
        boolean isDle = false;
        if (listeners.size() == 0) {
            tagMap.remove(view);
            isDle = true;
        }
        if (isDle) {
            ViewCompat.setOnApplyWindowInsetsListener(view, null);
        }
    }

    /**
     * 请求系统向指定视图重新分发当前 Insets，不代表占用发生变化，也不保证同步回调。
     *
     * @param view 非 null 的接收视图；应已附着到窗口，尚未附着时可按头部示例 post 后调用
     */
    public void requestApplyInsets(@NonNull View view) {
        ViewCompat.requestApplyInsets(view);
    }

    /**
     * 读取指定视图所属窗口最近一次可用的 Insets，不会注册监听或主动触发回调。
     *
     * @param view 非 null、属于目标窗口的视图
     * @return 窗口最近一次可用的信息；视图未附着或信息尚未就绪时可能返回 null
     */
    @Nullable
    public WindowInsetsCompat getRootWindowInsets(@NonNull View view) {
        return ViewCompat.getRootWindowInsets(view);
    }


    class OnWindowListener implements OnApplyWindowInsetsListener {

        //WindowInsetsCompat:记录系统界面占用窗口边缘多少空间的对象。例如状态栏、导航栏、键盘各占了多少。
        //键盘在底部占用的高度，单位 px。
        //int height = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        //键盘是否显示。
        //boolean visible = insets.isVisible(WindowInsetsCompat.Type.ime());
        //状态栏在顶部占用的高度。
        //int top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
        //底部导航条
        //int bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
        @NonNull
        @Override
        public WindowInsetsCompat onApplyWindowInsets(@NonNull View view, @NonNull WindowInsetsCompat insets) {
            ArrayList<OnApplyWindowInsetsListener> listeners = tagMap.get(view);
            if (listeners != null) {
                // 遍历分发开始时的副本，避免回调中增删原集合导致漏通知。
                // 本次按副本通知，即使回调中删除副本里的其他监听，它仍会收到本次通知。
                for (OnApplyWindowInsetsListener listener : new ArrayList<>(listeners)) {
                    listener.onApplyWindowInsets(view, insets);
                }
            }
            return insets;
        }
    }
}
