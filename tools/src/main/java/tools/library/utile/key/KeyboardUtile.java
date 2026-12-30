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
 * 呼出软键盘和关闭软键盘。
 */
public class KeyboardUtile {

    /**
     * 在 Activity 中呼出软键盘，主线程、setContentView 后调用。
     * 调用：KeyboardUtile.showInActivity(this, editText);
     *
     * @param activity 所属 Activity
     * @param editText 该 Activity 窗口中的输入框
     */
    public static void showInActivity(Activity activity, EditText editText) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || activity.getWindow() == null) {
            return;
        }
        showKeyboard(activity.getWindow().getDecorView(), editText);
    }

    /**
     * 关闭 Activity 窗口的软键盘，主线程、窗口关闭前调用。
     * 调用：KeyboardUtile.hideInActivity(this);
     *
     * @param activity 所属 Activity
     */
    public static void hideInActivity(Activity activity) {
        if (activity == null || activity.isDestroyed() || activity.getWindow() == null) {
            return;
        }
        hideKeyboard(activity.getWindow().getDecorView());
    }

    /**
     * 在 Dialog 中呼出软键盘，主线程、dialog.show() 后调用。
     * <pre>{@code
     * dialog.show();
     * KeyboardUtile.showInDialog(dialog, dialog.findViewById(R.id.edit_text));
     * }</pre>
     * @param dialog 已显示且允许获取焦点和输入法交互的 Dialog
     * @param editText 该 Dialog 中的输入框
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
     * 关闭 Dialog 窗口的软键盘，主线程、dialog.dismiss() 前调用。
     * 调用：KeyboardUtile.hideInDialog(dialog);
     *
     * @param dialog 所属 Dialog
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
     * 在 PopupWindow 中呼出软键盘，主线程、弹窗显示后调用。
     * <pre>{@code
     * popupWindow.setFocusable(true);
     * popupWindow.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
     * popupWindow.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
     * popupWindow.showAtLocation(anchor, android.view.Gravity.BOTTOM, 0, 0);
     * KeyboardUtile.showInPopupWindow(popupWindow, editText);
     * }</pre>
     * @param popupWindow 已显示、可获取焦点且允许输入法交互的 PopupWindow
     * @param editText 该 PopupWindow 内容视图中的输入框
     */
    public static void showInPopupWindow(PopupWindow popupWindow, EditText editText) {
        if (popupWindow == null || !popupWindow.isShowing() || !popupWindow.isFocusable()
                || popupWindow.getInputMethodMode() == PopupWindow.INPUT_METHOD_NOT_NEEDED) {
            return;
        }
        showKeyboard(popupWindow.getContentView(), editText);
    }

    /**
     * 关闭 PopupWindow 窗口的软键盘，主线程、popupWindow.dismiss() 前调用。
     * 调用：KeyboardUtile.hideInPopupWindow(popupWindow);
     *
     * @param popupWindow 所属 PopupWindow
     */
    public static void hideInPopupWindow(PopupWindow popupWindow) {
        if (popupWindow == null) {
            return;
        }
        hideKeyboard(popupWindow.getContentView());
    }

    /**
     * 获取输入框焦点并发起键盘显示请求，由三个 showIn 方法调用。
     * 内部调用：showKeyboard(rootView, editText);
     *
     * @param rootView 所属窗口视图
     * @param editText 同一窗口中要输入的输入框
     */
    private static void showKeyboard(View rootView, EditText editText) {
        if (rootView == null || editText == null || rootView.getRootView() != editText.getRootView()
                || !editText.isEnabled() || !editText.isFocusable()
                || !editText.getShowSoftInputOnFocus() || !editText.requestFocus()) {
            return;
        }
        new ShowKeyboardRequest(rootView, editText).start();
    }

    /**
     * 等待视图附着和窗口焦点后呼出软键盘。
     * 内部调用：new ShowKeyboardRequest(rootView, editText).start();
     */
    private static class ShowKeyboardRequest implements Runnable,
            ViewTreeObserver.OnWindowFocusChangeListener, View.OnAttachStateChangeListener {
        // 所属窗口视图，用于排队和保存当前请求。
        private final View rootView;
        // 本次要输入的输入框，外层已请求输入焦点。
        private final EditText editText;
        // 窗口焦点观察器，取消时用它移除监听。
        private ViewTreeObserver observer;

        /**
         * 保存窗口视图和输入框，由 showKeyboard 调用。
         *
         * @param rootView 所属窗口视图
         * @param editText 已请求输入焦点的输入框
         */
        private ShowKeyboardRequest(View rootView, EditText editText) {
            this.rootView = rootView;
            this.editText = editText;
        }

        /**
         * 替换旧请求并排队执行 run，post 不阻塞线程。
         * 内部调用：new ShowKeyboardRequest(rootView, editText).start();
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
         * 检查条件并请求显示键盘；窗口尚未获得焦点时注册监听等待。
         * 由 rootView.post(this) 排队调用。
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
         * 系统窗口焦点回调，获得焦点后通过 post 重新排队执行 run。
         *
         * @param hasFocus true 窗口获得焦点；false 窗口失去焦点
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
         * 系统视图附着回调，start 已安排任务，此处无需重复处理。
         *
         * @param view 本请求监听的 rootView
         */
        @Override
        public void onViewAttachedToWindow(View view) {
            // start 中的 post 在附着后执行，不重复请求。
        }

        /**
         * 系统视图分离回调，调用 cancel 取消等待显示的请求。
         *
         * @param view 本请求监听的 rootView
         */
        @Override
        public void onViewDetachedFromWindow(View view) {
            cancel();
        }

        /**
         * 清理排队任务、监听和请求记录，不隐藏已经显示的键盘。
         * 内部调用：cancel(); 或 previousRequest.cancel();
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

    /**
     * 取消等待显示的请求，并关闭该窗口的软键盘，由三个 hideIn 方法调用。
     * 内部调用：hideKeyboard(rootView);
     *
     * @param rootView 所属窗口视图
     */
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
