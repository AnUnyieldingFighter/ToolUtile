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
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.NestedScrollingChild3;
import androidx.core.view.NestedScrollingParent3;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ListViewCompat;

/** 第三版嵌套滚动接口：累计消费距离、兼容旧版父容器，并判断内容是否到顶。 */
abstract class Base3 extends Base2 implements NestedScrollingParent3, NestedScrollingChild3 {
    //===================仅 Base3 使用的属性====================================
    // 记录外层父容器处理滚动前后，本容器在窗口中的位置变化。
    private final int[] mParentOffsetInWindow = new int[2];

    public Base3(Context context) {
        super(context);
    }

    public Base3(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public Base3(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public Base3(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    //===================NestedScrollingParent3 中的方法===============================================
    // 作为内容视图的父容器，接收内容视图发起的嵌套滚动。
    // 第三版在第二版基础上增加 consumed 数组，供沿途父容器累计消费的距离。
    // 第一、二版的接口方法分别继承自 Base1、Base2，本组只实现第三版新增的回调。
    // 沿用前两版的排列顺序；本组只新增“滚动”回调，其他阶段使用继承的方法。

    // 先让外层父容器消费，剩余下拉距离再用于移动刷新头；仅处理触摸滚动。
    // target 为实际发起滚动的内容视图；type 为滚动类型，仅处理 TYPE_TOUCH。
    // dxConsumed、dyConsumed 为内容视图已消费的距离，dxUnconsumed、dyUnconsumed 为剩余距离。
    // consumed[0]、consumed[1] 为累计消费的水平、垂直距离，本层需在原值上追加。
    @Override
    public void onNestedScroll(@NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, @ViewCompat.NestedScrollType int type, @NonNull int[] consumed) {
        if (type != ViewCompat.TYPE_TOUCH) {
            return;
        }

        // 通过消费距离的增量，计算外层父容器消费后剩余的垂直距离。
        int consumedBeforeParents = consumed[1];
        dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, mParentOffsetInWindow, type, consumed);
        int consumedByParents = consumed[1] - consumedBeforeParents;
        int unconsumedAfterParents = dyUnconsumed - consumedByParents;

        // 兼容旧版父容器：剩余距离为零时，沿用窗口位置偏移来估算可用于下拉的距离。
        // 旧版协议无法准确报告实际消费量，不能仅凭 consumed 判断距离已被全部消费。
        int remainingDistanceToScroll;
        if (unconsumedAfterParents == 0) {
            remainingDistanceToScroll = dyUnconsumed + mParentOffsetInWindow[1];
        } else {
            remainingDistanceToScroll = unconsumedAfterParents;
        }

        // 内容视图已不能继续向上滚动时，才将剩余下拉距离累计到刷新头。
        if (remainingDistanceToScroll < 0 && !canChildScrollUp()) {
            mTotalUnconsumed += Math.abs(remainingDistanceToScroll);
            moveSpinner(mTotalUnconsumed);

            // 将本层消费的剩余距离追加到累计结果中。
            consumed[1] += unconsumedAfterParents;
        }
    }



    //===================NestedScrollingChild3 中的方法=====================================
    // 本容器同时作为外层父容器的子视图，向外层传递滚动。
    // 第三版通过 consumed 数组接收外层父容器追加的消费距离。
    // 仅转发 TYPE_TOUCH 类型，TYPE_NON_TOUCH 类型不转发。
    // 本组只新增“滚动转发”方法，开始、查询、预滚动和停止方法沿用 Base1、Base2。

    // 将触摸滚动的已消费、未消费距离传给外层父容器，消费结果累计到 consumed。
    // consumed[0]、consumed[1] 分别为累计消费的水平、垂直距离，调用前保留已有值。
    // offsetInWindow 用于接收回调前后本容器在窗口中的位置变化。
    @Override
    public void dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, @Nullable int[] offsetInWindow, @ViewCompat.NestedScrollType int type, @NonNull int[] consumed) {
        if (type == ViewCompat.TYPE_TOUCH) {
            mNestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type, consumed);
        }
    }

    //===================内容视图的滚动能力判断====================================
    // 默认判断在本类完成，具体容器可重写以支持自定义滚动判断。

    // 判断内容视图是否还能向上滚动，避免在内容尚未到顶部时拉出刷新头。
    public boolean canChildScrollUp() {
        if (mTarget instanceof ListView) {
            return ListViewCompat.canScrollList((ListView) mTarget, -1);
        }
        return mTarget != null && mTarget.canScrollVertically(-1);
    }
}
