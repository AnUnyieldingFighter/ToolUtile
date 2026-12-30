package com.apparr.toolutile.page.key;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.apparr.toolutile.R;
import com.apparr.toolutile.act.KeyboardAct;

/** Tab：输入法。打开独立页面，演示 KeyboardManager3，监听不影响其他演示页。 */
public class KeyboardEntryFrg extends Fragment {
    public KeyboardEntryFrg() {
        super(R.layout.frg_keyboard_entry);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.keyboard_demo_open).setOnClickListener(button ->
                startActivity(new Intent(requireContext(), KeyboardAct.class)));
    }
}
