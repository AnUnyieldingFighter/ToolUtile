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

package tools.library.view.refresh.cover;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.RelativeLayout;

import androidx.core.view.NestedScrollingChild;
import androidx.core.view.NestedScrollingChildHelper;
import androidx.core.view.NestedScrollingParent;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;

/** 第一版嵌套滚动接口，以及各版协议共用的下拉状态和刷新头位移。 */
abstract class Base1 extends RelativeLayout implements NestedScrollingParent, NestedScrollingChild {
    //===================仅 Base1 使用的属性====================================
    private final NestedScrollingParentHelper mNestedScrollingParentHelper =
            new NestedScrollingParentHelper(this);
    private final int[] mParentScrollConsumed = new int[2];
    // 第一版回调转调第三版时使用，本类自行创建和复用。
    private final int[] mNestedScrollingV1ConsumedCompat = new int[2];
    private int mCustomSlingshotDistance;

    //===================各层共用的嵌套滚动属性====================================
    // 连接状态必须共用同一个辅助对象，不能在 Base2、Base3 中分别创建。
    protected final NestedScrollingChildHelper mNestedScrollingChildHelper =
            new NestedScrollingChildHelper(this);
    protected boolean mNestedScrollInProgress;
    protected View mTarget;
    protected float mTotalUnconsumed;

    //===================与 RefreshLayoutCover 共用的刷新属性====================================
    // Base1 参与手势判断和位移计算，RefreshLayoutCover 负责内容创建、布局和刷新动画。
    protected boolean mRefreshing = false;
    protected boolean refreshOpen = true;
    protected boolean mReturningToStart;
    protected View mCircleView;
    protected boolean mUsingCustomStart;
    protected float mTotalDragDistance = -1;
    protected boolean mScale;
    protected int mOriginalOffsetTop;
    protected int mCurrentTargetOffsetTop;
    protected int mSpinnerOffsetEnd;

    public Base1(Context context) {
        this(context, null);
    }

    public Base1(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public Base1(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public Base1(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setNestedScrollingEnabled(true);
    }

    //===================NestedScrollingParent 中的方法===============================================
    // 作为内容视图的父容器，接收内容视图发起的嵌套滚动。
    // 方法按开始、接受、预滚动、滚动、预惯性、惯性、停止、方向查询排列。

    // 判断是否接收本次滚动：允许刷新、控件已启用、未处于刷新或回弹状态，且包含垂直方向。
    @Override
    public boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) {
        return refreshOpen && isEnabled() && !mReturningToStart && !mRefreshing && (nestedScrollAxes & ViewCompat.SCROLL_AXIS_VERTICAL) != 0;
    }

    // 接收滚动后记录目标视图、清空下拉累计距离，并向外层父容器发起嵌套滚动。
    @Override
    public void onNestedScrollAccepted(View child, View target, int axes) {
        mNestedScrollingParentHelper.onNestedScrollAccepted(child, target, axes);
        mTarget = target;
        startNestedScroll(axes & ViewCompat.SCROLL_AXIS_VERTICAL);
        mTotalUnconsumed = 0;
        mNestedScrollInProgress = true;
    }

    // 内容视图滚动前优先收回已拉出的刷新头，再将剩余距离交给外层父容器。
    // consumed[0]、consumed[1] 分别记录本次消费的水平、垂直距离。
    @Override
    public void onNestedPreScroll(View target, int dx, int dy, int[] consumed) {
        if (dy > 0 && mTotalUnconsumed > 0) {
            if (dy > mTotalUnconsumed) {
                consumed[1] = (int) mTotalUnconsumed;
                mTotalUnconsumed = 0;
            } else {
                mTotalUnconsumed -= dy;
                consumed[1] = dy;
            }
            moveSpinner(mTotalUnconsumed);
        }

        if (mUsingCustomStart && dy > 0 && mTotalUnconsumed == 0 && Math.abs(dy - consumed[1]) > 0) {
            mCircleView.setVisibility(View.GONE);
        }

        // 先处理本层刷新头，再将剩余距离交给外层父容器。
        int[] parentConsumed = mParentScrollConsumed;
        if (dispatchNestedPreScroll(dx - consumed[0], dy - consumed[1], parentConsumed, null)) {
            consumed[0] += parentConsumed[0];
            consumed[1] += parentConsumed[1];
        }
    }

    // 接收内容视图滚动后的已消费、未消费距离，转交原有第三版方法统一处理。
    @Override
    public void onNestedScroll(View target, int dxConsumed, int dyConsumed,
                               int dxUnconsumed, int dyUnconsumed) {
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, ViewCompat.TYPE_TOUCH, mNestedScrollingV1ConsumedCompat);
    }

    // 内容视图惯性滑动前，询问外层父容器是否优先消费此次惯性滑动。
    @Override
    public boolean onNestedPreFling(View target, float velocityX, float velocityY) {
        return dispatchNestedPreFling(velocityX, velocityY);
    }

