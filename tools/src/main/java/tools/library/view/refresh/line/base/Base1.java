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

package tools.library.view.refresh.line.base;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;

import androidx.core.view.NestedScrollingChild;
import androidx.core.view.NestedScrollingChildHelper;
import androidx.core.view.NestedScrollingParent;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;

/**
 * 第一版嵌套滚动接口，管理滚动连接、消费距离和各版共用的状态。
 *
 * 嵌套滚动（子 -> 父）
 * 1.startNestedScroll       ->  onStartNestedScroll,onNestedScrollAccepted
 * 2.dispatchNestedPreScroll ->  onNestedPreScroll
 * 3.dispatchNestedScroll    ->  onNestedScroll
 * 4.dispatchNestedPreFling  ->  onNestedPreFling  子 View 处理 Fling 前先问父 View 是否要处理，父 View 处理了则子 View 放弃
 * 5.dispatchNestedFling     ->  onNestedFling     通知父 View 惯性滑动速度，以及子 View 是否消费；不是传递剩余滑动距离
 * 6.stopNestedScroll        ->  onStopNestedScroll
 *
 * 本类同时承担两种角色：通过 onNested... 接收内容视图的滚动通知，
 * 再通过 startNestedScroll、dispatchNested... 和 stopNestedScroll 与外层父容器协作。
 */
abstract class Base1 extends LinearLayout implements NestedScrollingParent, NestedScrollingChild {
    //===================仅 Base1 使用的属性====================================
    // 作为父容器时，记录内容视图已开始的嵌套滚动方向，供开始、停止和方向查询使用。
    private NestedScrollingParentHelper base1NestedScrollingParentHelper;

    // 接收外层父容器在预滚动阶段消费的距离；下标 0 为水平距离，1 为垂直距离，单位为像素。
    private int[] base1ParentScrollConsumed = new int[2];

    // 旧版滚动入口转调第三版时使用的消费距离数组；每次调用前清零，避免重复创建数组。
    private int[] base1NestedScrollingV1ConsumedCompat = new int[2];

    // 本次嵌套滚动中，当前剩余的有效下拉距离 比如：下拉 50px，再上推收回 20px，它就是 30px，不是总路程 70px
    protected float base1TotalDistance;

    // 刷新中逐帧换算阻力后的小数余量，与 RefreshLayoutLine 一样保留慢速拖动的不足 1px 部分。
    private float base1DragMoveRemainder;

    //===================各层共用的嵌套滚动属性====================================
    // 作为外层父容器的子视图时，管理嵌套滚动连接并转发事件；三版协议共用同一个实例。
    protected NestedScrollingChildHelper base1NestedScrollingChildHelper;

    //===================与 RefreshLayoutCover 共用的刷新属性====================================
    // 各层共用滚动状态和下拉距离，RefreshLayoutCover 负责刷新头显示及状态复位。

    //是否正在处理内容视图发起的嵌套滚动，防止原始触摸处理重复接管同一手势。
    //true： Base1，Base2，Base3 正在滑动
    //false：Base1，Base2，Base3 滑动停止
    protected boolean base1IsScroll;


    public Base1(Context context, AttributeSet attrs) {
        super(context, attrs);
        initNestedScrolling(this);
    }

    private ViewGroup viewGroup;

    public void initNestedScrolling(ViewGroup viewGroup) {
        this.viewGroup = viewGroup;
        base1NestedScrollingParentHelper = new NestedScrollingParentHelper(viewGroup);
        base1NestedScrollingChildHelper = new NestedScrollingChildHelper(viewGroup);
        //true 启用联动
        setNestedScrollingEnabled(true);
    }
    //##==========================NestedScrollingParent 开始=======================
    // 作为内容视图的父容器，接收内容视图发起的嵌套滚动。
    // 方法按开始、接受、预滚动、滚动、预惯性、惯性、停止、方向查询排列。

