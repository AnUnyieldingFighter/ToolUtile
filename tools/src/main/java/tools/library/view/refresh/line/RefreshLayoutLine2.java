/*
 * Copyright 2018 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package tools.library.view.refresh.line;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.RecyclerView;

import com.lib.tools.R;

import tools.library.view.refresh.head.RefreshHeadView;
import tools.library.view.refresh.line.base.Base3;
import tools.library.view.refresh.listener.OnRefreshListener;

/**
 * 线性刷新2，刷新头通过高度推动内容。
 * 支持 RecyclerView、NestedScrollView 和自定义刷新头。
 * 嵌套滚动流程全部继承 Base1/2/3，本类只实现抽象方法，负责刷新头和刷新动画。
 * 使用前通过 setRecyclerViewTag 或 setScrollViewTag 指定内容视图。
 * 刷新中不接收新的嵌套滚动，惯性事件由父类向外层转发。
 */
public class RefreshLayoutLine2 extends Base3 {
    //===================刷新头与状态====================================
    // 刷新头、最大展开高度和触发阈值，单位为 px。
    protected View rlRootLoad;
    protected int headViewHeight;
    protected int loadViewHeight;
    protected STATE stateType = STATE.Empty;

    // 外部指定的内容视图，用于判断内容是否已经到顶部。
    protected View mTargetView;
    private boolean mRefreshOpen = true;
    private OnRefreshListener mRefreshListener;

    // 三种动画共用一个实例，切换时先取消，防止同时修改刷新头高度。
    private ValueAnimator mHeadAnimator;

    public RefreshLayoutLine2(@NonNull Context context) {
        this(context, null);
    }

