package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.apparr.toolutile.R;

import tools.library.view.refresh.line.RefreshLayoutLine;

/**
 * Tab：线性刷新。
 * RefreshLayoutLine + RecyclerView 列表刷新用例。
 * 与“线性刷新2”使用相同的数据和操作，可对比下拉、回弹及刷新中的收放行为。
 */
public class RefreshListFrg extends BaseRefreshFrg {
    private RefreshLayoutLine refresh;

    public RefreshListFrg() {
        super(R.layout.demo_refresh_list);
    }

    @Override
    protected void bindPage(@NonNull View view) {
        refresh = view.findViewById(R.id.refresh_demo_layout);
        RecyclerView list = view.findViewById(R.id.refresh_demo_list);
        bindList(list);
        refresh.setRecyclerViewTag(list);
        // 下拉达到阈值松手，或主动展开完成后，统一发起模拟请求。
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
