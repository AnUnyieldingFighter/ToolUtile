package tools.library.view.refresh.tab;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;

import com.lib.tools.R;
import tools.library.view.refresh.head.RefreshHeadView;

/**
 * 只支持 CoordinatorLayout 的外层下拉刷新容器。
 *
 * 推荐结构：
 * RefreshLayoutTab
 *   - RefreshHeadView
 *   - CoordinatorLayout(AppBarLayout + ViewPager2/列表内容)
 *
 * 设计思路：
 * 1. AppBar 折叠时不接管手势，先交给 CoordinatorLayout 展开头部。
 * 2. AppBar 完全展开并且当前列表到顶后，才接管下拉，整体露出刷新头。
 * 3. 刷新中允许列表继续滚动，刷新头可被上滑收起，回到顶部后仍可再次拉出。
 */
public class RefreshLayoutCoordinator extends LinearLayout {

    private static final int STATE_IDLE = 0;
    private static final int STATE_DRAGGING = 1;
    private static final int STATE_SETTLING = 2;
    private static final int STATE_REFRESHING = 3;
    private static final int MODE_UNDECIDED = 0;
    private static final int MODE_CHILD = 1;
    private static final int MODE_REFRESH = 2;
    private static final int MODE_PARENT = 3;

    private CoordinatorLayout coordinatorLayout;
    private View headView;
    private int headMaxHeight;
    private int refreshHeight;
    private int state = STATE_IDLE;
    private int touchSlop;

    private float downX;
    private float downY;
    private float lastY;
    private float dragRemainder;
    private boolean isDragging;
    private boolean isRefreshOpen = true;
    private int gestureMode = MODE_UNDECIDED;
    private boolean downInHorizontalTouchView;

    private ValueAnimator heightAnimator;
    private OnRefreshListener refreshListener;
    private CanRefreshChecker canRefreshChecker;
    private View horizontalTouchView;
    private final int[] tempLocation = new int[2];

    public RefreshLayoutCoordinator(Context context) {
        super(context);
        init(context);
    }

