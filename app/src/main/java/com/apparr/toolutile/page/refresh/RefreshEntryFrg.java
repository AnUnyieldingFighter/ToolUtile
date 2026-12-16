package com.apparr.toolutile.page.refresh;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.apparr.toolutile.R;
import com.apparr.toolutile.act.RefreshAct;

/** Tab：刷新用例。只提供打开 RefreshAct 的按钮，具体刷新页面由 RefreshAct 管理。 */
public class RefreshEntryFrg extends Fragment {
    public RefreshEntryFrg() {
        super(R.layout.frg_refresh_entry);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.refresh_demo_open).setOnClickListener(button ->
                startActivity(new Intent(requireContext(), RefreshAct.class)));
    }
}
