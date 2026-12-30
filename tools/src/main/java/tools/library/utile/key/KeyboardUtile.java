package tools.library.utile.key;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.PopupWindow;

import com.lib.tools.R;

/**
 * 请求显示或隐藏 Activity、Dialog、PopupWindow 中的软键盘，所有方法在主线程调用。
 * 显示时让指定 EditText 获取焦点，等待视图附着及窗口获得焦点后请求输入法；不使用强制显示或固定延迟重试。
 * 隐藏时使用所属窗口的 token，不依赖当前是否还有输入框持有焦点，也不清除输入框焦点。
 * <p>输入框须启用、可见、可获取焦点，且属于指定窗口；窗口须可获得焦点且允许输入法交互。
 * Activity 在 setContentView 后调用；Dialog、PopupWindow 须先显示再调用。
 * 窗口关闭、输入框不可见或焦点已转移时，尚未执行的显示请求会放弃。
 * 同一窗口重复请求显示会替换前一次等待；请求隐藏会先取消尚未执行的显示请求，避免稍后再次弹出。
 * 无效对象或不满足上述条件时不执行；显隐请求由系统决定是否接受，不保证立即弹出或收起。
 * 可用 KeyboardManager3 监听实际显隐状态；连接实体键盘时，系统也可能不显示软键盘。</p>
 */
public class KeyboardUtile {

