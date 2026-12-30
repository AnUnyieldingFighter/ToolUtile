package tools.library.utile.window;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import java.lang.reflect.Method;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.lib.tools.R;

public class StatusNavigation {
    //只隐藏系统状态栏 window=getWindow()
    public static void hideSystemStatusBar(Window window) {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.hide(WindowInsetsCompat.Type.statusBars());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    //显示状态栏
    public static void showSystemStatusBar(Window window) {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.show(WindowInsetsCompat.Type.statusBars());
    }

    //isBlack true 黑色  false  白色
    public static void setSystemStatusLight(Window window, boolean isBlack) {
        //关闭浅色系统栏模式，使用白色图标，适配半透明黑色背景。
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        // false：状态栏使用浅色图标，通常为白色（时间、电量等）, true 是黑色
        controller.setAppearanceLightStatusBars(isBlack);
    }

    //只隐藏系统导航栏 window=getWindow()
    public static void hideSystemNavigationBar(Window window) {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.hide(WindowInsetsCompat.Type.navigationBars());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    //显示导航条
    public static void showSystemNavigationBar(Window window) {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.show(WindowInsetsCompat.Type.navigationBars());
    }

    //isBlack true 黑色  false  白色
    public static void setSystemNavigationLight(Window window, boolean isBlack) {
        //关闭浅色系统栏模式，使用白色图标，适配半透明黑色背景。
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        // false：导航栏使用浅色按钮或手势条，通常为白色, true 是黑色
        controller.setAppearanceLightNavigationBars(isBlack);
    }

    //隐藏全部(状态栏/导航栏)；边缘手势可临时划出，覆盖内容显示后由系统自动收起。
    public static void hideAll(Window window, boolean isNormal) {
        //false：沉浸式（状态栏和导航条） ，true 内容在状态栏下方
        WindowCompat.setDecorFitsSystemWindows(window, isNormal);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        //允许通过屏幕边缘滑动临时显示系统栏。
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    /**
     * 显示全部状态栏和导航条，同一内容视图复用一组遮罩及监听，避免重复叠加。
     * 遮罩绘制在铺满窗口的 DecorView 上，普通模式下也不会画进已经避让系统栏的内容区域。
     * 遮罩根据 Insets 显隐和布局尺寸更新范围；视图分离时取消监听，重新附着时恢复。
     *
     * @param window   所属窗口，须与 activity 的窗口一致
     * @param activity 所属 Activity，须已执行 setContentView
     * @param isNormal true 请求普通布局；false 请求内容延伸到系统栏下方
     * @return 两个遮罩对象，索引 0 为状态栏、1 为导航条；重复调用返回的元素是同一组对象，勿自行移除
     */
    protected ColorDrawable[] showAll(Window window, Activity activity, boolean isNormal) {
        //false：沉浸式（状态栏和导航条） true 内容在状态栏下方
        WindowCompat.setDecorFitsSystemWindows(window, isNormal);
        // 系统栏保持透明，由 DecorView 上的遮罩提供半透明背景，兼容新系统强制透明的情况。
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            //关闭系统自动添加的对比度背景，避免与自定义遮罩叠加。
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        // 在内容视图中保存本窗口的遮罩，不占用业务的普通 tag，也不保存静态 Activity 引用。
        View rootView = activity.findViewById(android.R.id.content);
        SystemBarScrim scrim = (SystemBarScrim) rootView.getTag(R.id.status_navigation_scrim);
        if (scrim == null) {
            scrim = new SystemBarScrim(rootView, window.getDecorView());
            rootView.setTag(R.id.status_navigation_scrim, scrim);
        }
        //关闭浅色系统栏模式，使用白色图标，适配半透明黑色背景。
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        // false：状态栏使用浅色图标，通常为白色（时间、电量等）, true 是黑色
        controller.setAppearanceLightStatusBars(false);
        // false：导航栏使用浅色按钮或手势条，通常为白色, true 是黑色
        controller.setAppearanceLightNavigationBars(false);
        //配置隐藏后通过边缘滑动临时呼出的行为；下方show()主动显示不会自动收起。
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        //显示状态栏、导航栏和 caption bar
        controller.show(WindowInsetsCompat.Type.systemBars());
        scrim.setSystemBarScrimBounds(WindowInsets.getInstance().getRootWindowInsets(rootView));

        return new ColorDrawable[]{scrim.statusBarScrim, scrim.navigationBarScrim};
    }

    /**
     * 设置内容是否延伸到刘海区域，须在 Activity.setContentView 之后调用。
     * 窗口属性不能阻止新系统强制延伸时，通过最外层页面的 margin 补足刘海安全距离。
     * 只补足窗口尚未避让的部分，保留原有 margin；切回延伸时移除本方法添加的边距。
     * 页面根布局应铺满 android.R.id.content，LayoutParams 须支持 margin。
     *
     * @param isExtend true 允许进入刘海区域；false 按刘海四边安全区域避让
     * @param activity 已设置布局的所属 Activity，Insets 监听统一由 WindowInsets 管理
     */
    protected void setHairlineContent(boolean isExtend, Activity activity) {
        Window window = activity.getWindow();
        ViewGroup content = activity.findViewById(android.R.id.content);
        View page = content.getChildAt(0);
        CutoutMargins cutout = (CutoutMargins) page.getTag(R.id.status_navigation_cutout);
        if (cutout == null) {
            cutout = new CutoutMargins(content, page, window.getDecorView());
            page.setTag(R.id.status_navigation_cutout, cutout);
        }
        cutout.extend = isExtend;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            int cutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            if (isExtend) {
                //Android 11及以上允许所有边缘进入刘海区域，旧版本使用短边模式。
                cutoutMode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            //以窗口实际属性为准，避免横竖屏切换后仅凭缓存跳过设置。
            if (lp.layoutInDisplayCutoutMode != cutoutMode) {
                lp.layoutInDisplayCutoutMode = cutoutMode;
                window.setAttributes(lp);
            }
        }
        cutout.updateMargins(WindowInsets.getInstance().getRootWindowInsets(content));
    }

    //切换当前页面方向：true 横屏，false 竖屏。
    public static void setScreenOrientation(Activity act, boolean isLandscape) {
        int orientation = act.getResources().getConfiguration().orientation;
        if (isLandscape) {
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                return;
            }
            act.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } else {
            if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                return;
            }
            act.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
    }


    //获取状态栏高度
    public int getStatusBarHeight(Context context) {
        int result = 0;
        int resourceId = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = context.getResources().getDimensionPixelSize(resourceId);
        }
        return result;
    }

    //获取虚拟按键的高度
    public static int getNavigationBarHeight(Context context) {
        int result = 0;
        if (hasNavBar(context)) {
            Resources res = context.getResources();
            int resourceId = res.getIdentifier("navigation_bar_height", "dimen", "android");
            if (resourceId > 0) {
                result = res.getDimensionPixelSize(resourceId);
            }
        }
        return result;
    }

    /**
     * 检查是否存在虚拟按键栏
     *
     * @param context
     * @return
     */
    @TargetApi(Build.VERSION_CODES.ICE_CREAM_SANDWICH)
    public static boolean hasNavBar(Context context) {
        Resources res = context.getResources();//读取系统资源函数
        int resourceId = res.getIdentifier("config_showNavigationBar", "bool", "android");//获取资源id
        if (resourceId != 0) {
            boolean hasNav = res.getBoolean(resourceId);
            // check override flag
            String sNavBarOverride = getNavBarOverride();
            if ("1".equals(sNavBarOverride)) {
                hasNav = false;
            } else if ("0".equals(sNavBarOverride)) {
                hasNav = true;
            }
            return hasNav;
        } else { // fallback
            return !ViewConfiguration.get(context).hasPermanentMenuKey();
        }
    }

    /**
     * 判断虚拟按键栏是否重写
     *
     * @return
     */
    private static String getNavBarOverride() {
        String sNavBarOverride = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            try {
                Class c = Class.forName("android.os.SystemProperties");
                Method m = c.getDeclaredMethod("get", String.class);
                m.setAccessible(true);
                sNavBarOverride = (String) m.invoke(null, "qemu.hw.mainkeys");
            } catch (Throwable e) {
            }
        }
        return sNavBarOverride;
    }


