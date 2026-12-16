/*
 * Copyright (C) 2016 Frederik Schweiger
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

package tools.library.view.stack;

import android.content.Context;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Adapter;

import com.lib.tools.R;

import java.util.Random;

/** 卡片堆容器：管理数据位置和卡片布局；手势及滑出动画由 SwipeHelper 处理。 */
public class SwipeStack extends ViewGroup {

    public static final int SWIPE_DIRECTION_BOTH = 0;
    public static final int SWIPE_DIRECTION_ONLY_LEFT = 1;
    public static final int SWIPE_DIRECTION_ONLY_RIGHT = 2;
    public static final int STACKING_DIRECTION_UP = 1;
    public static final int STACKING_DIRECTION_DOWN = 2;

    public static final int DEFAULT_ANIMATION_DURATION = 300;
    public static final int DEFAULT_STACK_SIZE = 3;
    public static final int DEFAULT_STACK_ROTATION = 8;
    public static final float DEFAULT_SWIPE_ROTATION = 30f;
    public static final float DEFAULT_SWIPE_OPACITY = 1f;
    public static final float DEFAULT_SCALE_FACTOR = 1f;
    public static final boolean DEFAULT_DISABLE_HW_ACCELERATION = true;
    public static final int DEFAULT_STACKING_DIRECTION = STACKING_DIRECTION_DOWN;
    public static final int DEFAULT_STACKING_LESSEN = 0;
    public static final boolean DEFAULT_STACK_LOOP = false;
    public static final boolean DEFAULT_SWIPE_GESTURE_ENABLED = true;

    private static final String KEY_SUPER_STATE = "superState";
    private static final String KEY_CURRENT_INDEX = "currentIndex";

    private Adapter mAdapter;
    private Random mRandom;
    //滑动方向
    private int stackSwipeDirections;
    //动画持续时长
    private int swipeAnimDuration;

    //卡片可见数
    private int stackSize;
    //两个视图之间的垂直间距
    private int stackSpacing;
    //最大随机旋转角度
    private int stackRotation;
    //向左/右滑动时的旋转角度
    private float swipeRotation;
    //向左/右滑动时的不透明度
    private float swipeOpacity;
    //缩放比例
    private float scaleFactor;
    // true 表示不为卡片强制开启硬件图层。
    private boolean scackDisableHw;

    // 叠影方向，默认向下堆叠，保持原有显示效果。
    private int stackDirection;
    // 每一层叠影相对上一层左右各缩进的距离。
    private int stackLessen;
    //为true时，当数据大于1的时候 开启循环
    private boolean stackLoop;
    // 是否允许通过手势滑动删除卡片，关闭后仍可通过代码删除。
    private boolean swipeGestureEnabled = DEFAULT_SWIPE_GESTURE_ENABLED;
    private boolean mIsFirstLayout = true;
    // 下一张待加入的累计位置；减去当前子视图数量即为顶部卡片的位置。
    private int mCurrentViewIndex;
    private View mTopView;
    private SwipeHelper mSwipeHelper;
    private DataSetObserver mDataObserver;
    private SwipeStackListener mListener;
    private SwipeProgressListener mProgressListener;
    private SwipeCurrentViewListener mCurrentViewListener;
    private int mLastNotifiedCurrentPosition = -1;
    // 保存数据更新前的数量，用于按旧循环规则计算当前卡片编号。
    private int mAdapterCount;

    //===================初始化与 XML 配置====================================
    public SwipeStack(Context context) {
        this(context, null);
    }

