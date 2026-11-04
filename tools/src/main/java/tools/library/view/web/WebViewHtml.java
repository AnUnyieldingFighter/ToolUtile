package tools.library.view.web;

import android.content.Context;
import android.os.Build;
import android.text.Html;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.RelativeLayout;


import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


//只加载Html文本
public class WebViewHtml extends WebView {
    public WebViewHtml(Context context) {
        super(context);
    }

    public WebViewHtml(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public WebViewHtml(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public WebViewHtml(Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    private RelativeLayout webVideoRl;

    //设置全屏videoRl
    public void setVideoAllRl(RelativeLayout videoRl) {
        this.webVideoRl = videoRl;
        webVideoRl.setVisibility(View.GONE);
    }

    private String htmlText;
    // 原生图片预览列表；加载正文时收集，点击动态图片时补充。
    private final ArrayList<String> webImgs = new ArrayList<>();

    /**
     * @param content  页面 Context
     * @param htmlText HTML 正文；为空时保留当前内容
     */
    public void setHtml(Context content, String htmlText) {
        if (TextUtils.isEmpty(htmlText)) {
            return;
        }
        //htmlText= "<p><span style=\"font-family: Roboto, Roboto; font-weight:400; font-size:13px; color:#181818; overflow-wrap: break-word; white-space: normal;\"><span style=\"font-family: Roboto, Roboto; font-weight:400; font-size:13px; color:#181818; overflow-wrap: break-word; white-space: normal;\">hello world~</span></span></p><p><span style=\"font-family: Roboto, Roboto; font-weight:400; font-size:13px; color:#181818; overflow-wrap: break-word; white-space: normal;\"><span style=\"font-family: Roboto, Roboto; font-weight:400; font-size:13px; color:#181818; overflow-wrap: break-word; white-space: normal;\">HAhaha</span></span></p><p><br></p><p><img src=\"https://nbc.vtnbo.com/nbc/msg/image/dev/17781191335145985.jpg\" alt=\"\" data-href=\"https://nbc.vtnbo.com/nbc/msg/image/dev/17781191335145985.jpg\"></p><p><br></p><div data-w-e-type=\"video\" data-w-e-is-void=\"\">\n<video poster=\"https://nbc.vtnbo.com/nbc/msg/image/beta/17787593818804188.jpg\" controls=\"true\" width=\"auto\" height=\"auto\"><source src=\"https://nbc.vtnbo.com/nbc/msg/video/beta/17787593835725604.mp4\" type=\"video/mp4\"></video>\n</div><p><br></p>";
        this.htmlText = htmlText;
        webImgs.clear();
        // 解析 img 的 src，保留完整查询参数；data:image 不加入原生预览。
        Html.fromHtml(htmlText, source -> {
            if (!TextUtils.isEmpty(source) && !source.regionMatches(true, 0, "data:image/", 0, 11)) {
                webImgs.add(source);
            }
            return null;
        }, null);
        setWebViewSetting(this);
        // JS 接口需在加载正文前注册，本次页面加载后才能使用。
        addJavascriptInterface(new WebAppInterface(content), "android");
        loadDataWithBaseURL(null, getHtmlData(htmlText), "text/html", "utf-8", null);
    }


    private boolean init;

    private void setWebViewSetting(WebView webView) {
        if (init) {
            return;
        }
        init = true;
        webView.setHorizontalScrollBarEnabled(false);//水平不显示
        webView.setVerticalScrollBarEnabled(false); //垂直不显示
        //
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        //设置显示图片
        settings.setBlockNetworkImage(false);
        //支持显示https 网址图片
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        //显示h5网页
        settings.setDomStorageEnabled(true);
        settings.setDefaultTextEncodingName("UTF-8");

        //
        settings.setUseWideViewPort(true);
        settings.setLayoutAlgorithm(WebSettings.LayoutAlgorithm.NARROW_COLUMNS);
        settings.setLoadWithOverviewMode(true);
        //settings.setTextZoom(100);
        settings.setSupportZoom(false); // 支持缩放
        webView.setWebChromeClient(new WebClient());
        webView.setWebViewClient(new WebViewCustomClient());

    }


    //添加头部，设置样式
    private String getHtmlData(String html) {
        html = setVideo(html);
        //<style>
        //    body {
        //        background-color: transparent !important; /* 设置为透明 */
        //        background-image: none !important; /* 移除背景图片 */
        //    }
        //</style>
        String head = ("<head>" + "<meta name=viewport content=width=device-width,initial-scale=1.0,"
                + " maximum-scale=1.0,minimum-scale=1.0 user-scalable=no />"
                + "<style>"
                //+ "img{border-radius:4px!important;max-width: 100%; width:auto; height:auto;}"
                //+ "video{border-radius:4px!important;max-width: 100%; width:auto; height:auto;}"
                //+ "body{padding: 0;margin: 0;}"
                + "body, img, iframe, video,p, h1, h2, h3, h4, h5, h6, span, div"
                + "{"
                + "border-radius:4px!important;max-width: 100% !important;height: auto !important;"
                //控制字体
                //+ "font-family: Roboto; font-weight:400; font-size:13px; color:#181818;"
                //默认背景透明，正文标签的内联背景色优先。
                + "background-color:transparent;"
                + "}"
                + "</style>"
                + "</head>");

        return "<html>" + head + "<body>" + html + "</body></html>";
    }

    //设置播放器
    private String setVideo(String html) {
        // 匹配 video 起始标签，兼容大小写、属性前换行和无属性标签。
        Pattern pattern = Pattern.compile("<video(?=[\\s>])", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(html);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            // 画中画禁用是独立布尔属性；保留原标签的属性分隔符。
            matcher.appendReplacement(sb, "<video controlsList=\"nodownload noremoteplayback noplaybackrate\" disablePictureInPicture");
        }
        matcher.appendTail(sb); // 将剩余的文本追加到sb中
        html = sb.toString();
        //Logx.d("==>视频" + html);
        return html;
    }

    // 返回 true 表示已消费返回键，统一执行全屏退出和清理。
    public boolean setVideoAllBack() {
        if (videoAllType == 1) {
            setVideoAll(2, null, null);
            return true;
        }
        return false;
    }

    //1 全屏 2 非全屏
    private int videoAllType = 0;
    //  用于保存 WebView 进入视频全屏时提供的回调( onCustomViewHidden 退出全屏)
    private WebChromeClient.CustomViewCallback webCallback;

    private void setVideoAll(int type, View view, WebChromeClient.CustomViewCallback callback) {
        switch (type) {
            case 1:
                //全屏
                // 未设置容器或已在全屏时，拒绝本次请求，避免重复添加子 View。
                if (view == null || webVideoRl == null || videoAllType == 1) {
                    if (callback != null) {
                        callback.onCustomViewHidden();
                    }
                    return;
                }
                webCallback = callback;
                ViewParent parents = view.getParent();
                if (parents != null && (parents instanceof ViewGroup)) {
                    ((ViewGroup) parents).removeView(view);
                }
                RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                        RelativeLayout.LayoutParams.WRAP_CONTENT,
                        RelativeLayout.LayoutParams.WRAP_CONTENT);
                params.addRule(RelativeLayout.CENTER_IN_PARENT, RelativeLayout.TRUE);
                webVideoRl.addView(view, params);
                webVideoRl.setVisibility(View.VISIBLE);
                videoAllType = 1;
                if (itemClick != null) {
                    //进入全屏
                    itemClick.onViewScreen(true);
                }
                break;
            case 2:
                // 非全屏或退出回调重入时，不重复清理和发送回调 29。
                if (videoAllType != 1) {
                    return;
                }
                // 先清理状态和子 View，再通知 WebView，避免回调重入时重复退出。
                WebChromeClient.CustomViewCallback exitCallback = webCallback;
                videoAllType = 2;
                webCallback = null;
                if (webVideoRl != null) {
                    webVideoRl.removeAllViews();
                    webVideoRl.setVisibility(View.GONE);
                }
                if (exitCallback != null) {
                    exitCallback.onCustomViewHidden();
                }
                if (itemClick != null) {
                    //退出全屏
                    itemClick.onViewScreen(false);
                }
                break;
        }
    }

    //视频全屏以及退出全屏
    private class WebClient extends WebChromeClient {
        // 全屏的时候调用
        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            setVideoAll(1, view, callback);

        }

        // 退出全屏
        @Override
        public void onHideCustomView() {
            setVideoAll(2, null, null);
        }

        @Override
        public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
            //Logx.d("视频地址：" + consoleMessage.message());
            return super.onConsoleMessage(consoleMessage);
        }
    }