    /**
     * 每个内容视图只创建一份，监听内容视图的 Insets，在 DecorView 上绘制系统栏背景。
     */
    private static class SystemBarScrim implements OnApplyWindowInsetsListener,
            View.OnLayoutChangeListener, View.OnAttachStateChangeListener {
        // 内容视图负责接收 Insets，避免替换 DecorView 自身的系统 Insets 处理。
        private final View rootView;
        // DecorView 覆盖整个窗口，遮罩范围按它的宽高计算，不受内容区域避让影响。
        private final View overlayView;
        private final ColorDrawable statusBarScrim = new ColorDrawable(Color.argb(128, 0, 0, 0));
        private final ColorDrawable navigationBarScrim = new ColorDrawable(Color.argb(128, 0, 0, 0));

        private SystemBarScrim(View rootView, View overlayView) {
            this.rootView = rootView;
            this.overlayView = overlayView;
            overlayView.getOverlay().add(statusBarScrim);
            overlayView.getOverlay().add(navigationBarScrim);
            rootView.addOnAttachStateChangeListener(this);
            if (ViewCompat.isAttachedToWindow(rootView)) {
                onViewAttachedToWindow(rootView);
            }
        }

        /**
         * 监听系统栏显隐和占用区域变化，使用共享分发器，保留同一视图的其他业务监听。
         */
        @NonNull
        @Override
        public WindowInsetsCompat onApplyWindowInsets(@NonNull View view, @NonNull WindowInsetsCompat insets) {
            setSystemBarScrimBounds(insets);
            return insets;
        }

        /**
         * 横竖屏、分屏或布局尺寸改变后，按新宽高重新计算遮罩位置。
         */
        @Override
        public void onLayoutChange(View view, int left, int top, int right, int bottom,
                                   int oldLeft, int oldTop, int oldRight, int oldBottom) {
            WindowInsetsCompat insets = WindowInsets.getInstance().getRootWindowInsets(rootView);
            setSystemBarScrimBounds(insets);
        }

        /**
         * 附着后注册监听；已有 Insets 时由共享分发器回报，否则等待系统后续分发，不主动请求。
         */
        @Override
        public void onViewAttachedToWindow(View view) {
            overlayView.addOnLayoutChangeListener(this);
            WindowInsets.getInstance().setListenerAdd(rootView, this);
        }

        /**
         * 窗口分离时删除本回调，避免共享分发器的单例通过监听持有已经关闭的页面。
         */
        @Override
        public void onViewDetachedFromWindow(View view) {
            WindowInsets.getInstance().setListenerDelete(rootView, this);
            overlayView.removeOnLayoutChangeListener(this);
        }

        /**
         * 系统栏隐藏时占用为零；导航条可在底部或左右侧，状态栏避开导航条，避免重叠变深。
         */

        private void setSystemBarScrimBounds(WindowInsetsCompat windowInsets) {
            if (windowInsets == null) {
                return;
            }
            int width = overlayView.getWidth();
            int height = overlayView.getHeight();
            //读取可见导航栏区域，供导航栏绘制和状态栏避让使用。
            Insets navigation = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
            if (navigationBarScrim != null) {
                //底部占用大于零，表示导航栏位于屏幕底部。
                if (navigation.bottom > 0) {
                    //从根视图底边向上取导航栏高度，遮罩横向铺满根视图。
                    navigationBarScrim.setBounds(0, Math.max(0, height - navigation.bottom), width, height);
                    //底部没有占用但右侧有占用，表示导航栏位于屏幕右侧。
                } else if (navigation.right > 0) {
                    //从根视图右边向左取导航栏宽度，遮罩纵向铺满根视图。
                    navigationBarScrim.setBounds(Math.max(0, width - navigation.right), 0, width, height);
                    //其余情况按左侧处理；导航栏隐藏时左侧占用同样为零。
                } else {
                    //绘制左侧导航栏遮罩；left为零时遮罩宽度为零，不再显示。
                    navigationBarScrim.setBounds(0, 0, Math.min(width, navigation.left), height);
                }
            }
            if (statusBarScrim != null) {
                //读取可见状态栏的四边占用；状态栏隐藏时对应值为零。
                Insets status = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
                //左右避开侧边导航栏；根视图很小时，底边也不能进入底部导航栏区域。
                int left = Math.min(width, navigation.left);
                int right = Math.max(left, width - navigation.right);
                int bottom = Math.max(0, Math.min(status.top, height - navigation.bottom));
                //仅绘制不与导航栏重叠的状态栏区域，避免两个半透明遮罩叠加变深。
                statusBarScrim.setBounds(left, 0, right, bottom);
            }
        }
    }

