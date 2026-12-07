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
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.Animation;
import android.view.animation.Animation.AnimationListener;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Transformation;
import android.widget.AbsListView;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;

import com.lib.tools.R;
import com.bumptech.glide.Glide;

import tools.library.view.refresh.listener.OnRefreshListener;

/** 刷新头覆盖内容的下拉刷新容器，负责刷新头创建、布局、触摸及刷新动画和监听。 */
public class RefreshLayoutCover extends Base3 {

    //===================配置与状态属性===============================================
    // 日志标识。
    private String LOG_TAG = RefreshLayoutCover.class.getSimpleName();

    // 回弹动画的减速系数。
    private float DECELERATE_INTERPOLATION_FACTOR = 2f;

    // 表示当前没有有效的触摸点。
    private int INVALID_POINTER = -1;

    // 手指移动距离换算为刷新头拖动距离的比例。
    private float DRAG_RATE = .5f;

    // 刷新头缩小消失的动画时长，单位为毫秒。
    private int SCALE_DOWN_DURATION = 150;

    // 刷新头回到刷新停留位置的动画时长，单位为毫秒。
    private int ANIMATE_TO_TRIGGER_DURATION = 200;

    // 刷新头回到初始位置的动画时长，单位为毫秒。
    private int ANIMATE_TO_START_DURATION = 200;

    // 默认刷新停留距离，单位为 dp，初始化时转换为像素。
    private int DEFAULT_CIRCLE_TARGET = 64;

    // 对外通知业务层执行刷新的监听器。
    OnRefreshListener mListener;

    // 识别拖动手势所需的最小移动距离，单位为像素。
    private int mTouchSlop;

    // 扣除手势识别距离后，计算实际下拉距离的起始纵坐标。
    private float mInitialMotionY;

    // 手指按下时的纵坐标。
    private float mInitialDownY;

    // 是否已进入下拉拖动状态。
    private boolean mIsBeingDragged;

    // 当前用于计算拖动距离的触摸点编号，多指操作时可能切换。
    private int mActivePointerId = INVALID_POINTER;

    // 回弹动画使用的减速插值器。
    private DecelerateInterpolator mDecelerateInterpolator;

    // 从布局属性中读取容器是否启用。
    private int[] LAYOUT_ATTRS = new int[]{android.R.attr.enabled};

    // 刷新头在子视图中的索引，用于让它最后绘制并覆盖内容。
    private int mCircleViewIndex = -1;

    // 位移动画开始时，刷新头顶部的纵坐标。
    protected int mFrom;

    // 缩放回位分支记录的初始缩放比例。
    float mStartingScale;

    // 刷新结束时使用的缩小消失动画。
    private Animation mScaleDownAnimation;

    // 是否在刷新头到位后通知业务层；主动调用 setRefreshing(true) 时不通知。
    boolean mNotify;

    // 是否启用旧版的禁止父容器拦截触摸请求处理方式。
    private boolean mEnableLegacyRequestDisallowInterceptTouch;

    // 加载中的 GIF 图片与未刷新时的静态图标。
    private ImageView ivLoadData, ivLoadLogo;

    //===================动画监听器与动画对象===============================================
    // 刷新头回到停留位置时显示加载动画，到位后按需触发业务刷新。
    private Animation.AnimationListener mRefreshListener = new Animation.AnimationListener() {
        @Override
        public void onAnimationStart(Animation animation) {
            setViewShow(2);
        }

        @Override
        public void onAnimationRepeat(Animation animation) {
        }

        @Override
        public void onAnimationEnd(Animation animation) {
            if (mRefreshing) {
                if (mNotify) {
                    if (mListener != null) {
                        mListener.onRefresh();
                    }
                }
                mCurrentTargetOffsetTop = mCircleView.getTop();
            } else {
                reset();
            }
        }
    };

    // 缩小消失动画结束后，清理刷新状态并复位刷新头。
    private Animation.AnimationListener mVanishListener = new Animation.AnimationListener() {
        @Override
        public void onAnimationStart(Animation animation) {

        }

        @Override
        public void onAnimationRepeat(Animation animation) {
        }

        @Override
        public void onAnimationEnd(Animation animation) {
            reset();
        }
    };

    // 按动画进度计算刷新停留位置；默认模式需计入初始负偏移。
    private Animation mAnimateToCorrectPosition = new Animation() {
        @Override
        public void applyTransformation(float interpolatedTime, Transformation t) {
            int endTarget;
            if (!mUsingCustomStart) {
                endTarget = mSpinnerOffsetEnd - Math.abs(mOriginalOffsetTop);
            } else {
                endTarget = mSpinnerOffsetEnd;
            }
            int targetTop = (mFrom + (int) ((endTarget - mFrom) * interpolatedTime));
            int offset = targetTop - mCircleView.getTop();
            setTargetOffsetTopAndBottom(offset);
        }
    };

