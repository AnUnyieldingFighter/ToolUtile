package tools.library.utile.key;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.widget.PopupWindow;

import androidx.annotation.NonNull;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import tools.library.utile.window.WindowInsets;

/**
 * 监听 Activity、Dialog、PopupWindow 中软键盘的显隐状态和扣除导航栏后的底部占位高度。
 */
public class KeyboardManager3 {


    /**
     * 在 Activity 内容容器注册监听，并请求分发当前 Insets；应在 setContentView 之后调用一次。
     * 不要与同一容器上的其他 Insets 监听同时使用，本操作会替换已有监听。
     * 此 Activity 窗口只能使用一个管理器实例，该实例不能同时注册其他窗口。
     *
     * @param act 非 null 的所属 Activity，须已设置内容视图，退出时用同一个 Activity 调用 setCancelAct
     */
    public void setAct(Activity act) {
        View rootView = act.findViewById(android.R.id.content);
        // 注册系统窗口边距变化监听，rootView 接收 Insets 后继续向子布局分发。
        WindowInsets.getInstance().setListenerAdd(rootView,listener);
    }

    /**
     * 在 Dialog 的 DecorView 注册输入法监听，并请求分发当前 Insets。
     * 应在 dialog.show() 之后调用；必须先设置回调，且该 View 不能已有需要保留的其他 Insets 监听。
     * 使用独立的管理器实例，关闭时调用 setCancelDialog；若重新显示，可在设置回调后再次注册。
     * 此 Dialog 窗口只能使用一个实例，不能与 Activity 或其他弹窗共用实例。
     *
     * @param dialog 非 null、已显示的 Dialog，getWindow() 须非 null；本方法不进行空值检查
     */
    public void setDialog(Dialog dialog) {
        View rootView = dialog.getWindow().getDecorView();
        // 注册系统窗口边距变化监听，rootView 接收 Insets 后继续向子布局分发。
        WindowInsets.getInstance().setListenerAdd(rootView,listener);
    }

    /**
     * 在 PopupWindow 的内容 View 注册输入法监听，并请求分发当前 Insets。
     * 先设置 ContentView、配置焦点及输入法模式并显示窗口，再调用本方法。
     * 接入成功不等于所有窗口配置都能准确回报键盘状态，尤其是旧系统，需实机验证。
     * 应使用独立的管理器实例，在关闭窗口时调用 setCancelPopupWindow。
     * 此 PopupWindow 只能使用一个实例，不能与 Activity、Dialog 或其他 PopupWindow 共用实例。
     *
     * @param popupWindow 非 null、已显示的 PopupWindow，ContentView 须非 null 且已附着到窗口
     */
    public void setPopupWindow(PopupWindow popupWindow) {
        View rootView = popupWindow.getContentView();
        // 注册系统窗口边距变化监听，rootView 接收 Insets 后继续向子布局分发。
        WindowInsets.getInstance().setListenerAdd(rootView,listener);
    }


    /**
     * 移除指定 Activity 内容容器上的 Insets 监听；不会触发关闭回调，也不会清空外部回调或页面占位。
     * 如有占位需由页面自行清零；本方法会移除该位置当前的监听，不能用来清理别人的注册。
     * 取消时将显隐状态重置为 null、高度清零，再次注册后首次状态仍会通知。
     *
     * @param act 非 null，须与 setAct 时传入的 Activity 一致，内容容器应仍是注册时的视图
     */
    public void setCancelAct(Activity act) {
        View rootView = act.findViewById(android.R.id.content);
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
        WindowInsets.getInstance().setListenerDelete(rootView,listener);
        keyboardVisible = null;
        lastKeyboardHeight = 0;
    }