    /**
     * 刘海避让：保存页面原有 margin，通过窗口与内容区域的位置差只补足缺少的安全距离。
     */
    private static class CutoutMargins implements OnApplyWindowInsetsListener,
            View.OnLayoutChangeListener, View.OnAttachStateChangeListener {
        private final View content;
        private final View page;
        private final View decor;
        // 初始业务边距，切换模式时不会在上一次避让结果上反复叠加。
        private final Insets originalMargins;
        // 复用位置数组；getLocationInWindow 得到同一窗口内的坐标，用于计算已有避让。
        private final int[] contentPosition = new int[2];
        private final int[] decorPosition = new int[2];
        private boolean extend = true;

        private CutoutMargins(View content, View page, View decor) {
            this.content = content;
            this.page = page;
            this.decor = decor;
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) page.getLayoutParams();
            originalMargins = Insets.of(params.leftMargin, params.topMargin, params.rightMargin, params.bottomMargin);
            page.addOnAttachStateChangeListener(this);
            if (ViewCompat.isAttachedToWindow(page)) {
                onViewAttachedToWindow(page);
            }
        }

        @NonNull
        @Override
        public WindowInsetsCompat onApplyWindowInsets(@NonNull View view, @NonNull WindowInsetsCompat insets) {
            updateMargins(insets);
            return insets;
        }

