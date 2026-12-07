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

import androidx.core.view.NestedScrollingChild2;
import androidx.core.view.NestedScrollingParent2;
import androidx.core.view.ViewCompat;

/** 第二版嵌套滚动接口：筛选滚动类型，复用 Base1 的状态和第一版处理。 */
abstract class Base2 extends Base1 implements NestedScrollingParent2, NestedScrollingChild2 {
    //===================仅 Base2 使用的属性====================================
    // 第二版回调转调第三版时使用，本类自行创建和复用。
    private final int[] mNestedScrollingV2ConsumedCompat = new int[2];

    public Base2(Context context) {
        super(context);
    }

    public Base2(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public Base2(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public Base2(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    //===================NestedScrollingParent2 中的方法===============================================
    // 作为内容视图的父容器，接收内容视图发起的嵌套滚动。
    // 第二版在第一版基础上增加 type 参数：TYPE_TOUCH 为触摸滚动，TYPE_NON_TOUCH 为惯性等非触摸滚动。
    // 本容器仅接收触摸滚动；第一版的接口方法继承自 Base1。
    // 与 Base1 保持相同顺序：开始、接受、预滚动、滚动、停止。

    // 触摸滚动沿用第一版的接收条件，非触摸滚动直接拒绝。
    // child 为本容器的直接子视图，target 为实际发起滚动的内容视图，axes 为滚动方向。
    @Override
    public boolean onStartNestedScroll(View child, View target, int axes, int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            return onStartNestedScroll(child, target, axes);
        } else {
            return false;
        }
    }

    // 接收触摸滚动时，调用第一版方法记录目标视图并初始化滚动状态。
    @Override
    public void onNestedScrollAccepted(View child, View target, int axes, int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedScrollAccepted(child, target, axes);
        }
    }

    // 触摸滚动前，沿用第一版方法收回刷新头并向外层转发剩余距离。
    // consumed[0]、consumed[1] 分别记录本次消费的水平、垂直距离。
    @Override
    public void onNestedPreScroll(View target, int dx, int dy, int[] consumed, int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedPreScroll(target, dx, dy, consumed);
        }
    }

    // 将滚动距离和类型转交原有第三版方法，复用兼容数组记录消费距离。
    // dxConsumed、dyConsumed 为内容视图已消费的距离，dxUnconsumed、dyUnconsumed 为剩余距离。
    @Override
    public void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int type) {
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type, mNestedScrollingV2ConsumedCompat);
    }

    // 触摸滚动结束时，调用第一版方法完成刷新或回弹并结束嵌套滚动。
    @Override
    public void onStopNestedScroll(View target, int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onStopNestedScroll(target);
        }
    }



    //===================NestedScrollingChild2 中的方法=====================================
    // 本容器同时作为外层父容器的子视图，向外层传递滚动。
    // 仅转发 TYPE_TOUCH 类型；TYPE_NON_TOUCH 类型不建立连接，也不转发距离。
    // 与 Base1 保持相同顺序：开始、连接查询、预滚动、滚动、停止。

    // 仅为触摸滚动寻找并连接外层父容器。
    @Override
    public boolean startNestedScroll(int axes, int type) {
        return type == ViewCompat.TYPE_TOUCH && startNestedScroll(axes);
    }

    // 查询触摸滚动是否已连接外层父容器，其他类型返回 false。
    @Override
    public boolean hasNestedScrollingParent(int type) {
        return type == ViewCompat.TYPE_TOUCH && hasNestedScrollingParent();
    }

    // 触摸滚动前询问外层父容器消费的距离，结果写入 consumed 数组。
    // consumed[0]、consumed[1] 分别为水平、垂直消费距离；返回 true 表示外层消费了距离。
    @Override
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow, int type) {
        return type == ViewCompat.TYPE_TOUCH && dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow);
    }

    // 将触摸滚动后的已消费、未消费距离转发给外层父容器。
    // offsetInWindow 用于接收回调前后本容器在窗口中的位置变化。
    @Override
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offsetInWindow, int type) {
        return type == ViewCompat.TYPE_TOUCH && mNestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type);
    }

    // 仅在触摸滚动结束时，通知外层父容器并解除连接。
    @Override
    public void stopNestedScroll(int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            stopNestedScroll();
        }
    }
}
