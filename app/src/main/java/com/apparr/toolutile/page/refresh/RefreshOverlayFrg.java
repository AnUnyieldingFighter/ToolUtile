package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.apparr.toolutile.R;

import tools.library.view.refresh.cover.RefreshLayoutCover;

/**
 * Tab：覆盖刷新。
 * RefreshLayoutCover + RecyclerView 覆盖刷新用例：刷新头浮在列表上方，列表保持原位。
 */
public class RefreshOverlayFrg extends BaseRefreshFrg {
    private RefreshLayoutCover refresh;

    public RefreshOverlayFrg() {
        super(R.layout.demo_refresh_overlay);
    }

    @Override
    protected void bindPage(@NonNull View view) {
        refresh = view.findViewById(R.id.refresh_demo_layout);
        RecyclerView list = view.findViewById(R.id.refresh_demo_list);
        bindList(list);
        refresh.setRecyclerViewTag(list);
        refresh.setOnRefreshListener(this::requestData);
    }

    @Override
    protected void setPullEnabled(boolean enabled) {
        refresh.setRefreshOpen(enabled);
    }

    @Override
    protected void startRefreshing() {
        // 此组件的主动刷新只改变 UI，需要由本页面发起数据请求。
        refresh.setRefreshing(true);
        requestData();
    }

    @Override
    protected void finishRefreshing() {
        refresh.setRefreshing(false);
    }

    @Override
    protected void clearPage() {
        refresh.setOnRefreshListener(null);
        finishRefreshing();
        refresh = null;
    }
}
