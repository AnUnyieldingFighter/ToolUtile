package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.apparr.toolutile.R;

import tools.library.view.refresh.line.RefreshLayoutLine;

/**
 *
 * Tab：列表。
 * RefreshLl + RecyclerView 列表刷新用例。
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
