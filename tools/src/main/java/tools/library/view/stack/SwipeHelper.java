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

import android.animation.Animator;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.OvershootInterpolator;

import tools.library.view.stack.util.AnimationUtils;

/**
 * 处理卡片的点击、拖动、滑出和回弹，更新旋转角度及透明度。
 */
public class SwipeHelper implements View.OnTouchListener {

    private final SwipeStack mSwipeStack;
    private View mObservedView;

    private boolean mListenForTouchEvents;
    // 滑出动画期间暂停卡片堆重排，避免数据更新或其他布局请求打断滑出。
    private boolean mIsSwiping;
    private float mDownX;
    private float mDownY;
    private float mDownRawX;
    private float mDownRawY;
    private float mInitialX;
    private float mInitialY;
    private int mPointerId;
    private int mTouchSlop;
    private int mClickTimeout;
    private long mDownTime;
    private boolean mIsClickCandidate;
    private boolean mIsDragging;
    private boolean mHasSwipeStarted;

    private float mRotateDegrees = SwipeStack.DEFAULT_SWIPE_ROTATION;
    private float mOpacityEnd = SwipeStack.DEFAULT_SWIPE_OPACITY;
    private int mAnimationDuration = SwipeStack.DEFAULT_ANIMATION_DURATION;

    /**
     * 创建滑动辅助类，并绑定需要处理滑动事件的 SwipeStack。
     *
     * @param swipeStack 当前要控制的卡片堆。
     */
    public SwipeHelper(SwipeStack swipeStack) {
        mSwipeStack = swipeStack;
        mTouchSlop = ViewConfiguration.get(swipeStack.getContext()).getScaledTouchSlop();
        mClickTimeout = ViewConfiguration.getLongPressTimeout();
    }