    // 每帧调用 moveToStart，逐步完成位置回弹。
    private Animation mAnimateToStartPosition = new Animation() {
        @Override
        public void applyTransformation(float interpolatedTime, Transformation t) {
            moveToStart(interpolatedTime);
        }
    };

    //===================构造方法===============================================
    /** 在代码中创建刷新容器。 */
    public RefreshLayoutCover(@NonNull Context context) {
        this(context, null);
    }

    /**
     * 从 XML 布局创建容器，初始化刷新头、拖动阈值、动画和起始位置。
     *
     * @param context 当前上下文
     * @param attrs XML 布局中的属性，可为空
     */
    public RefreshLayoutCover(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);

        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        setWillNotDraw(false);
        mDecelerateInterpolator = new DecelerateInterpolator(DECELERATE_INTERPOLATION_FACTOR);

        DisplayMetrics metrics = getResources().getDisplayMetrics();


        createProgressView();
        setChildrenDrawingOrderEnabled(true);
        // 将默认距离转换为像素；刷新头初始顶部位于容器上方的负偏移处。
        mSpinnerOffsetEnd = (int) (DEFAULT_CIRCLE_TARGET * metrics.density);
        mTotalDragDistance = mSpinnerOffsetEnd;
        int initTop1 = (int) (60 * metrics.density);
        int initTop = context.getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);
        initTop1 = initTop;
        mCurrentTargetOffsetTop = -initTop1;
        mOriginalOffsetTop = -initTop1;
        moveToStart(1.0f);

        TypedArray a = context.obtainStyledAttributes(attrs, LAYOUT_ATTRS);
        setEnabled(a.getBoolean(0, true));
        a.recycle();
    }

    //===================对外接口===============================================
    // 只关闭手势，保留 setRefreshing(true) 主动显示刷新头的能力。
    public void setRefreshOpen(boolean open) {
        refreshOpen = open;
    }

    /** 设置手势触发刷新时的业务回调，传入空值可移除监听。 */
    public void setOnRefreshListener(@Nullable OnRefreshListener listener) {
        mListener = listener;
    }

    /**
     * 主动设置刷新状态。传入 true 显示刷新头，但不触发业务刷新回调；
     * 业务刷新完成后传入 false，执行缩小消失动画。
     *
     * @param refreshing 是否显示正在刷新的状态
     */
    public void setRefreshing(boolean refreshing) {
        if (refreshing && mRefreshing != refreshing) {
            // 将刷新头移到停留位置，恢复缩放比例并显示加载动画。
            mRefreshing = refreshing;
            int endTarget = 0;
            if (!mUsingCustomStart) {
                endTarget = mSpinnerOffsetEnd + mOriginalOffsetTop;
            } else {
                endTarget = mSpinnerOffsetEnd;
            }
            setTargetOffsetTopAndBottom(endTarget - mCurrentTargetOffsetTop);
            mNotify = false;
            mCircleView.setVisibility(View.VISIBLE);
            setAnimationProgress(1);
            setViewShow(2);
        } else {
            setRefreshing(refreshing, false /* 不触发业务刷新回调 */);
        }
    }

    /**
     * @return 当前是否处于刷新状态
     */
    public boolean isRefreshing() {
        return mRefreshing;
    }

    /**
     * 启用旧版触摸拦截兼容行为。启用后，在 API 低于 21 且内容为
     * {@link AbsListView}，或内容未启用嵌套滚动时，忽略禁止拦截的请求，
     * 也不将该请求继续传给父容器。
     *
     * @param enabled true 启用旧版兼容行为，false 使用默认行为
     * @deprecated 仅在默认触摸拦截行为引发兼容问题时使用。
     */
    @Deprecated
    public void setLegacyRequestDisallowInterceptTouchEventEnabled(boolean enabled) {
        mEnableLegacyRequestDisallowInterceptTouch = enabled;
    }

    //===================启用状态与生命周期===============================================
    // 禁用容器时同步清理刷新状态。
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            reset();
        }
    }

    // 离开窗口时停止动画并清理状态。
    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        reset();
    }

    //===================刷新头创建、显示与布局===============================================
    /** 创建刷新头、加载 GIF 资源，并作为内部子视图加入容器。 */
    private void createProgressView() {
        View view = LayoutInflater.from(getContext()).inflate(R.layout.tools_view_refresh, this, false);

        ivLoadData = view.findViewById(R.id.tools_refresh_animation);
        Glide.with(this).asGif().load(R.drawable.tools_refresh_loading).into(ivLoadData);

        ivLoadLogo = view.findViewById(R.id.tools_refresh_logo);
        mCircleView = view;
        setViewShow(1);
        mCircleView.setVisibility(View.GONE);
        addView(mCircleView);
    }

    /** 查找内容视图：使用第一个不属于内部刷新头的子视图。 */
    private void ensureTarget() {
        if (mTarget == null) {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (!child.equals(mCircleView)) {
                    mTarget = child;
                    break;
                }
            }
        }
    }

    /** 切换刷新头内容：1 显示静态图标，2 显示加载中的 GIF。 */
    private void setViewShow(int type) {
        if (type == 1) {
            ivLoadData.setVisibility(View.GONE);
            ivLoadLogo.setVisibility(View.VISIBLE);
        }
        if (type == 2) {
            ivLoadData.setVisibility(View.VISIBLE);
            ivLoadLogo.setVisibility(View.GONE);
        }
    }

    // 内容填满容器的内边距区域，刷新头使用内容宽度和资源指定的高度。
    @Override
    public void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (mTarget == null) {
            ensureTarget();
        }
        if (mTarget == null) {
            return;
        }
        int mTargetW = MeasureSpec.makeMeasureSpec(getMeasuredWidth() - getPaddingLeft() - getPaddingRight(),
                MeasureSpec.EXACTLY);
        int mTargetH = MeasureSpec.makeMeasureSpec(getMeasuredHeight() - getPaddingTop() - getPaddingBottom(), MeasureSpec.EXACTLY);
        mTarget.measure(mTargetW, mTargetH);
        // 初始刷新头为 GONE，RelativeLayout 不会测量它，必须显式给出尺寸。
        mCircleView.measure(mTargetW, MeasureSpec.makeMeasureSpec(
                getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height),
                MeasureSpec.EXACTLY));
        mCircleViewIndex = -1;
        // 记录刷新头索引，供自定义绘制顺序使用。
        for (int index = 0; index < getChildCount(); index++) {
            View temp = getChildAt(index);
            if (temp == mCircleView) {
                mCircleViewIndex = index;
                break;
            }
        }
    }

    // 内容视图保持原位；刷新头水平居中，按当前顶部偏移单独布局。
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int width = getMeasuredWidth();
        int height = getMeasuredHeight();
        if (getChildCount() == 0) {
            return;
        }
        if (mTarget == null) {
            ensureTarget();
        }
        if (mTarget == null) {
            return;
        }
        View child = mTarget;
        int childLeft = getPaddingLeft();
        int childTop = getPaddingTop();
        int childWidth = width - getPaddingLeft() - getPaddingRight();
        int childHeight = height - getPaddingTop() - getPaddingBottom();
        child.layout(childLeft, childTop, childLeft + childWidth, childTop + childHeight);
        int circleWidth = mCircleView.getMeasuredWidth();
        int circleHeight = mCircleView.getMeasuredHeight();
        mCircleView.layout((width / 2 - circleWidth / 2), mCurrentTargetOffsetTop, (width / 2 + circleWidth / 2), mCurrentTargetOffsetTop + circleHeight);

    }

    // 调整绘制顺序，使刷新头覆盖在内容上方。
    @Override
    protected int getChildDrawingOrder(int childCount, int i) {
        if (mCircleViewIndex < 0) {
            return i;
        } else if (i == childCount - 1) {
            // 最后绘制刷新头。
            return mCircleViewIndex;
        } else if (i >= mCircleViewIndex) {
            // 刷新头之后的子视图提前一个位置绘制。
            return i + 1;
        } else {
            // 刷新头之前的子视图保持原绘制顺序。
            return i;
        }
    }

    //===================原始触摸事件与手势识别===============================================
    // 内容无法继续向上滚动，且下拉距离超过手势阈值时，拦截并接管拖动。
    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        ensureTarget();

        int action = ev.getActionMasked();
        int pointerIndex;

        if (mReturningToStart && action == MotionEvent.ACTION_DOWN) {
            mReturningToStart = false;
        }

        if (!refreshOpen || !isEnabled() || mReturningToStart || canChildScrollUp() || mRefreshing || mNestedScrollInProgress) {
            // 当前状态不允许手势刷新，不接管触摸事件。
            return false;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCircleView.getTop());
                mActivePointerId = ev.getPointerId(0);
                mIsBeingDragged = false;

                pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    return false;
                }
                mInitialDownY = ev.getY(pointerIndex);
                break;

            case MotionEvent.ACTION_MOVE:
                if (mActivePointerId == INVALID_POINTER) {
                    Log.e(LOG_TAG, "Got ACTION_MOVE event but don't have an active pointer id.");
                    return false;
                }

                pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    return false;
                }
                float y = ev.getY(pointerIndex);
                startDragging(y);
                break;

            case MotionEvent.ACTION_POINTER_UP:
                onSecondaryPointerUp(ev);
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mIsBeingDragged = false;
                mActivePointerId = INVALID_POINTER;
                break;
        }

        return mIsBeingDragged;
    }

    // 处理已接管的拖动、多指切换与松手，刷新头只响应向下拖动。
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        int pointerIndex = -1;

        if (mReturningToStart && action == MotionEvent.ACTION_DOWN) {
            mReturningToStart = false;
        }

        if (!refreshOpen || !isEnabled() || mReturningToStart || canChildScrollUp() || mRefreshing || mNestedScrollInProgress) {
            // 当前状态不允许手势刷新，不处理本次触摸事件。
            return false;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                mActivePointerId = ev.getPointerId(0);
                mIsBeingDragged = false;
                break;

            case MotionEvent.ACTION_MOVE: {
                pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    Log.e(LOG_TAG, "Got ACTION_MOVE event but have an invalid active pointer id.");
                    return false;
                }

                float y = ev.getY(pointerIndex);
                startDragging(y);

                if (mIsBeingDragged) {
                    float overscrollTop = (y - mInitialMotionY) * DRAG_RATE;
                    if (overscrollTop > 0) {
                        // 下拉过程中禁止父容器拦截，避免当前拖动被中断。
                        getParent().requestDisallowInterceptTouchEvent(true);
                        moveSpinner(overscrollTop);
                    } else {
                        return false;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                pointerIndex = ev.getActionIndex();
                if (pointerIndex < 0) {
                    Log.e(LOG_TAG, "Got ACTION_POINTER_DOWN event but have an invalid action index.");
                    return false;
                }
                mActivePointerId = ev.getPointerId(pointerIndex);
                break;
            }

            case MotionEvent.ACTION_POINTER_UP:
                onSecondaryPointerUp(ev);
                break;

            case MotionEvent.ACTION_UP: {
                pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    Log.e(LOG_TAG, "Got ACTION_UP event but don't have an active pointer id.");
                    return false;
                }

                if (mIsBeingDragged) {
                    float y = ev.getY(pointerIndex);
                    float overscrollTop = (y - mInitialMotionY) * DRAG_RATE;
                    mIsBeingDragged = false;
                    finishSpinner(overscrollTop);
                }
                mActivePointerId = INVALID_POINTER;
                return false;
            }
            case MotionEvent.ACTION_CANCEL:
                return false;
        }

        return true;
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean b) {
        if (mEnableLegacyRequestDisallowInterceptTouch && ((android.os.Build.VERSION.SDK_INT < 21 && mTarget instanceof AbsListView) || (mTarget != null && !ViewCompat.isNestedScrollingEnabled(mTarget)))) {
            // 兼容旧列表或未启用嵌套滚动的内容，保留容器拦截竖向手势的机会。
            return;
        }
        super.requestDisallowInterceptTouchEvent(b);
    }

    /** 下移距离超过最小阈值后进入拖动状态，并扣除这段识别距离。 */
    private void startDragging(float y) {
        float yDiff = y - mInitialDownY;
        if (yDiff > mTouchSlop && !mIsBeingDragged) {
            mInitialMotionY = mInitialDownY + mTouchSlop;
            mIsBeingDragged = true;
        }
    }

    /** 多指操作中，当前活动手指抬起时切换到另一触摸点。 */
    private void onSecondaryPointerUp(MotionEvent ev) {
        int pointerIndex = ev.getActionIndex();
        int pointerId = ev.getPointerId(pointerIndex);
        if (pointerId == mActivePointerId) {
            // 当前追踪的手指已抬起，选取剩余手指继续追踪。
            int newPointerIndex = pointerIndex == 0 ? 1 : 0;
            mActivePointerId = ev.getPointerId(newPointerIndex);
        }
    }

    //===================内部刷新状态与复位===============================================
    /** 切换内部刷新状态，并决定刷新头到位后是否通知业务层。 */
    private void setRefreshing(boolean refreshing, boolean notify) {
        if (mRefreshing != refreshing) {
            mNotify = notify;
            ensureTarget();
            mRefreshing = refreshing;
            if (mRefreshing) {
                animateOffsetToCorrectPosition(mCurrentTargetOffsetTop, mRefreshListener);
            } else {
                startScaleDownAnimation(mVanishListener);
            }
        }
    }

    // 松手时根据下拉距离决定触发刷新，还是让刷新头回位。
    @Override
    protected void finishSpinner(float overscrollTop) {
        if (overscrollTop > mTotalDragDistance) {
            setRefreshing(true, true /* 到位后触发业务刷新回调 */);
        } else {
            // 未超过刷新阈值，取消本次刷新并回位。
            mRefreshing = false;
            Animation.AnimationListener listener = null;
            if (!mScale) {
                listener = new Animation.AnimationListener() {

                    @Override
                    public void onAnimationStart(Animation animation) {
                    }

                    @Override
                    public void onAnimationEnd(Animation animation) {
                        if (!mScale) {
                            startScaleDownAnimation(null);
                        }
                    }

                    @Override
                    public void onAnimationRepeat(Animation animation) {
                    }

                };
            }
            animateOffsetToStartPosition(mCurrentTargetOffsetTop, listener);
        }
    }

    /** 清理刷新和嵌套滚动状态，隐藏刷新头并恢复静态图标。 */
    void reset() {
        mRefreshing = false;
        mNotify = false;
        mNestedScrollInProgress = false;
        mTotalUnconsumed = 0;
        mCircleView.clearAnimation();
        mCircleView.setVisibility(View.GONE);
        setViewShow(1);

        // 缩放模式将刷新头缩至不可见，位移模式将其移回初始位置。
        if (mScale) {

            setAnimationProgress(0 /* 缩放比例为零，刷新头不可见 */);
        } else {
            setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCurrentTargetOffsetTop);
        }
        mCurrentTargetOffsetTop = mCircleView.getTop();
    }

    //===================刷新头位移与回弹动画===============================================
    // 触发刷新后，将刷新头从当前位置移动到刷新停留位置。
    private void animateOffsetToCorrectPosition(int from, AnimationListener listener) {
        mFrom = from;
        mAnimateToCorrectPosition.reset();
        mAnimateToCorrectPosition.setDuration(ANIMATE_TO_TRIGGER_DURATION);
        mAnimateToCorrectPosition.setInterpolator(mDecelerateInterpolator);
        mCircleView.clearAnimation();
        mCircleView.startAnimation(mAnimateToCorrectPosition);
        mAnimateToCorrectPosition.setAnimationListener(listener);
    }

    // 未触发刷新时回位；缩放分支目前只记录起始状态。
    private void animateOffsetToStartPosition(int from, AnimationListener listener) {
        if (mScale) {
            // 记录缩放回位所需的起始位置和比例。
            startScaleDownReturnToStartAnimation(from, listener);
        } else {
            // 位移模式通过动画将刷新头移回初始位置。
            mFrom = from;
            mAnimateToStartPosition.reset();
            mAnimateToStartPosition.setDuration(ANIMATE_TO_START_DURATION);
            mAnimateToStartPosition.setInterpolator(mDecelerateInterpolator);
            mCircleView.clearAnimation();
            mCircleView.startAnimation(mAnimateToStartPosition);
        }
    }

    /** 按动画进度从 mFrom 移动到刷新头的初始顶部位置。 */
    void moveToStart(float interpolatedTime) {
        int targetTop = (mFrom + (int) ((mOriginalOffsetTop - mFrom) * interpolatedTime));
        int offset = targetTop - mCircleView.getTop();
        setTargetOffsetTopAndBottom(offset);
    }

    /** 缩小并隐藏刷新头；当前固定使用消失监听器，在动画结束后复位。 */
    void startScaleDownAnimation(Animation.AnimationListener listener) {
        mScaleDownAnimation = new Animation() {
            @Override
            public void applyTransformation(float interpolatedTime, Transformation t) {
                setAnimationProgress(1 - interpolatedTime);
            }
        };
        mScaleDownAnimation.setDuration(SCALE_DOWN_DURATION);
        mCircleView.clearAnimation();
        mCircleView.startAnimation(mScaleDownAnimation);
        mScaleDownAnimation.setAnimationListener(mVanishListener);

    }

    // 当前仅记录起始位置和缩放比例，尚未创建或启动缩放回位动画。
    private void startScaleDownReturnToStartAnimation(int from, Animation.AnimationListener listener) {
        mFrom = from;
        mStartingScale = mCircleView.getScaleX();

    }

    /** 判断动画是否已经开始且尚未结束。 */
    private boolean isAnimationRunning(Animation animation) {
        return animation != null && animation.hasStarted() && !animation.hasEnded();
    }
}
