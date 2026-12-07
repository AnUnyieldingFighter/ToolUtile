package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;

import com.apparr.toolutile.R;

import tools.library.view.refresh.RefreshLayoutLl;

/**
 * Tab：线性刷新。
 * RefreshLayoutLl + RecyclerView 线性刷新用例：刷新头撑开并推动列表。
 */
public class RefreshLinearFrg extends BaseRefreshFrg {
    private RefreshLayoutLl refresh;

    public RefreshLinearFrg() {
        super(R.layout.demo_refresh_linear);
    }

    @Override
    protected void bindPage(@NonNull View view) {
        refresh = view.findViewById(R.id.refresh_demo_layout);
        bindList(view.findViewById(R.id.refresh_demo_list));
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
        refresh.setOnRefreshListener(null);
        finishRefreshing();
        refresh = null;
    }
}
