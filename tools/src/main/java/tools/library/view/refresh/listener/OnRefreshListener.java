package tools.library.view.refresh.listener;

/** 各刷新容器共用的刷新回调，由页面在回调中请求数据。 */
@FunctionalInterface
public interface OnRefreshListener {
    void onRefresh();
}
