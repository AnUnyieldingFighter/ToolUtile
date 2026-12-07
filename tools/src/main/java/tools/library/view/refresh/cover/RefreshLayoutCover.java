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
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Transformation;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.lib.tools.R;

import tools.library.view.refresh.listener.OnRefreshListener;

/**
 * 刷新头覆盖内容的下拉刷新容器，负责布局、触摸、刷新动画和业务回调。
 */
public class RefreshLayoutCover extends Base3 {

    //===================配置与状态属性===============================================
    // 日志标识，用于输出触摸点无效等异常信息。
    private final String LOG_TAG = RefreshLayoutCover.class.getSimpleName();

    // 无效触摸点编号，表示当前没有正在跟踪的手指。
    private final int INVALID_POINTER = -1;

    // 手指移动距离换算为下拉距离的比例；0.5 表示按手指移动距离的一半计算。
    private final float DRAG_RATE = .5f;

    // 刷新头移动到刷新停留位置或回到初始位置的动画时长，单位为毫秒。
    private final int OFFSET_ANIMATION_DURATION = 200;

    // 刷新结束后，刷新头缩小消失的动画时长，单位为毫秒。
    private final int SCALE_DOWN_DURATION = 150;

    // 系统提供的最小拖动识别距离，超过后才开始处理下拉，单位为像素。
    private final int mTouchSlop;

    // 位移动画的减速插值器，使刷新头先快后慢地到达目标位置。
    private final DecelerateInterpolator mDecelerateInterpolator = new DecelerateInterpolator(2f);

    // 对外刷新监听器；手势触发且刷新头到位后调用，主动刷新不调用，可为空。
    private OnRefreshListener mListener;

    // 外部指定的主滚动视图，用于筛选嵌套滚动和判断内容是否到顶；不负责该视图的布局。
    private View mTargetView;

    // 手势刷新开关，默认开启；关闭后仍可通过 setRefreshing(true) 主动显示刷新状态。
    private boolean mRefreshOpen = true;

    // 当前是否处于刷新状态；刷新期间不再接收新的下拉刷新手势。
    private boolean mRefreshing;

    // 手指按下时的纵坐标，单位为像素；切换手指时修正，保持拖动距离连续。
    private float mInitialDownY;

    // 扣除最小拖动识别距离后的起始纵坐标，用于计算有效下拉距离，单位为像素。
    private float mInitialMotionY;

    // 是否已超过拖动识别距离并进入下拉状态，供触摸拦截和松手判断使用。
    private boolean mIsBeingDragged;

    // 当前跟踪的手指编号，不是触摸点数组下标；该手指抬起后切换，结束时置为无效编号。
    private int mActivePointerId = INVALID_POINTER;

    // ivLoadData 显示加载中的 GIF，ivLoadLogo 显示未刷新时的静态图标，两者切换显示。
    private ImageView ivLoadData, ivLoadLogo;

    // 内部刷新头视图，供拖动位移和刷新动画使用。
    private View mCircleView;

    // 触发刷新的下拉阈值，也是刷新头从初始位置到刷新停留位置的距离，单位为像素。
    private int mTotalDragDistance;

    // 刷新头初始顶部相对容器顶部的位置，通常为负的刷新头高度，使其隐藏在容器上方。
    private int mOriginalOffsetTop;

    // 刷新头当前顶部相对容器顶部的位置；每次位移后同步，用于后续拖动、布局和动画。
    private int mCurrentTargetOffsetTop;

    //===================构造方法===============================================
    public RefreshLayoutCover(@NonNull Context context) {
        this(context, null);
    }

    /**
     * 初始化刷新头，默认下拉阈值为 64dp，起始位置在容器上方。
     */
    public RefreshLayoutCover(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mTotalDragDistance = (int) (64 * getResources().getDisplayMetrics().density);
        mOriginalOffsetTop = -getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);

