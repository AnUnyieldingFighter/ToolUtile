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

package tools.library.view.refresh;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Animation;
import android.view.animation.Animation.AnimationListener;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Transformation;
import android.widget.AbsListView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RelativeLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.NestedScrollingChild;
import androidx.core.view.NestedScrollingChild2;
import androidx.core.view.NestedScrollingChild3;
import androidx.core.view.NestedScrollingChildHelper;
import androidx.core.view.NestedScrollingParent;
import androidx.core.view.NestedScrollingParent2;
import androidx.core.view.NestedScrollingParent3;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ListViewCompat;

import com.lib.tools.R;
import tools.library.view.refresh.head.RefreshHeadView;
import tools.library.view.refresh.ll.BaseRefreshLl;
import com.bumptech.glide.Glide;
import com.google.android.material.appbar.AppBarLayout;


/** 通过改变刷新头高度推动内容的下拉刷新容器，需要在 XML 中提供 tools_refresh_head。 */
public class RefreshLayoutLl extends LinearLayout implements NestedScrollingParent3, NestedScrollingParent2, NestedScrollingChild3, NestedScrollingChild2, NestedScrollingParent, NestedScrollingChild {


    private static String LOG_TAG = RefreshLayoutLl.class.getSimpleName();


    private View mTarget;
    boolean mRefreshing = false;
    private boolean refreshOpen = true;

    public void setRefreshOpen(boolean open) {
        refreshOpen = open;
    }
    private int mTouchSlop;

    private NestedScrollingParentHelper mNestedScrollingParentHelper;
    private NestedScrollingChildHelper mNestedScrollingChildHelper;
    private int[] mParentScrollConsumed = new int[2];
    private int[] mParentOffsetInWindow = new int[2];

    // Used for calls from old versions of onNestedScroll to v3 version of onNestedScroll. This only
    // exists to prevent GC costs that are present before API 21.
    private int[] mNestedScrollingV2ConsumedCompat = new int[2];
    private boolean mNestedScrollInProgress;


    private boolean mReturningToStart;
    private static int[] LAYOUT_ATTRS = new int[]{android.R.attr.enabled};


    private boolean mEnableLegacyRequestDisallowInterceptTouch;

    public RefreshLayoutLl(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Constructor that is called when inflating TestTeam from XML.
     *
     * @param context
     * @param attrs
     */
    public RefreshLayoutLl(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);
        DisplayMetrics metrics = getResources().getDisplayMetrics();

        setChildrenDrawingOrderEnabled(true);
        mNestedScrollingParentHelper = new NestedScrollingParentHelper(this);

        mNestedScrollingChildHelper = new NestedScrollingChildHelper(this);
        //
        // the absolute offset has to take into account that the circle starts at an offset


        setNestedScrollingEnabled(true);
        //createProgressView();
        //int initTop1 = (int) (60 * metrics.density);
        //int initTop = context.getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);//(int) (60 * metrics.density);
        //initTop1 = initTop;
        //mCurrentTargetOffsetTop = -initTop1;
        //mOriginalOffsetTop = -initTop1;
        //moveToStart(1.0f);

        TypedArray a = context.obtainStyledAttributes(attrs, LAYOUT_ATTRS);
        setEnabled(a.getBoolean(0, true));
        a.recycle();
    }

    //=======================设置自定义head开始===============
    private View rlRootLoad;
    private int headViewHeight, loadViewHeight;
    private AppBarLayout appBarLayout;
    private int appBarOffset;