    public RefreshLayoutLine2(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        headViewHeight = getResources().getDimensionPixelSize(R.dimen.tools_refresh_max_height);
        loadViewHeight = getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);
    }

    /** 设置首位刷新头、最大展开高度和触发刷新的阈值，尺寸单位为 px。 */
    public void setHeadView(@NonNull View headView, int headViewHeight, int loadViewHeight) {
        if (loadViewHeight <= 0 || headViewHeight < loadViewHeight) {
            throw new IllegalArgumentException("Header height must be >= trigger height > 0");
        }
        resetRefresh();
        if (rlRootLoad != null) {
            removeView(rlRootLoad);
        }
        if (headView.getParent() == this) {
            removeView(headView);
        }
        rlRootLoad = headView;
        this.headViewHeight = headViewHeight;
        this.loadViewHeight = loadViewHeight;
        addView(headView, 0, new LayoutParams(LayoutParams.MATCH_PARENT, 0));
        stateType = STATE.Init;
        setRefreshEnd();
    }

    private void ensureHeadView() {
        if (rlRootLoad == null) {
            View head = findViewById(R.id.tools_refresh_head);
            if (head == null || head.getParent() != this) {
                head = new RefreshHeadView(getContext());
                head.setId(R.id.tools_refresh_head);
            }
            setHeadView(head, headViewHeight, loadViewHeight);
        }
    }

    //===================刷新目标、开关与监听====================================
    public void setRecyclerViewTag(@Nullable RecyclerView target) {
        mTargetView = target;
    }

    public void setScrollViewTag(@Nullable NestedScrollView target) {
        mTargetView = target;
    }

    public void setRefreshOpen(boolean open) {
        mRefreshOpen = open;
    }

    @Override
    protected boolean isRefreshOpen() {
        return mRefreshOpen && mTargetView != null && mHeadAnimator == null;
    }

    public void setOnRefreshListener(@Nullable OnRefreshListener listener) {
        mRefreshListener = listener;
    }

    @Override
    public boolean canChildScrollUp() {
        return mTargetView == null || mTargetView.canScrollVertically(-1);
    }

    //===================父类抽象入口：下拉与松手====================================
    // pullDistance 是当前有效下拉距离，单位为 px；向下拉时增大，向上收回时减小，不是总路程。
    @Override
    protected void moveSpinner(float pullDistance) {
        ensureHeadView();
        if (stateType != STATE.Init && stateType != STATE.Refresh) {
            return;
        }
        int maxHeight = stateType == STATE.Refresh ? loadViewHeight : headViewHeight;
        float distance = Math.min(pullDistance, maxHeight / getDragCoefficient());
        setViewParams((int) (distance * getDragCoefficient()) - getHeadViewHeight());
        // 超过最大高度的距离不保留，避免回拉时出现一段刷新头不动的空行程。
        base1TotalDistance = distance;
    }

    // pullDistance 是松手时剩余的有效下拉距离，单位为 px；不是曾经拉到的最大距离。
    // 与 RefreshLayoutLine 一致，以经过阻力换算后的刷新头高度判断，达到阈值即可刷新。
    @Override
    protected void finishSpinner(float pullDistance) {
        if (stateType != STATE.Init || rlRootLoad == null) {
            return;
        }
        boolean refresh = mRefreshOpen && isEnabled() && getHeadViewHeight() >= loadViewHeight;
        stateType = refresh ? STATE.AminRebound_Refresh : STATE.AminRebound_Init;
        animateHeadTo(refresh ? loadViewHeight : 0, reboundDuration(), () -> {
            stateType = refresh ? STATE.Refresh : STATE.Init;
            if (refresh) {
                setOnRefresh();
            } else {
                setRefreshEnd();
            }
        });
    }

    //===================主动刷新、结束刷新与回调====================================
    /** 从当前高度缓慢展开，进入刷新状态后回调监听器；重复调用不会重复刷新。 */
    public void setRefreshing() {
        ensureHeadView();
        if (stateType != STATE.Init || mHeadAnimator != null) {
            return;
        }
        stateType = STATE.AminRebound_Refresh;
        animateHeadTo(loadViewHeight, 420L, () -> {
            stateType = STATE.Refresh;
            setOnRefresh();
        });
    }

    public void setRefreshingEnd() {
        if (rlRootLoad == null || stateType == STATE.RefreshEnd_Init) {
            return;
        }
        cancelHeadAnimation();
        stateType = STATE.RefreshEnd_Init;
        base1TotalDistance = 0;
        animateHeadTo(0, reboundDuration(), () -> {
            stateType = STATE.Init;
            setRefreshEnd();
        });
    }

    @Override
    public boolean isRefreshing() {
        return stateType == STATE.Refresh || stateType == STATE.AminRebound_Refresh;
    }

    protected void setOnRefresh() {
        if (rlRootLoad instanceof RefreshHeadView) {
            ((RefreshHeadView) rlRootLoad).setLoading();
        }
        if (mRefreshListener != null) {
            mRefreshListener.onRefresh();
        }
    }

    protected void setRefreshEnd() {
        if (rlRootLoad instanceof RefreshHeadView) {
            ((RefreshHeadView) rlRootLoad).setCompleted();
        }
    }

    //===================高度、阻力与动画====================================
    protected float getDragCoefficient() {
        return 0.4f;
    }

    protected int getHeadViewHeight() {
        return rlRootLoad == null ? 0 : Math.max(0, rlRootLoad.getLayoutParams().height);
    }

    protected int setViewParams(int dy) {
        int maxHeight = stateType == STATE.Refresh || stateType == STATE.RefreshEnd_Init
                ? loadViewHeight : headViewHeight;
        int height = Math.max(0, Math.min(maxHeight, getHeadViewHeight() + dy));
        ViewGroup.LayoutParams params = rlRootLoad.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            rlRootLoad.setLayoutParams(params);
        }
        return height;
    }

    private long reboundDuration() {
        return Math.max(80L, Math.min(260L, getHeadViewHeight() / 2L));
    }

    private void animateHeadTo(int height, long duration, Runnable completed) {
        cancelHeadAnimation();
        if (getHeadViewHeight() == height) {
            completed.run();
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(getHeadViewHeight(), height);
        mHeadAnimator = animator;
        animator.setDuration(duration);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.addUpdateListener(value ->
                setViewParams((Integer) value.getAnimatedValue() - getHeadViewHeight()));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mHeadAnimator = null;
                // 先清除动画状态再回调，业务同步结束刷新时可以安全启动收起动画。
                completed.run();
            }
        });
        animator.start();
    }

    private void cancelHeadAnimation() {
        if (mHeadAnimator != null) {
            ValueAnimator animator = mHeadAnimator;
            mHeadAnimator = null;
            animator.removeAllListeners();
            animator.removeAllUpdateListeners();
            animator.cancel();
        }
    }

    //===================更换刷新头前复位====================================
    private void resetRefresh() {
        cancelHeadAnimation();
        stateType = STATE.Init;
        if (rlRootLoad != null) {
            setViewParams(-getHeadViewHeight());
            setRefreshEnd();
        }
    }

    // 与 RefreshLayoutLine 的状态名称一致，便于自定义子类处理刷新头。
    public enum STATE {
        Empty, Init, Refresh, RefreshEnd_Init,
        AminRebound_Refresh, AminRebound_Init
    }
}