    //在此可以判断参数target是哪一个子view以及滚动的方向，然后决定是否要配合其进行嵌套滚动
    //返回true 表示要配合子view做出响应
    //本类在允许刷新、控件已启用，且包含垂直方向时接收滚动；刷新中也可收放刷新头。
    @Override
    public boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) {
        return isRefreshOpen() && viewGroup.isEnabled()
                && (nestedScrollAxes & ViewCompat.SCROLL_AXIS_VERTICAL) != 0;
    }

    // 由具体容器返回手势刷新开关，本类只查询，不保存开关状态。
    protected abstract boolean isRefreshOpen();

    // 由具体容器返回当前刷新状态，本类只查询，不保存刷新状态。
    protected abstract boolean isRefreshing();

    // 返回当前刷新头对应的有效下拉距离，单位为 px；由具体容器换算拖动阻力。
    protected abstract float getPullDistance();

    // 具体容器提供拖动阻力，用于刷新中逐帧换算收放距离。
    protected abstract float getDragCoefficient();

    // 内容是否还能向上滚动；第一版预滚动和第三版剩余距离处理共用此判断。
    public abstract boolean canChildScrollUp();

    /**
     * 是嵌套滑动的「初始化回调」，在 onStartNestedScroll 返回 true 后触发，核心做状态初始化；
     * 不是处理滑动事件，而是初始化状态。
     * 本类记录滚动方向、初始化当前有效下拉距离、标记滚动开始，并向外层父容器发起嵌套滚动。
     *
     * @param child  父 View 的直接子 View，不一定是 target 的直接父级。
     *               比如 ParentLayout -> ChildLayout -> RecyclerView，child 是 ChildLayout，target 是 RecyclerView；
     *               如果是 ParentLayout -> RecyclerView，那么 child 和 target 是同一个 View。
     * @param target 实际触发嵌套滑动的子 View，比如 RecyclerView、NestedScrollView。
     * @param axes   表示嵌套滑动的方向轴（二进制位标识）：
     *               ViewCompat.SCROLL_AXIS_HORIZONTAL 为水平方向，ViewCompat.SCROLL_AXIS_VERTICAL 为垂直方向。
     */
    @Override
    public void onNestedScrollAccepted(View child, View target, int axes) {
        base1NestedScrollingParentHelper.onNestedScrollAccepted(child, target, axes);
        startNestedScroll(axes & ViewCompat.SCROLL_AXIS_VERTICAL);
        // 刷新中从当前展开位置继续收放，避免新手势清零后无法上推或下拉时突然跳动。
        base1TotalDistance = isRefreshing() ? getPullDistance() : 0;
        base1DragMoveRemainder = 0;
        base1IsScroll = true;
    }

    //先于child滚动
    //在子视图消费滚动之前调用
    //做出相应的处理把处理完后的结果通过 consumed 传给子 view。
    //前3个为输入参数，最后一个是输出参数；dy 正数：子 View 内容向上滚动；负数：子 View 内容向下滚动。
    //刷新中与 RefreshLayoutLine 一致，在预滚动阶段优先收放刷新头。
    //参与收放时消费完整 dy，即使本次到达高度边界，也不让内容视图在同一帧额外滚动。
    //未刷新时优先收回已拉出的刷新头，再将剩余距离交给外层父容器。
    //consumed[0]、consumed[1] 分别记录本次消费的水平、垂直距离，单位为像素。
    @Override
    public void onNestedPreScroll(View target, int dx, int dy, int[] consumed) {
        if (isRefreshOpen() && isRefreshing()) {
            // 接收手势后，惯性动画可能仍改变高度，以上推这一帧的实际展开距离为准。
            if ((dy > 0 && getPullDistance() > 0) || (dy < 0 && !canChildScrollUp())) {
                // 按本帧位移取整并保留余量，避免直接截断总高度导致上推 1px 就少显示 1px。
                float coefficient = getDragCoefficient();
                float move = dy * coefficient + base1DragMoveRemainder;
                int pixels = (int) move;
                base1DragMoveRemainder = move - pixels;
                base1TotalDistance = Math.max(0, getPullDistance() - pixels / coefficient);
                moveSpinner(base1TotalDistance);
                consumed[1] = dy;
            }
        } else if (isRefreshOpen() && dy > 0 && base1TotalDistance > 0) {
            float distance = Math.min(dy, base1TotalDistance);
            consumed[1] = (int) distance;
            base1TotalDistance -= distance;
            moveSpinner(base1TotalDistance);
        }

        // 先处理本层刷新头，再将剩余距离交给外层父容器。
        int[] parentConsumed = base1ParentScrollConsumed;
        if (dispatchNestedPreScroll(dx - consumed[0], dy - consumed[1], parentConsumed, null)) {
            consumed[0] += parentConsumed[0];
            consumed[1] += parentConsumed[1];
        }
    }

    //后于child滚动
    //接收内容视图滚动后的已消费、未消费距离，转交第三版方法统一处理。
    //dxConsumed、dyConsumed 为子 View 已消费的距离，dxUnconsumed、dyUnconsumed 为剩余未消费的距离。
    @Override
    public void onNestedScroll(View target, int dxConsumed, int dyConsumed,
                               int dxUnconsumed, int dyUnconsumed) {
        base1NestedScrollingV1ConsumedCompat[0] = 0;
        base1NestedScrollingV1ConsumedCompat[1] = 0;
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, ViewCompat.TYPE_TOUCH, base1NestedScrollingV1ConsumedCompat);
    }

    /**
     * 在子 View 处理惯性滑动之前调用，刷新头可见时先尝试收放，再询问外层父容器。
     *
     * @param target    触发 fling 事件的子 View，比如 RecyclerView、NestedScrollView。
     * @param velocityX 水平方向的 fling 速度（单位：像素 / 秒）。
     * @param velocityY 垂直方向的 fling 速度（单位：像素 / 秒）。
     *                  正数：子 View 内容向上滚动；负数：子 View 内容向下滚动。
     * @return 返回 true 表示刷新头或外层父容器已处理，子 View 不再处理。
     */
    @Override
    public boolean onNestedPreFling(View target, float velocityX, float velocityY) {
        if (getPullDistance() > 0 && flingSpinner(velocityY)) {
            return true;
        }
        return dispatchNestedPreFling(velocityX, velocityY);
    }

    /**
     * 子 View 未消费惯性滑动时，先尝试收放刷新头，再向外层父容器转发。
     *
     * @param target    触发 fling 事件的子 View，比如 RecyclerView、NestedScrollView。
     * @param velocityX 水平方向的 fling 速度（单位：像素 / 秒）。
     * @param velocityY 垂直方向的 fling 速度（单位：像素 / 秒）。
     *                  正数：子 View 内容向上滚动；负数：子 View 内容向下滚动。
     * @param consumed  true 表示子 View 消费了此次 fling；false 表示未消费，不代表剩余滑动距离。
     * @return 返回 true 表示刷新头或外层父容器消费了此次 fling。
     */
    @Override
    public boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) {
        if (!consumed && flingSpinner(velocityY)) {
            return true;
        }
        return dispatchNestedFling(velocityX, velocityY, consumed);
    }

    //本次滑动结束
    //根据下拉距离触发刷新或回弹，并结束与外层父容器的嵌套滚动。
    @Override
    public void onStopNestedScroll(View target) {
        base1NestedScrollingParentHelper.onStopNestedScroll(target);
        base1IsScroll = false;
        base1DragMoveRemainder = 0;
        if (base1TotalDistance > 0) {
            finishSpinner(base1TotalDistance);
            base1TotalDistance = 0;
        }
        stopNestedScroll();
    }

    // 返回当前已接收的嵌套滚动方向，可包含水平和垂直方向。
    @Override
    public int getNestedScrollAxes() {
        return base1NestedScrollingParentHelper.getNestedScrollAxes();
    }

    //##==========================NestedScrollingParent 结束=======================

    //##==========================NestedScrollingChild 开始=======================
    // 本容器同时作为外层父容器的子视图，向外层传递滚动和惯性滑动。
    // 方法按开关、开始、连接查询、预滚动、滚动、预惯性、惯性、停止排列。

    // 开启或关闭本容器向外层父容器发起嵌套滚动的能力。
    @Override
    public void setNestedScrollingEnabled(boolean enabled) {
        base1NestedScrollingChildHelper.setNestedScrollingEnabled(enabled);
    }

    // 查询本容器是否开启嵌套滚动能力。
    @Override
    public boolean isNestedScrollingEnabled() {
        return base1NestedScrollingChildHelper.isNestedScrollingEnabled();
    }

    // 按指定方向寻找并连接愿意接收嵌套滚动的外层父容器。
    @Override
    public boolean startNestedScroll(int axes) {
        return base1NestedScrollingChildHelper.startNestedScroll(axes);
    }

    // 查询当前是否已连接接收嵌套滚动的外层父容器。
    @Override
    public boolean hasNestedScrollingParent() {
        return base1NestedScrollingChildHelper.hasNestedScrollingParent();
    }

    // 滚动前询问外层父容器要消费多少距离，结果写入 consumed 数组。
    @Override
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow) {
        return base1NestedScrollingChildHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow);
    }

    // 将滚动后的已消费、未消费距离传给外层父容器。
    // offsetInWindow 用于接收回调前后本容器在窗口中的位置变化。
    @Override
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed,
                                        int dyUnconsumed, int[] offsetInWindow) {
        return base1NestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed,
                dxUnconsumed, dyUnconsumed, offsetInWindow);
    }

    // 惯性滑动开始前询问外层父容器是否优先消费，返回 true 表示已消费。
    @Override
    public boolean dispatchNestedPreFling(float velocityX, float velocityY) {
        //子 View 处理 Fling 前先问父 View 是否要处理，父 View 处理了则子 View 放弃。
        return base1NestedScrollingChildHelper.dispatchNestedPreFling(velocityX, velocityY);
    }

    // 向外层父容器传递惯性滑动速度，以及本层是否已消费的状态。
    @Override
    public boolean dispatchNestedFling(float velocityX, float velocityY, boolean consumed) {
        return base1NestedScrollingChildHelper.dispatchNestedFling(velocityX, velocityY, consumed);
    }

    // 通知外层父容器结束嵌套滚动，并解除本次连接。
    @Override
    public void stopNestedScroll() {
        base1NestedScrollingChildHelper.stopNestedScroll();
    }
    //##==========================NestedScrollingChild 结束=======================

    //===================嵌套滚动兼容入口====================================
    // Base3 完成第三版回调；第一、二版转调它，以统一累计消费距离及旧版父容器兼容逻辑。
    public abstract void onNestedScroll(View target, int dxConsumed, int dyConsumed,
                                        int dxUnconsumed, int dyUnconsumed, int type, int[] consumed);

    //===================共用刷新状态复位====================================
    // 清除嵌套滚动标记和当前有效下拉距离。
    protected void reset() {
        base1IsScroll = false;
        base1TotalDistance = 0;
        base1DragMoveRemainder = 0;
    }

    //===================刷新流程入口，由具体容器实现====================================
    //只要指定了刷新目标、刷新开关开启、控件启用，即使 onInterceptTouchEvent() 不接管
    //RecyclerView / NestedScrollView 到顶后重新下拉
    //  → 子视图继续处理手势
    //  → 发起嵌套滚动，父类接受
    //  → 子视图无法消费下拉距离
    //  → Base3 处理剩余距离
    //  → 调用 moveSpinner() 拉出刷新头

    //RecyclerView 先滚动
    //  → 到达顶部，无法继续消费下拉距离
    //  → 剩余距离先交给外层父容器
    //  → 仍有剩余，才调用 moveSpinner() 拉出刷新头
    //例如本次下拉 20px，列表回到顶部用了 15px，外层没有消费，剩下的 5px 就用于拉出刷新头


    // 下拉或向上收回时，多次调用，根据当前有效下拉距离移动刷新头，不触发业务刷新。
    //moveSpinner(20);  // 拉出一点
    //moveSpinner(80);  // 继续拉出
    //moveSpinner(40);  // 往回收了一部分

    // pullDistance 为当前有效下拉距离，单位为 px，值 >= 0；不是手势经过的总路程。
    //向下拉：距离增大，例如 10 → 20 → 30。
    //向上收回：距离减小，例如 30 → 20 → 10 → 0。
    protected abstract void moveSpinner(float pullDistance);

    // 松手或嵌套滚动结束时	根据结束时的距离，决定刷新还是回弹
    //嵌套滚动结束且 base1TotalDistance > 0 时回调。

    // pullDistance 为结束时剩余的有效下拉距离，单位为 px，值 >= 0；不是手势经过的总路程。
    //向下拉：距离增大，例如 10 → 20 → 30。
    //向上收回：距离减小，例如 30 → 20 → 10 → 0。
    //结束时按剩余距离判断刷新或回弹，不按曾经拉到的最大距离判断。
    protected abstract void finishSpinner(float pullDistance);

    // 刷新中根据惯性方向收放刷新头；velocityY > 0 收起，< 0 展开，返回是否消费。
    // 具体容器负责判断刷新状态和执行动画，本类只转交惯性速度。
    protected abstract boolean flingSpinner(float velocityY);

}
