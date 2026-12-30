package tools.library.utile.key;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.widget.PopupWindow;

import androidx.annotation.NonNull;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * 通过 WindowInsetsCompat 监听软键盘显示状态及底部占位高度，所有方法在主线程调用。
 * 本类只报告状态，不负责打开/关闭键盘，不自动移动布局，也不提供键盘动画回调。
 * <p>使用约定：一个窗口只能使用一个 KeyboardManager3 实例，一个实例只监听一个窗口。
 * Activity、Dialog、PopupWindow 分别属于不同窗口，应各自持有独立实例，不能共用。
 * 不要对同一窗口创建多个实例注册，否则后注册的监听会覆盖先注册的监听，取消时也可能互相影响。
 * 此约定由调用方遵守，代码不自动检查。先设置回调，再注册监听：
 * Activity 在 setContentView 之后调用 setAct，退出时调用 setCancelAct；
 * Dialog 在 show 之后调用 setDialog，关闭时调用 setCancelDialog；
 * PopupWindow 在 showAtLocation/showAsDropDown 之后调用 setPopupWindow，关闭时调用 setCancelPopupWindow。
 * 分别注册到 Activity 的 android.R.id.content、Dialog 的 DecorView、PopupWindow 的 ContentView。
 * 同一视图只能有一个 Insets 监听，注册会替换已有监听，取消也会清除该位置当前的监听。
 * 当前 onApplyWindowInsets 是私有方法，不能从外部已有监听中转调，接入前应协调好监听归属。</p>
 * <p>当前方法不检查空对象：Dialog 及其 Window、PopupWindow 及其 ContentView 须有效。
 * Dialog/PopupWindow 的 View 应在窗口显示并附着后再请求 Insets。
 * 同一实例不要同时监听多个窗口，否则 keyboardVisible 会在窗口间相互影响。
 * 取消监听会将 keyboardVisible 重置为 false，但不会清空回调或清零页面占位；占位由调用方清理。
 * 同一窗口取消后可重新注册，首次收到显示状态时按开启回报；若已清空回调，须先重新设置回调。</p>
 * <p>回调高度单位为 px，计算方式是 max(0, IME底部高度 - 可见导航栏底部高度)。
 * 适用于页面已经单独避让导航栏的情况；它不是所有键盘（例如浮动键盘）的实际面板高度。
 * 浮动键盘可能显示但底部占位为0，显示状态应以 isOpen 为准。
 * Android 11 及以上通常更可靠；较旧系统依赖兼容推算，建议使用 adjustResize，并验证窗口配置。
 * PopupWindow 能否收到可靠的 IME Insets 还受焦点、输入法模式及系统版本影响，须在目标设备验证。
 * 布局自行处理键盘避让时不要把系统自动缩小的区域再重复扣除。</p>
 * <pre>{@code
 * // Activity 成员变量，供 onDestroy 取消监听。
 * private final KeyboardManager3 keyboardManager = new KeyboardManager3();
 *
 * // 在 onCreate 中、setContentView 之后调用；回调先于注册设置，以接收首次状态。
 * KeyboardListener listener = new KeyboardListener() {
 *     @Override
 *     public void onVisibilityChanged(boolean isOpen, int keyboardHeight, int status) {
 *         // isOpen：是否显示；keyboardHeight：扣除导航栏后的底部占位，单位 px。
 *         // status：0关闭、1首次开启、2已开启时再次收到 Insets。
 *         // 在这里更新页面状态；占位布局应根据自己的窗口避让方式选择是否调整。
 *     }
 *     @Override
 *     public void onMove(float move, int moveLength) {
 *         // KeyboardManager3 不触发此回调，无需处理。
 *     }
 * };
 * keyboardManager.setKeyboardListener(listener);
 * keyboardManager.setAct(this);
 *
 * // 在同一个 Activity 的 onDestroy 中、super.onDestroy() 之前调用。
 * keyboardManager.setCancelAct(this);
 * keyboardManager.setKeyboardListener(null);
 *
 * // Dialog 用法：dialog 已创建，listener 是上面同类形式的回调；每个窗口单独创建管理器。
 * KeyboardManager3 dialogManager = new KeyboardManager3();
 * dialogManager.setKeyboardListener(listener);
 * dialog.setOnDismissListener(ignored -> {
 *     dialogManager.setCancelDialog(dialog);
 *     dialogManager.setKeyboardListener(null);
 * });
 * dialog.show();
 * dialogManager.setDialog(dialog);
 *
 * // PopupWindow 用法：已设置 ContentView，并配置好所需的焦点和输入法模式。
 * KeyboardManager3 popupManager = new KeyboardManager3();
 * popupManager.setKeyboardListener(listener);
 * popupWindow.setOnDismissListener(() -> {
 *     popupManager.setCancelPopupWindow(popupWindow);
 *     popupManager.setKeyboardListener(null);
 * });
 * popupWindow.showAtLocation(anchor, android.view.Gravity.BOTTOM, 0, 0);
 * popupManager.setPopupWindow(popupWindow);
 * // 若已有 dismiss 监听，请把清理代码合并进去，避免重新设置覆盖原来的业务逻辑。
 * }</pre>
 *
 * ViewCompat.requestApplyInsets() //请求系统重新向这个 View 分发当前的窗口边距信息
 */
