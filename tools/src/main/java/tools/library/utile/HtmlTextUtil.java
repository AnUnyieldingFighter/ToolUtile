package tools.library.utile;

import android.net.Uri;
import android.text.Spanned;
import android.text.TextUtils;


import java.util.regex.Matcher;
import java.util.regex.Pattern;

import androidx.core.text.HtmlCompat;

/**
 * 处理 HTML 文本，以及读取、添加和修改 URL 参数。
 */
public class HtmlTextUtil {
    /**
     * <em style=\"color:red;\">test</em>
     * <font color=red>test</font>
     * 替换em便签
     *
     * @param html
     * @return
     */
    public static String getTextDelEm(String html) {
        if (TextUtils.isEmpty(html)) {
            return html;
        }
        html = html.replace("em", "font");
        html = html.replace("style=", "");
        html = html.replace("color:", "color=");
        html = html.replace("\"", "");
        html = html.replace(";", "");
        return html;
    }

    public static Spanned getHtmlSpanned(String str) {
        if (TextUtils.isEmpty(str)) {
            return null;
        }
        //String msg = HtmlTextUtil.getTextDelEm(str);
        Spanned html = HtmlCompat.fromHtml(str, HtmlCompat.FROM_HTML_OPTION_USE_CSS_COLORS);
        //Html.fromHtml(numStr, Html.FROM_HTML_MODE_LEGACY)
        return html;
    }

    //=================================修改url的值===============================================
    //添加查询参数，自动处理分隔符，保留原链接的锚点。
    public static String setParamAdd(String url, String name, String value) {
        if (TextUtils.isEmpty(url)) {
            return url;
        }
        return Uri.parse(url).buildUpon().appendQueryParameter(name, value).build().toString();
    }

    //获取查询参数，自动解码，参数不存在时返回null。
    public static String getUrlParam(String url, String name) {
        if (TextUtils.isEmpty(url)) {
            return null;
        }
        return Uri.parse(url).getQueryParameter(name);
    }


    /**
     * 1.更新 name的value
     * 2.不存在 则添加
     *
     * @param urlOriginal url
     * @param name        参数名称
     * @param value       测试值
     * @return
     */
    public static String setParamUpdate(String urlOriginal, String name, String value) {
        if (TextUtils.isEmpty(urlOriginal) || TextUtils.isEmpty(name) || TextUtils.isEmpty(value)) {
            return urlOriginal;
        }
        // 只修改 # 前的查询参数，保留其它参数及完整锚点。
        int fragmentIndex = urlOriginal.indexOf('#');
        String url = fragmentIndex >= 0 ? urlOriginal.substring(0, fragmentIndex) : urlOriginal;
        String fragment = fragmentIndex >= 0 ? urlOriginal.substring(fragmentIndex) : "";
        String encodedName = Uri.encode(name);
        Pattern tokenPattern = Pattern.compile("([?&]" + Pattern.quote(encodedName) + "=)[^&#]*");
        Matcher matcher = tokenPattern.matcher(url);
        String encodedToken = Uri.encode(value);
        String newUrl;
        if (matcher.find()) {
            newUrl = matcher.replaceFirst(Matcher.quoteReplacement(matcher.group(1) + encodedToken));
        } else {
            if (!url.contains("?")) {
                newUrl = url + "?" + encodedName + "=" + encodedToken;
            } else if (url.endsWith("?") || url.endsWith("&")) {
                newUrl = url + encodedName + "=" + encodedToken;
            } else {
                newUrl = url + "&" + encodedName + "=" + encodedToken;
            }
        }
        return newUrl + fragment;
    }

}