        /**
         * 内容区域随系统栏、窗口属性或旋转改变后，再核对已经预留的安全距离。
         */
        @Override
        public void onLayoutChange(View view, int left, int top, int right, int bottom,
                                   int oldLeft, int oldTop, int oldRight, int oldBottom) {
            updateMargins(WindowInsets.getInstance().getRootWindowInsets(content));
        }

        @Override
        public void onViewAttachedToWindow(View view) {
            content.addOnLayoutChangeListener(this);
            WindowInsets.getInstance().setListenerAdd(content, this);
        }

        @Override
        public void onViewDetachedFromWindow(View view) {
            WindowInsets.getInstance().setListenerDelete(content, this);
            content.removeOnLayoutChangeListener(this);
        }

        private void updateMargins(WindowInsetsCompat insets) {
            // 首次布局回调时 isLaidOut 标记可能尚未更新，按实际宽高判断能否计算，避免漏掉避让。
            if (insets == null || content.getWidth() <= 0 || content.getHeight() <= 0
                    || decor.getWidth() <= 0 || decor.getHeight() <= 0) {
                return;
            }
            Insets safe = extend ? Insets.NONE : insets.getInsets(WindowInsetsCompat.Type.displayCutout());
            content.getLocationInWindow(contentPosition);
            decor.getLocationInWindow(decorPosition);
            int x = contentPosition[0] - decorPosition[0];
            int y = contentPosition[1] - decorPosition[1];
            // 内容容器的位置、padding 和原有 margin 都可能已提供安全距离，只补足不足的部分。
            // 没有刘海占用或切回延伸时，恢复该方向原有 margin（包括业务主动设置的负边距）。
            int left = safe.left == 0 ? originalMargins.left
                    : Math.max(originalMargins.left, safe.left - x - content.getPaddingLeft());
            int top = safe.top == 0 ? originalMargins.top
                    : Math.max(originalMargins.top, safe.top - y - content.getPaddingTop());
            int right = safe.right == 0 ? originalMargins.right
                    : Math.max(originalMargins.right, safe.right
                    - (decor.getWidth() - x - content.getWidth()) - content.getPaddingRight());
            int bottom = safe.bottom == 0 ? originalMargins.bottom
                    : Math.max(originalMargins.bottom, safe.bottom
                    - (decor.getHeight() - y - content.getHeight()) - content.getPaddingBottom());
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) page.getLayoutParams();
            if (params.leftMargin != left || params.topMargin != top
                    || params.rightMargin != right || params.bottomMargin != bottom) {
                params.leftMargin = left;
                params.topMargin = top;
                params.rightMargin = right;
                params.bottomMargin = bottom;
                page.setLayoutParams(params);
            }
        }
    }
}
