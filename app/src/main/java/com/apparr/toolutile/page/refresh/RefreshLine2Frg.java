package com.apparr.toolutile.page.refresh;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.apparr.toolutile.R;

import tools.library.view.refresh.line.RefreshLayoutLine2;

/**
 * Tab：线性刷新2。
 * RefreshLayoutLine2 + RecyclerView 线性刷新用例：刷新头占据首位，下拉时把列表推向下方。
 * 滚动流程全部继承 line.base.Base3，本类演示下拉刷新、主动刷新和完成收起。
 * 与“线性刷新”使用相同的数据和操作；刷新中优先收放刷新头，松手后支持惯性收起或展开。
 */
public class RefreshLine2Frg extends BaseRefreshFrg {
    private RefreshLayoutLine2 refresh;

    public RefreshLine2Frg() {
        super(R.layout.demo_refresh_line2);
    }

    @Override
    protected void bindPage(@NonNull View view) {
        refresh = view.findViewById(R.id.refresh_demo_layout);
        RecyclerView list = view.findViewById(R.id.refresh_demo_list);
        bindList(list);
        // 必须指定内容视图，Base3 才能通过 canChildScrollUp 判断列表是否到顶。
        refresh.setRecyclerViewTag(list);
        // 下拉达到阈值松手，或主动展开完成后，统一发起模拟请求。
        // BaseRefreshFrg 延迟 30 秒更新列表，再调用 finishRefreshing 收起刷新头。
        refresh.setOnRefreshListener(this::requestData);
    }

    @Override
    protected void setPullEnabled(boolean enabled) {
        refresh.setRefreshOpen(enabled);
    }

    @Override
    protected void startRefreshing() {
        // 工具栏刷新按钮调用此方法；请求由刷新监听发起，避免重复请求。
        refresh.setRefreshing();
    }

    @Override
    protected void finishRefreshing() {
        // 模拟请求完成后收起刷新头，恢复到可再次下拉的状态。
        refresh.setRefreshingEnd();
    }

    @Override
    protected void clearPage() {
        // 切换 Tab 销毁视图时解除监听，避免展开动画结束后发起旧页面请求。
        refresh.setOnRefreshListener(null);
        finishRefreshing();
        refresh = null;
    }
}
