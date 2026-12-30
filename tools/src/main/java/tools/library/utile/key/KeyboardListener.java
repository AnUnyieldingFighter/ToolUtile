package tools.library.utile.key;

/**
 * 键盘状态回调，由具体管理器决定支持哪些事件。
 */
public interface KeyboardListener {
    /**
     * @param isOpen 键盘是否显示；浮动键盘显示时占位高度仍可能为0，不应仅靠高度判断显隐
     * @param keyboardHeight 底部占位高度，单位 px；KeyboardManager3 返回扣除可见导航栏后的高度
     * @param status 0：关闭，1：开启，2：已开启状态下更新；3 为旧版管理器的分屏标记，KeyboardManager3 不产生
     */
    void onVisibilityChanged(boolean isOpen, int keyboardHeight, int status);

    /**
     * 高度动画回调，KeyboardManager3 不触发；需要跟随系统键盘动画时另用 WindowInsetsAnimationCompat。
     *
     * @param move 动画当前高度，单位 px
     * @param moveLength 动画目标高度，单位 px
     */
    void onMove(float move, int moveLength);
}
