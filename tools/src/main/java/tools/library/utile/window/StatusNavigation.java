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
import android.view.Window;
import android.view.WindowManager;

import java.lang.reflect.Method;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.DisplayCutoutCompat;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.lib.tools.R;

/**
 * 控制状态栏和导航条的显隐、图标明暗及背景，设置刘海区域和屏幕方向，获取系统栏高度。
 */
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
     */
    public static void showAll(Window window, Activity activity, boolean isNormal) {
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
        WindowInsetsCompat windowInsets = WindowInsets.getInstance().getRootWindowInsets(rootView);
        scrim.setSystemBarScrimBounds(windowInsets);

    }

    /**
     * 设置内容是否延伸到刘海区域，须在 Activity.setContentView 之后调用。
     * 窗口 Insets 已就绪且没有刘海时直接返回；其余情况按 Android 版本设置窗口属性。
     *
     * @param isExtend true 允许进入刘海区域；false 设置窗口不进入刘海区域
     * @param activity 已设置布局的所属 Activity
     */
    public static void setHairlineContent(boolean isExtend, Activity activity) {
        View content = activity.findViewById(android.R.id.content);
        WindowInsetsCompat insets = WindowInsets.getInstance().getRootWindowInsets(content);
        // 窗口信息已就绪且没有刘海，不需要设置刘海模式。
        if (insets != null) {
            //缺口信息
            DisplayCutoutCompat cutout = insets.getDisplayCutout();
            if (cutout == null) {
                return;
            }
            //缺口所在形成的区域
            //int top = cutout.getSafeInsetTop();       // 顶部安全距离，单位 px
            //int bottom = cutout.getSafeInsetBottom(); // 底部安全距离
            //int left = cutout.getSafeInsetLeft();     // 左侧安全距离
            //int right = cutout.getSafeInsetRight();   // 右侧安全距离
            //List<Rect> bounds = cutout.getBoundingRects(); // 缺口所在的矩形区域
        }
        Window window = activity.getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            int cutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            if (isExtend) {

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    //允许窗口内容延伸到屏幕各个边缘的刘海、挖孔区域，不限于短边。
                    cutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                } else {
                    //允许窗口内容延伸到屏幕短边的刘海区域，长边的刘海区域仍需避让。
                    //竖屏：短边是顶部和底部。
                    //横屏：短边是左侧和右侧。
                    cutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                }
            }
            // 读取配置
            //0	DEFAULT	按系统默认规则处理
            //1	SHORT_EDGES	允许内容进入屏幕短边的刘海区域
            //2	NEVER	请求内容不进入刘海区域
            //3	ALWAYS	允许内容进入各边的刘海区域，Android 11 起支持
            int mode = lp.layoutInDisplayCutoutMode;
            //以窗口实际属性为准，避免横竖屏切换后仅凭缓存跳过设置。
            if (mode != cutoutMode) {
                lp.layoutInDisplayCutoutMode = cutoutMode;
                window.setAttributes(lp);
            }
        }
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
    public static int getStatusBarHeight(Context context) {
        int result = 0;
        int resourceId = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = context.getResources().getDimensionPixelSize(resourceId);
        }
        return result;
    }

    // 获取当前顶部状态栏占用高度，单位 px；Insets 未就绪返回 -1，状态栏隐藏时返回 0。
    public static int getStatusBarHeightNow(Activity activity) {
        View rootView = activity.findViewById(android.R.id.content);
        WindowInsetsCompat insets = WindowInsets.getInstance().getRootWindowInsets(rootView);
        if (insets == null) {
            return -1;
        }
        int statusHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
        return statusHeight;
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

    // 获取当前底部导航条占用高度，单位 px；Insets 未就绪返回 -1，隐藏或位于侧边时返回 0。
    public static int getNavigationBarHeightNow(Activity activity) {
        View rootView = activity.findViewById(android.R.id.content);
        WindowInsetsCompat insets = WindowInsets.getInstance().getRootWindowInsets(rootView);
        if (insets == null) {
            return -1;
        }
        //仅仅是导航条高度(底部导航条)
        int navigationHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
        return navigationHeight;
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

}