    public RefreshLayoutCoordinator(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);
        ViewCompat.setNestedScrollingEnabled(this, false);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        headMaxHeight = context.getResources().getDimensionPixelSize(R.dimen.tools_refresh_max_height);
        refreshHeight = context.getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        headView = findViewById(R.id.tools_refresh_head);
        findCoordinatorLayoutFromChildren();
        setHeadHeight(0);
        setHeadCompleted();
    }

    private void findCoordinatorLayoutFromChildren() {
        if (coordinatorLayout != null) {
            return;
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof CoordinatorLayout) {
                coordinatorLayout = (CoordinatorLayout) child;
                return;
            }
        }
    }

    /**
     * 绑定唯一支持的内容容器。该控件只面向 CoordinatorLayout，不处理 RecyclerView/NestedScrollView 直连场景。
     */
    public void setCoordinatorLayoutTag(CoordinatorLayout coordinatorLayout) {
        this.coordinatorLayout = coordinatorLayout;
    }

    /**
     * 页面层提供真实刷新边界：
     * 例如 AppBar 已完全展开 && 当前 ViewPager 页面里的 RecyclerView 已经到顶部。
     */
    public void setCanRefreshChecker(@Nullable CanRefreshChecker checker) {
        this.canRefreshChecker = checker;
    }

    /**
     * 绑定内部带横向手势的区域，例如 banner 里的 ViewPager2。
     * 从该区域按下时，外层刷新会等方向明确后再露出刷新头，避免轻微斜滑打断 banner 触摸流。
     */
    public void setHorizontalTouchView(@Nullable View view) {
        horizontalTouchView = view;
    }

    public void setOnRefreshListener(@Nullable OnRefreshListener listener) {
        this.refreshListener = listener;
    }

    public void setRefreshOpen(boolean refreshOpen) {
        isRefreshOpen = refreshOpen;
    }

    public boolean isRefreshing() {
        return state == STATE_REFRESHING;
    }

    /**
     * 主动触发刷新。
     * 刷新头缓慢展开到刷新高度，完整显示后进入刷新状态并回调刷新监听。
     */
    public void setRefreshing() {
        if (headView == null || refreshHeight <= 0) {
            return;
        }
        if (state == STATE_REFRESHING || state == STATE_SETTLING) {
            return;
        }
        if (heightAnimator != null && heightAnimator.isRunning()) {
            return;
        }
        animateHeadTo(refreshHeight, STATE_REFRESHING, true, 420);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        // 不在 MOVE 中途拦截子控件，避免 RecyclerView/ViewPager 收到 CANCEL 后出现“断触”。
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (!isRefreshOpen || coordinatorLayout == null || headView == null) {
            return super.dispatchTouchEvent(event);
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                lastY = downY;
                isDragging = false;
                dragRemainder = 0f;
                gestureMode = MODE_UNDECIDED;
                downInHorizontalTouchView = isTouchInView(horizontalTouchView, event);
                if (downInHorizontalTouchView) {
                    // banner 内有 ViewPager2，DOWN 后先保护本次触摸流，防止 Coordinator/AppBar 在首个 MOVE 抢走事件。
                    setHorizontalTouchProtect(true);
                }
                super.dispatchTouchEvent(event);
                // 根刷新容器需要接住 DOWN，保证后续 MOVE/UP 可以连续进入 dispatchTouchEvent。
                return true;

            case MotionEvent.ACTION_MOVE:
                boolean childHandled = super.dispatchTouchEvent(event);
                float dy = event.getY() - lastY;
                float totalX = event.getX() - downX;
                float totalY = event.getY() - downY;
                lastY = event.getY();

                if (state == STATE_SETTLING) {
                    return childHandled;
                }
                if (!isDragging) {
                    if (shouldKeepBannerGestureForChild(totalX, totalY)) {
                        return childHandled;
                    }
                    if (Math.abs(totalY) <= touchSlop || Math.abs(totalY) <= Math.abs(totalX)) {
                        return childHandled;
                    }
                    if (totalY <= 0 && getHeadHeight() == 0) {
                        return childHandled;
                    }
                }

                boolean refreshHandled = handleDrag(dy);
                if (refreshHandled) {
                    // 这里只标记外层正在刷新拖动，不中断子控件的手势流，避免未抬手就 CANCEL。
                    isDragging = true;
                }
                return childHandled || refreshHandled;

            case MotionEvent.ACTION_UP:
                boolean wasDragging = isDragging;
                boolean upHandled = super.dispatchTouchEvent(event);
                setHorizontalTouchProtect(false);
                finishDrag();
                return upHandled || wasDragging;

            case MotionEvent.ACTION_CANCEL:
                boolean wasCancelDragging = isDragging;
                boolean cancelHandled = super.dispatchTouchEvent(event);
                setHorizontalTouchProtect(false);
                cancelDrag();
                return cancelHandled || wasCancelDragging;

            default:
                return super.dispatchTouchEvent(event);
        }
    }

    private boolean shouldKeepBannerGestureForChild(float totalX, float totalY) {
        if (!downInHorizontalTouchView) {
            return false;
        }
        if (gestureMode == MODE_CHILD) {
            // 横向 banner 已接管本次手势，持续禁止父层中途拦截。
            setHorizontalTouchProtect(true);
            return true;
        }
        if (gestureMode == MODE_REFRESH) {
            setHorizontalTouchProtect(true);
            return false;
        }
        if (gestureMode == MODE_PARENT) {
            setHorizontalTouchProtect(false);
            return true;
        }

        float absX = Math.abs(totalX);
        float absY = Math.abs(totalY);
        if (absX <= touchSlop && absY <= touchSlop) {
            setHorizontalTouchProtect(true);
            return true;
        }
        if (absX > touchSlop && absX >= absY) {
            gestureMode = MODE_CHILD;
            setHorizontalTouchProtect(true);
            return true;
        }
        if (totalY < -touchSlop) {
            // banner 区域向上滑动时交还给 AppBar，保持头部可折叠。
            gestureMode = MODE_PARENT;
            setHorizontalTouchProtect(false);
            return true;
        }
        if (totalY > touchSlop * 2f && absY > absX * 1.5f) {
            if (getHeadHeight() > 0 || canStartPull()) {
                gestureMode = MODE_REFRESH;
                setHorizontalTouchProtect(true);
                return false;
            }
            // 还没到刷新边界时不要露出刷新头，让 Coordinator 继续处理展开逻辑。
            gestureMode = MODE_PARENT;
            setHorizontalTouchProtect(false);
            return true;
        }

        // 斜向或方向还不稳定时先不改刷新头高度，减少 banner 下拉时的布局抖动和断触。
        setHorizontalTouchProtect(true);
        return true;
    }

    private boolean handleDrag(float dy) {
        if (dy > 0 && getHeadHeight() == 0 && !canStartPull()) {
            return false;
        }
        if (dy < 0 && getHeadHeight() == 0) {
            return false;
        }

        cancelHeightAnimator();
        if (state != STATE_REFRESHING) {
            state = STATE_DRAGGING;
        }

        int move = getDragMove(dy);
        if (move == 0) {
            return true;
        }
        int maxHeight = state == STATE_REFRESHING ? refreshHeight : headMaxHeight;
        setHeadHeight(clamp(getHeadHeight() + move, 0, maxHeight));
        return true;
    }

    private int getDragMove(float dy) {
        float coefficient = getHeadHeight() < refreshHeight ? 0.5f : 0.35f;
        float move = dy * coefficient + dragRemainder;
        int result = (int) move;
        dragRemainder = move - result;
        return result;
    }

    private void finishDrag() {
        isDragging = false;
        dragRemainder = 0f;
        if (state == STATE_REFRESHING) {
            // 刷新中不强制回弹，允许用户把刷新头滑走后继续浏览内容。
            return;
        }
        if (getHeadHeight() >= refreshHeight) {
            animateHeadTo(refreshHeight, STATE_REFRESHING, true);
        } else {
            animateHeadTo(0, STATE_IDLE, false);
        }
    }

    private void cancelDrag() {
        isDragging = false;
        dragRemainder = 0f;
        if (state != STATE_REFRESHING && getHeadHeight() > 0) {
            // 系统取消手势时不触发刷新，直接收回已露出的刷新头。
            animateHeadTo(0, STATE_IDLE, false);
        }
    }

    private boolean canStartPull() {
        if (canRefreshChecker != null) {
            return canRefreshChecker.canRefresh();
        }
        // 没有业务边界回调时，只做保底判断；复杂页面建议一定由页面层传入 checker。
        return coordinatorLayout != null && !ViewCompat.canScrollVertically(coordinatorLayout, -1);
    }

    private boolean isTouchInView(@Nullable View view, MotionEvent event) {
        if (view == null || view.getVisibility() != VISIBLE || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return false;
        }
        view.getLocationOnScreen(tempLocation);
        float rawX = event.getRawX();
        float rawY = event.getRawY();
        return rawX >= tempLocation[0]
                && rawX <= tempLocation[0] + view.getWidth()
                && rawY >= tempLocation[1]
                && rawY <= tempLocation[1] + view.getHeight();
    }

    private void setHorizontalTouchProtect(boolean protect) {
        if (horizontalTouchView == null || horizontalTouchView.getParent() == null) {
            return;
        }
        horizontalTouchView.getParent().requestDisallowInterceptTouchEvent(protect);
    }

    private void animateHeadTo(int targetHeight, int endState, boolean notifyRefresh) {
        int startHeight = getHeadHeight();
        int distance = Math.abs(targetHeight - startHeight);
        int duration = Math.max(80, Math.min(260, distance * 2));
        animateHeadTo(targetHeight, endState, notifyRefresh, duration);
    }

    private void animateHeadTo(int targetHeight, int endState, boolean notifyRefresh, int duration) {
        cancelHeightAnimator();
        state = STATE_SETTLING;
        int startHeight = getHeadHeight();
        int distance = Math.abs(targetHeight - startHeight);
        if (distance == 0) {
            finishAnimate(endState, notifyRefresh);
            return;
        }

        heightAnimator = ValueAnimator.ofInt(startHeight, targetHeight);
        heightAnimator.setDuration(duration);
        heightAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        heightAnimator.addUpdateListener(animation -> setHeadHeight((int) animation.getAnimatedValue()));
        heightAnimator.addListener(new Animator.AnimatorListener() {
            private boolean canceled;

            @Override
            public void onAnimationStart(Animator animation) {
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!canceled) {
                    finishAnimate(endState, notifyRefresh);
                }
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationRepeat(Animator animation) {
            }
        });
        heightAnimator.start();
    }

    private void finishAnimate(int endState, boolean notifyRefresh) {
        heightAnimator = null;
        state = endState;
        if (notifyRefresh) {
            // 先进入刷新态再回调业务，避免业务同步结束刷新时状态还停在回弹中。
            setHeadLoading();
            if (refreshListener != null) {
                refreshListener.onRefresh();
            }
        }
    }

    public void setRefreshingEnd() {
        if (headView == null) {
            state = STATE_IDLE;
            return;
        }
        setHeadCompleted();
        animateHeadTo(0, STATE_IDLE, false);
    }

    private void cancelHeightAnimator() {
        if (heightAnimator != null && heightAnimator.isRunning()) {
            heightAnimator.cancel();
        }
        heightAnimator = null;
    }

    private int getHeadHeight() {
        if (headView == null || headView.getLayoutParams() == null) {
            return 0;
        }
        return headView.getLayoutParams().height;
    }

    private void setHeadHeight(int height) {
        if (headView == null) {
            return;
        }
        ViewGroup.LayoutParams lp = headView.getLayoutParams();
        if (lp == null) {
            lp = new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0);
        }
        if (lp.height == height) {
            return;
        }
        lp.height = height;
        headView.setLayoutParams(lp);
    }

    private void setHeadLoading() {
        if (headView instanceof RefreshHeadView) {
            ((RefreshHeadView) headView).setLoading();
        }
    }

    private void setHeadCompleted() {
        if (headView instanceof RefreshHeadView) {
            ((RefreshHeadView) headView).setCompleted();
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelHeightAnimator();
        super.onDetachedFromWindow();
    }

    public interface CanRefreshChecker {
        boolean canRefresh();
    }

    public interface OnRefreshListener {
        void onRefresh();
    }
}