    // 向外层父容器转发惯性滑动，以及内容视图是否已消费的状态。
    @Override
    public boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) {
        return dispatchNestedFling(velocityX, velocityY, consumed);
    }

    // 滚动结束时根据下拉距离触发刷新或回弹，并结束与外层父容器的嵌套滚动。
    @Override
    public void onStopNestedScroll(View target) {
        mNestedScrollingParentHelper.onStopNestedScroll(target);
        mNestedScrollInProgress = false;
        if (mTotalUnconsumed > 0) {
            finishSpinner(mTotalUnconsumed);
            mTotalUnconsumed = 0;
        }
        stopNestedScroll();
    }

    // 返回当前已接收的嵌套滚动方向，可包含水平和垂直方向。
    @Override
    public int getNestedScrollAxes() {
        return mNestedScrollingParentHelper.getNestedScrollAxes();
    }

    //===================NestedScrollingChild 中的方法=====================================
    // 本容器同时作为外层父容器的子视图，向外层传递滚动和惯性滑动。
    // 方法按开关、开始、连接查询、预滚动、滚动、预惯性、惯性、停止排列。

    // 开启或关闭本容器向外层父容器发起嵌套滚动的能力。
    @Override
    public void setNestedScrollingEnabled(boolean enabled) {
        mNestedScrollingChildHelper.setNestedScrollingEnabled(enabled);
    }

    // 查询本容器是否开启嵌套滚动能力。
    @Override
    public boolean isNestedScrollingEnabled() {
        return mNestedScrollingChildHelper.isNestedScrollingEnabled();
    }

    // 按指定方向寻找并连接愿意接收嵌套滚动的外层父容器。
    @Override
    public boolean startNestedScroll(int axes) {
        return mNestedScrollingChildHelper.startNestedScroll(axes);
    }

    // 查询当前是否已连接接收嵌套滚动的外层父容器。
    @Override
    public boolean hasNestedScrollingParent() {
        return mNestedScrollingChildHelper.hasNestedScrollingParent();
    }

    // 滚动前询问外层父容器要消费多少距离，结果写入 consumed 数组。
    @Override
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow) {
        return mNestedScrollingChildHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow);
    }

    // 将滚动后的已消费、未消费距离传给外层父容器。
    // offsetInWindow 用于接收回调前后本容器在窗口中的位置变化。
    @Override
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed,
                                        int dyUnconsumed, int[] offsetInWindow) {
        return mNestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed,
                dxUnconsumed, dyUnconsumed, offsetInWindow);
    }

    // 惯性滑动开始前询问外层父容器是否优先消费，返回 true 表示已消费。
    @Override
    public boolean dispatchNestedPreFling(float velocityX, float velocityY) {
        return mNestedScrollingChildHelper.dispatchNestedPreFling(velocityX, velocityY);
    }

    // 向外层父容器传递惯性滑动速度，以及本层是否已消费的状态。
    @Override
    public boolean dispatchNestedFling(float velocityX, float velocityY, boolean consumed) {
        return mNestedScrollingChildHelper.dispatchNestedFling(velocityX, velocityY, consumed);
    }

    // 通知外层父容器结束嵌套滚动，并解除本次连接。
    @Override
    public void stopNestedScroll() {
        mNestedScrollingChildHelper.stopNestedScroll();
    }

    //===================共用的刷新头位移和缩放====================================
    // 所需状态和位移计算由本类完成，触摸事件及各版嵌套滚动均可直接复用。

    // 根据累计下拉距离移动刷新头。
    protected void moveSpinner(float overscrollTop) {
        float originalDragPercent = overscrollTop / mTotalDragDistance;

        float dragPercent = Math.min(1f, Math.abs(originalDragPercent));
        float extraOS = Math.abs(overscrollTop) - mTotalDragDistance;
        float slingshotDist = mCustomSlingshotDistance > 0 ? mCustomSlingshotDistance : (mUsingCustomStart ? mSpinnerOffsetEnd - mOriginalOffsetTop : mSpinnerOffsetEnd);
        float tensionSlingshotPercent = Math.max(0, Math.min(extraOS, slingshotDist * 2) / slingshotDist);
        float tensionPercent = (float) ((tensionSlingshotPercent / 4) - Math.pow((tensionSlingshotPercent / 4), 2)) * 2f;
        float extraMove = slingshotDist * tensionPercent * 2;

        int targetY = mOriginalOffsetTop + (int) ((slingshotDist * dragPercent) + extraMove);
        if (mCircleView.getVisibility() != View.VISIBLE) {
            mCircleView.setVisibility(View.VISIBLE);
        }
        if (!mScale) {
            mCircleView.setScaleX(1f);
            mCircleView.setScaleY(1f);
        }

        if (mScale) {
            setAnimationProgress(Math.min(1f, overscrollTop / mTotalDragDistance));
        }
        setTargetOffsetTopAndBottom(targetY - mCurrentTargetOffsetTop);
    }

    // 设置刷新头的缩放比例，供拖动及刷新动画共用。
    void setAnimationProgress(float progress) {
        mCircleView.setScaleX(progress);
        mCircleView.setScaleY(progress);
    }

    // 移动刷新头并同步顶部位置，避免动画与嵌套滚动各自维护一份偏移。
    void setTargetOffsetTopAndBottom(int offset) {
        mCircleView.bringToFront();
        ViewCompat.offsetTopAndBottom(mCircleView, offset);
        mCurrentTargetOffsetTop = mCircleView.getTop();
    }

    //===================由后续层完成的方法====================================

    // RefreshLayoutCover 根据下拉距离执行刷新或回弹，涉及动画、图标和业务监听。
    protected abstract void finishSpinner(float overscrollTop);

    // Base3 完成第三版回调；第一、二版转调它，以统一累计消费距离及旧版父容器兼容逻辑。
    public abstract void onNestedScroll(View target, int dxConsumed, int dyConsumed,
                                        int dxUnconsumed, int dyUnconsumed, int type, int[] consumed);
}