    //获取子view
    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        rlRootLoad = findViewById(R.id.tools_refresh_head);
        headViewHeight = getContext().getResources().getDimensionPixelSize(R.dimen.tools_refresh_max_height);
        loadViewHeight = getContext().getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);
        stateType = STATE.Init;
        //
        appBarLayout = findViewById(R.id.tools_refresh_app_bar);
        if (appBarLayout != null) {
            appBarLayout.addOnOffsetChangedListener((bar, offset) -> appBarOffset = offset);
        }
    }

    //拖动阻力
    protected float getDragCoefficient() {
        return 0.4f;
    }

    protected int setViewParams(int dy) {
        ViewGroup.LayoutParams lp = rlRootLoad.getLayoutParams();
        int tempHeight = lp.height;
        int newHeight = tempHeight + (dy);
        int minHeight = getHeadMinHeight();
        if (newHeight < minHeight) {
            newHeight = minHeight;
        }
        int maxHeight = getHeadMaxHeight();
        if (newHeight > maxHeight) {
            newHeight = maxHeight;
        }
        if (newHeight != lp.height) {
            lp.height = newHeight;
            rlRootLoad.setLayoutParams(lp);
            //setTargetViewOffset(newHeight);
        }
        return newHeight;
    }

    private int getHeadViewHeight() {
        return Math.max(0, rlRootLoad.getLayoutParams().height);
    }

    //返回head可以显示的最小高度
    private int getHeadMinHeight() {
        int temp = 0;
        if (STATE.AminRebound_Refresh == stateType) {
            temp = loadViewHeight;
        }
        return temp;
    }

    //返回head可以显示的最大高度
    private int getHeadMaxHeight() {
        int temp = headViewHeight;
        if (STATE.Empty == stateType || STATE.Init == stateType) {
            temp = headViewHeight;
        }
        if (STATE.AminRebound_Refresh == stateType || STATE.AminRebound_Init == stateType) {
            temp = headViewHeight;
        }
        if (STATE.Refresh == stateType || STATE.RefreshEnd_Init == stateType) {
            temp = loadViewHeight;
        }
        return temp;
    }

    //=======================设置自定义head结束===============

    private void ensureTarget() {
        // Don't bother getting the parent height if the parent hasn't been laid
        // out yet.
        if (mTarget == null) {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child != rlRootLoad) {
                    mTarget = child;
                    break;
                }
            }
           /* for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (!child.equals(mCircleView)) {
                    mTarget = child;
                    break;
                }
            }*/
        }
    }


    /**
     * @return Whether it is possible for the child view of this layout to
     * scroll up. Override this if the child view is a custom view.
     */
    public boolean canChildScrollUp() {
        ensureTarget();
        if (mTarget instanceof ListView) {
            return ListViewCompat.canScrollList((ListView) mTarget, -1);
        }
        return mTarget != null && mTarget.canScrollVertically(-1);
    }


    /**
     * Enables the legacy behavior of {@link #requestDisallowInterceptTouchEvent} from before
     * 1.1.0-alpha03, where the request is neither honored, nor propagated up to its parents,
     * in either of the following two cases:
     * <ul>
     *     <li>The child as an {@link AbsListView} and the runtime is API < 21</li>
     *     <li>The child has nested scrolling disabled</li>
     * </ul>
     * Use this method <em>only</em> if your application:
     * <ul>
     *     <li>is upgrading TestTeam from &lt; 1.1.1 to &gt;= 1.1.0-alpha03</li>
     *     <li>has a TestTeam, or its parent, that no longer responds to touch events
     *     when it should</li>
     *     <li>setting this method to {@code true} fixes that issue</li>
     * </ul>
     *
     * @param enabled {@code true} to enable the legacy behavior, {@code false} for default behavior
     * @deprecated Only use this method if the changes introduced in
     * {@link #requestDisallowInterceptTouchEvent} in version 1.1.0-alpha03 and 1.1.1
     * are breaking your application.
     */
    @Deprecated
    public void setLegacyRequestDisallowInterceptTouchEventEnabled(boolean enabled) {
        mEnableLegacyRequestDisallowInterceptTouch = enabled;
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean b) {
        if (mEnableLegacyRequestDisallowInterceptTouch &&
                ((android.os.Build.VERSION.SDK_INT < 21 && mTarget instanceof AbsListView) ||
                        (mTarget != null && !ViewCompat.isNestedScrollingEnabled(mTarget)))) {
            // Legacy behavior: if this is a List < L or another view that doesn't support
            // nested scrolling, ignore this request so that the vertical scroll event
            // isn't stolen
            return;
        }
        super.requestDisallowInterceptTouchEvent(b);
    }

    // NestedScrollingParent 3

    @Override
    public void onNestedScroll(@NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, @ViewCompat.NestedScrollType int type, @NonNull int[] consumed) {
        if (type != ViewCompat.TYPE_TOUCH) {
            return;
        }

        // This is a bit of a hack. onNestedScroll is typically called up the hierarchy of nested
        // scrolling parents/children, where each consumes distances before passing the remainder
        // to parents.  In our case, we want to try to run after children, and after parents, so we
        // first pass scroll distances to parents and consume after everything else has.
        int consumedBeforeParents = consumed[1];
        dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, mParentOffsetInWindow, type, consumed);
        int consumedByParents = consumed[1] - consumedBeforeParents;
        int unconsumedAfterParents = dyUnconsumed - consumedByParents;

        // There are two reasons why scroll distance may be totally consumed.  1) All of the nested
        // scrolling parents up the hierarchy implement NestedScrolling3 and consumed all of the
        // distance or 2) at least 1 nested scrolling parent doesn't implement NestedScrolling3 and
        // for comparability reasons, we are supposed to act like they have.
        //
        // We must assume 2) is the case because we have no way of determining that it isn't, and
        // therefore must fallback to a previous hack that was done before nested scrolling 3
        // existed.
        int remainingDistanceToScroll;
        if (unconsumedAfterParents == 0) {
            // The previously implemented hack is to see how far we were offset and assume that that
            // distance is equal to how much all of our parents consumed.
            remainingDistanceToScroll = dyUnconsumed + mParentOffsetInWindow[1];
        } else {
            remainingDistanceToScroll = unconsumedAfterParents;
        }

        // Not sure why we have to make sure the child can't scroll up... but seems dangerous to
        // remove.
        if (remainingDistanceToScroll < 0 && !canChildScrollUp()) {
            int move = Math.abs(remainingDistanceToScroll);
            move = (int) (move * getDragCoefficient());
            moveSpinner(move);
            // If we've gotten here, we need to consume whatever is left to consume, which at this
            // point is either equal to 0, or remainingDistanceToScroll.
            consumed[1] += unconsumedAfterParents;
        }
    }

    // NestedScrollingParent 2

    @Override
    public boolean onStartNestedScroll(View child, View target, int axes, int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            return onStartNestedScroll(child, target, axes);
        } else {
            return false;
        }
    }

    @Override
    public void onNestedScrollAccepted(View child, View target, int axes, int type) {
        // Should always be true because onStartNestedScroll returns false for all type !=
        // ViewCompat.TYPE_TOUCH, but check just in case.
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedScrollAccepted(child, target, axes);
        }
    }

    @Override
    public void onStopNestedScroll(View target, int type) {
        // Should always be true because onStartNestedScroll returns false for all type !=
        // ViewCompat.TYPE_TOUCH, but check just in case.
        if (type == ViewCompat.TYPE_TOUCH) {
            onStopNestedScroll(target);
        }
    }

    @Override
    public void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int type) {
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type, mNestedScrollingV2ConsumedCompat);
    }

    @Override
    public void onNestedPreScroll(View target, int dx, int dy, int[] consumed, int type) {
        // Should always be true because onStartNestedScroll returns false for all type !=
        // ViewCompat.TYPE_TOUCH, but check just in case.
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedPreScroll(target, dx, dy, consumed);
        }
    }

    // NestedScrollingParent 1

    @Override
    public boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) {
        return refreshOpen && isEnabled() && stateType == STATE.Init
                && (nestedScrollAxes & ViewCompat.SCROLL_AXIS_VERTICAL) != 0;
    }

    @Override
    public void onNestedScrollAccepted(View child, View target, int axes) {
        // Reset the counter of how much leftover scroll needs to be consumed.
        mNestedScrollingParentHelper.onNestedScrollAccepted(child, target, axes);
        mTarget = target;
        // Dispatch up to the nested parent
        startNestedScroll(axes & ViewCompat.SCROLL_AXIS_VERTICAL);
        //mTotalUnconsumed = 0;
        mNestedScrollInProgress = true;
    }

    @Override
    public void onNestedPreScroll(View target, int dx, int dy, int[] consumed) {
        // If we are in the middle of consuming, a scroll, then we want to move the spinner back up
        // before allowing the list to scroll
        int height = getHeadViewHeight();
        if (dy > 0 && height > 0) {
            int move = 0;
            if (dy > height) {
                move = (int) (height * getDragCoefficient());
                consumed[1] = (int) height;
            } else {
                move = (int) (dy * getDragCoefficient());
                consumed[1] = dy;
            }
            moveSpinner(-move);
        }

        // If a client layout is using a custom start position for the circle
        // view, they mean to hide it again before scrolling the child view
        // If we get back to mTotalUnconsumed == 0 and there is more to go, hide
        // the circle so it isn't exposed if its blocking content is moved
        /*if (mUsingCustomStart && dy > 0 && mTotalUnconsumed == 0 && Math.abs(dy - consumed[1]) > 0) {
            mCircleView.setVisibility(View.GONE);
        }*/

        // Now let our nested parent consume the leftovers
        int[] parentConsumed = mParentScrollConsumed;
        if (dispatchNestedPreScroll(dx - consumed[0], dy - consumed[1], parentConsumed, null)) {
            consumed[0] += parentConsumed[0];
            consumed[1] += parentConsumed[1];
        }
    }

    @Override
    public int getNestedScrollAxes() {
        return mNestedScrollingParentHelper.getNestedScrollAxes();
    }

    @Override
    public void onStopNestedScroll(View target) {
        mNestedScrollingParentHelper.onStopNestedScroll(target);
        mNestedScrollInProgress = false;
        stopNestedScroll();
        setStop();
    }

    @Override
    public void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, ViewCompat.TYPE_TOUCH, mNestedScrollingV2ConsumedCompat);
    }

    @Override
    public boolean onNestedPreFling(View target, float velocityX, float velocityY) {
        return dispatchNestedPreFling(velocityX, velocityY);
    }

    @Override
    public boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) {
        return dispatchNestedFling(velocityX, velocityY, consumed);
    }

    // NestedScrollingChild 3

    @Override
    public void dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, @Nullable int[] offsetInWindow, @ViewCompat.NestedScrollType int type, @NonNull int[] consumed) {
        if (type == ViewCompat.TYPE_TOUCH) {
            mNestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type, consumed);
        }
    }

    // NestedScrollingChild 2

    @Override
    public boolean startNestedScroll(int axes, int type) {
        return type == ViewCompat.TYPE_TOUCH && startNestedScroll(axes);
    }

    @Override
    public void stopNestedScroll(int type) {
        if (type == ViewCompat.TYPE_TOUCH) {
            stopNestedScroll();
        }
    }

    @Override
    public boolean hasNestedScrollingParent(int type) {
        return type == ViewCompat.TYPE_TOUCH && hasNestedScrollingParent();
    }

    @Override
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offsetInWindow, int type) {
        return type == ViewCompat.TYPE_TOUCH && mNestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type);
    }

    @Override
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow, int type) {
        return type == ViewCompat.TYPE_TOUCH && dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow);
    }

    // NestedScrollingChild 1

    @Override
    public void setNestedScrollingEnabled(boolean enabled) {
        mNestedScrollingChildHelper.setNestedScrollingEnabled(enabled);
    }

    @Override
    public boolean isNestedScrollingEnabled() {
        return mNestedScrollingChildHelper.isNestedScrollingEnabled();
    }

    @Override
    public boolean startNestedScroll(int axes) {
        return mNestedScrollingChildHelper.startNestedScroll(axes);
    }

    @Override
    public void stopNestedScroll() {
        mNestedScrollingChildHelper.stopNestedScroll();
    }

    @Override
    public boolean hasNestedScrollingParent() {
        return mNestedScrollingChildHelper.hasNestedScrollingParent();
    }

    @Override
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offsetInWindow) {
        return mNestedScrollingChildHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow);
    }

    @Override
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow) {
        return mNestedScrollingChildHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow);
    }

    @Override
    public boolean dispatchNestedFling(float velocityX, float velocityY, boolean consumed) {
        return mNestedScrollingChildHelper.dispatchNestedFling(velocityX, velocityY, consumed);
    }

    @Override
    public boolean dispatchNestedPreFling(float velocityX, float velocityY) {
        return mNestedScrollingChildHelper.dispatchNestedPreFling(velocityX, velocityY);
    }


    private String tag = "这里是滑动逻辑_";

    private void startDragging(float y) {
        float yDiff = y - firstY;
        //内容下滑 yDiff>0 内容上划 yDiff<0
        if (appBarOffset == 0 && yDiff > mTouchSlop && !mIsBeingDragged) {
            mIsBeingDragged = true;
        }
        if (appBarOffset == 0 && getHeadViewHeight() > 0 && !mIsBeingDragged) {
            mIsBeingDragged = true;
        }
    }

    private boolean mIsBeingDragged;//true 被拦截

    private static int INVALID_POINTER = -1;
    private int mActivePointerId = INVALID_POINTER;

    private float firstY;

    //事件 分发：
    // true 拦截事件 → 后续该触摸事件序列（MOVE/UP）会直接交给当前 ViewGroup 的 onTouchEvent 处理，子 View 再也收不到；
    //false 不拦截
    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        ensureTarget();
        int action = ev.getActionMasked();
        int pointerIndex;

        if (mReturningToStart && action == MotionEvent.ACTION_DOWN) {
            mReturningToStart = false;
        }

        if (!refreshOpen || !isEnabled() || mReturningToStart || canChildScrollUp() || mRefreshing || mNestedScrollInProgress) {
            // Fail fast if we're not in a state where a swipe is possible
            return false;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                //setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCircleView.getTop());
                mActivePointerId = ev.getPointerId(0);
                mIsBeingDragged = false;

                pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    return false;
                }
                firstY = ev.getY(pointerIndex);
                lastY = firstY;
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

    private float lastY;

    //事件被拦击以后走这里
    //true 消费事件
    //false 事件没有被消费
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        int pointerIndex = -1;
        if (mReturningToStart && action == MotionEvent.ACTION_DOWN) {
            mReturningToStart = false;
        }

        if (!refreshOpen || !isEnabled() || mReturningToStart || canChildScrollUp() || mRefreshing || mNestedScrollInProgress) {
            // Fail fast if we're not in a state where a swipe is possible
            return false;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                mActivePointerId = ev.getPointerId(0);
                mIsBeingDragged = false;
                //
                //setTargetOffsetTopAndBottom(mOriginalOffsetTop - mCircleView.getTop());
                pointerIndex = ev.findPointerIndex(mActivePointerId);
                if (pointerIndex < 0) {
                    return false;
                }
                lastY = ev.getY(pointerIndex);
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
                    float overscrollTop = (y - lastY) * getDragCoefficient();
                    lastY = y;
                    //if (overscrollTop > 0) {
                    // While the spinner is being dragged down, our parent shouldn't try
                    // to intercept touch events. It will stop the drag gesture abruptly.
                    getParent().requestDisallowInterceptTouchEvent(true);
                    moveSpinner(overscrollTop);
                   /* } else {
                        return false;
                    }*/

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
                    //float y = ev.getY(pointerIndex);
                    //float overscrollTop = (y - mInitialMotionY) * getDragCoefficient();
                    //finishSpinner(overscrollTop);

                    mIsBeingDragged = false;
                    setStop();
                }
                mActivePointerId = INVALID_POINTER;
                return false;
            }
            case MotionEvent.ACTION_CANCEL:
                return false;
        }

        return true;
    }

    private void onSecondaryPointerUp(MotionEvent ev) {
        int pointerIndex = ev.getActionIndex();
        int pointerId = ev.getPointerId(pointerIndex);
        if (pointerId == mActivePointerId) {
            // This was our active pointer going up. Choose a new
            // active pointer and adjust accordingly.
            int newPointerIndex = pointerIndex == 0 ? 1 : 0;
            mActivePointerId = ev.getPointerId(newPointerIndex);
        }
    }

    void moveToStart(float interpolatedTime) {
        // int targetTop = (mFrom + (int) ((mOriginalOffsetTop - mFrom) * interpolatedTime));
        //int offset = targetTop - mCircleView.getTop();
        //setTargetOffsetTopAndBottom(offset);
    }

    //移动
    private void moveSpinner(float overscrollTop) {
        setViewParams((int) overscrollTop);
    }


    void setTargetOffsetTopAndBottom(int offset) {
        // mCircleView.bringToFront();
        // ViewCompat.offsetTopAndBottom(mCircleView, offset);
        // mCurrentTargetOffsetTop = mCircleView.getTop();
    }

    //================================状态====================================
    protected STATE stateType = STATE.Empty;

    // 修改stateType的状态  （1： Init 2： Refresh）
    public static enum STATE {

        Empty,//空
        Init,//初始状态
        Refresh, //刷新状态
        RefreshEnd_Init,//刷新结束状态->Init
        AminRebound_Refresh,//回弹动画->Refresh
        AminRebound_Init//回弹动画->Init
    }


    //=======================================动画======================
    private void setStop() {
        if (stateType != STATE.Init) {
            //只有初始化状态 才有回弹
            return;
        }
        if (animationRebound != null && animationRebound.isAnimRunning()) {
            //正在动画就停止
            return;
        }
        int viewHeight = getHeadViewHeight();
        int teamHeight = 0;
        int tempType = 0;
        if (viewHeight >= loadViewHeight) {
            //只显示大于loadViewHeight的部分
            teamHeight = viewHeight - loadViewHeight;
            tempType = 2;
        } else {
            //全部消失
            teamHeight = viewHeight;
            tempType = 1;
        }
        if (teamHeight == 0 && tempType == 2) {
            stateType = STATE.Refresh;
            mRefreshing = true;
            setOnRefresh();
            return;
        }
        if (teamHeight == 0) {
            return;
        }
        setReboundAnimator(tempType, teamHeight);
    }

    //===================回弹动画======================================
    private AnimationManager animationRebound;

    /**
     * @param type      修改stateType的状态  （1： Init 2： Refresh）
     * @param velocityY 移动距离
     */
    private void setReboundAnimator(int type, int velocityY) {
        if (type == 1) {
            stateType = STATE.AminRebound_Init;
        }
        if (type == 2) {
            stateType = STATE.AminRebound_Refresh;
        }
        animationRebound = new AnimationManager();
        animationRebound.setTypeState(type);
        animationRebound.setAnimatorPar(velocityY, new OnAnimationListener() {
            //上次移动距离
            private float upMoveValue;
            //移动总距离
            private float numTotal;

            @Override
            public void onAnimationStart(AnimationManager manager, Animator animation) {

            }

            @Override
            public void onAnimationEnd(AnimationManager manager, Animator animation) {
                // 修改stateType的状态  （1： Init 2： Refresh）
                switch (manager.typeState) {
                    case 1:
                        int viewHeight = getHeadViewHeight();
                        if (viewHeight != 0) {
                            setViewParams(-viewHeight);
                        }
                        stateType = STATE.Init;
                        break;
                    case 2:
                        viewHeight = getHeadViewHeight();
                        int tempHeight = viewHeight - loadViewHeight;
                        if (tempHeight != 0) {
                            setViewParams(-tempHeight);
                        }
                        stateType = STATE.Refresh;
                        mRefreshing = true;
                        // 先进入刷新态，允许监听器同步结束刷新。
                        setOnRefresh();
                        break;
                }
            }

            @Override
            public void onAnimationUpdate(AnimationManager manager, ValueAnimator animation) {
                //动画移动速度
                float value = (float) animation.getAnimatedValue(); // 获取当前动画值
                long animationTime = animation.getCurrentPlayTime(); // 获取动画已播放的时间（毫秒）
                int move = (int) (value - upMoveValue);
                if (move > 0) {
                    upMoveValue = value;
                }
                if (value == manager.animDistance) {
                    move = (int) (manager.animDistance - numTotal) + 1;
                }
                String str = "隐藏";
                numTotal += move;
                if (move > 0) {
                    setViewParams(-move);
                } else {
                }
                //
            }
        });
    }

    //设置刷新
    protected void setOnRefresh() {
        if (rlRootLoad != null && rlRootLoad instanceof RefreshHeadView) {
            ((RefreshHeadView) rlRootLoad).setLoading();
        }
        if (mListener != null) {
            mListener.onRefresh();
        }
    }

    //============================惯性动画（显示和消失动画 这里没有）===================================================
    private AnimationManager animationFling;
    private AnimationManager animationFinish;
    private int animationType;

    /**
     * @param type      显示和消失动画
     * @param velocityY 正数：子 View 内容向上滚动；  负数：子 View 内容向下滚动；
     * @param
     * @return true 已消耗
     */
    private boolean setFlingAnimator(int type, float velocityY) {
        if (stateType != STATE.Refresh) {
            return false;
        }
        if (animationRebound != null && animationRebound.isAnimRunning()) {
            //正在回弹动画
            return false;
        }
        if (velocityY == 0) {
            return false;
        }
        int viewHeight = getHeadViewHeight();
        int tempHeight = 0;
        int y = (int) Math.abs(velocityY);
        if (velocityY > 0) {
            if (viewHeight == 0) {
                return false;
            }
            //head 全部消失
            //tempHeight = Math.min(height, y);
            tempHeight = viewHeight;
            animationType = 1;
        }
        if (velocityY < 0) {
            //head 全部显示
            int maxHeight = getHeadMaxHeight();
            if (viewHeight >= maxHeight) {
                return false;
            }
            int surplusHeight = maxHeight - viewHeight;
            //tempHeight = Math.min(surplusHeight, y);
            tempHeight = surplusHeight;
            animationType = 2;
        }

        //消失 或者全部显示
        animationFling = new AnimationManager();
        animationFling.setAnimatorPar(tempHeight, new OnAnimationListener() {
            //上次移动距离
            private float upMoveValue;
            //移动总距离
            private float numTotal;

            @Override
            public void onAnimationStart(AnimationManager manager, Animator animation) {

            }

            @Override
            public void onAnimationEnd(AnimationManager manager, Animator animation) {

            }

            @Override
            public void onAnimationUpdate(AnimationManager manager, ValueAnimator animation) {
                //动画移动速度
                float value = (float) animation.getAnimatedValue(); // 获取当前动画值
                long animationTime = animation.getCurrentPlayTime(); // 获取动画已播放的时间（毫秒）

                int move = (int) (value - upMoveValue);
                if (move > 0) {
                    upMoveValue = value;
                }
                if (value == manager.animDistance) {
                    move = (int) (manager.animDistance - numTotal) + 1;
                }
                String str = "";
                if (animationType == 1 && move > 0) {
                    str = "隐藏";
                    numTotal += move;
                    setViewParams(-move);
                }
                if (animationType == 2 && move > 0) {
                    numTotal += move;
                    setViewParams(move);
                    str = "显示";
                }
            }
        });
        return true;
    }

    //====================设置下拉刷新 结束动画=======================================
    /** 主动刷新会展开刷新头，并触发与下拉手势相同的监听器。 */
    public void setRefreshing() {
        if (stateType != STATE.Init) return;
        stateType = STATE.Refresh;
        mRefreshing = true;
        setViewParams(loadViewHeight - rlRootLoad.getLayoutParams().height);
        setOnRefresh();
    }

    public boolean isRefreshing() {
        return mRefreshing;
    }

    public void setRefreshingEnd() {
        if (stateType == STATE.AminRebound_Refresh || stateType == STATE.AminRebound_Init) {
            resetRefresh();
            return;
        }
        if (stateType != STATE.Refresh) {
            setRefreshEnd();
            return;
        }
        stateType = STATE.RefreshEnd_Init;
        mRefreshing = false;
        if (animationFling != null && animationFling.isAnimRunning()) {
            animationFling.setAnimStop();
        }
        int viewHeight = getHeadViewHeight();
        if (viewHeight == 0) {
            stateType = STATE.Init;
            setRefreshEnd();
            return;
        }
        animationFinish = new AnimationManager();
        animationFinish.setAnimatorPar(viewHeight, new OnAnimationListener() {
            //上次移动距离
            private float upMoveValue;
            //移动总距离
            private float numTotal;

            @Override
            public void onAnimationStart(AnimationManager manager, Animator animation) {

            }

            @Override
            public void onAnimationEnd(AnimationManager manager, Animator animation) {
                // 修改stateType的状态
                stateType = STATE.Init;
                setViewParams(-getHeadViewHeight());
                setRefreshEnd();
            }

            @Override
            public void onAnimationUpdate(AnimationManager manager, ValueAnimator animation) {
                //动画移动速度
                float value = (float) animation.getAnimatedValue(); // 获取当前动画值
                long animationTime = animation.getCurrentPlayTime(); // 获取动画已播放的时间（毫秒）
                int move = (int) (value - upMoveValue);
                if (move > 0) {
                    upMoveValue = value;
                }
                if (value == manager.animDistance) {
                    move = (int) (manager.animDistance - numTotal) + 1;
                }
                String str = "隐藏";
                numTotal += move;
                if (move > 0) {
                    setViewParams(-move);
                }
                //
            }
        });
    }

    //刷新完成
    protected void setRefreshEnd() {
        if (rlRootLoad != null && rlRootLoad instanceof RefreshHeadView) {
            ((RefreshHeadView) rlRootLoad).setCompleted();
        }
    }

    private void resetRefresh() {
        if (animationRebound != null) animationRebound.setAnimStop();
        if (animationFling != null) animationFling.setAnimStop();
        if (animationFinish != null) animationFinish.setAnimStop();
        stateType = STATE.Init;
        mRefreshing = false;
        mNestedScrollInProgress = false;
        mIsBeingDragged = false;
        if (rlRootLoad != null) {
            setViewParams(-rlRootLoad.getLayoutParams().height);
            setRefreshEnd();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        resetRefresh();
        stopNestedScroll();
        super.onDetachedFromWindow();
    }

    class AnimationManager {
        private ValueAnimator animator;
        private boolean cancelled;
        //移动总距离
        private int animDistance;
        // 修改stateType的状态  （1： Init 2： Refresh）
        private int typeState;

        private void setTypeState(int typeState) {
            this.typeState = typeState;
        }

        private boolean isAnimRunning() {
            return animator.isRunning();
        }

        private void setAnimStop() {
            animator.cancel();
        }

        /**
         * @param animationDistance 移动距离
         */
        private void setAnimatorPar(int animationDistance, OnAnimationListener listener) {
            animDistance = animationDistance;
            animator = ValueAnimator.ofFloat(0, animationDistance);
            //
            float temp = ((float) animationDistance) / 100;
            //每100的距离 移动时间是50毫秒
            int time = (int) (temp * 50);
            if (time == 0) {
                time = 10;
            }
            animator.setDuration(time);
            animator.setInterpolator(new AccelerateDecelerateInterpolator()); // 插值器（先加速后减速）
            // animator.setRepeatCount(ValueAnimator.INFINITE); // 重复次数（INFINITE 无限）
            // animator.setRepeatMode(ValueAnimator.REVERSE); // 重复模式（REVERSE 反向，RESTART 重启）
            animator.addListener(new Animator.AnimatorListener() {

                @Override
                public void onAnimationStart(@NonNull Animator animation) {
                    listener.onAnimationStart(AnimationManager.this, animation);
                }

                @Override
                public void onAnimationEnd(@NonNull Animator animation) {
                    if (!cancelled) listener.onAnimationEnd(AnimationManager.this, animation);
                }

                @Override
                public void onAnimationCancel(@NonNull Animator animation) {
                    cancelled = true;
                }

                @Override
                public void onAnimationRepeat(@NonNull Animator animation) {
                    //动画重复
                }
            });
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(@NonNull ValueAnimator animation) {
                    listener.onAnimationUpdate(AnimationManager.this, animation);
                }
            });

            animator.start();
        }
    }

    interface OnAnimationListener {
        void onAnimationStart(AnimationManager manager, Animator animation);

        void onAnimationEnd(AnimationManager manager, Animator animation);

        void onAnimationUpdate(AnimationManager manager, ValueAnimator animation);
    }

    private OnRefreshListener mListener;

    public void setOnRefreshListener(@Nullable OnRefreshListener listener) {
        mListener = listener;
    }

    public interface OnRefreshListener {

        void onRefresh();
    }


}
