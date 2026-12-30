# ToolUtile

Android 自定义 View 和工具包。`tools` 为功能库，Java 包名前缀为 `tools.library`；`app` 为演示应用。

## 一：DirUtile 目录

源码：[DirUtile.java](tools/src/main/java/tools/library/utile/dir/DirUtile.java)

1. 获取应用内部文件目录：`getInternalFilesRoot()`。
2. 获取应用内部缓存目录：`getInternalCacheRoot()`。
3. 获取应用内部免备份目录：`getNoBackupRoot()`。
4. 获取外部应用专属文件目录，支持指定图片、下载等分类：`getExternalFilesRoot()`。
5. 获取外部应用专属缓存目录：`getExternalCacheRoot()`。
6. 获取公共目录下的业务路径：`getPublicRoot()`。

返回值为 `File`，统一追加业务目录名 `nbc`，不主动创建该业务目录；返回公共路径不代表拥有读写权限。

## 二：FileSave 文件保存

源码：[FileSave.java](tools/src/main/java/tools/library/utile/dir/FileSave.java)

1. 按源图片的 MIME 类型保存 Bitmap，支持 JPEG、PNG、WebP：`saveBit(bitmap, options, dirs, name)`。
2. 按指定图片格式保存 Bitmap：`saveBit(bitmap, format, dirs, name)`。
3. 将本地视频原样复制到指定目录，并保留源文件扩展名：`saveVideo()`。
4. 成功返回文件绝对路径，同名文件已存在时不覆盖。

图片编码质量固定为 100，名称参数不带扩展名。保存操作应在后台线程执行，不自动登记系统相册。

## 三：MediaStoreUtile 相册保存

源码：[MediaStoreUtile.java](tools/src/main/java/tools/library/utile/dir/MediaStoreUtile.java)

1. 将本地图片文件原样复制到系统相册，保留源文件中的 EXIF 等信息：`saveImage(context, file, albumName)`。
2. 将 Bitmap 默认编码为 PNG 保存到相册：`saveImage(context, bitmap, displayName, albumName)`。
3. 将 Bitmap 按指定格式、质量保存到相册：`saveImage(context, bitmap, displayName, format, quality, albumName)`。
4. 将本地视频原样复制到系统相册：`saveVideo()`。
5. 支持指定单层相册名，图片保存到 Pictures，视频保存到 Movies，成功返回 `content Uri`。

保存操作应在后台线程执行。当前实现中，API 26 到 28 需调用方动态取得写存储权限；API 29 及以上保存本应用提供的媒体无需存储权限，源文件仍需有读取权限。

## 四：ImageUtile 图片处理

源码：[ImageUtile.java](tools/src/main/java/tools/library/utile/img/ImageUtile.java)

1. 解码本地图片，支持自定义解码配置：`decodeBitmap()`。
2. 采样读取图片，减少解码后的像素数量和内存占用：`decodeSampledBitmap()`。
3. 根据原图与目标尺寸计算采样值：`calculateInSampleSize()`。
4. 按目标宽度等比缩放图片：`scaleBitmapToWidth()`。
5. 按目标高度等比缩放图片：`scaleBitmapToHeight()`。
6. 按指定宽高缩放图片：`scaleBitmap()`。
7. 将 Drawable 转为 Bitmap：`drawableToBitmap()`。
8. 按目标宽度等比缩放 Drawable：`scaleDrawableToWidth()`。
9. 旋转图片：`rotateBitmap()`。
10. 生成圆角图片：`createRoundedBitmap()`。
11. 生成带倒影的图片：`createReflectedDrawable()`。
12. 将 Bitmap 编码为 PNG 字节数组：`bitmapToPngBytes()`。
13. 统计 PNG 或指定质量 JPEG 的编码大小：`getPngEncodedSize()`、`getJpegEncodedSize()`。
14. 查询并格式化 Bitmap 像素内存大小：`formatBitmapMemorySize()`。
15. 将字节数格式化为带 B、K、M、G 单位的文本：`formatByteSize()`。
16. 查询 Bitmap 像素配置名称：`getBitmapConfigName()`。
17. 复制为可修改的 ARGB_8888 软件位图：`copyBitmapAsArgb8888()`。
18. 按指定像素配置复制 Bitmap：`copyBitmapWithConfig()`。
19. 从原图片的本地路径或 `content Uri` 读取 EXIF，按开关纠正 Bitmap 的旋转与镜像：`getBitDegreeRedress()`。

