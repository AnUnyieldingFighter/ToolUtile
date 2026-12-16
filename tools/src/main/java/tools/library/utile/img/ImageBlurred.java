package tools.library.utile.img;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Looper;
import android.renderscript.Allocation;
import android.renderscript.BaseObj;
import android.renderscript.Element;
import android.renderscript.RenderScript;
import android.renderscript.ScriptIntrinsicBlur;
import android.view.View;

/**
 * 图片模糊工具，保留原图，不回收调用方传入的位图。
 * 图片模糊建议在后台线程执行；View 截图必须在主线程执行。
 * 参数无效时返回 null；不捕获处理异常或内存不足错误，由调用方处理。
 * 当前使用 RenderScript（API 31 起弃用），不支持对 SurfaceView 等独立渲染表面完整截图。
 */
public class ImageBlurred {


    /**
     * 先缩小图片再模糊，最后恢复到原图宽高，降低模糊过程的计算量。
     * 同样的 radius 下，scale 越小，恢复尺寸后的模糊效果通常越明显。
     * 例如 blurBitmapWithScale(context, bitmap, 15f, 0.25f)。
     *
     * @param context 创建 RenderScript 所需的上下文，不能为 null
     * @param source 原始位图，不能为空或已经回收
     * @param radius 缩小后图片的模糊半径，单位 px，范围为 0 < radius <= 25
     * @param scale 缩小比例，范围为 0 < scale <= 1；计算出的宽高不足 1px 时返回 null，不自动补齐尺寸
     * @return 原图尺寸的模糊位图；参数无效或底层未能生成位图时返回 null，处理异常直接向外传递
     */
    public static Bitmap blurBitmapWithScale(Context context, Bitmap source, float radius, float scale) {
        if (context == null || source == null || source.isRecycled()
                || Float.isNaN(radius) || radius <= 0 || radius > 25
                || Float.isNaN(scale) || scale <= 0 || scale > 1) {
            // 上下文、原图、模糊半径或缩小比例无效，不能继续处理。
            return null;
        }
        int width = (int) (source.getWidth() * scale);
        int height = (int) (source.getHeight() * scale);
        if (width <= 0 || height <= 0) {
            // 比例过小，计算出的宽高不足 1px，无法缩放。
            return null;
        }
        Bitmap scaledBitmap = null;
        Bitmap blurredBitmap = null;
        Bitmap result = null;
        try {
            scaledBitmap = Bitmap.createScaledBitmap(source, width, height, true);
            blurredBitmap = blurBitmap(context, scaledBitmap, radius);
            if (blurredBitmap == null || blurredBitmap.isRecycled()) {
                return null;
            }
            result = Bitmap.createScaledBitmap(
                    blurredBitmap,
                    source.getWidth(),
                    source.getHeight(),
                    true
            );
            return result;
        } finally {
            // 缩放可能返回同一实例，必须同时排除原图、最终结果和重复的中间图。
            if (blurredBitmap != null && blurredBitmap != source && blurredBitmap != result
                    && blurredBitmap != scaledBitmap && !blurredBitmap.isRecycled()) {
                blurredBitmap.recycle();
            }
            if (scaledBitmap != null && scaledBitmap != source && scaledBitmap != result
                    && !scaledBitmap.isRecycled()) {
                scaledBitmap.recycle();
            }
        }
    }