    public SwipeStack(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SwipeStack(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        readAttributes(attrs);
        initialize();
    }

    private void readAttributes(AttributeSet attributeSet) {
        TypedArray attrs = getContext().obtainStyledAttributes(attributeSet, R.styleable.SwipeStack);

        try {
            stackSwipeDirections =
                    attrs.getInt(R.styleable.SwipeStack_stack_swipe_directions,
                            SWIPE_DIRECTION_BOTH);
            stackSize =
                    attrs.getInt(R.styleable.SwipeStack_stack_size, DEFAULT_STACK_SIZE);
            stackSpacing =
                    attrs.getDimensionPixelSize(R.styleable.SwipeStack_stack_spacing,
                            getResources().getDimensionPixelSize(R.dimen.tools_stack_spacing));
            stackRotation =
                    attrs.getInt(R.styleable.SwipeStack_stack_rotation, DEFAULT_STACK_ROTATION);
            scaleFactor =
                    attrs.getFloat(R.styleable.SwipeStack_scale_factor, DEFAULT_SCALE_FACTOR);
            scackDisableHw =
                    attrs.getBoolean(R.styleable.SwipeStack_stack_disable_hw,
                            DEFAULT_DISABLE_HW_ACCELERATION);
            // 读取叠影方向，默认向下，兼容原来的堆叠效果。
            stackDirection =
                    attrs.getInt(R.styleable.SwipeStack_stack_direction,
                            DEFAULT_STACKING_DIRECTION);
            // 读取每层叠影左右缩进距离，0 表示不额外缩小。
            stackLessen =
                    attrs.getDimensionPixelSize(R.styleable.SwipeStack_stack_lessen,
                            DEFAULT_STACKING_LESSEN);
            // 读取是否开启循环，只有数据量大于 1 时才会真正循环。
            stackLoop =
                    attrs.getBoolean(R.styleable.SwipeStack_stack_loop,
                            DEFAULT_STACK_LOOP);

            swipeAnimDuration =
                    attrs.getInt(R.styleable.SwipeStack_stack_swipe_anim_duration,
                            DEFAULT_ANIMATION_DURATION);
            swipeRotation =
                    attrs.getFloat(R.styleable.SwipeStack_stack_swipe_rotation, DEFAULT_SWIPE_ROTATION);
            swipeOpacity =
                    attrs.getFloat(R.styleable.SwipeStack_stack_swipe_opacity, DEFAULT_SWIPE_OPACITY);
        } finally {
            attrs.recycle();
        }
    }

    private void initialize() {
        mRandom = new Random();

        setClipToPadding(false);
        setClipChildren(false);

        mSwipeHelper = new SwipeHelper(this);
        mSwipeHelper.setAnimationDuration(swipeAnimDuration);
        mSwipeHelper.setRotation(swipeRotation);
        mSwipeHelper.setOpacityEnd(swipeOpacity);

        mDataObserver = new DataSetObserver() {
            @Override
            public void onChanged() {
                super.onChanged();
                int position = Math.max(0, mCurrentViewIndex - getChildCount());
                if (stackLoop && mAdapterCount > 1) {
                    position %= mAdapterCount;
                }
                mAdapterCount = mAdapter == null ? 0 : mAdapter.getCount();
                position = isStackLoopEnabled() ? position % mAdapterCount
                        : Math.min(position, mAdapterCount);
                // 重新绑定已有卡片，避免循环追加后画面、当前编号和点击回调不一致。
                rebuildStack(position);
            }
        };
    }

    //===================位置保存与恢复====================================
    @Override
    public Parcelable onSaveInstanceState() {
        Bundle bundle = new Bundle();
        bundle.putParcelable(KEY_SUPER_STATE, super.onSaveInstanceState());
        bundle.putInt(KEY_CURRENT_INDEX, mCurrentViewIndex - getChildCount());
        return bundle;
    }

    @Override
    public void onRestoreInstanceState(Parcelable state) {
        int position = 0;
        if (state instanceof Bundle) {
            Bundle bundle = (Bundle) state;
            position = Math.max(0, bundle.getInt(KEY_CURRENT_INDEX));
            state = bundle.getParcelable(KEY_SUPER_STATE);
        }

        super.onRestoreInstanceState(state);
        rebuildStack(position);
    }

    // 清理旧视图与动画后重新填充；重置从 0 开始，数据更新时保留当前卡片编号。
    private void rebuildStack(int position) {
        mSwipeHelper.unregisterObservedView();
        mTopView = null;
        mIsFirstLayout = true;
        mCurrentViewIndex = position;
        mLastNotifiedCurrentPosition = -1;
        removeAllViewsInLayout();
        requestLayout();
    }

    //===================卡片测量与排列====================================
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        // 滑出动画结束后移除卡片会再次触发布局，期间不重新绑定或移动正在滑出的卡片。
        if (mSwipeHelper.isSwiping()) {
            return;
        }
        if (mAdapter == null || mAdapter.isEmpty()) {
            // 设置 Adapter 和数据更新时已统一清理，不在布局中重复维护空状态。
            return;
        }
        for (int x = getChildCount(); x < stackSize && canAddNextView(); x++) {
            addNextView();
        }
        reorderItems();
        mIsFirstLayout = false;
    }