public class KeyboardManager3 {

    // 当前实例上次收到的键盘显隐状态，用于区分开启/更新；取消时重置为 false，不应在多个窗口间共用。
    private boolean keyboardVisible;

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
        ViewCompat.setOnApplyWindowInsetsListener(rootView, new OnChangeListener());
        //请求系统给 rootView 重新分发一次当前的 Insets 信息
        ViewCompat.requestApplyInsets(rootView);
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
        ViewCompat.setOnApplyWindowInsetsListener(rootView, new OnChangeListener());
        //请求系统给 rootView 重新分发一次当前的 Insets 信息
        ViewCompat.requestApplyInsets(rootView);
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
        ViewCompat.setOnApplyWindowInsetsListener(rootView, new OnChangeListener());
        //请求系统给 rootView 重新分发一次当前的 Insets 信息
        ViewCompat.requestApplyInsets(rootView);
    }


    /**
     * 移除指定 Activity 内容容器上的 Insets 监听；不会触发关闭回调，也不会清空外部回调或页面占位。
     * 如有占位需由页面自行清零；本方法会移除该位置当前的监听，不能用来清理别人的注册。
     * 取消时重置 keyboardVisible，再次注册后首次收到显示状态时按开启回报。
     *
     * @param act 非 null，须与 setAct 时传入的 Activity 一致，内容容器应仍是注册时的视图
     */
    public void setCancelAct(Activity act) {
        View rootView = act.findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(rootView, null);
        keyboardVisible = false;
    }

    /**
     * 移除 Dialog 的 DecorView 上的 Insets 监听，通常在 onDismiss 中调用。
     * 重置 keyboardVisible，不会触发关闭回调，不清空外部回调，也不修改页面布局。
     * 建议随后调用 setKeyboardListener(null)；不能用来移除其他代码注册的监听。
     *
     * @param dialog 非 null，须与 setDialog 时相同，Window 和 DecorView 必须仍然有效且未被更换
     */
    public void setCancelDialog(Dialog dialog) {
        View rootView = dialog.getWindow().getDecorView();
        ViewCompat.setOnApplyWindowInsetsListener(rootView, null);
        keyboardVisible = false;
    }

    /**
     * 移除 PopupWindow 内容 View 上的 Insets 监听，通常在 OnDismissListener 中调用。
     * 重置 keyboardVisible，不会触发关闭回调，不清空外部回调，也不修改页面布局。
     * 必须在替换或清空 ContentView 之前取消，否则会操作到新的 View，旧 View 上的监听仍然保留。
     * 建议随后调用 setKeyboardListener(null)，已有关闭监听时将清理代码合并到原监听中。
     *
     * @param popupWindow 非 null，须与 setPopupWindow 时相同，ContentView 必须仍是原注册视图且非 null
     */
    public void setCancelPopupWindow(PopupWindow popupWindow) {
        View rootView = popupWindow.getContentView();
        ViewCompat.setOnApplyWindowInsetsListener(rootView, null);
        keyboardVisible = false;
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

    /**
     * 内部读取并回报键盘信息，由 OnChangeListener 调用，不对外提供转调入口。
     * status=2 只表示此前已打开，本次又收到 Insets，不保证高度发生了变化；也可能重复回报关闭状态。
     * 本类不产生 status=3（旧版监听的分屏状态），也不会调用 onMove。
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
        //0：关闭，1：开启，2：更新。
        int status = 0;
        if (visible) {
            status = keyboardVisible ? 2 : 1;
        }
        keyboardVisible = visible;
        if (keyboardListener != null) {
            keyboardListener.onVisibilityChanged(visible, height, status);
        }
    }

    //监听对象
    class OnChangeListener implements OnApplyWindowInsetsListener {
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
        public WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
            KeyboardManager3.this.onApplyWindowInsets(insets);
            //继续传给子布局，保留原来的导航栏处理。
            return insets;
        }
    }

}