    /**
     * 截取整个 View（包含背景、文字和子控件），再生成模糊图片，不修改 View 本身。
     * 例如 blurViewSnapshot(context, imageView, 15f)，必须在主线程且 View 已完成布局后调用。
     * 使用软件 Canvas 截图；常见 BitmapDrawable 的硬件像素会先转换，不支持的绘制方式直接抛出底层异常。
     *
     * @param context 创建 RenderScript 所需的上下文，不能为 null
     * @param view 要截图的 View，不能为 null，宽高必须大于 0
     * @param radius 模糊半径，单位 px，范围为 0 < radius <= 25
     * @return View 尺寸的模糊截图；非主线程、参数无效或像素转换失败时返回 null，处理异常直接向外传递
     */
    public static Bitmap blurViewSnapshot(Context context, View view, float radius) {
        if (context == null || view == null || view.getWidth() <= 0 || view.getHeight() <= 0
                || Float.isNaN(radius) || radius <= 0 || radius > 25
                || Looper.myLooper() != Looper.getMainLooper()) {
            // View 未完成布局、参数无效或不在主线程，不能安全截图。
            return null;
        }
        Bitmap snapshot = null;
        Bitmap result = null;
        try {
            snapshot = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            snapshot.setDensity(view.getResources().getDisplayMetrics().densityDpi);
            SoftwareBitmapCanvas canvas = new SoftwareBitmapCanvas(snapshot);
            view.draw(canvas);
            if (canvas.conversionFailed) {
                // 硬件像素转换失败，不能使用不完整的截图。
                return null;
            }
            result = blurBitmap(context, snapshot, radius);
            return result;
        } finally {
            if (snapshot != null && snapshot != result && !snapshot.isRecycled()) {
                snapshot.recycle();
            }
        }
    }

    /**
     * 按原图尺寸执行模糊，将 RGB_565、HARDWARE 等配置临时转换为 ARGB_8888。
     * 例如 blurBitmap(context, bitmap, 15f)，结果保留原图的密度信息。
     *
     * @param context 创建 RenderScript 所需的上下文，不能为 null
     * @param source 原始位图，不能为空或已经回收；不会修改或回收它
     * @param radius 模糊半径，单位 px，范围为 0 < radius <= 25；超出范围、NaN 或无穷大时返回 null
     * @return ARGB_8888 模糊位图；参数无效或格式转换未生成位图时返回 null，处理异常直接向外传递
     */
    public static Bitmap blurBitmap(Context context, Bitmap source, float radius) {
        if (context == null || source == null || source.isRecycled()
                || Float.isNaN(radius) || radius <= 0 || radius > 25) {
            // 上下文、原图或模糊半径无效。
            return null;
        }
        Bitmap inputBitmap = source;
        Bitmap result = null;
        boolean completed = false;
        RenderScript rs = null;
        Allocation input = null;
        Allocation output = null;
        ScriptIntrinsicBlur blurScript = null;
        try {
            // ScriptIntrinsicBlur 使用 U8_4，格式转换也纳入失败处理和资源清理。
            if (source.getConfig() != Bitmap.Config.ARGB_8888) {
                inputBitmap = source.copy(Bitmap.Config.ARGB_8888, false);
                if (inputBitmap == null) {
                    // 无法创建 ARGB_8888 副本。
                    return null;
                }
            }
            rs = RenderScript.create(context);
            input = Allocation.createFromBitmap(rs, inputBitmap);
            output = Allocation.createTyped(rs, input.getType());
            blurScript = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs));
            blurScript.setRadius(radius);
            blurScript.setInput(input);
            blurScript.forEach(output);

            result = Bitmap.createBitmap(
                    inputBitmap.getWidth(),
                    inputBitmap.getHeight(),
                    Bitmap.Config.ARGB_8888
            );
            result.setDensity(source.getDensity());
            output.copyTo(result);
            completed = true;
            return result;
        } finally {
            try {
                // 先释放可能共享位图内存的 RenderScript 资源，再回收临时位图。
                destroyResource(blurScript);
                destroyResource(output);
                destroyResource(input);
                if (rs != null) rs.destroy();
            } finally {
                if (!completed && result != null && !result.isRecycled()) {
                    result.recycle();
                }
                if (inputBitmap != null && inputBitmap != source && !inputBitmap.isRecycled()) {
                    inputBitmap.recycle();
                }
            }
        }
    }

    private static void destroyResource(BaseObj resource) {
        if (resource != null) {
            resource.destroy();
        }
    }

}
