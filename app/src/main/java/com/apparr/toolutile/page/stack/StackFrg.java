package com.apparr.toolutile.page.stack;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.apparr.toolutile.R;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.slider.Slider;

import tools.library.view.stack.SwipeStack;

/**
 * SwipeStack + BaseAdapter 卡片堆用例。
 * 展示手势及代码左右滑出、循环、叠影方向与缩进、滑动进度、卡片点击、追加数据和重置。
 */
public class StackFrg extends Fragment {
    private SwipeStack stack;
    private TextView status;
    private TextView event;
    private TextView progressStatus;
    private ProgressBar progress;
    private StackAdapter adapter;
    private int cardCount = 6;
    private boolean loop;
    private boolean gestures = true;
    private boolean stackUp;
    private int swipeDirection;
    private float stackingLessenDp = 8f;

    public StackFrg() {
        super(R.layout.frg_stack);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            cardCount = savedInstanceState.getInt("cards", 6);
            loop = savedInstanceState.getBoolean("loop");
            gestures = savedInstanceState.getBoolean("gestures", true);
            stackUp = savedInstanceState.getBoolean("stackUp");
            swipeDirection = savedInstanceState.getInt("direction");
            stackingLessenDp = Math.max(0f, Math.min(24f, savedInstanceState.getFloat("lessenDp", 8f)));
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        stack = view.findViewById(R.id.stack_demo_view);
        status = view.findViewById(R.id.stack_demo_status);
        event = view.findViewById(R.id.stack_demo_event);
        progressStatus = view.findViewById(R.id.stack_demo_progress_status);
        progress = view.findViewById(R.id.stack_demo_progress);
        adapter = new StackAdapter();
        stack.setAdapter(adapter);
        stack.setStackLoop(loop);
        stack.setSwipeGestureEnabled(gestures);
        stack.setStackingDirection(stackUp ? SwipeStack.STACKING_DIRECTION_UP
                : SwipeStack.STACKING_DIRECTION_DOWN);
        stack.setAllowedSwipeDirections(swipeDirection);
        stack.setListener(new SwipeStack.SwipeStackListener() {
            @Override
            public void onViewSwipedToLeft(int position) {
                event.setText(getString(R.string.stack_demo_swiped_left, position + 1));
            }

            @Override
            public void onViewSwipedToRight(int position) {
                event.setText(getString(R.string.stack_demo_swiped_right, position + 1));
            }

            @Override
            public void onStackEmpty() {
                resetProgress();
                updateStatus();
            }
        });
        stack.setSwipeCurrentViewListener(new SwipeStack.SwipeCurrentViewListener() {
            @Override
            public void onCurrentViewChanged(int position, View card) {
                updateStatus();
            }

            @Override
            public void onCurrentViewClicked(int position, View card) {
                event.setText(getString(R.string.stack_demo_clicked, position + 1));
            }
        });
        stack.setSwipeProgressListener(new SwipeStack.SwipeProgressListener() {
            @Override
            public void onSwipeStart(int position) {
                progress.setProgress(0);
                progressStatus.setText(getString(R.string.stack_demo_drag_started, position + 1));
            }

            @Override
            public void onSwipeProgress(int position, float value) {
                int percent = Math.round(Math.abs(value) * 100);
                progress.setProgress(percent);
                int direction = value < 0 ? R.string.stack_demo_toward_left
                        : value > 0 ? R.string.stack_demo_toward_right : R.string.stack_demo_center;
                progressStatus.setText(getString(R.string.stack_demo_drag_progress,
                        position + 1, getString(direction), percent));
            }

            @Override
            public void onSwipeEnd(int position) {
                progress.setProgress(0);
                progressStatus.setText(getString(R.string.stack_demo_drag_ended, position + 1));
            }
        });

        view.findViewById(R.id.stack_demo_left).setOnClickListener(v -> stack.swipeTopViewToLeft());
        view.findViewById(R.id.stack_demo_right).setOnClickListener(v -> stack.swipeTopViewToRight());
        view.findViewById(R.id.stack_demo_reset).setOnClickListener(v -> {
            stack.resetStack();
            resetProgress();
            event.setText(R.string.stack_demo_reset_done);
        });
        view.findViewById(R.id.stack_demo_add).setOnClickListener(v -> {
            cardCount++;
            // SwipeStack 按更新前的循环编号重建当前卡片，重新绑定后再回调当前编号。
            adapter.notifyDataSetChanged();
            resetProgress();
            event.setText(getString(R.string.stack_demo_added, cardCount));
        });
        bindSwitch(view, R.id.stack_demo_loop, loop, checked -> {
            if (loop == checked) {
                return;
            }
            loop = checked;
            stack.setStackLoop(checked);
            // 切换循环模式后从第一张开始，避免已有循环索引超出非循环数据范围。
            stack.resetStack();
            resetProgress();
        });
        Slider lessen = view.findViewById(R.id.stack_demo_lessen);
        lessen.setValue(stackingLessenDp);
        updateStackingLessen(view);
        lessen.addOnChangeListener((slider, value, fromUser) -> {
            stackingLessenDp = value;
            updateStackingLessen(view);
        });
        bindSwitch(view, R.id.stack_demo_gestures, gestures, checked -> {
            gestures = checked;
            stack.setSwipeGestureEnabled(checked);
        });
        bindSwitch(view, R.id.stack_demo_up, stackUp, checked -> {
            stackUp = checked;
            stack.setStackingDirection(checked ? SwipeStack.STACKING_DIRECTION_UP
                    : SwipeStack.STACKING_DIRECTION_DOWN);
        });
        Spinner directions = view.findViewById(R.id.stack_demo_direction);
        ArrayAdapter<CharSequence> choices = ArrayAdapter.createFromResource(requireContext(),
                R.array.stack_demo_directions, android.R.layout.simple_spinner_item);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        directions.setAdapter(choices);
        directions.setSelection(swipeDirection);
        directions.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selected, int position, long id) {
                swipeDirection = position;
                stack.setAllowedSwipeDirections(position);
                updateSwipeButtons();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        for (int id : new int[]{R.id.stack_demo_left, R.id.stack_demo_right,
                R.id.stack_demo_add, R.id.stack_demo_reset}) {
            View button = view.findViewById(id);
            button.setTooltipText(button.getContentDescription());
        }
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // SwipeStack 已恢复位置；即使没有可见卡片，也能直接恢复正确的页面状态。
        updateStatus();
    }

