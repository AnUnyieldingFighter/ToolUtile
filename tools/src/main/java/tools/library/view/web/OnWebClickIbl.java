package tools.library.view.web;

import java.util.ArrayList;

/**
 * 接收 HTML 页面中的视频、图片、链接点击和全屏切换事件。
 */
public interface OnWebClickIbl {
    //1 播放 2 暂停 3 完成
    default void onVideo(int type, String html) {
    }

    //点击了图片
    default void onImg(ArrayList<String> img, int index) {
    }

    //点击了超链接
    default void onLinkUrl(String url) {
    }

    //全屏/退出全屏 isFull true 全屏
    default void onViewScreen(boolean isFull) {
    }
}
