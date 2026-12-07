# SwipeStack

来源：`D:\android_pros\demo\SwipeStack-master\library\src\main`。
原项目：https://github.com/flschweiger/SwipeStack ，Apache License 2.0，见 LICENSE.txt。

保留本地源项目中的循环、堆叠方向、叠影缩进、手势开关和卡片回调实现。
包名迁移为 `tools.library.view.stack`，资源使用本模块的 `com.lib.tools.R`。
内部资源名改为 `tools_stack_spacing` 和 `tools_stack_new_view`，XML 属性保持源项目命名。
滑出动画期间暂停重排，重置时清理旧动画回调，避免快速追加或重置导致卡片被重复移除。

演示入口：App 主界面右上角菜单 → 卡片堆用例。
页面结构：`StackAct` → `page.stack.StackFrg` → `SwipeStack + BaseAdapter`。