    private void updateStatus() {
        int position = stack.getCurrentPosition();
        boolean looping = loop && cardCount > 1;
        boolean empty = cardCount == 0 || (!looping && position >= cardCount);
        if (empty) {
            status.setText(R.string.stack_demo_empty);
        } else {
            status.setText(getString(R.string.stack_demo_position, position + 1, cardCount));
        }
        updateSwipeButtons();
    }

    // Slider 使用 dp，控件接口使用 px；修改后立即重新布局叠影。
    private void updateStackingLessen(View root) {
        int pixels = Math.round(stackingLessenDp * getResources().getDisplayMetrics().density);
        stack.setStackingLessen(pixels);
        ((TextView) root.findViewById(R.id.stack_demo_lessen_value))
                .setText(getString(R.string.stack_demo_lessen_value, Math.round(stackingLessenDp)));
    }

    private void resetProgress() {
        progress.setProgress(0);
        progressStatus.setText(R.string.stack_demo_drag_idle);
    }

    private void bindSwitch(View root, int id, boolean checked,
                            java.util.function.Consumer<Boolean> listener) {
        SwitchMaterial control = root.findViewById(id);
        control.setChecked(checked);
        control.setOnCheckedChangeListener((button, value) -> listener.accept(value));
    }

    private void updateSwipeButtons() {
        View root = getView();
        if (root == null) {
            return;
        }
        boolean hasCards = stack.getRemainingCardCount() > 0;
        root.findViewById(R.id.stack_demo_left).setEnabled(hasCards
                && swipeDirection != SwipeStack.SWIPE_DIRECTION_ONLY_RIGHT);
        root.findViewById(R.id.stack_demo_right).setEnabled(hasCards
                && swipeDirection != SwipeStack.SWIPE_DIRECTION_ONLY_LEFT);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt("cards", cardCount);
        outState.putBoolean("loop", loop);
        outState.putBoolean("gestures", gestures);
        outState.putBoolean("stackUp", stackUp);
        outState.putInt("direction", swipeDirection);
        outState.putFloat("lessenDp", stackingLessenDp);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onDestroyView() {
        stack.setListener(null);
        stack.setSwipeCurrentViewListener(null);
        stack.setSwipeProgressListener(null);
        // 解除数据观察并取消顶部动画，避免销毁视图后保留旧 Adapter 或动画回调。
        stack.setAdapter(null);
        stack = null;
        status = null;
        event = null;
        progressStatus = null;
        progress = null;
        adapter = null;
        super.onDestroyView();
    }

    private class StackAdapter extends BaseAdapter {
        private final int[] colors = {0xFFDBEEE7, 0xFFFBE1E5, 0xFFDCEAF7,
                0xFFFFEDB8, 0xFFE3E6F0, 0xFFD9F0F2};

        @Override
        public int getCount() {
            return cardCount;
        }

        @Override
        public String getItem(int position) {
            return getString(R.string.stack_demo_card, position + 1);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View card = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_stack, parent, false);
            ((MaterialCardView) card).setCardBackgroundColor(colors[position % colors.length]);
            ((TextView) card.findViewById(R.id.stack_demo_card_number))
                    .setText(String.valueOf(position + 1));
            ((TextView) card.findViewById(R.id.stack_demo_card_title)).setText(getItem(position));
            card.setContentDescription(getItem(position));
            return card;
        }
    }
}