尺寸单位为 px，路径接口接收本地文件路径。当前采样计算只返回 `1、2、4、8、16`；`decodeSampledBitmap(path, size)` 的 `size` 单位为 MiB，仅估算采样，不保证再次保存后小于目标大小。圆角参数为半径占短边的百分比，范围为 0 到 50。大图解码、转换和编码应在后台线程执行。

Uri 方向校正示例，需在后台线程执行；`bitmap` 必须来自该 Uri 且尚未自动纠正方向，调用方需持有 Uri 读取权限：

```java
Bitmap corrected = ImageUtile.getBitDegreeRedress(context, uri, bitmap, true, true);
```

两个布尔值分别控制旋转和镜像。无需变换时返回原 Bitmap，无法读取或缺少有效 EXIF 方向时返回 `null`，不修改原图、不回收传入位图。

## 五：ImageBlurred 图片模糊

源码：[ImageBlurred.java](tools/src/main/java/tools/library/utile/img/ImageBlurred.java)

1. 按原图尺寸执行模糊：`blurBitmap()`。
2. 先缩小图片再模糊，最后恢复原图尺寸：`blurBitmapWithScale()`。
3. 截取 View 的背景、文字和子控件，再生成模糊图片：`blurViewSnapshot()`。

模糊半径范围为 `0 < radius <= 25`，缩小比例为 `0 < scale <= 1`。图片模糊应在后台线程执行；View 截图须在主线程且布局完成后执行，不支持完整截取 SurfaceView 等独立渲染表面。当前使用 RenderScript。

## 六：ImageBase64 图片与 Base64 转换

源码：[ImageBase64.java](tools/src/main/java/tools/library/utile/img/ImageBase64.java)

1. 将 Bitmap 编码为不换行的 PNG Base64：`convertBitmapToBase64()`。
2. 将 Bitmap 按 Base64 默认方式编码：`convertBitmapToBase64Def()`。
3. 将 Base64 解码为 Bitmap：`convertBase64ToBitmap()`。

解码建议传入纯 Base64；当前仅自动移除 `data:image/jpeg;base64,` 前缀。

## 七：ImageUrlExtract 图片地址提取

源码：[ImageUrlExtract.java](tools/src/main/java/tools/library/utile/img/ImageUrlExtract.java)

1. 从文本提取带常见图片后缀的 HTTP / HTTPS 地址：`extractImageUrls()`。
2. 从文本提取 `data:image/...;base64,...` 图片数据：`extractBase64Images()`。
3. 合并提取图片地址与 Base64 图片数据：`extractAllImages()`。

## 八：DateUtile 日期与时长

源码：[DateUtile.java](tools/src/main/java/tools/library/utile/time/DateUtile.java)

1. 提供常用日期和时间格式常量。
2. 将 Date 格式化为指定格式的文本：`getDateFormat()`。
3. 将格式化结果去掉末尾三位，适用于去掉秒部分：`getDateFormatNoS()`。
4. 将日期文本解析为 Date，支持指定来源时区：`stringToDate()`。
5. 判断上午或下午，返回数字或 AM / PM 文本：`getAmOrPm()`、`getAmOrPmStr()`。
6. 将毫秒时长格式化为时、分、秒文本：`getTimeStr()`。
7. 将秒数拆分为天、时、分、秒：`getTimeDown()`。
8. 将秒数拆分为累计小时、分、秒：`getTimeDown2()`。