    /**
     * 请求显示 Activity 中指定输入框的软键盘。
     * 用法：KeyboardUtile.showInActivity(this, editText);
     * 在 setContentView 后或按钮点击时调用；首次进入时内部等待窗口获得焦点再发出请求。
     *
     * @param activity 所属 Activity；null、正在退出或已销毁时不执行
     * @param editText 该 Activity 窗口中的有效输入框；不能传属于 Dialog 或 PopupWindow 的输入框
     */
    public static void showInActivity(Activity activity, EditText editText) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || activity.getWindow() == null) {
            return;
        }
        showKeyboard(activity.getWindow().getDecorView(), editText);
    }

    /**
     * 请求隐藏 Activity 窗口的软键盘，不清除输入框焦点。
     * 用法：KeyboardUtile.hideInActivity(this);
     * 若键盘属于当前打开的 Dialog 或 PopupWindow，应使用对应窗口的隐藏方法。
     *
     * @param activity 所属 Activity；null、已销毁或窗口未附着时不执行；建议在窗口关闭前调用
     */
    public static void hideInActivity(Activity activity) {
        if (activity == null || activity.isDestroyed() || activity.getWindow() == null) {
            return;
        }
        hideKeyboard(activity.getWindow().getDecorView());
    }

    /**
     * 请求显示 Dialog 中指定输入框的软键盘，应在 dialog.show() 之后调用。
     * <pre>{@code
     * dialog.show();
     * KeyboardUtile.showInDialog(dialog, dialog.findViewById(R.id.edit_text));
     * }</pre>
     * Dialog 窗口不能设置阻止获取焦点或阻止输入法交互的标志。
     * DialogFragment 应在 onStart 中获取实际 Dialog 后调用。
     *
     * @param dialog 已显示的 Dialog；null、尚未显示或 Window 为 null 时不执行
     * @param editText 属于这个 Dialog 窗口的有效输入框，不能传 Activity 中的输入框
     */
    public static void showInDialog(Dialog dialog, EditText editText) {
        if (dialog == null || !dialog.isShowing()) {
            return;
        }
        Window window = dialog.getWindow();
        if (window != null) {
            showKeyboard(window.getDecorView(), editText);
        }
    }

    /**
     * 请求隐藏 Dialog 窗口的软键盘，应在 dismiss 之前调用，不会关闭 Dialog 或清除输入焦点。
     * 用法：KeyboardUtile.hideInDialog(dialog); dialog.dismiss();
     *
     * @param dialog 所属 Dialog；null、Window 为 null 或窗口已分离时不执行
     */
    public static void hideInDialog(Dialog dialog) {
        if (dialog == null) {
            return;
        }
        Window window = dialog.getWindow();
        if (window != null) {
            hideKeyboard(window.getDecorView());
        }
    }

    /**
     * 请求显示 PopupWindow 中指定输入框的软键盘；须先配置、显示窗口，再调用本方法。
     * <pre>{@code
     * popupWindow.setFocusable(true);
     * popupWindow.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
     * popupWindow.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
     * popupWindow.showAtLocation(anchor, android.view.Gravity.BOTTOM, 0, 0);
     * KeyboardUtile.showInPopupWindow(popupWindow, editText);
     * }</pre>
     * INPUT_METHOD_NEEDED 表示窗口需要与输入法交互，adjustResize 控制避让方式；这两个设置本身不会弹出键盘。
     * 本方法不修改窗口配置；PopupWindow 的显隐和布局适配仍须在目标设备上验证。
     *
     * @param popupWindow 已显示且可获取焦点的 PopupWindow；null、内容为空或显式设置 INPUT_METHOD_NOT_NEEDED 时不执行
     * @param editText 属于该 PopupWindow 的有效输入框，须在其 ContentView 内，不能传 Activity 中的输入框
     */
    public static void showInPopupWindow(PopupWindow popupWindow, EditText editText) {
        if (popupWindow == null || !popupWindow.isShowing() || !popupWindow.isFocusable()
                || popupWindow.getInputMethodMode() == PopupWindow.INPUT_METHOD_NOT_NEEDED) {
            return;
        }
        showKeyboard(popupWindow.getContentView(), editText);
    }

    /**
     * 请求隐藏 PopupWindow 窗口的软键盘，应在 dismiss 之前调用，不关闭弹窗、不清除输入焦点。
     * 用法：KeyboardUtile.hideInPopupWindow(popupWindow); popupWindow.dismiss();
     *
     * @param popupWindow 所属 PopupWindow；null、ContentView 为空或窗口已分离时不执行
     */
    public static void hideInPopupWindow(PopupWindow popupWindow) {
        if (popupWindow == null) {
            return;
        }
        hideKeyboard(popupWindow.getContentView());
    }

    /** 共用显示流程：获取焦点 → 等待视图附着和窗口焦点 → 请求显示；不切换到其他输入框。 */
    private static void showKeyboard(View rootView, EditText editText) {
        if (rootView == null || editText == null || rootView.getRootView() != editText.getRootView()
                || !editText.isEnabled() || !editText.isFocusable()
                || !editText.getShowSoftInputOnFocus() || !editText.requestFocus()) {
            return;
        }
        new ShowKeyboardRequest(rootView, editText).start();
    }

    /**
     * 一次性的键盘显示请求，负责等待视图附着和窗口焦点；全部在主线程通过消息或事件执行，不阻塞线程。
     * <p>流程：start 排队 → run 检查条件 → 无窗口焦点时注册监听并返回 →
     * onWindowFocusChanged 收到焦点后重新排队 → run 清理等待记录并请求显示键盘。</p>
     * <p>Runnable：让本对象的 run 可以被 post 排队执行；
     * OnWindowFocusChangeListener：监听所属窗口是否获得焦点；
     * OnAttachStateChangeListener：监听视图离开窗口，及时取消失效的等待。</p>
     * <p>一个窗口的根视图只保存一个待处理请求，新请求会取消旧请求；隐藏键盘也会取消该等待。
     * 无静态窗口引用，但等待期间会通过视图 tag、监听和消息队列持有本对象。
     * cancel 会解除这些关系；它仅清理显示请求，不负责隐藏已经显示的键盘。</p>
     */
    private static class ShowKeyboardRequest implements Runnable,
            ViewTreeObserver.OnWindowFocusChangeListener, View.OnAttachStateChangeListener {
        // 所属窗口的根部视图，用于排队、监听窗口状态，以及通过独立的 tag key 保存当前请求。
        private final View rootView;
        // 本次要弹出键盘的输入框；由外层先 requestFocus，等待期间不替换输入框、不再次抢夺焦点。
        private final EditText editText;
        // 已注册窗口焦点监听的观察器；null 表示尚未注册或已经取消，用它移除原来的监听。
        private ViewTreeObserver observer;

        /**
         * 保存本次请求的窗口视图和输入框，构造时不注册监听、不显示键盘。
         *
         * @param rootView 非 null 的所属窗口视图，由外层完成基础校验
         * @param editText 非 null 且已请求输入焦点的输入框，实际执行时再次核对所属窗口和状态
         */
        private ShowKeyboardRequest(View rootView, EditText editText) {
            this.rootView = rootView;
            this.editText = editText;
        }

        /**
         * 启动一次请求：取消同一窗口的旧请求，保存本对象，监听视图分离，然后将 run 排队。
         * post 不阻塞，也不保证执行时已有窗口焦点；尚未附着时任务通常在视图附着后才提交执行。
         */
        private void start() {
            // 使用带资源 ID 的 tag，不占用业务可能正在使用的普通 setTag(Object)。
            Object previous = rootView.getTag(R.id.keyboard_pending_show_request);
            if (previous instanceof ShowKeyboardRequest) {
                // 避免连续点击或换输入框时，旧请求稍后又弹出键盘。
                ((ShowKeyboardRequest) previous).cancel();
            }
            rootView.setTag(R.id.keyboard_pending_show_request, this);
            // 窗口关闭导致视图分离时，onViewDetachedFromWindow 会取消本请求。
            rootView.addOnAttachStateChangeListener(this);
            // 未附着时 post 会随视图附着后执行，避免 Dialog.show 后立即调用时 token 尚未就绪。
            rootView.post(this);
        }

        /**
         * 执行排队后的条件检查，只有窗口和输入框仍有效且获得窗口焦点时才请求显示键盘。
         * 输入框自身有焦点不代表窗口有焦点，例如 Dialog 刚 show 时可能仍在等待窗口切换。
         * 条件失效则取消；仅缺少窗口焦点时等待事件，不循环、不使用固定时间重试。
         */
        @Override
        public void run() {
            // windowToken 标识所属窗口；必须属于同一有效窗口，且输入框未禁用、隐藏或丢失输入焦点。
            if (rootView.getWindowToken() == null
                    || !rootView.getWindowToken().equals(editText.getWindowToken())
                    || !editText.isEnabled() || !editText.isShown() || !editText.isFocused()
                    || !editText.getShowSoftInputOnFocus()) {
                cancel();
                return;
            }
            if (!editText.hasWindowFocus()) {
                if (observer == null) {
                    // 同一请求只注册一次焦点监听，等待时直接返回，不占用主线程。
                    observer = rootView.getViewTreeObserver();
                    observer.addOnWindowFocusChangeListener(this);
                }
                return;
            }
            // 条件已满足，先移除任务、监听和 tag；随后发出一次显示请求，避免焦点变化时重复执行。
            cancel();
            InputMethodManager manager = editText.getContext().getSystemService(InputMethodManager.class);
            if (manager != null) {
                // SHOW_IMPLICIT 是普通显示请求，最终是否显示由系统决定，真实状态由 KeyboardManager3 监听。
                manager.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT);
            }
        }

        /**
         * 窗口焦点变化回调；获得焦点后重新排队 run，失去焦点时继续等待。
         *
         * @param hasFocus true 表示窗口获得焦点；false 表示窗口失去焦点，不等同于输入框焦点
         */
        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            if (hasFocus) {
                // 让系统先完成窗口焦点处理，再请求输入法。
                rootView.removeCallbacks(this);
                rootView.post(this);
            }
        }

        /**
         * 视图附着窗口时回调；start 已安排 post，故此处不重复安排显示请求。
         *
         * @param view 本请求监听的 rootView
         */
        @Override
        public void onViewAttachedToWindow(View view) {
            // start 中的 post 在附着后执行，不重复请求。
        }

        /**
         * 视图从窗口分离时取消请求，避免窗口关闭后仍保留焦点监听或继续请求显示。
         *
         * @param view 本请求监听的 rootView
         */
        @Override
        public void onViewDetachedFromWindow(View view) {
            cancel();
        }

        /**
         * 取消尚未执行的任务并解除所有等待监听，可重复调用；不清除输入焦点、不隐藏现有键盘。
         * 仅在窗口 tag 仍指向本对象时清除它，避免误清除已被新请求替换的记录。
         */
        private void cancel() {
            // 从消息队列或视图尚未附着时的待执行队列中移除本次 run。
            rootView.removeCallbacks(this);
            rootView.removeOnAttachStateChangeListener(this);
            // 观察器可能随窗口分离而失效，只有仍有效时才能移除焦点监听。
            if (observer != null && observer.isAlive()) {
                observer.removeOnWindowFocusChangeListener(this);
            }
            observer = null;
            if (rootView.getTag(R.id.keyboard_pending_show_request) == this) {
                rootView.setTag(R.id.keyboard_pending_show_request, null);
            }
        }
    }

    /** 按当前视图的窗口 token 请求隐藏；使用 windowToken，确保 Dialog/PopupWindow 不误用宿主窗口。 */
    private static void hideKeyboard(View rootView) {
        if (rootView == null) {
            return;
        }
        Object pending = rootView.getTag(R.id.keyboard_pending_show_request);
        if (pending instanceof ShowKeyboardRequest) {
            ((ShowKeyboardRequest) pending).cancel();
        }
        if (rootView.getWindowToken() == null) {
            return;
        }
        InputMethodManager manager = rootView.getContext().getSystemService(InputMethodManager.class);
        if (manager != null) {
            manager.hideSoftInputFromWindow(rootView.getWindowToken(), 0);
        }
    }
}
