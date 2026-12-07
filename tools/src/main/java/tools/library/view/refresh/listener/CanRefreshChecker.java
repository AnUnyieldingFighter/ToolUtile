package tools.library.view.refresh.listener;

/** 判断页面当前是否允许下拉刷新，例如 AppBar 已展开且列表已到顶部。 */
@FunctionalInterface
public interface CanRefreshChecker {
    boolean canRefresh();
}