日期解析支持 `yyyy-MM-dd`、`yyyy-MM-dd HH:mm`、`yyyy-MM-dd HH:mm:ss`、`yyyyMMdd` 及对应中文年月日格式，无效日期返回传入的默认值。

## 九：DateZoneUtil 时区转换

源码：[DateZoneUtil.java](tools/src/main/java/tools/library/utile/time/DateZoneUtil.java)

1. 将当前时刻按指定格式输出为 UTC 时间：`getLocalToUTCFormat()`。
2. 将毫秒时间戳格式化为 UTC 时间：`getTimeToUTCDate(timestamp)`。
3. 将指定来源时区的时间文本转换为 UTC 时间：`getTimeToUTCDate(text, timeZone)`。
4. 将 UTC 时间文本转换为手机本地时间：`getUTCToLocal()`。
5. 将毫秒时间戳按指定格式输出为手机本地时间：`getLocalFormat()`。
6. 按指定时区解析日期文本：`stringToDate()`。

## 十：YearMonthUtile 年月日计算

源码：[YearMonthUtile.java](tools/src/main/java/tools/library/utile/time/YearMonthUtile.java)

1. 获取当前年份、月份和日期：`getNowYear()`、`getNowMonth()`、`getNowDay()`。
2. 获取指定月份的天数：`getMonthDayLength()`。
3. 获取指定月份第一天是星期几：`getMonthDayFirstWeek()`。
4. 获取指定日期是星期几：`getDayToWeek()`。
5. 将指定年月日转换为 Date：`getDayToDate()`。
6. 将指定年月日转换为 LocalDate：`getDay()`。
7. 将指定年月日输出为 `yyyy-MM-dd` 文本：`getDateStr()`。

月份为 1 到 12，星期为 1 到 7，1 表示星期一。

## 十一：TimeBean 时间结果

源码：[TimeBean.java](tools/src/main/java/tools/library/utile/time/TimeBean.java)

1. 保存格式化后的时间文本：`time`。
2. 保存毫秒时间戳：`timeStamp`。
3. 保存时区 ID：`zoneId`。
4. 标记是否按 UTC 输出：`isUtc`。

## 十二：HtmlTextUtil HTML 与 URL 处理

源码：[HtmlTextUtil.java](tools/src/main/java/tools/library/utile/HtmlTextUtil.java)

1. 将特定 `em` 标签替换为 `font` 标签：`getTextDelEm()`。
2. 将 HTML 转换为可供 TextView 显示的 Spanned：`getHtmlSpanned()`。
3. 为 URL 添加查询参数：`setParamAdd()`。
4. 获取并解码 URL 查询参数：`getUrlParam()`。
5. 更新 URL 查询参数，不存在时添加：`setParamUpdate()`。

## 十三：SafeZipFile ZIP 读取与解压

源码：[SafeZipFile.java](tools/src/main/java/tools/library/utile/SafeZipFile.java)

1. 打开已有 ZIP 文件：`new SafeZipFile(file)`。
2. 遍历文件和目录条目，并检查名称中的上级目录跳转片段：`entries()`。
3. 按包内相对路径解压单个条目，并检查目标是否位于解压目录内：`unzipToPath()`。
4. 将单个文件条目解压到指定文件，支持重命名：`unzipToFile()`。

解压文件前需创建父目录，同名文件会覆盖；`unzipToFile()` 不执行解压根目录检查。解压整个 ZIP 需遍历条目逐个处理，使用后关闭，推荐 try-with-resources。

## 十四：RefreshLayoutLine 线性下拉刷新

源码：[RefreshLayoutLine.java](tools/src/main/java/tools/library/view/refresh/line/RefreshLayoutLine.java)

