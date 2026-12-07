package com.apparr.toolutile.act;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.apparr.toolutile.R;
import com.apparr.toolutile.page.refresh.RefreshCoordinatorFrg;
import com.apparr.toolutile.page.refresh.RefreshLinearFrg;
import com.apparr.toolutile.page.refresh.RefreshListFrg;
import com.apparr.toolutile.page.refresh.RefreshOverlayFrg;
import com.apparr.toolutile.page.refresh.RefreshScrollFrg;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.tabs.TabLayout;

/** 刷新用例入口，仅负责工具栏和标签切换；各子 Fragment 管理自己的刷新流程。 */
public class RefreshAct extends AppCompatActivity {
    private int selectedMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            selectedMode = Math.max(0, Math.min(4, savedInstanceState.getInt("mode")));
        }
        setContentView(R.layout.act_refresh);
        View root = findViewById(R.id.refresh_demo_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
        MaterialToolbar toolbar = findViewById(R.id.refresh_demo_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        TabLayout tabs = findViewById(R.id.refresh_demo_tabs);
        tabs.addTab(tabs.newTab().setText(R.string.refresh_demo_list));
        tabs.addTab(tabs.newTab().setText(R.string.refresh_demo_scroll));
        tabs.addTab(tabs.newTab().setText(R.string.refresh_demo_coordinator));
        tabs.addTab(tabs.newTab().setText(R.string.refresh_demo_linear));
        tabs.addTab(tabs.newTab().setText(R.string.refresh_demo_overlay));
        tabs.selectTab(tabs.getTabAt(selectedMode));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showPage(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        showPage(selectedMode);
    }

    private void showPage(int mode) {
        selectedMode = mode;
        FragmentManager manager = getSupportFragmentManager();
        String tag = "refresh_page_" + mode;
        Fragment page = manager.findFragmentByTag(tag);
        Fragment current = manager.getPrimaryNavigationFragment();
        if (page != null && page == current) {
            return;
        }
        FragmentTransaction transaction = manager.beginTransaction().setReorderingAllowed(true);
        // detach 会销毁旧视图并清理请求，Fragment 实例保留各自已完成的刷新记录。
        if (current != null) {
            transaction.detach(current);
        }
        if (page == null) {
            page = createPage(mode);
            transaction.add(R.id.view_fl, page, tag);
        } else {
            transaction.attach(page);
        }
        transaction.setPrimaryNavigationFragment(page).commitNow();
    }

    private Fragment createPage(int mode) {
        switch (mode) {
            case 0:
                return new RefreshListFrg();
            case 1:
                return new RefreshScrollFrg();
            case 2:
                return new RefreshCoordinatorFrg();
            case 3:
                return new RefreshLinearFrg();
            case 4:
                return new RefreshOverlayFrg();
            default:
                throw new IllegalArgumentException("Unknown refresh page: " + mode);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt("mode", selectedMode);
        super.onSaveInstanceState(outState);
    }
}
