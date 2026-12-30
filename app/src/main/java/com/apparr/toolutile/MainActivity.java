package com.apparr.toolutile;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.apparr.toolutile.databinding.ActivityMainBinding;
import com.apparr.toolutile.page.image.ImageBlurredFrg;
import com.apparr.toolutile.page.image.ImageUtileFrg;
import com.apparr.toolutile.page.key.KeyboardEntryFrg;
import com.apparr.toolutile.page.refresh.RefreshEntryFrg;
import com.apparr.toolutile.page.stack.StackFrg;
import com.google.android.material.tabs.TabLayoutMediator;

/** 演示首页：通过标签和 ViewPager2 切换现有用例，各 Fragment 保留自己的交互逻辑。 */
public class MainActivity extends AppCompatActivity {
    private TabLayoutMediator tabMediator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(binding.getRoot());

        DemoPagerAdapter adapter = new DemoPagerAdapter(this);
        binding.viewPager.setAdapter(adapter);
        tabMediator = new TabLayoutMediator(binding.tabs, binding.viewPager,
                (tab, position) -> tab.setText(adapter.getPageTitle(position)));
        tabMediator.attach();
    }

    @Override
    protected void onDestroy() {
        if (tabMediator != null) {
            tabMediator.detach();
        }
        super.onDestroy();
    }

    /** 页面顺序与标签一一对应，复用现有演示 Fragment。 */
    private static class DemoPagerAdapter extends FragmentStateAdapter {
        private final int[] pageTitles = {
                R.string.refresh_demo_title,
                R.string.stack_demo_title,
                R.string.image_demo_title,
                R.string.blur_demo_title,
                R.string.keyboard_demo_title
        };

        private DemoPagerAdapter(@NonNull FragmentActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case 1:
                    return new StackFrg();
                case 2:
                    return new ImageUtileFrg();
                case 3:
                    return new ImageBlurredFrg();
                case 4:
                    return new KeyboardEntryFrg();
                default:
                    return new RefreshEntryFrg();
            }
        }

        private int getPageTitle(int position) {
            return pageTitles[position];
        }

        @Override
        public int getItemCount() {
            return pageTitles.length;
        }
    }
}