    private void addNextView() {
        // onLayout 已检查是否有下一张；这里仅负责创建并加入视图。
        int adapterPosition = getAdapterPosition(mCurrentViewIndex);
        View bottomView = mAdapter.getView(adapterPosition, null, this);
        bottomView.setTag(R.id.tools_stack_new_view, true);

        if (!scackDisableHw) {
            bottomView.setLayerType(LAYER_TYPE_HARDWARE, null);
        }
        if (stackRotation > 0) {
            bottomView.setRotation(mRandom.nextInt(stackRotation) - (stackRotation / 2));
        }

        LayoutParams params = bottomView.getLayoutParams();
        if (params == null) {
            params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        }
        // 所有卡片都在 reorderItems 中按最终层数统一测量。
        addViewInLayout(bottomView, 0, params, true);
        mCurrentViewIndex++;
    }

    /**
     * 判断当前是否还能继续添加下一张卡片。
     *
     * @return 普通模式下未超过数据总数时返回 true；循环模式下数据量大于 1 时一直返回 true。
     */
    private boolean canAddNextView() {
        if (mAdapter == null || mAdapter.isEmpty()) {
            return false;
        }

        return isStackLoopEnabled() || mCurrentViewIndex < mAdapter.getCount();
    }

    /**
     * 判断当前是否满足循环条件。
     *
     * @return stackLoop 为 true 且适配器数据量大于 1 时返回 true。
     */
    private boolean isStackLoopEnabled() {
        return stackLoop && mAdapter != null && mAdapter.getCount() > 1;
    }

    /**
     * 根据当前模式计算真实的适配器下标。
     *
     * @param position 当前累计到的卡片位置。
     * @return 循环模式下返回取模后的下标，普通模式下返回原始下标。
     */
    private int getAdapterPosition(int position) {
        if (!isStackLoopEnabled()) {
            return position;
        }

        int count = mAdapter.getCount();
        return ((position % count) + count) % count;
    }

    // 按底层到顶层排列卡片，最后一个子视图接收触摸事件。
    private void reorderItems() {
        int topViewIndex = getChildCount() - 1;
        for (int x = 0; x < getChildCount(); x++) {
            View childView = getChildAt(x);

            // 根据距离顶层卡片的层级差，重新计算叠影位置和缩小量。
            int distanceToTopView = topViewIndex - x;
            measureChildForStack(childView, topViewIndex);
            int newPositionX = getStackedViewX(childView);
            int newPositionY = getStackedViewY(distanceToTopView, topViewIndex);

            childView.layout(
                    newPositionX,
                    getPaddingTop(),
                    newPositionX + childView.getMeasuredWidth(),
                    getPaddingTop() + childView.getMeasuredHeight());

            childView.setTranslationZ(x);

            boolean isNewView = (boolean) childView.getTag(R.id.tools_stack_new_view);
            float scaleFactor = (float) Math.pow(this.scaleFactor, distanceToTopView);
            float scaleX = scaleFactor * getStackingLessenScale(childView, distanceToTopView);

            if (x == topViewIndex) {
                mSwipeHelper.unregisterObservedView();
                mTopView = childView;
                mSwipeHelper.registerObservedView(mTopView, newPositionX, newPositionY);
            }

            // 新卡片先放到目标位置，非首次布局时再淡入；已有卡片平滑移动到新层级。
            if (mIsFirstLayout || isNewView) {
                childView.setTag(R.id.tools_stack_new_view, false);
                childView.setY(newPositionY);
                childView.setScaleY(scaleFactor);
                childView.setScaleX(scaleX);
                childView.setAlpha(mIsFirstLayout ? 1 : 0);
            }
            if (!mIsFirstLayout) {
                childView.animate()
                        .y(newPositionY)
                        .scaleX(scaleX)
                        .scaleY(scaleFactor)
                        .alpha(1)
                        .setDuration(swipeAnimDuration);
            }
        }
        notifyCurrentViewChanged();
    }

