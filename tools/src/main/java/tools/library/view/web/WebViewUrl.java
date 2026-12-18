package tools.library.view.web;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.text.Html;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;

import com.lib.tools.R;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tools.library.utile.img.ImageBase64;

import static android.provider.Settings.System.getString;


//只加载Url
public class WebViewUrl extends WebView {
    public WebViewUrl(Context context) {
        super(context);
    }

    public WebViewUrl(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public WebViewUrl(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public WebViewUrl(Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    protected WebView web;
    protected String urlOriginal = "";//原始url
    protected String tag = "WebViewUrl:->";
    //协议 如 nbcopen://m.nbc.com
    protected String schemes = "";

    //入口
    public void setInitSetting(String urlOriginal, ProgressBar progressBar) {
        this.web = this;
        this.progressBar = progressBar;
        this.urlOriginal = urlOriginal;
        WebSettings settings = web.getSettings();
        initWeb(settings);
        setWebChrome();
        setWebViewClient();
        setWebJavascriptInterface();
    }

    //设置参数
    protected void setSchemes(String schemes) {
        if (schemes == null) {
            schemes = "";
        }
        this.schemes = schemes;
    }

    protected void initWeb(WebSettings settings) {

        //支持显示https 网址图片
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        // 让网页宽度适配屏幕宽度（核心代码）
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setLayoutAlgorithm(WebSettings.LayoutAlgorithm.SINGLE_COLUMN);
        settings.setDefaultTextEncodingName("UTF -8");
        // 图片必现设置
        //显示js
        settings.setJavaScriptEnabled(true);
        settings.setLoadWithOverviewMode(true);
        //显示h5网页
        settings.setDomStorageEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setBlockNetworkImage(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        //缓存
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        //允许网页没有用户点击就播放背景音乐
        settings.setMediaPlaybackRequiresUserGesture(false);

    }

    //=======================
    private boolean isCompleted;

    protected void setWebChrome() {
        //WebChromeClient：处理浏览器功能，例如加载进度、网页标题、JS 弹窗、新窗口和文件选择。
        //设置进度条
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                setProgress(view, newProgress);
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback,
                                             FileChooserParams fileChooserParams) {
                //收到文件请求
                return openWebFileChooser(filePathCallback, fileChooserParams);
            }

            //网页请求新窗口时回调，例如 window.open 或 target="_blank"。
            //接管时需通过 resultMsg 中的 WebViewTransport 交回新 WebView
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                //默认 false
                //return true：表示 App 已接管新窗口创建，并且通过 resultMsg 提供了子 WebView。
                //return false：表示不创建新窗口，网页可能认为弹窗被拦截。
                return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg);
            }

            //网页请求关闭窗口时回调，例如 window.close；App 在这里移除并销毁对应窗口。
            @Override
            public void onCloseWindow(WebView window) {
                super.onCloseWindow(window);
            }
        });
    }

    private ValueCallback<Uri[]> webFileCallback;


    //按H5的accept区分图片、视频或两者，再按multiple设置单选或多选。
    protected boolean openWebFileChooser(ValueCallback<Uri[]> callback,
                                         WebChromeClient.FileChooserParams params) {
        //结束上一次选择
        if (webFileCallback != null) {
            webFileCallback.onReceiveValue(null);
        }
        webFileCallback = callback;

        String[] acceptTypes = params.getAcceptTypes();
        //true 请求拍摄，结合文件类型判断拍照或录像。
        boolean isCapture = params.isCaptureEnabled();
        if (acceptTypes == null) {
            webFileCallback = null;
            callback.onReceiveValue(null);
            return true;
        }
        String types = Arrays.toString(acceptTypes);

        boolean multiple = params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE;
        Log.d(tag, "openUrl==> 选择文件  " + types + " isCapture:" + isCapture + " multiple:" + multiple);
        //ArrayList<String> types = new ArrayList<>(Arrays.asList(acceptTypes));
        if (types.contains("*/*") || (types.contains("image/") && types.contains("video/"))) {
            //全部
            setOpt(1, multiple);
            return true;
        }
        if (types.contains("image/")) {
            //照片
            setOpt(2, multiple);
            return true;
        }
        if (types.contains("video/")) {
            //视频
            setOpt(3, multiple);
            return true;
        }
        if (isCapture && types.contains("image/")) {
            //拍照
            setOpt(4, false);
            return true;
        }
        //不支持的文件类型结束本次选择。
        webFileCallback = null;
        callback.onReceiveValue(null);
        return true;
    }

    //1 图片和视频 2 图片 3 视频。 isMultiple true 多选 false 单选
    //4 拍照
    protected void setOpt(int type, boolean isMultiple) {


    }

    protected ProgressBar progressBar;

    protected void setProgress(WebView view, int newProgress) {
        if (isCompleted) {
            return;
        }
        if (progressBar != null) {
            progressBar.setProgress(newProgress);
        }
        if (newProgress == 100) {
            // 加载完成 → 隐藏
            isCompleted = true;
            if (progressBar != null) {
                progressBar.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        progressBar.setVisibility(View.GONE);
                    }
                }, 200);
            }
            web.post(() -> web.scrollTo(0, 0));
        } else if (progressBar != null) {
            // 加载中 → 显示
            progressBar.setVisibility(View.VISIBLE);
        }
    }

    //=========================
    protected boolean isWebLoadError;
    //状态栏高度
    private int statusBarHeight;

    protected void setWebViewClient() {
        //WebViewClient:负责网页加载、链接跳转、加载完成及错误。
        web.setWebViewClient(new WebViewClient() {

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                //本地错误 HTML 也会触发加载回调，不重置它的显示状态。
                if (url != null && !"about:blank".equals(url) && !url.startsWith("data:")) {
                    isWebLoadError = false;
                }
            }

            @androidx.annotation.Nullable
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                //资源请求：主文档、外部 JS、CSS、图片等会经过这里，执行 JS 代码本身不会。
                //在后台线程执行，不能直接更新 UI；javascript:、blob: 等请求不会经过这里。
                String url = request.getUrl().toString();
                Log.d(tag, "WebView资源请求：" + url);
                /*
                 * 替换资源示例（取消注释前，先修改匹配地址并准备本地文件）：
                 * 网页请求 https://example.com/js/a.js 时，改用 assets/web/b.js 的内容。
                 * 本地文件放在 app/src/main/assets/web/b.js，网页仍认为加载的是原地址。
                 */
                /*
                //JS替换
                if ("GET".equalsIgnoreCase(request.getMethod())
                        && "https://example.com/js/a.js".equals(url)) {
                    try {
                        return new WebResourceResponse(
                                "application/javascript", "UTF-8",
                                getAssets().open("web/b.js"));
                    } catch (java.io.IOException exception) {
                        Logx.d("替换资源读取失败：" + exception.getMessage());
                    }
                }

                //本地图片替换
                if ("https://example.com/logo.png".equals(url)) {
                    try {
                        return new WebResourceResponse(
                                "image/png", null, getAssets().open("web/logo.png"));
                    } catch (java.io.IOException exception) {
                        Logx.d("替换图片失败：" + exception.getMessage());
                    }
                }

                //图片网址替换
                if ("https://example.com/old.png".equals(url)) {
                    try {
                        java.net.URL imageUrl =
                                new java.net.URL("https://example.com/new.png");
                        java.net.URLConnection connection = imageUrl.openConnection();
                        connection.setConnectTimeout(10000);
                        connection.setReadTimeout(10000);

                        return new WebResourceResponse(
                                "image/png", null, connection.getInputStream());
                    } catch (java.io.IOException exception) {
                        Logx.d("替换图片失败：" + exception.getMessage());
                    }
                }
                */
                //未替换或本地文件读取失败时，继续加载原资源。
                return super.shouldInterceptRequest(view, request);
            }

            //请求加载失败时回调，例如 DNS 解析失败、连接失败、超时。
            //主页面和 JS、CSS、图片等子资源都可能触发；
            // request.isForMainFrame() 可判断是否主页面。
            //request.getUrl() 获取失败地址，error.getErrorCode()/getDescription() 获取错误码和说明。
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                setWebLoadError(view, request, error);
            }

            //收到 HTTP 状态码 >= 400 的响应时回调，例如 404、500，与网络连接失败不同。
            //主页面和子资源都可能触发；
            //request.isForMainFrame() 可判断是否主页面。
            //request.getUrl() 获取请求地址，errorResponse.getStatusCode() 获取 HTTP 状态码。
            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
                super.onReceivedHttpError(view, request, errorResponse);
            }

            // Android 7.0（API 24）起：URL、请求方式、请求头、是否主框架、是否由用户操作触发等
            // 默认都返回 false，表示不拦截，由 WebView 继续加载
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                String tempUrl = getSchemeHost(url);
                if (schemes.contains(tempUrl)) {
                    setOperation(url);
                    return true;
                }
                //view.loadUrl(url);
                return false;
            }

            //旧版接口，API 24 起弃用 :旧版链接跳转回调，仅提供 URL，返回值含义与新版相同。
            //默认都返回 false，表示不拦截，由 WebView 继续加载
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                String tempUrl = getSchemeHost(url);
                if (schemes.contains(tempUrl)) {
                    setOperation(url);
                    return true;
                }
                //view.loadUrl(url);
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                //表示主页面加载完成，图片等所有资源 可能还在加载
                if (itemClick != null) {
                    itemClick.onPageFinished(url);
                }
            }
        });
    }

    protected void setOperation(String schemes) {
        Log.d(tag, "openUrl==>" + schemes);
        if (itemClick != null) {
            itemClick.onSchemes(schemes);
        }
    }

    //主页面断网时显示本地HTML，重试链接直接加载原网址。
    protected void setWebLoadError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (!request.isForMainFrame() ||
                !"net::ERR_INTERNET_DISCONNECTED".contentEquals(error.getDescription())) {
            return;
        }
        Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.mipmap.icon_net_erroe);
        String image = ImageBase64.convertBitmapToBase64(bitmap);
        bitmap.recycle();
        Context context = getContext();
        String message = TextUtils.htmlEncode(context.getString(R.string.data_loading_fai2));
        String retry = TextUtils.htmlEncode(context.getString(R.string.data_loading_again2));
        String url = TextUtils.htmlEncode(urlOriginal);
        String html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<style>html,body{margin:0;width:100%;height:100%;background:#fff;}"
                + "body{display:flex;align-items:center;justify-content:center;"
                + "box-sizing:border-box;padding:24px;font-family:sans-serif;}"
                + ".error{text-align:center;max-width:100%;}"
                + "img{display:block;width:116px;height:116px;margin:0 auto;}"
                + "p{margin:26px 0 23px;color:#969696;font-size:13px;line-height:20px;"
                + "overflow-wrap:break-word;}"
                + "a{display:inline-block;box-sizing:border-box;min-width:73px;"
                + "padding:4px 18px;border-radius:4px;background:#c01c29;color:#fff;"
                + "font-size:13px;line-height:18px;text-decoration:none;}"
                + "</style></head><body><div class=\"error\">"
                + "<img alt=\"\" src=\"data:image/png;base64," + image + "\">"
                + "<p>" + message + "</p><a href=\"" + url + "\">" + retry + "</a>"
                + "</div></body></html>";
        isWebLoadError = true;
        view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
    }


    //=======================================================================
    protected String getSchemeHost(String url) {
        if (TextUtils.isEmpty(url)) {
            return "";
        }
        Uri uri = Uri.parse(url);
        //Uri uri = Uri.parse("market://details?id=com.xxx.app");
        // uri.getScheme();                 // "market"
        // uri.getHost();                   // "details"
        // uri.getQueryParameter("id");     // "com.xxx.app"
        return uri.getScheme() + ":" + uri.getHost();
    }

    private OnWebUrlClickIbl itemClick;


    /**
     * @param itemClick 点击回调：
     *                  20 为图片（obj 为ImgRes(包含当前点击的网址 index就是索引)），
     *                  21 点击了超链接（obj 网址地址）
     *                  25 播放（obj 为 HTML 正文）
     *                  26 暂停播放（obj 为 HTML 正文）
     *                  27 完成播放（obj 为 HTML 正文）
     *                  28 切换了全屏
     *                  29 全屏缩回
     */
    public void setOnItemClickIbl(OnWebUrlClickIbl itemClick) {
        this.itemClick = itemClick;
    }

    //=====================================================给H5 添加android方法，H5调用android
    protected void setWebJavascriptInterface() {
        //添加方法
        web.addJavascriptInterface(new JsCallBack(), "NativeApp");
    }

    private Handler mainHandler = new Handler(Looper.getMainLooper());

    //laya调用：
    //private toShareAndroid(img: string) {
    //        const nativeApp = Laya.Browser.window.NativeApp;
    //        if (!nativeApp || typeof nativeApp.onCallBack !== "function") {
    //            console.warn("图片发帖失败：当前环境未提供NativeApp.onCallBack");
    //            return;
    //        }
    //        let vo = new ShareVo()
    //        vo.topicId = this.modelData.getTopicId()
    //        vo.topicTitle = this.modelData.getTopicTitle()
    //        vo.gameId = "10004";
    //        const json = JSON.stringify(vo);
    //        // Android接口需要纯Base64，去掉截图自带的Data URL前缀。
    //        const base64 = img.substring(img.indexOf(",") + 1);
    //        nativeApp.onCallBack(2, json, base64);
    //    }
    //H5调用：
    //function toShareAndroid(img, topicId, topicTitle, gameId) {
    //    const nativeApp = window.NativeApp;
    //    if (!nativeApp || typeof nativeApp.onCallBack !== "function") {
    //        console.warn("图片发帖失败：当前环境未提供NativeApp.onCallBack");
    //        return;
    //    }
    //    const vo = {
    //        topicId: topicId,
    //        topicTitle: topicTitle,
    //        gameId: gameId
    //    };
    //    const json = JSON.stringify(vo);
    //    //Android接口需要纯Base64，去掉截图自带的Data URL前缀；纯Base64保持不变。
    //    const base64 = img.substring(img.indexOf(",") + 1);
    //    nativeApp.onCallBack(2, json, base64);
    //}
    public class JsCallBack {
        @JavascriptInterface
        public void onCallBack(int type, String parameters) {
            Log.d(tag, "onCallBack====>1");
            onCallBack(type, parameters, "", "");
        }

        @JavascriptInterface
        public void onCallBack(int type, String parameters1, String parameters2) {
            Log.d(tag, "onCallBack====>2");
            onCallBack(type, parameters1, parameters2, "");
        }

        @JavascriptInterface
        public void onCallBack(int type, String parameters1,
                               String parameters2, String parameters3) {
            Log.d(tag, "onCallBack  type=" + type + "\nparameters1:" + parameters1 + "\nparameters2:" + parameters2 + " \nparameters3:" + parameters3);
            // JavaScript 接口在后台线程调用，统一切到主线程通知监听器。
            mainHandler.post(() -> {
                if (itemClick != null) {
                    itemClick.onCallBack(type, parameters1,
                            parameters2, parameters3);
                }
            });
        }
    }

    //=====================================================调用h5的方法

    //检查有没有此方法
    //   web.evaluateJavascript("typeof window.setLoginToken === 'function'",
    //                new ValueCallback<String>() {
    //                    @Override
    //                    public void onReceiveValue(String res) {
    //                        Log.d(tag, "=====>修改token：" + res);
    //                        if ("true".equals(res)) {
    //                            String token = MainApplication.application.getToken();
    //                            String js = "window.setLoginToken(" + new Gson().toJson(token) + ")";
    //                            web.evaluateJavascript(js, null);
    //
    //                        } else if ("false".equals(res)) {
    //
    //
    //                        }
    //                    }
    //                });

    /**
     * evaluateJavascript 是执行方法
     *
     * @param webFunName 如  window.setLoginToken；
     *                   onReceiveValue 回调是异步的
     */
    public void setWebFun(String webFunName) {
        web.evaluateJavascript("typeof " + webFunName + " === 'function'",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String res) {
                        Log.d(tag, "=====>修改token：" + res);
                        if ("true".equals(res)) {
                            //方法存在
                            if (itemClick != null) {
                                itemClick.onWebFun(webFunName, true);
                            }
                            //调用方法
                            //String js = "window.setLoginToken(" +"123" + ")";
                            //web.evaluateJavascript(js, null);
                        } else if ("false".equals(res)) {
                            //方法不存在
                            if (itemClick != null) {
                                itemClick.onWebFun(webFunName, false);
                            }
                        }
                    }
                });
    }

    @Override
    public void destroy() {
        if (webFileCallback != null) {
            ValueCallback<Uri[]> callback = webFileCallback;
            callback.onReceiveValue(null);
            webFileCallback = null;
        }
        super.destroy();
    }
}