    /**
     * 处理顶部卡片的触摸事件，负责拖动、旋转、透明度变化和松手后的滑出/复位判断。
     *
     * @param v 当前接收触摸事件的顶部卡片。
     * @param event 触摸事件。
     * @return true 表示事件已被 SwipeHelper 消费，false 表示不处理该事件。
     */
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                return handleActionDown(v, event);
            case MotionEvent.ACTION_MOVE:
                return handleActionMove(event);
            case MotionEvent.ACTION_UP:
                return handleActionUp(v, event);
            case MotionEvent.ACTION_CANCEL:
                return handleActionCancel(v);
        }

        return false;
    }

    /**
     * 处理手指按下事件，记录点击和拖动的起始位置。
     *
     * @param view 当前顶部卡片。
     * @param event 当前触摸事件。
     * @return true 表示开始接管本次触摸事件。
     */
    private boolean handleActionDown(View view, MotionEvent event) {
        if(!mListenForTouchEvents || !mSwipeStack.isEnabled()) {
            return false;
        }

        view.getParent().requestDisallowInterceptTouchEvent(true);
        mPointerId = event.getPointerId(0);
        mDownX = event.getX(mPointerId);
        mDownY = event.getY(mPointerId);
        mDownRawX = event.getRawX();
        mDownRawY = event.getRawY();
        mDownTime = event.getEventTime();
        mIsClickCandidate = true;
        mIsDragging = false;
        mHasSwipeStarted = false;

        return true;
    }

    /**
     * 处理手指移动事件，区分点击候选和拖动，并在允许手势时更新卡片位置。
     *
     * @param event 当前触摸事件。
     * @return true 表示事件已处理，false 表示当前指针无效。
     */
    private boolean handleActionMove(MotionEvent event) {
        int pointerIndex = event.findPointerIndex(mPointerId);
        if (pointerIndex < 0) return false;

        updateClickCandidate(event);

        if (!mSwipeStack.isSwipeGestureEnabled()) {
            return true;
        }

        if (mIsDragging) {
            notifySwipeStartIfNeeded();
            updateObservedViewPosition(event, pointerIndex);
        }
        return true;
    }

    /**
     * 处理手指抬起事件，点击候选触发点击回调，否则继续判断滑出或复位。
     *
     * @param view 当前顶部卡片。
     * @param event 当前触摸事件。
     * @return true 表示事件已处理。
     */
    private boolean handleActionUp(View view, MotionEvent event) {
        view.getParent().requestDisallowInterceptTouchEvent(false);

        if (isClickEvent(event)) {
            resetViewPosition();
            mSwipeStack.onCurrentViewClicked(mObservedView);
            return true;
        }

        notifySwipeEndIfNeeded();
        checkViewPosition();
        return true;
    }

    /**
     * 处理触摸取消事件，结束本次交互并恢复卡片位置。
     *
     * @param view 当前顶部卡片。
     * @return true 表示事件已处理。
     */
    private boolean handleActionCancel(View view) {
        view.getParent().requestDisallowInterceptTouchEvent(false);
        notifySwipeEndIfNeeded();
        resetViewPosition();
        return true;
    }

    /**
     * 手势滑动开启时通知 SwipeStack 开始滑动。
     */
    private void notifySwipeStartIfNeeded() {
        if (mSwipeStack.isSwipeGestureEnabled() && !mHasSwipeStarted) {
            mHasSwipeStarted = true;
            mSwipeStack.onSwipeStart();
        }
    }

    /**
     * 手势滑动开启时通知 SwipeStack 结束滑动。
     */
    private void notifySwipeEndIfNeeded() {
        if (mSwipeStack.isSwipeGestureEnabled() && mHasSwipeStarted) {
            mHasSwipeStarted = false;
            mSwipeStack.onSwipeEnd();
        }
    }

    /**
     * 根据移动距离更新当前事件是否仍然可以视为点击。
     *
     * @param event 当前触摸事件。
     */
    private void updateClickCandidate(MotionEvent event) {
        if (isMoveOverClickSlop(event)) {
            mIsClickCandidate = false;
            mIsDragging = true;
        }

        if (isOverClickTime(event)) {
            mIsClickCandidate = false;
        }
    }

    /**
     * 判断本次触摸是否是点击事件。
     * 点击和拖动互斥，只有未进入拖动、未超出移动阈值、未超过点击时间时才算点击。
     *
     * @param event 当前触摸事件。
     * @return true 表示本次触摸应该按点击处理。
     */
    private boolean isClickEvent(MotionEvent event) {
        return mIsClickCandidate && !mIsDragging && !isOverClickTime(event);
    }

    /**
     * 根据手指移动距离更新顶部卡片位置、旋转角度、透明度和滑动进度。
     *
     * @param event 当前触摸事件。
     * @param pointerIndex 当前触摸指针下标。
     */
    private void updateObservedViewPosition(MotionEvent event, int pointerIndex) {
        float dx = event.getX(pointerIndex) - mDownX;
        float dy = event.getY(pointerIndex) - mDownY;

        float newX = mObservedView.getX() + dx;
        float newY = mObservedView.getY() + dy;

        mObservedView.setX(newX);
        mObservedView.setY(newY);

        float swipeProgress = getSwipeProgress(newX);
        mSwipeStack.onSwipeProgress(swipeProgress);
        applySwipeRotation(swipeProgress);
        applySwipeAlpha(swipeProgress);
    }

    /**
     * 根据当前 X 坐标计算滑动进度。
     *
     * @param newX 当前卡片 X 坐标。
     * @return 范围在 -1 到 1 之间的滑动进度。
     */
    private float getSwipeProgress(float newX) {
        float dragDistanceX = newX - mInitialX;
        return Math.min(Math.max(dragDistanceX / mSwipeStack.getWidth(), -1), 1);
    }

    /**
     * 根据滑动进度应用卡片旋转角度。
     *
     * @param swipeProgress 当前滑动进度。
     */
    private void applySwipeRotation(float swipeProgress) {
        if (mRotateDegrees > 0) {
            float rotation = mRotateDegrees * swipeProgress;
            mObservedView.setRotation(rotation);
        }
    }

    /**
     * 根据滑动进度应用卡片透明度。
     *
     * @param swipeProgress 当前滑动进度。
     */
    private void applySwipeAlpha(float swipeProgress) {
        // 拖动半个容器宽度时达到配置的结束透明度，例如 0.4，不直接降为全透明。
        float fraction = Math.min(Math.abs(swipeProgress * 2), 1);
        float alpha = 1 - (1 - mOpacityEnd) * fraction;
        mObservedView.setAlpha(alpha);
    }

    /**
     * 判断当前移动距离是否已经超过点击允许范围。
     *
     * @param event 当前触摸事件。
     * @return true 表示已经超过点击阈值，应按拖动处理。
     */
    private boolean isMoveOverClickSlop(MotionEvent event) {
        float dx = event.getRawX() - mDownRawX;
        float dy = event.getRawY() - mDownRawY;
        return (dx * dx) + (dy * dy) > (mTouchSlop * mTouchSlop);
    }

    /**
     * 判断当前触摸时长是否超过点击允许时间。
     *
     * @param event 当前触摸事件。
     * @return true 表示已经超过点击时间，应排除点击。
     */
    private boolean isOverClickTime(MotionEvent event) {
        return event.getEventTime() - mDownTime > mClickTimeout;
    }

    /**
     * 检查顶部卡片松手后的位置，决定向左滑出、向右滑出或回到初始位置。
     */
    private void checkViewPosition() {
        if(!mSwipeStack.isEnabled() || !mSwipeStack.isSwipeGestureEnabled()) {
            resetViewPosition();
            return;
        }

        float viewCenterHorizontal = mObservedView.getX() + (mObservedView.getWidth() / 2);
        float parentFirstThird = mSwipeStack.getWidth() / 3f;
        float parentLastThird = parentFirstThird * 2;

        if (viewCenterHorizontal < parentFirstThird &&
                mSwipeStack.getAllowedSwipeDirections() != SwipeStack.SWIPE_DIRECTION_ONLY_RIGHT) {
            swipeViewToLeft(mAnimationDuration / 2);
        } else if (viewCenterHorizontal > parentLastThird &&
                mSwipeStack.getAllowedSwipeDirections() != SwipeStack.SWIPE_DIRECTION_ONLY_LEFT) {
            swipeViewToRight(mAnimationDuration / 2);
        } else {
            resetViewPosition();
        }
    }

    /**
     * 将顶部卡片恢复到拖动前的位置、角度和透明度。
     */
    private void resetViewPosition() {
        mObservedView.animate()
                .x(mInitialX)
                .y(mInitialY)
                .rotation(0)
                .alpha(1)
                .setDuration(mAnimationDuration)
                .setInterpolator(new OvershootInterpolator(1.4f))
                .setListener(null);
    }

    /**
     * 将顶部卡片向左滑出屏幕，并在动画结束后通知 SwipeStack 移除该卡片。
     *
     * @param duration 滑出动画持续时间，单位毫秒。
     */
    private void swipeViewToLeft(int duration) {
        if (!mListenForTouchEvents) return;
        mListenForTouchEvents = false;
        mObservedView.animate().cancel();
        mIsSwiping = true;
        mObservedView.animate()
                .x(-mSwipeStack.getWidth() + mObservedView.getX())
                .rotation(-mRotateDegrees)
                .alpha(0f)
                .setDuration(duration)
                .setListener(new AnimationUtils.AnimationEndListener() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        mObservedView.animate().setListener(null);
                        mIsSwiping = false;
                        mSwipeStack.onViewSwipedToLeft();
                    }
                });
    }

    /**
     * 将顶部卡片向右滑出屏幕，并在动画结束后通知 SwipeStack 移除该卡片。
     *
     * @param duration 滑出动画持续时间，单位毫秒。
     */
    private void swipeViewToRight(int duration) {
        if (!mListenForTouchEvents) return;
        mListenForTouchEvents = false;
        mObservedView.animate().cancel();
        mIsSwiping = true;
        mObservedView.animate()
                .x(mSwipeStack.getWidth() + mObservedView.getX())
                .rotation(mRotateDegrees)
                .alpha(0f)
                .setDuration(duration)
                .setListener(new AnimationUtils.AnimationEndListener() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        mObservedView.animate().setListener(null);
                        mIsSwiping = false;
                        mSwipeStack.onViewSwipedToRight();
                    }
                });
    }

    /**
     * 注册当前需要监听触摸事件的顶部卡片。
     *
     * @param view 当前顶部卡片。
     * @param initialX 顶部卡片的初始 X 坐标。
     * @param initialY 顶部卡片的初始 Y 坐标。
     */
    public void registerObservedView(View view, float initialX, float initialY) {
        if (view == null) return;
        mObservedView = view;
        mObservedView.setOnTouchListener(this);
        mInitialX = initialX;
        mInitialY = initialY;
        mListenForTouchEvents = true;
    }

    /**
     * 注销当前监听的顶部卡片，并停止接收触摸事件。
     */
    public void unregisterObservedView() {
        if (mObservedView != null) {
            mObservedView.animate().setListener(null);
            mObservedView.animate().cancel();
            mObservedView.setOnTouchListener(null);
        }
        mObservedView = null;
        mListenForTouchEvents = false;
        mIsSwiping = false;
    }

    // 仅供卡片堆判断是否应等待当前滑出动画结束。
    boolean isSwiping() {
        return mIsSwiping;
    }

    /**
     * 设置卡片复位和滑出动画的持续时间。
     *
     * @param duration 动画持续时间，单位毫秒。
     */
    public void setAnimationDuration(int duration) {
        mAnimationDuration = duration;
    }

    /**
     * 设置卡片滑动过程中的最大旋转角度。
     *
     * @param rotation 最大旋转角度，单位度。
     */
    public void setRotation(float rotation) {
        mRotateDegrees = rotation;
    }

    /**
     * 设置卡片滑动过程中的透明度结束值。
     *
     * @param alpha 透明度结束值，限制在 0..1；1 表示不随滑动变透明，NaN 按 1 处理。
     */
    public void setOpacityEnd(float alpha) {
        mOpacityEnd = Float.isNaN(alpha) ? 1f : Math.max(0f, Math.min(1f, alpha));
    }

    /**
     * 使用默认动画时长将当前顶部卡片向左滑出。
     */
    public void swipeViewToLeft() {
        swipeViewToLeft(mAnimationDuration);
    }

    /**
     * 使用默认动画时长将当前顶部卡片向右滑出。
     */
    public void swipeViewToRight() {
        swipeViewToRight(mAnimationDuration);
    }

}