    /**
     * 获取 SwipeStack 去掉左右内边距后的内容宽度。
     *
     * @return 卡片可以铺满的内容区宽度。
     */
    private int getStackContentWidth() {
        return Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
    }

    /**
     * 获取 SwipeStack 去掉上下内边距后的内容高度。
     *
     * @return 卡片可以铺满的内容区高度。
     */
    private int getStackContentHeight() {
        return Math.max(0, getHeight() - getPaddingTop() - getPaddingBottom());
    }

    /**
     * 按当前可见叠影数量重新测量卡片。
     * 高度会减去所有层级间距，确保顶层卡片贴一侧 padding，最后一个叠影贴另一侧 padding。
     *
     * @param childView 当前卡片。
     * @param topViewIndex 顶层卡片下标，也是当前最大层级差。
     */
    private void measureChildForStack(View childView, int topViewIndex) {
        int width = getStackContentWidth();
        int height = Math.max(0, getStackContentHeight() - (topViewIndex * stackSpacing));

        LayoutParams params = childView.getLayoutParams();
        int measureSpecWidth = MeasureSpec.AT_MOST;
        int measureSpecHeight = MeasureSpec.AT_MOST;

        if (params != null && params.width == LayoutParams.MATCH_PARENT) {
            measureSpecWidth = MeasureSpec.EXACTLY;
        }

        if (params != null && params.height == LayoutParams.MATCH_PARENT) {
            measureSpecHeight = MeasureSpec.EXACTLY;
        }

        childView.measure(
                MeasureSpec.makeMeasureSpec(width, measureSpecWidth),
                MeasureSpec.makeMeasureSpec(height, measureSpecHeight));
    }

    /**
     * 根据内容区和卡片测量宽度计算 X 轴位置。
     * 当卡片是 match_parent 时，第一张卡片左边缘正好贴着 SwipeStack 的左内边距。
     *
     * @param childView 当前卡片。
     * @return 当前卡片应该摆放的 X 坐标。
     */
    private int getStackedViewX(View childView) {
        int contentLeft = getPaddingLeft();
        int contentWidth = getStackContentWidth();
        return contentLeft + ((contentWidth - childView.getMeasuredWidth()) / 2);
    }

    /**
     * 根据叠影方向计算卡片的 Y 轴位置。
     *
     * @param distanceToTopView 当前卡片距离顶层卡片的层级差，顶层为 0。
     * @param topViewIndex 顶层卡片下标，也是当前最大层级差。
     * @return 当前卡片应该摆放的 Y 坐标。
     */
    private int getStackedViewY(int distanceToTopView, int topViewIndex) {
        if (stackDirection == STACKING_DIRECTION_UP) {
            // 叠影在上：顶层卡片贴 paddingBottom，最后一个叠影贴 paddingTop。
            return getPaddingTop() + ((topViewIndex - distanceToTopView) * stackSpacing);
        }

        // 叠影在下：顶层卡片贴 paddingTop，最后一个叠影贴 paddingBottom。
        return getPaddingTop() + (distanceToTopView * stackSpacing);
    }