        createProgressView();
        setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCircleView.getTop());

        TypedArray attributes = context.obtainStyledAttributes(attrs, new int[]{android.R.attr.enabled});
        setEnabled(attributes.getBoolean(0, true));
        attributes.recycle();
    }

    //===================刷新目标、开关与监听===============================================

    /**
     * 指定参与刷新的列表；未指定目标时不处理手势刷新。
     */
    public void setRecyclerViewTag(@Nullable RecyclerView target) {
        mTargetView = target;
    }

    /**
     * 指定参与刷新的滚动容器，可位于内容布局内部。
     */
    public void setScrollViewTag(@Nullable NestedScrollView target) {
        mTargetView = target;
    }

    /**
     * 开启或关闭手势刷新，不影响 setRefreshing(true) 主动显示刷新头。
     */
    public void setRefreshOpen(boolean open) {
        mRefreshOpen = open;
    }

    // 向父类提供当前的手势刷新开关状态。
    @Override
    protected boolean isRefreshOpen() {
        return mRefreshOpen;
    }

    /**
     * 设置手势刷新回调，传入空值可移除监听。
     */
    public void setOnRefreshListener(@Nullable OnRefreshListener listener) {
        mListener = listener;
    }

    //===================启用状态与生命周期===============================================
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            reset();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        reset();
    }

    //===================刷新头创建、显示与布局===============================================
    private void createProgressView() {
        mCircleView = LayoutInflater.from(getContext()).inflate(R.layout.tools_view_refresh, this, false);
        ivLoadData = mCircleView.findViewById(R.id.tools_refresh_animation);
        ivLoadLogo = mCircleView.findViewById(R.id.tools_refresh_logo);
        Glide.with(this).asGif().load(R.drawable.tools_refresh_loading).into(ivLoadData);
        showLoading(false);
        mCircleView.setVisibility(View.GONE);
        addView(mCircleView);
    }

    @Override
    public void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int contentWidth = getMeasuredWidth() - getPaddingLeft() - getPaddingRight();
        int contentWidthSpec = MeasureSpec.makeMeasureSpec(contentWidth, MeasureSpec.EXACTLY);
        // 刷新头初始为 GONE，仍需显式测量，保证第一次下拉时尺寸正确。
        mCircleView.measure(contentWidthSpec,
                MeasureSpec.makeMeasureSpec(-mOriginalOffsetTop, MeasureSpec.EXACTLY));
    }

    // 内容保持原位，刷新头按顶部偏移独立布局。
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int headerLeft = (getMeasuredWidth() - mCircleView.getMeasuredWidth()) / 2;
        mCircleView.layout(headerLeft, mCurrentTargetOffsetTop,
                headerLeft + mCircleView.getMeasuredWidth(),
                mCurrentTargetOffsetTop + mCircleView.getMeasuredHeight());
    }

    /**
     * 加载时显示 GIF，其他时候显示静态图标。
     */
    private void showLoading(boolean loading) {
        ivLoadData.setVisibility(loading ? View.VISIBLE : View.GONE);
        ivLoadLogo.setVisibility(loading ? View.GONE : View.VISIBLE);
    }

    //===================刷新目标与滚动能力判断===============================================
    // 只接收指定目标发起的滚动，不随嵌套滚动回调替换目标。
    @Override
    public boolean onStartNestedScroll(View child, View target, int axes) {
        return mTargetView != null && target == mTargetView
                && super.onStartNestedScroll(child, target, axes);
    }

    @Override
    public boolean canChildScrollUp() {
        return mTargetView != null && mTargetView.canScrollVertically(-1);
    }

    //===================原始触摸事件与手势识别  判断要不要接管手势 true 接管===============================================
    //1.Base1，Base2，Base3 正在滑动 时不会接管
    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (mTargetView == null || !mRefreshOpen || !isEnabled() || canChildScrollUp()
                || mRefreshing || base1IsScroll) {
            return false;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mCircleView.clearAnimation();
                setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCurrentTargetOffsetTop);
                mActivePointerId = event.getPointerId(0);
                mInitialDownY = event.getY(0);
                mIsBeingDragged = false;
                break;
            case MotionEvent.ACTION_MOVE:
                int pointerIndex = event.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    return false;
                }
                startDragging(event.getY(pointerIndex));
                break;
            case MotionEvent.ACTION_POINTER_UP:
                onSecondaryPointerUp(event);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mIsBeingDragged = false;
                mActivePointerId = INVALID_POINTER;
                break;
        }
        return mIsBeingDragged;
    }
    //=================== 接管手势之后 在这里识别下拉,回弹 等===============================================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (mTargetView == null || !mRefreshOpen || !isEnabled() || canChildScrollUp()
                || mRefreshing || base1IsScroll) {
            return false;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mCircleView.clearAnimation();
                mActivePointerId = event.getPointerId(0);
                mInitialDownY = event.getY(0);
                mIsBeingDragged = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                int pointerIndex = event.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    Log.e(LOG_TAG, "Invalid active pointer during drag.");
                    return false;
                }
                float y = event.getY(pointerIndex);
                startDragging(y);
                if (mIsBeingDragged) {
                    float distance = (y - mInitialMotionY) * DRAG_RATE;
                    if (distance <= 0) {
                        return false;
                    }
                    // 防止外层父容器中途接管下拉手势。
                    getParent().requestDisallowInterceptTouchEvent(true);
                    moveSpinner(distance);
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_UP:
                onSecondaryPointerUp(event);
                break;
            case MotionEvent.ACTION_UP: {
                int pointerIndex = event.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    return false;
                }
                if (mIsBeingDragged) {
                    float distance = Math.max(0, (event.getY(pointerIndex) - mInitialMotionY) * DRAG_RATE);
                    finishSpinner(distance);
                }
                mIsBeingDragged = false;
                mActivePointerId = INVALID_POINTER;
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                reset();
                return false;
        }
        return true;
    }

    private void startDragging(float y) {
        if (!mIsBeingDragged && y - mInitialDownY > mTouchSlop) {
            mInitialMotionY = mInitialDownY + mTouchSlop;
            mIsBeingDragged = true;
        }
    }

    // 始终跟踪同一手指；它抬起后切换到另一手指，并保持下拉距离连续。
    private void onSecondaryPointerUp(MotionEvent event) {
        int oldIndex = event.getActionIndex();
        if (event.getPointerId(oldIndex) == mActivePointerId) {
            int newIndex = oldIndex == 0 ? 1 : 0;
            float deltaY = event.getY(newIndex) - event.getY(oldIndex);
            mInitialDownY += deltaY;
            mInitialMotionY += deltaY;
            mActivePointerId = event.getPointerId(newIndex);
        }
    }

    //===================刷新流程：下拉显示===============================================
    // 原始触摸与嵌套滚动都从这里更新刷新头，统一距离计算和显示方式。
    // pullDistance 为当前有效下拉距离，单位为 px，值 >= 0；不是单次增量或手势经过的总路程，也不通过正负表示方向。
    // 向下拉时距离增大，向上收回时距离减小至 0；方向由触摸或嵌套滚动处理，此处只根据距离更新位置。
    // 原始触摸传入扣除识别距离并乘以 DRAG_RATE 后的距离，嵌套滚动传入当前有效下拉距离，上推时扣减。
    // 此距离用于计算刷新头位置，经过阻力换算后不一定等于刷新头的实际位移。
    @Override
    protected void moveSpinner(float pullDistance) {
        float dragPercent = Math.min(1f, pullDistance / mTotalDragDistance);
        // 超过阈值后逐渐增加阻力，最多额外拉出一个刷新距离。
        float extraDistance = Math.max(0, pullDistance - mTotalDragDistance);
        float tension = Math.min(extraDistance / mTotalDragDistance, 2f) / 4f;
        float extraMove = mTotalDragDistance * (tension - tension * tension) * 4f;
        int targetY = mOriginalOffsetTop + (int) (mTotalDragDistance * dragPercent + extraMove);

        mCircleView.setVisibility(View.VISIBLE);
        setAnimationProgress(1f);
        setTargetOffsetTopAndBottom(targetY - mCurrentTargetOffsetTop);
    }

    //===================刷新流程：松手判断===============================================
    // 超过阈值则停留并通知刷新，否则回到初始位置并隐藏。
    // pullDistance 为松手或嵌套滚动结束时剩余的有效下拉距离，单位为 px，值 >= 0；不是手势经过的总路程。
    //向下拉：距离增大，例如 10 → 20 → 30。
    //向上收回：距离减小，例如 30 → 20 → 10 → 0。
    //结束时按剩余距离判断刷新或回弹，不按曾经拉到的最大距离判断。
    @Override
    protected void finishSpinner(float pullDistance) {
        mRefreshing = pullDistance > mTotalDragDistance;
        if (mRefreshing) {
            showLoading(true);
            animateOffsetToPosition(mOriginalOffsetTop + mTotalDragDistance, mRefreshListener);
        } else {
            // 未达到阈值，回到初始位置后直接隐藏并复位。
            animateOffsetToPosition(mOriginalOffsetTop, mResetListener);
        }
    }

    //===================刷新流程：刷新完成与复位===============================================

    /**
     * 主动显示刷新状态，不触发业务回调；刷新完成后传入 false。
     */
    public void setRefreshing(boolean refreshing) {
        if (mRefreshing == refreshing) {
            return;
        }
        mRefreshing = refreshing;
        mCircleView.clearAnimation();
        if (refreshing) {
            mCircleView.setVisibility(View.VISIBLE);
            setAnimationProgress(1f);
            showLoading(true);
            int targetTop = mOriginalOffsetTop + mTotalDragDistance;
            setTargetOffsetTopAndBottom(targetTop - mCurrentTargetOffsetTop);
        } else {
            startScaleDownAnimation();
        }
    }

    /**
     * 返回当前是否处于刷新状态。
     */
    @Override
    public boolean isRefreshing() {
        return mRefreshing;
    }

    // 刷新完成、回弹结束、手势取消或离开窗口时，统一清理状态和恢复刷新头。

    public void reset() {
        mRefreshing = false;
        super.reset();
        mIsBeingDragged = false;
        mActivePointerId = INVALID_POINTER;
        // 父类构造过程中也可能调用 setEnabled，此时刷新头尚未创建。
        if (mCircleView == null) {
            return;
        }
        stopNestedScroll();
        mCircleView.clearAnimation();
        mCircleView.setVisibility(View.GONE);
        showLoading(false);
        setAnimationProgress(1f);
        setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCurrentTargetOffsetTop);
    }

    //===================刷新流程：动画与位置更新===============================================
    // 刷新到位与取消回位共用同一段位移动画，通过监听器决定结束后的动作。
    private void animateOffsetToPosition(int targetTop, Animation.AnimationListener listener) {
        int from = mCurrentTargetOffsetTop;
        Animation animation = new Animation() {
            @Override
            protected void applyTransformation(float progress, Transformation transformation) {
                int top = from + (int) ((targetTop - from) * progress);
                setTargetOffsetTopAndBottom(top - mCurrentTargetOffsetTop);
            }
        };
        animation.setDuration(OFFSET_ANIMATION_DURATION);
        animation.setInterpolator(mDecelerateInterpolator);
        animation.setAnimationListener(listener);
        mCircleView.clearAnimation();
        mCircleView.startAnimation(animation);
    }

    private void startScaleDownAnimation() {
        Animation animation = new Animation() {
            @Override
            protected void applyTransformation(float progress, Transformation transformation) {
                setAnimationProgress(1f - progress);
            }
        };
        animation.setDuration(SCALE_DOWN_DURATION);
        animation.setAnimationListener(mResetListener);
        mCircleView.startAnimation(animation);
    }

    // 设置刷新头的缩放比例，供拖动及刷新动画共用。
    private void setAnimationProgress(float progress) {
        mCircleView.setScaleX(progress);
        mCircleView.setScaleY(progress);
    }

    // 移动刷新头并同步顶部位置，避免动画与嵌套滚动各自维护一份偏移。
    private void setTargetOffsetTopAndBottom(int offset) {
        mCircleView.bringToFront();
        ViewCompat.offsetTopAndBottom(mCircleView, offset);
        mCurrentTargetOffsetTop = mCircleView.getTop();
    }

    //===================动画监听器===============================================
    // 手势触发的到位动画监听器；动画结束且仍在刷新时通知业务层，主动刷新不使用它。
    private final Animation.AnimationListener mRefreshListener = new Animation.AnimationListener() {
        @Override
        public void onAnimationStart(Animation animation) {
        }

        @Override
        public void onAnimationRepeat(Animation animation) {
        }

        @Override
        public void onAnimationEnd(Animation animation) {
            if (mRefreshing && mListener != null) {
                mListener.onRefresh();
            }
        }
    };

    // 取消刷新后的回位动画、刷新结束后的缩小动画共用；结束且未在刷新时隐藏刷新头并复位。
    private final Animation.AnimationListener mResetListener = new Animation.AnimationListener() {
        @Override
        public void onAnimationStart(Animation animation) {
        }

        @Override
        public void onAnimationRepeat(Animation animation) {
        }

        @Override
        public void onAnimationEnd(Animation animation) {
            if (!mRefreshing) {
                reset();
            }
        }
    };
}
