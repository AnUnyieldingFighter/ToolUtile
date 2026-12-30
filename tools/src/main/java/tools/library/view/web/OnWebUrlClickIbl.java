package tools.library.view.web;

import java.util.ArrayList;

/**
 * 接收网页自定义协议、业务数据、JavaScript 函数检查结果和页面加载完成事件。
 */
public interface OnWebUrlClickIbl {

    /**
     * 网页跳转地址命中 WebViewUrl 配置的自定义协议时回调。
     * 由链接拦截流程在主线程调用，网页跳转已被拦截，由应用处理该地址。
     *
     * @param scheme 被拦截的完整地址，包含协议、主机、路径和查询参数（如果有），
     *               例如 nbcopen://m.nbc.com/detail?id=123，不只是协议名称 nbcopen
     */
    default void onSchemes(String scheme) {
    }

    /**
     * 在主线程中回调
     * 网页通过 NativeApp.onCallBack(...) 向应用传递业务数据时回调。
     * WebViewUrl 将 JavaScript 接口收到的数据投递到主线程后调用本方法，可在此更新界面。
     * 例如网页调用 NativeApp.onCallBack(2, json, base64)，
     * 此处依次收到 2、JSON 字符串、Base64 字符串和空字符串。
     *
     * @param type        网页与应用约定的业务类型，不是固定的 WebView 事件编号
     * @param parameters1 网页传入的第一个业务参数，例如 JSON 字符串
     * @param parameters2 网页传入的第二个业务参数，例如图片 Base64；使用两参数重载时补空字符串
     * @param parameters3 网页传入的第三个业务参数；使用两参数或三参数重载时补空字符串
     */
    default void onCallBack(int type, String parameters1,
                            String parameters2, String parameters3) {
    }

    /**
     * 异步
     * WebViewUrl.setWebFun(webFunName) 检查网页函数是否存在后，异步在主线程返回结果。
     * 调用 setWebFun 后不会等待本回调；依赖检查结果的逻辑应写在本方法内。
     * 本回调仅报告函数是否存在，不表示已经调用该函数。
     *
     * @param webFunName 被检查的完整 JavaScript 函数名称，例如 window.setLoginToken，不包含括号和实参
     * @param isExist    true 表示检查时该名称对应函数；false 表示检查时不是函数，包括尚未定义的情况
     */
    default void onWebFun(String webFunName, boolean isExist) {
    }

    default void onPageFinished(String url) {
    }
}