    /**
     * 根据 stackingLessen 计算水平缩放值，让叠影每层左右各缩进指定距离。
     *
     * @param childView         当前要计算的卡片。
     * @param distanceToTopView 当前卡片距离顶层卡片的层级差，顶层为 0。
     * @return 当前卡片的水平缩放值。
     */
    private float getStackingLessenScale(View childView, int distanceToTopView) {
        if (stackLessen <= 0 || distanceToTopView <= 0 || childView.getMeasuredWidth() <= 0) {
            return 1f;
        }

        int lessenSize = stackLessen * distanceToTopView * 2;
        float targetWidth = Math.max(0, childView.getMeasuredWidth() - lessenSize);
        return targetWidth / childView.getMeasuredWidth();
    }

    //===================滑动事件与回调====================================
    private void removeTopView() {
        if (mTopView == null) {
            return;
        }
        removeView(mTopView);
        mTopView = null;
        if (getChildCount() == 0 && !isStackLoopEnabled() && mListener != null) {
            mListener.onStackEmpty();
        }
    }

    public void onSwipeStart() {
        if (mProgressListener != null) mProgressListener.onSwipeStart(getCurrentPosition());
    }

    public void onSwipeProgress(float progress) {
        if (mProgressListener != null)
            mProgressListener.onSwipeProgress(getCurrentPosition(), progress);
    }

    public void onSwipeEnd() {
        if (mProgressListener != null) mProgressListener.onSwipeEnd(getCurrentPosition());
    }

    public void onViewSwipedToLeft() {
        if (mListener != null) mListener.onViewSwipedToLeft(getCurrentPosition());
        removeTopView();
    }

    public void onViewSwipedToRight() {
        if (mListener != null) mListener.onViewSwipedToRight(getCurrentPosition());
        removeTopView();
    }

    /**
     * 当前顶部卡片被点击时调用，并分发给当前显示卡片监听器。
     *
     * @param view 被点击的顶部卡片视图。
     */
    public void onCurrentViewClicked(View view) {
        if (mCurrentViewListener != null) {
            mCurrentViewListener.onCurrentViewClicked(getCurrentPosition(), view);
        }
    }

    //===================对外查询与设置====================================
    /**
     * 返回当前适配器位置。
     *
     * @return 当前显示到的适配器位置。
     */
    public int getCurrentPosition() {
        return getAdapterPosition(mCurrentViewIndex - getChildCount());
    }

    /**
     * 获取卡片堆配置的总卡片数。
     * 这里返回的是 SwipeStack 最多同时承载的卡片数量，不是适配器里的数据数量。
     *
     * @return 卡片堆最多同时显示/维护的卡片数量。
     */
    public int getStackCardCount() {
        return stackSize;
    }

    /**
     * 获取当前卡片堆里剩余的实际卡片数。
     * 这里返回的是当前已经添加到 SwipeStack 中、还没有被滑走的卡片 View 数量。
     *
     * @return 当前卡片堆里剩余的实际卡片数量。
     */
    public int getRemainingCardCount() {
        return getChildCount();
    }

    /**
     * 返回当前 SwipeStack 使用的适配器。
     *
     * @return 当前用于显示数据的适配器。
     */
    public Adapter getAdapter() {
        return mAdapter;
    }

    /**
     * 设置 SwipeStack 的数据适配器。
     *
     * @param adapter 负责维护数据源并创建视图；null 表示解除数据观察并清空卡片堆。
     * @see #getAdapter()
     */
    public void setAdapter(Adapter adapter) {
        if (mAdapter != null) mAdapter.unregisterDataSetObserver(mDataObserver);
        mAdapter = adapter;
        mAdapterCount = adapter == null ? 0 : adapter.getCount();
        if (mAdapter != null) mAdapter.registerDataSetObserver(mDataObserver);
        resetStack();
    }

    /**
     * 返回允许的滑动方向。
     *
     * @return 当前允许的滑动方向。
     */
    public int getAllowedSwipeDirections() {
        return stackSwipeDirections;
    }

