package com.apparr.toolutile.page.refresh;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.apparr.toolutile.R;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 共用的示例数据、模拟请求和状态展示，不依赖具体刷新组件。
 * 子类分别负责布局、刷新监听、手势开关、主动刷新与结束刷新。
 */
public abstract class BaseRefreshFrg extends Fragment implements MenuProvider {
    private static final int ITEM_COUNT = 24;
    private final int pageLayout;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int refreshCount;
    private String updatedTime = "";
    private boolean pullEnabled = true;
    private boolean loading;
    private TextView status;
    private RecyclerView list;
    private LinearLayout rows;

    protected BaseRefreshFrg(@LayoutRes int pageLayout) {
        this.pageLayout = pageLayout;
    }

    private final Runnable completeRefresh = () -> {
        if (getView() == null) {
            return;
        }
        refreshCount++;
        updatedTime = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        loading = false;
        showData();
        finishRefreshing();
        showStatus();
        requireActivity().invalidateMenu();
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            refreshCount = savedInstanceState.getInt("refreshCount");
            updatedTime = savedInstanceState.getString("updatedTime", "");
            pullEnabled = savedInstanceState.getBoolean("pullEnabled", true);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.frg_refresh, container, false);
        ViewGroup page = root.findViewById(R.id.page_fl);
        inflater.inflate(pageLayout, page, true);
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        status = view.findViewById(R.id.refresh_demo_status);
        bindPage(view);
        SwitchMaterial enabled = view.findViewById(R.id.refresh_demo_enabled);
        enabled.setChecked(pullEnabled);
        enabled.setOnCheckedChangeListener((button, checked) -> {
            pullEnabled = checked;
            setPullEnabled(checked);
        });
        setPullEnabled(pullEnabled);
        showData();
        showStatus();
        // 只有当前恢复到前台的子页面接收工具栏刷新事件。
        requireActivity().addMenuProvider(this, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    protected abstract void bindPage(@NonNull View view);

    protected abstract void setPullEnabled(boolean enabled);

    protected abstract void startRefreshing();

    protected abstract void finishRefreshing();

    protected abstract void clearPage();

    protected final void bindList(RecyclerView list) {
        this.list = list;
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new DemoAdapter());
    }

    protected final void bindRows(LinearLayout rows) {
        this.rows = rows;
    }

    /** 以 30 秒延迟模拟请求；真实接入时替换为数据层调用。 */
    protected final void requestData() {
        if (loading || getView() == null) {
            return;
        }
        loading = true;
        showStatus();
        requireActivity().invalidateMenu();
        handler.postDelayed(completeRefresh, 30_000L);
    }

    private void showData() {
        if (list != null && list.getAdapter() != null) {
            list.getAdapter().notifyItemRangeChanged(0, ITEM_COUNT);
        }
        if (rows != null) {
            rows.removeAllViews();
            for (int position = 0; position < ITEM_COUNT; position++) {
                View row = getLayoutInflater().inflate(R.layout.item_refresh_demo, rows, false);
                bindRow(row, position);
                rows.addView(row);
            }
        }
    }

    private void bindRow(View row, int position) {
        TextView title = row.findViewById(R.id.refresh_demo_item_title);
        TextView detail = row.findViewById(R.id.refresh_demo_item_detail);
        ImageView avatar = row.findViewById(R.id.refresh_demo_avatar);
        title.setText(getString(R.string.refresh_demo_item_title, position + 1));
        detail.setText(getString(R.string.refresh_demo_item_detail, refreshCount));
        int[] avatars = {R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3, R.drawable.avatar_4};
        avatar.setImageResource(avatars[position % avatars.length]);
    }

    private void showStatus() {
        if (loading) {
            status.setText(R.string.refresh_demo_loading);
        } else if (refreshCount == 0) {
            status.setText(getString(R.string.refresh_demo_ready, ITEM_COUNT));
        } else {
            status.setText(getString(R.string.refresh_demo_updated, refreshCount, updatedTime));
        }
    }

    @Override
    public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
        menu.add(Menu.NONE, R.id.refresh_demo_action, Menu.NONE, R.string.refresh_demo_action)
                .setIcon(android.R.drawable.ic_popup_sync)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
    }

    @Override
    public void onPrepareMenu(@NonNull Menu menu) {
        MenuItem action = menu.findItem(R.id.refresh_demo_action);
        if (action != null) {
            action.setEnabled(!loading);
        }
    }

    @Override
    public boolean onMenuItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() != R.id.refresh_demo_action) {
            return false;
        }
        if (!loading) {
            startRefreshing();
        }
        return true;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("refreshCount", refreshCount);
        outState.putString("updatedTime", updatedTime);
        outState.putBoolean("pullEnabled", pullEnabled);
    }

    @Override
    public void onDestroyView() {
        // 离开用例即取消请求，防止旧页面的回调更新新页面或已销毁的视图。
        handler.removeCallbacks(completeRefresh);
        loading = false;
        clearPage();
        if (list != null) {
            list.setAdapter(null);
        }
        list = null;
        rows = null;
        status = null;
        super.onDestroyView();
    }

    private class DemoAdapter extends RecyclerView.Adapter<DemoHolder> {
        @NonNull
        @Override
        public DemoHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new DemoHolder(getLayoutInflater().inflate(R.layout.item_refresh_demo, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull DemoHolder holder, int position) {
            bindRow(holder.itemView, position);
        }

        @Override
        public int getItemCount() {
            return ITEM_COUNT;
        }
    }

    private static class DemoHolder extends RecyclerView.ViewHolder {
        DemoHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