    /**
     * 移除 Dialog 的 DecorView 上的 Insets 监听，通常在 onDismiss 中调用。
     * 将显隐状态重置为 null、高度清零；不会触发关闭回调，不清空外部回调，也不修改页面布局。
     * 建议随后调用 setKeyboardListener(null)；不能用来移除其他代码注册的监听。
     *
     * @param dialog 非 null，须与 setDialog 时相同，Window 和 DecorView 必须仍然有效且未被更换
     */
    public void setCancelDialog(Dialog dialog) {
        View rootView = dialog.getWindow().getDecorView();
        WindowInsets.getInstance().setListenerDelete(rootView,listener);
        keyboardVisible = null;
        lastKeyboardHeight = 0;

    }

    /**
     * 移除 PopupWindow 内容 View 上的 Insets 监听，通常在 OnDismissListener 中调用。
     * 将显隐状态重置为 null、高度清零；不会触发关闭回调，不清空外部回调，也不修改页面布局。
     * 必须在替换或清空 ContentView 之前取消，否则会操作到新的 View，旧 View 上的监听仍然保留。
     * 建议随后调用 setKeyboardListener(null)，已有关闭监听时将清理代码合并到原监听中。
     *
     * @param popupWindow 非 null，须与 setPopupWindow 时相同，ContentView 必须仍是原注册视图且非 null
     */
    public void setCancelPopupWindow(PopupWindow popupWindow) {
        View rootView = popupWindow.getContentView();
        WindowInsets.getInstance().setListenerDelete(rootView,listener);
        keyboardVisible = null;
        lastKeyboardHeight = 0;

    }

    // 外部状态回调，null 表示暂不向外通知。
    private KeyboardListener keyboardListener;

    /**
     * 设置或替换回调，不会立即触发；应先设置回调，再注册窗口监听。
     *
     * @param keyboardListener 键盘回调，null 表示清除；本类只触发 onVisibilityChanged
     */
    public void setKeyboardListener(KeyboardListener keyboardListener) {
        this.keyboardListener = keyboardListener;
    }

    // 上次收到的软键盘状态：null 表示尚未收到，true 表示显示，false 表示隐藏；取消时重置为 null。
    private Boolean keyboardVisible;
    // 上次收到的占位高度，单位 px；与显隐状态一起用于去重，取消时清零。
    private int lastKeyboardHeight;

    /**
     * 内部读取并回报键盘信息，由 OnChangeListener 调用，不对外提供转调入口。
     * 首次始终通知；后续显隐状态和占位高度都未改变时跳过，status=2 表示已开启时占位高度改变。
     * 只产生状态0、1、2，不提供高度动画回调。
     *
     * @param insets 非 null 的当前窗口 Insets，来自 Activity、Dialog 或 PopupWindow 注册视图的回调
     */
    private void onApplyWindowInsets(WindowInsetsCompat insets) {
        boolean visible = insets.isVisible(WindowInsetsCompat.Type.ime());
        //软件盘 是在导航条之上 ，这里的 bottom 是指 手机屏幕底部(包括导航条) 到 软键盘顶部的距离
        int height = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        //仅仅是导航条高度(底部导航条)
        int navigationHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
        height = Math.max(0, height - navigationHeight);
        //首次状态不能跳过；后续仅在显隐或高度变化时通知，避免重复刷新布局。
        if (keyboardVisible != null && visible == keyboardVisible && height == lastKeyboardHeight) {
            return;
        }
        //0：关闭，1：开启，2：更新。
        int status = 0;
        if (!visible) {
            status = 0;
        } else {
            if (keyboardVisible != null && keyboardVisible) {
                status = 2;
            } else {
                status = 1;
            }
        }
        keyboardVisible = visible;
        lastKeyboardHeight = height;
        if (keyboardListener != null) {
            keyboardListener.onVisibilityChanged(visible, height, status);
        }
    }

    private OnApplyWindowInsetsListener listener = new OnApplyWindowInsetsListener() {
        @NonNull
        @Override
        public WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
            KeyboardManager3.this.onApplyWindowInsets(insets);
            return insets;
        }
    };


}