    /**
     * 设置允许的滑动方向。
     *
     * @param directions 可传入 {@link #SWIPE_DIRECTION_BOTH}、
     *                   {@link #SWIPE_DIRECTION_ONLY_LEFT} 或 {@link #SWIPE_DIRECTION_ONLY_RIGHT}。
     */
    public void setAllowedSwipeDirections(int directions) {
        stackSwipeDirections = directions;
    }

    /**
     * 获取叠影方向。
     *
     * @return {@link #STACKING_DIRECTION_UP} 表示叠影在上面，
     * {@link #STACKING_DIRECTION_DOWN} 表示叠影在下面。
     */
    public int getStackingDirection() {
        return stackDirection;
    }

    /**
     * 设置叠影方向，并立即重新布局当前卡片堆。
     *
     * @param direction {@link #STACKING_DIRECTION_UP} 表示叠影在上面，
     *                  {@link #STACKING_DIRECTION_DOWN} 表示叠影在下面。
     */
    public void setStackingDirection(int direction) {
        if (direction != STACKING_DIRECTION_UP && direction != STACKING_DIRECTION_DOWN) {
            direction = DEFAULT_STACKING_DIRECTION;
        }
        stackDirection = direction;
        requestLayout();
    }

    /**
     * 获取叠影每层左右各缩进的距离。
     *
     * @return 每一层叠影相对上一层左右各缩进的像素值。
     */
    public int getStackingLessen() {
        return stackLessen;
    }

    /**
     * 设置叠影每层左右各缩进的距离，并立即重新布局当前卡片堆。
     *
     * @param lessen 每一层叠影相对上一层左右各缩进的像素值，小于 0 时按 0 处理。
     */
    public void setStackingLessen(int lessen) {
        stackLessen = Math.max(0, lessen);
        requestLayout();
    }

    /**
     * 获取是否开启卡片循环。
     *
     * @return true 表示开启循环；实际循环还需要适配器数据量大于 1。
     */
    public boolean isStackLoop() {
        return stackLoop;
    }

    /**
     * 设置是否开启卡片循环，并立即重新布局当前卡片堆。
     * 开启后，当适配器数据量大于 1 时，顶部卡片滑走后会自动重新排到最后。
     *
     * @param loop true 表示开启循环，false 表示按原来的方式滑完即结束。
     */
    public void setStackLoop(boolean loop) {
        stackLoop = loop;
        requestLayout();
    }

    /**
     * 获取是否允许手势滑动删除顶部卡片。
     *
     * @return true 表示允许用户通过手势滑动删除；false 表示只能通过代码调用删除方法。
     */
    public boolean isSwipeGestureEnabled() {
        return swipeGestureEnabled;
    }

    /**
     * 设置是否允许手势滑动删除顶部卡片。
     * 关闭后，用户拖动手势不会删除卡片，但仍可调用 {@link #swipeTopViewToLeft()} 或
     * {@link #swipeTopViewToRight()} 删除顶部卡片。
     *
     * @param enabled true 表示开启手势删除，false 表示关闭手势删除。
     */
    public void setSwipeGestureEnabled(boolean enabled) {
        swipeGestureEnabled = enabled;
    }

    /**
     * 开启手势滑动删除顶部卡片。
     */
    public void enableSwipeGesture() {
        setSwipeGestureEnabled(true);
    }

    /**
     * 关闭手势滑动删除顶部卡片，关闭后只能通过代码调用删除方法。
     */
    public void disableSwipeGesture() {
        setSwipeGestureEnabled(false);
    }

    /**
     * 注册顶部卡片被向左/向右滑出，或卡片堆为空时触发的回调。
     * 空状态回调仅表示最后一张卡片滑出；首次进入或恢复页面时，由页面自行查询状态。
     *
     * @param listener 要执行的回调。
     */
    public void setListener(SwipeStackListener listener) {
        mListener = listener;
    }

