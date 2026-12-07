package tools.library.view.refresh.line;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.RecyclerView;

import com.lib.tools.R;

import tools.library.view.refresh.head.RefreshHeadView;

/**
 * 线性刷新
 * 下拉刷新容器。
 * 目前支持 RecyclerView 和 NestedScrollView 作为主滚动内容。
 */
public class RefreshLayoutLine extends BaseRefreshLl {

    //主动刷新时展开刷新头的动画，避免直接修改高度造成界面跳变。
    private ValueAnimator refreshingAnimator;

    public RefreshLayoutLine(Context context) {
        super(context);
    }

    public RefreshLayoutLine(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        rlRootLoad = findViewById(R.id.tools_refresh_head);
        headViewHeight = getContext().getResources().getDimensionPixelSize(R.dimen.tools_refresh_max_height);
        loadViewHeight = getContext().getResources().getDimensionPixelSize(R.dimen.tools_refresh_trigger_height);
        stateType = STATE.Init;
    }

    // 内容是否还能继续向上滚动；能滚动时说明还没有到顶部，不能触发下拉刷新。
    private boolean canChildScrollToTop() {
        if (mTargetView == null) {
            return false;
        }
        return ViewCompat.canScrollVertically(mTargetView, -1);
    }

    private Object obtTag;

    // 复杂布局中明确指定 RecyclerView，避免内部其他滚动控件误触发刷新。
    public void setRecyclerViewTag(RecyclerView obtTag) {
        this.obtTag = obtTag;
    }

    // 页面主内容是 NestedScrollView 时，用它作为刷新锚点。
    public void setScrollViewTag(NestedScrollView obtTag) {
        this.obtTag = obtTag;
    }

    // 暂未接入 CoordinatorLayout 刷新，保留入口但不作为有效刷新目标。
    public void setCoordinatorLayoutTag(CoordinatorLayout obtTag) {
        this.obtTag = obtTag;
    }

    @Override
    protected boolean isStartNestedScroll(View child, View target, int nestedScrollAxes) {
        if (!isRefreshOpen) {
            return false;
        }
        // 只处理垂直方向，避免横向 RecyclerView 误触发下拉刷新。
        if ((nestedScrollAxes & ViewCompat.SCROLL_AXIS_VERTICAL) == 0) {
            return false;
        }
        boolean result = isRefreshTarget(target);
        if (result) {
            mTargetView = target;
        }
        return result;
    }

    private boolean isRefreshTarget(View target) {
        if (!(target instanceof RecyclerView) && !(target instanceof NestedScrollView)) {
            return false;
        }
        return obtTag == null || obtTag == target;
    }

    // false 全面禁止嵌套滑动刷新 UI。
    private boolean isRefreshOpen = true;

    public void setRefreshOpen(boolean isRefreshOpen) {
        this.isRefreshOpen = isRefreshOpen;
    }

    /**
     * dy > 0：内容向上滚动，优先收起刷新头。
     * dy < 0：内容向下滚动，到顶部后露出刷新头。
     */
    @Override
    protected void setPreScroll(View target, int dx, int dy, int[] consumed) {
        if (dy > 0) {
            setDataLoadHide(dy, consumed);
        }
        if (dy < 0) {
            setDataLoadShow(dy, consumed);
        }
    }

    private void setDataLoadShow(int dy, int[] consumed) {
        if (canChildScrollToTop()) {
            return;
        }
        // 使用父类的小数位移累积，慢速拖动也能连续露出刷新头。
        int temp = getDragMove(dy);
        setViewParams(-temp);
        consumed[1] = dy;
    }

    private void setDataLoadHide(int dy, int[] consumed) {
        int height = getHeadViewHeight();
        if (height == 0) {
            return;
        }
        // 使用父类的小数位移累积，避免慢速收起时出现顿挫。
        int temp = getDragMove(dy);
        setViewParams(-temp);
        consumed[1] = dy;
    }

    @Override
    protected void setTargetViewOffset(float dis) {
        // 当前布局通过刷新头高度推动内容，不额外平移目标 View，避免双重偏移。
    }

    @Override
    protected void setOnRefresh() {
        //开始刷新
        if (rlRootLoad instanceof RefreshHeadView) {
            ((RefreshHeadView) rlRootLoad).setLoading();
        }
        super.setOnRefresh();
    }

    @Override
    protected void setRefreshEnd() {
        //刷新完成
        if (rlRootLoad instanceof RefreshHeadView) {
            ((RefreshHeadView) rlRootLoad).setCompleted();
        }
        super.setRefreshEnd();
    }

    /**
     * 主动触发一次刷新。
     * 刷新头会从当前高度缓慢展开到刷新阈值，展开完成后进入刷新状态并回调原有刷新监听。
     */
    public void setRefreshing() {
        if (rlRootLoad == null || loadViewHeight <= 0) {
            return;
        }
        if (stateType == STATE.Refresh
                || stateType == STATE.AminRebound_Refresh
                || stateType == STATE.AminRebound_Init
                || stateType == STATE.RefreshEnd_Init) {
            return;
        }
        if (refreshingAnimator != null && refreshingAnimator.isRunning()) {
            return;
        }

        ViewGroup.LayoutParams layoutParams = rlRootLoad.getLayoutParams();
        if (layoutParams == null) {
            return;
        }
        int startHeight = Math.max(0, layoutParams.height);
        int targetHeight = loadViewHeight;
        if (startHeight == targetHeight) {
            stateType = STATE.Refresh;
            setOnRefresh();
            return;
        }

        stateType = STATE.AminRebound_Refresh;
        refreshingAnimator = ValueAnimator.ofInt(startHeight, targetHeight);
        refreshingAnimator.setDuration(420L);
        refreshingAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        refreshingAnimator.addUpdateListener(animation -> {
            int height = (int) animation.getAnimatedValue();
            ViewGroup.LayoutParams params = rlRootLoad.getLayoutParams();
            if (params != null && params.height != height) {
                params.height = height;
                rlRootLoad.setLayoutParams(params);
            }
        });
        refreshingAnimator.addListener(new Animator.AnimatorListener() {
            private boolean canceled;

            @Override
            public void onAnimationStart(Animator animation) {
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                refreshingAnimator = null;
                if (canceled) {
                    return;
                }
                stateType = STATE.Refresh;
                setOnRefresh();
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
                refreshingAnimator = null;
                stateType = STATE.Init;
            }

            @Override
            public void onAnimationRepeat(Animator animation) {
            }
        });
        refreshingAnimator.start();
    }

    @Override
    public void setRefreshingEnd() {
        if (refreshingAnimator != null && refreshingAnimator.isRunning()) {
            refreshingAnimator.cancel();
            if (rlRootLoad != null && rlRootLoad.getLayoutParams() != null) {
                ViewGroup.LayoutParams params = rlRootLoad.getLayoutParams();
                params.height = 0;
                rlRootLoad.setLayoutParams(params);
            }
        }
        super.setRefreshingEnd();
    }

    public boolean isRefreshing() {
        return stateType == STATE.Refresh || stateType == STATE.AminRebound_Refresh;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (refreshingAnimator != null) {
            refreshingAnimator.cancel();
            refreshingAnimator = null;
        }
        super.onDetachedFromWindow();
    }
}
