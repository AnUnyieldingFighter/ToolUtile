package com.apparr.toolutile.act;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.apparr.toolutile.R;
import com.google.android.material.appbar.MaterialToolbar;

import tools.library.utile.key.KeyboardListener;
import tools.library.utile.key.KeyboardManager3;

/**
 * 输入法演示：注册 KeyboardManager3，显示实际回调，提供键盘显隐按钮及底部输入框。
 * 管理器在 android.R.id.content 上监听；页面在其子布局处理系统栏和 IME 避让，避免互相覆盖监听。
 */
public class KeyboardAct extends AppCompatActivity {
    private final KeyboardManager3 keyboardManager = new KeyboardManager3();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.act_keyboard);

        View root = findViewById(R.id.keyboard_demo_root);
        EditText input = findViewById(R.id.keyboard_demo_input);
        TextView state = findViewById(R.id.keyboard_demo_state);
        MaterialToolbar toolbar = findViewById(R.id.keyboard_demo_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(view -> finish());

        // 页面负责完整避让；导航栏和键盘共用底部区域，取最大值，不将两者高度相加。
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            int imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, imeBottom));
            return insets;
        });

        // 先设置回调，再注册，以便接收首次 Insets 分发的键盘状态。
        keyboardManager.setKeyboardListener(new KeyboardListener() {
            @Override
            public void onVisibilityChanged(boolean isOpen, int keyboardHeight, int status) {
                int statusLabel;
                switch (status) {
                    case 1: // 关闭变为开启。
                        statusLabel = R.string.keyboard_demo_opened;
                        break;
                    case 2: // 键盘已开启时再次收到 Insets，不一定是高度改变。
                        statusLabel = R.string.keyboard_demo_updated;
                        break;
                    default: // 0：关闭。
                        statusLabel = R.string.keyboard_demo_closed;
                        break;
                }
                state.setText(getString(R.string.keyboard_demo_state_value,
                        getString(isOpen ? R.string.keyboard_demo_visible : R.string.keyboard_demo_hidden),
                        keyboardHeight, status, getString(statusLabel)));
            }

            @Override
            public void onMove(float move, int moveLength) {
                // KeyboardManager3 不触发动画回调，本例只观察系统 Insets 状态。
            }
        });
        keyboardManager.setAct(this);

        findViewById(R.id.keyboard_demo_show).setOnClickListener(view -> {
            input.requestFocus();
            WindowCompat.getInsetsController(getWindow(), input).show(WindowInsetsCompat.Type.ime());
        });
        findViewById(R.id.keyboard_demo_hide).setOnClickListener(view ->
                WindowCompat.getInsetsController(getWindow(), input).hide(WindowInsetsCompat.Type.ime()));
        ViewCompat.requestApplyInsets(root);
    }

    @Override
    protected void onDestroy() {
        // 独立 Activity 独占此监听，退出时注销并释放回调对界面控件的引用。
        keyboardManager.setCancelAct(this);
        keyboardManager.setKeyboardListener(null);
        super.onDestroy();
    }
}
