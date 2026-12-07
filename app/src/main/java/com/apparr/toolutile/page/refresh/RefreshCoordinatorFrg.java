package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.apparr.toolutile.R;
import com.google.android.material.appbar.AppBarLayout;

import tools.library.view.refresh.tab.RefreshLayoutCoordinator;

/**
 * 线性刷新
 * Tab：折叠头部。
 * RefreshLayoutTab + CoordinatorLayout（AppBarLayout + RecyclerView）折叠头部刷新用例。
 * 折叠头部完全展开且列表到顶时，才允许下拉刷新。
 */
public class RefreshCoordinatorFrg extends BaseRefreshFrg {
    private RefreshLayoutCoordinator refresh;
    private AppBarLayout appBar;
    private int appBarOffset;
    private final AppBarLayout.OnOffsetChangedListener offsetListener =
            (bar, offset) -> appBarOffset = offset;

    public RefreshCoordinatorFrg() {
        super(R.layout.demo_refresh_coordinator);
    }

    @Override
    protected void bindPage(@NonNull View view) {
        refresh = view.findViewById(R.id.refresh_demo_layout);
        RecyclerView list = view.findViewById(R.id.refresh_demo_list);
        bindList(list);
        refresh.setCoordinatorLayoutTag(view.findViewById(R.id.refresh_demo_coordinator));
        appBarOffset = 0;
        appBar = view.findViewById(com.lib.tools.R.id.tools_refresh_app_bar);
        appBar.addOnOffsetChangedListener(offsetListener);
        refresh.setCanRefreshChecker(() -> appBarOffset == 0 && !list.canScrollVertically(-1));
        refresh.setOnRefreshListener(this::requestData);
    }

    @Override
    protected void setPullEnabled(boolean enabled) {
        refresh.setRefreshOpen(enabled);
    }

    @Override
    protected void startRefreshing() {
        refresh.setRefreshing();
    }

    @Override
    protected void finishRefreshing() {
        refresh.setRefreshingEnd();
    }

    @Override
    protected void clearPage() {
        appBar.removeOnOffsetChangedListener(offsetListener);
        refresh.setCanRefreshChecker(null);
        refresh.setOnRefreshListener(null);
        finishRefreshing();
        appBar = null;
        refresh = null;
    }
}
