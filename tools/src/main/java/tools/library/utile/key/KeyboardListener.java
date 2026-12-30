package tools.library.utile.key;

/**
 * 键盘状态回调，由具体管理器决定支持哪些事件。
 */
public interface KeyboardListener {
    /**
     * @param isOpen 键盘是否显示；浮动键盘显示时占位高度仍可能为0，不应仅靠高度判断显隐
     * @param keyboardHeight 底部占位高度，单位 px；KeyboardManager3 返回扣除可见导航栏后的高度
     * @param status 0：关闭，1：开启，2：已开启状态下更新（KeyboardManager3 中表示占位高度改变）；
     *               KeyboardManager3 首次始终通知，后续过滤显隐及高度均未改变的重复状态；
     *
     */
    void onVisibilityChanged(boolean isOpen, int keyboardHeight, int status);
}
