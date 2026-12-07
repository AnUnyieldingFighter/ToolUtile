package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.widget.NestedScrollView;

import com.apparr.toolutile.R;

import tools.library.view.refresh.line.RefreshLayoutLine;

/**
 * Tab：长页面。
 * RefreshLl + NestedScrollView 长页面刷新用例。
 */
public class RefreshScrollFrg extends BaseRefreshFrg {
    private RefreshLayoutLine refresh;

    public RefreshScrollFrg() {
        super(R.layout.demo_refresh_scroll);
    }

    @Override
    protected void bindPage(@NonNull View view) {
        refresh = view.findViewById(R.id.refresh_demo_layout);
        NestedScrollView scroll = view.findViewById(R.id.refresh_demo_scroll);
        bindRows(view.findViewById(R.id.refresh_demo_rows));
        refresh.setScrollViewTag(scroll);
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