    /**
     * 注册用户开始/结束操作顶部卡片时触发的回调。
     *
     * @param listener 要执行的回调。
     */
    public void setSwipeProgressListener(SwipeProgressListener listener) {
        mProgressListener = listener;
    }

    /**
     * 注册当前显示卡片变化时触发的回调。
     * 设置适配器后首次显示卡片、以及顶部卡片切换到下一张时都会触发。
     *
     * @param listener 当前显示卡片变化时要执行的回调。
     */
    public void setSwipeCurrentViewListener(SwipeCurrentViewListener listener) {
        mCurrentViewListener = listener;
        mLastNotifiedCurrentPosition = -1;
        notifyCurrentViewChanged();
    }

    /**
     * 获取卡片堆顶部的视图。
     *
     * @return 卡片堆不为空时返回顶部视图，否则返回 null。
     */
    public View getTopView() {
        return mTopView;
    }

    /**
     * 通过代码将顶部卡片向右滑出。
     */
    public void swipeTopViewToRight() {
        if (getChildCount() == 0) return;
        mSwipeHelper.swipeViewToRight();
    }

    /**
     * 通过代码将顶部卡片向左滑出。
     */
    public void swipeTopViewToLeft() {
        if (getChildCount() == 0) return;
        mSwipeHelper.swipeViewToLeft();
    }

    /**
     * 重置当前适配器位置，并重新填充卡片堆。
     */
    public void resetStack() {
        rebuildStack(0);
    }

    /**
     * 通知当前顶部卡片发生变化。
     * 同一个位置重复布局时不会重复回调。
     */
    private void notifyCurrentViewChanged() {
        if (mCurrentViewListener == null || mTopView == null || getChildCount() == 0) {
            return;
        }

        int currentPosition = getCurrentPosition();
        if (currentPosition == mLastNotifiedCurrentPosition) {
            return;
        }

        mLastNotifiedCurrentPosition = currentPosition;
        mCurrentViewListener.onCurrentViewChanged(currentPosition, mTopView);
    }

    //===================对外监听接口====================================
    /**
     * 顶部卡片被向左/向右滑出，或卡片堆为空时触发的回调接口。
     */
    public interface SwipeStackListener {
        /**
         * 当卡片被向左滑出时调用。
         *
         * @param position 当前视图在适配器中的位置。
         */
        void onViewSwipedToLeft(int position);

        /**
         * 当卡片被向右滑出时调用。
         *
         * @param position 当前视图在适配器中的位置。
         */
        void onViewSwipedToRight(int position);

        /**
         * 最后一张卡片滑出后调用；首次进入、数据更新或状态恢复不触发此事件。
         */
        void onStackEmpty();
    }

    /**
     * 用户开始/结束操作顶部卡片时触发的进度回调接口。
     */
    public interface SwipeProgressListener {
        /**
         * 当用户开始操作顶部卡片时调用。
         *
         * @param position 当前视图在适配器中的位置。
         */
        void onSwipeStart(int position);

        /**
         * 当用户正在拖动顶部卡片时调用。
         *
         * @param position 当前视图在适配器中的位置。
         * @param progress 当前水平拖动位置相对拖动起点的进度。
         */
        void onSwipeProgress(int position, float progress);

        /**
         * 当用户停止操作顶部卡片时调用。
         *
         * @param position 当前视图在适配器中的位置。
         */
        void onSwipeEnd(int position);
    }

    /**
     * 当前显示卡片变化时触发的回调接口。
     */
    public interface SwipeCurrentViewListener {
        /**
         * 设置数据后首次显示卡片，或顶部卡片切换到下一张时调用。
         *
         * @param position 当前顶部卡片在适配器中的数据索引。
         * @param view 当前顶部卡片视图。
         */
        void onCurrentViewChanged(int position, View view);

        /**
         * 当当前顶部卡片被点击时调用。
         *
         * @param position 当前顶部卡片在适配器中的数据索引。
         * @param view 被点击的顶部卡片视图。
         */
        void onCurrentViewClicked(int position, View view);
    }
}