    //webview 里的 HTML 加载过程
    private class WebViewCustomClient extends WebViewClient {
        // 仅接管主页面跳转，iframe 等子框架仍由 WebView 加载。
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (!request.isForMainFrame()) {
                return false;
            }
            return shouldOverrideUrlLoading(view, request.getUrl().toString());
        }

        // a[href] 和 data-href 的有效跳转统一交给原生页面打开。
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            if (TextUtils.isEmpty(url) || TextUtils.isEmpty(url.trim())) {
                return false;
            }
            if (itemClick != null) {
                //点击超链接
                itemClick.onLinkUrl(url);
            }
            return true;
        }

        @Nullable
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
            if (url.contains(".mp4") || url.contains(".m3u8") || url.contains(".avi") || url.contains(".mov") || url.contains(".mkv") || url.contains(".flv") || url.contains(".f4v") || url.contains(".rmvb")) {
                //Logx.d("视频地址", url);
            }
            return super.shouldInterceptRequest(view, url);

        }

        // DOM 加载完成后绑定链接、图片和视频事件，脚本自身防止重复绑定。
        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            setLinkClick(view);
            setImgClick(view);
            // 播放,暂停播放,完成播放  回调
            view.evaluateJavascript(
                    "(function(){var videos=document.querySelectorAll('video');"
                            + "for(var i=0;i<videos.length;i++){(function(video){"
                            + "if(video.__androidVideoListener){return;}"
                            + "video.__androidVideoListener=true;"
                            + "video.addEventListener('play',function(){"
                            + "if(window.android){android.videoStateChanged('play');}});"
                            + "video.addEventListener('pause',function(){"
                            + "if(window.android&&!video.ended){android.videoStateChanged('pause');}});"
                            + "video.addEventListener('ended',function(){"
                            + "if(window.android){android.videoStateChanged('ended');}});"
                            + "})(videos[i]);}})();",
                    null
            );
        }

        // 有效 a[href] 优先走原生跳转；否则捕获最近的有效 data-href，空链接不拦截图片点击。
        private void setLinkClick(WebView webView) {
            webView.evaluateJavascript(
                    "(function(){"
                            + "if(document.__androidLinkListener){return;}"
                            + "document.__androidLinkListener=true;"
                            + "document.addEventListener('click',function(event){"
                            + "var node=event.target;var dataHref='';"
                            + "while(node&&node!==document){"
                            + "if(node.nodeType===1){"
                            + "if(node.tagName==='A'&&(node.getAttribute('href')||'').trim()){return;}"
                            + "if(!dataHref){dataHref=(node.getAttribute('data-href')||'').trim();}"
                            + "}node=node.parentElement;}"
                            + "if(!dataHref){return;}"
                            + "event.preventDefault();event.stopPropagation();"
                            + "window.location.href=dataHref;"
                            + "},true);})();",
                    null
            );
        }

        // 委托给 document 且每页只绑定一次；无有效链接的图片打开预览，排除 data:image。
        private void setImgClick(WebView webView) {
            webView.evaluateJavascript(
                    "(function(){"
                            + "if(document.__androidImageListener){return;}"
                            + "document.__androidImageListener=true;"
                            + "document.addEventListener('click',function(event){"
                            + "var img=event.target;"
                            + "if(!img||img.tagName!=='IMG'){return;}"
                            + "var node=img.parentElement;"
                            + "while(node){"
                            + "if(node.tagName==='A'&&(node.getAttribute('href')||'').trim()){return;}"
                            + "node=node.parentElement;}"
                            + "var url=img.getAttribute('src')||img.currentSrc||img.src;"
                            + "if(!url||!window.android){return;}"
                            + "if(/^data:image\\//i.test(url)){return;}"
                            + "event.preventDefault();"
                            + "android.imageClicked(url);"
                            + "});})();",
                    null
            );
        }

    }


    private OnWebClickIbl itemClick;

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
    public void setOnItemClickIbl(OnWebClickIbl itemClick) {
        this.itemClick = itemClick;
    }

    //注入方法
    class WebAppInterface {
        Context mContext;

        WebAppInterface(Context c) {
            mContext = c;
        }

        //每次按当前图片列表构建预览数据，动态图片补入后同步计算索引。
        private int getImgIndex(String imgUrl) {
            if (!webImgs.contains(imgUrl)) {
                webImgs.add(imgUrl);
            }

            int index = webImgs.indexOf(imgUrl);
            return index;
        }

        // 图片点击：主线程回调 20，obj 为包含图片列表和当前索引的 ImgRes，并打开预览。
        @JavascriptInterface
        public void imageClicked(String imgUrl) {
            if (TextUtils.isEmpty(imgUrl) || imgUrl.regionMatches(true, 0, "data:image/", 0, 11)) {
                return;
            }
            // JS 接口回调在后台线程，预览和点击回调交给主线程处理。
            post(() -> {
                int index = getImgIndex(imgUrl);
                if (itemClick != null) {
                    itemClick.onImg(webImgs, index);
                }
            });
        }

        // 视频状态：主线程回调 1 播放、2 暂停、3 自然播放结束，obj 为 HTML 正文。
        @JavascriptInterface
        public void videoStateChanged(String state) {
            if ("play".equals(state)) {
                //播放
                post(() -> {
                    if (itemClick != null) {
                        itemClick.onVideo(1, htmlText);
                    }
                });
            }
            if ("pause".equals(state)) {
                //暂停播放
                post(() -> {
                    if (itemClick != null) {
                        itemClick.onVideo(2, htmlText);
                    }
                });
            }
            if ("ended".equals(state)) {
                //完成播放（视频自然播放完成）
                post(() -> {
                    if (itemClick != null) {
                        itemClick.onVideo(3, htmlText);
                    }
                });
            }

        }
    }
}
