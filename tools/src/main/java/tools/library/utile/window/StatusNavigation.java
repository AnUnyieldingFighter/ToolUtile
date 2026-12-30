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

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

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


    //隐藏全部(状态栏/导航栏)；边缘手势可临时划出，覆盖内容显示后由系统自动收起。
    public static void hideAll(Window window, boolean isNormal) {
        //false：沉浸式（状态栏和导航条） ，true 内容在状态栏下方
        WindowCompat.setDecorFitsSystemWindows(window, isNormal);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        //允许通过屏幕边缘滑动临时显示系统栏。
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    //显示全部 状态栏和导航条 isNormal true ：普通 false 沉浸式
    protected ColorDrawable[] showAll(Window window, Activity activity, boolean isNormal) {
        //false：沉浸式（状态栏和导航条） true 内容在状态栏下方
        WindowCompat.setDecorFitsSystemWindows(window, isNormal);
        //系统栏保持透明，由内容上的遮罩提供半透明背景，兼容 Android 15 及以上。
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            //关闭系统自动添加的对比度背景，避免与自定义遮罩叠加。
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        //就是 setContentView(view)
        View rootView = activity.findViewById(android.R.id.content);
        //仅创建一次遮罩；Overlay绘制在内容上方，不占布局空间，也不拦截点击。
        // if (statusBarScrim == null) {
        int color1 = Color.argb(128, 0, 0, 0);
        ColorDrawable statusBarScrim = new ColorDrawable(color1);
        rootView.getOverlay().add(statusBarScrim);
        //}
        //if (navigationBarScrim == null) {
        int color2 = Color.argb(128, 0, 0, 0);
        ColorDrawable navigationBarScrim = new ColorDrawable(color2);
        rootView.getOverlay().add(navigationBarScrim);
        //}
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
        //setHairlineContent(true, false);
        return new ColorDrawable[]{statusBarScrim, navigationBarScrim};
    }

    //内容延伸到刘海
    protected void setHairlineContent(boolean isExtend, Activity activity) {
        View content = activity.findViewById(android.R.id.content);
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(content);
        //insets.getDisplayCutout() 返回屏幕的切口信息
        //Insets已就绪且没有刘海时无需主动刷新；尚未就绪时仍请求分发，避免漏掉避让。
        if (insets != null && insets.getDisplayCutout() == null) {
            return;
        }
        //已设置
       /* if (this.hairlineContentExtend != null && this.hairlineContentExtend == isExtend) {
            return;
        }
        hairlineContentExtend = isExtend;*/
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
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
                activity.getWindow().setAttributes(lp);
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
}