1. 下拉展开刷新头，推动下方内容。
2. 支持 RecyclerView 和 NestedScrollView，通过 `setRecyclerViewTag()`、`setScrollViewTag()` 指定目标。
3. 支持自定义刷新头、最大展开高度和刷新阈值：`setHeadView()`。
4. 支持刷新监听与手势刷新开关：`setOnRefreshListener()`、`setRefreshOpen()`。
5. 支持主动刷新、结束刷新和刷新状态查询：`setRefreshing()`、`setRefreshingEnd()`、`isRefreshing()`。

## 十五：RefreshLayoutLine2 线性下拉刷新 2

源码：[RefreshLayoutLine2.java](tools/src/main/java/tools/library/view/refresh/line/RefreshLayoutLine2.java)

1. 通过刷新头高度推动内容，嵌套滚动流程由 `line.base.Base1/2/3` 处理。
2. 支持 RecyclerView 和 NestedScrollView，使用前需指定滚动目标。
3. 支持默认刷新头和自定义刷新头：`setHeadView()`。
4. 刷新期间支持拖动收放刷新头，并根据松手惯性继续收起或展开。
5. 支持刷新监听、手势刷新开关、主动刷新、结束刷新和状态查询。

刷新头尺寸单位为 px，最大高度须大于或等于触发高度，触发高度须大于 0。

## 十六：RefreshLayoutCover 覆盖式下拉刷新

源码：[RefreshLayoutCover.java](tools/src/main/java/tools/library/view/refresh/cover/RefreshLayoutCover.java)

1. 下拉时刷新头覆盖在内容上方。
2. 支持 RecyclerView 和 NestedScrollView，使用前需指定滚动目标。
3. 支持下拉触发刷新回调：`setOnRefreshListener()`。
4. 支持开启或关闭手势刷新：`setRefreshOpen()`。
5. 支持主动显示和结束刷新状态：`setRefreshing(true/false)`。
6. 支持刷新状态查询与复位：`isRefreshing()`、`reset()`。

主动调用 `setRefreshing(true)` 不触发业务刷新监听，请求需由页面自行发起。

## 十七：RefreshLayoutCoordinator 联动下拉刷新

源码：[RefreshLayoutCoordinator.java](tools/src/main/java/tools/library/view/refresh/tab/RefreshLayoutCoordinator.java)

1. 为 CoordinatorLayout 提供外层下拉刷新，适合 AppBarLayout 与 ViewPager2 / 列表组合页面。
2. 绑定内容容器：`setCoordinatorLayoutTag()`。
3. 通过页面判断 AppBar 是否完全展开、当前列表是否到顶：`setCanRefreshChecker()`。
4. 绑定横向手势区域，协调轮播图等控件的滑动：`setHorizontalTouchView()`。
5. 支持刷新监听、手势刷新开关、主动刷新、结束刷新和状态查询。
6. 刷新期间允许列表滚动，刷新头可上滑收起，到顶后可再次拉出。

## 十八：RefreshHeadView 刷新头

源码：[RefreshHeadView.java](tools/src/main/java/tools/library/view/refresh/head/RefreshHeadView.java)

1. 提供可复用的刷新头视图。
2. 切换为加载状态：`setLoading()`。
3. 切换为完成状态：`setCompleted()`。

刷新相关接口：`OnRefreshListener.onRefresh()` 用于请求数据，`CanRefreshChecker` 用于判断联动容器能否开始下拉刷新。

## 十九：SwipeStack 滑动卡片栈

源码：[SwipeStack.java](tools/src/main/java/tools/library/view/stack/SwipeStack.java)

1. 使用 Adapter / BaseAdapter 提供卡片数据：`setAdapter()`。
2. 配置双向、仅向左或仅向右滑出：`setAllowedSwipeDirections()`。
3. 通过代码向左或向右滑出顶部卡片：`swipeTopViewToLeft()`、`swipeTopViewToRight()`。
4. 配置向上或向下堆叠：`setStackingDirection()`。
5. 配置叠影每层的左右缩进：`setStackingLessen()`。
6. 开启或关闭循环展示，实际循环要求数据量大于 1：`setStackLoop()`。
7. 开启或关闭手势滑出：`setSwipeGestureEnabled()`。
8. 查询当前位置、配置的卡片数量、实际剩余卡片数量和顶部视图。
9. 监听卡片滑出、卡片堆为空、滑动进度、当前卡片变化及点击事件。
10. 重置位置并重新填充卡片堆：`resetStack()`。
11. 通过 XML 配置卡片数量、间距、旋转、缩放和动画参数。

来源、迁移及许可说明见 [SwipeStack README](tools/src/main/java/tools/library/view/stack/README.md)。

## 二十：WebViewHtml HTML 正文展示

源码：[WebViewHtml.java](tools/src/main/java/tools/library/view/web/WebViewHtml.java)

1. 加载 HTML 正文：`setHtml()`。
2. 回调点击的图片列表与索引：`OnWebClickIbl.onImg()`。
3. 回调超链接点击：`OnWebClickIbl.onLinkUrl()`。
4. 回调视频播放、暂停和完成事件：`OnWebClickIbl.onVideo()`。
5. 绑定视频全屏容器：`setVideoAllRl()`。
6. 回调全屏切换，并处理返回键退出全屏：`onViewScreen()`、`setVideoAllBack()`。

## 二十一：WebViewUrl 网页与 JavaScript 交互

源码：[WebViewUrl.java](tools/src/main/java/tools/library/view/web/WebViewUrl.java)

1. 初始化网页配置和进度条：`setInitSetting()`，随后调用继承的 `loadUrl()` 加载网页。
2. 回调页面加载完成：`OnWebUrlClickIbl.onPageFinished()`。
3. 拦截配置的自定义协议：`OnWebUrlClickIbl.onSchemes()`。
4. 接收网页通过 `NativeApp.onCallBack(...)` 传入的业务数据：`OnWebUrlClickIbl.onCallBack()`。
5. 异步检查网页函数是否存在：`setWebFun()`，通过 `OnWebUrlClickIbl.onWebFun()` 返回结果。

`setSchemes()` 为 protected 方法，需在子类中配置自定义协议。`setWebFun()` 仅检查函数是否存在，实际调用需另行执行。

## 二十二：NumberUtile 数字处理

源码：[NumberUtile.java](tools/src/main/java/tools/library/utile/other/NumberUtile.java)

1. 字符串转 int，支持指定失败默认值：`getStringToInt()`，默认返回 -1。
2. 字符串转 long，支持指定失败默认值：`getStringToLong()`，默认返回 0。
3. 字符串转 float，支持指定失败默认值：`getStringToFloat()`，默认返回 0。
4. 字符串转 double，支持指定失败默认值：`getStringToDouble()`，默认返回 -1。
5. 将 double 转为 Float：`getDoubleToFloat()`。
6. 将字节数换算为 MB，截取两位小数：`convertBytesToMB2()`。
7. 解析颜色字符串，支持指定失败默认颜色：`getColor()`，未指定时失败返回 -100。
8. 将数字格式化为一位或两位小数的文本：`setDecimal1()`、`setDecimal2()`。
9. 将数字四舍五入到四位小数后返回固定四位小数的字符串：`setDecimal4()`。

MB 换算在 API 26 及以上使用 1000 进制。三个小数方法统一接收 Double，使用 BigDecimal 按十进制数值进行 HALF_UP 舍入，null、NaN、无穷值按 0 处理，并返回固定小数位、使用小数点且不随地区变化的字符串。`setDecimal4()` 固定显示四位小数，例如 1.2 返回 "1.2000"。

## 接入与演示

在同一 Gradle 工程中引用 `tools` 模块：

```groovy
dependencies {
    implementation project(':tools')
}
```

当前工程最低支持 Android 8.0（API 26），compileSdk 36.1，targetSdk 36，Java 源码兼容级别为 11。

运行 `app` 模块，首页提供刷新、卡片堆、图片工具、图片模糊四类演示。示例代码位于 [app 页面目录](app/src/main/java/com/apparr/toolutile/page)。
