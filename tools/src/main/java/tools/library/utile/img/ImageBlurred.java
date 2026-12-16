package tools.library.utile.img;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.renderscript.Allocation;
import android.renderscript.Element;
import android.renderscript.RenderScript;
import android.renderscript.ScriptIntrinsicBlur;
import android.view.View;

public class ImageBlurred {


    //scale 越小越模糊
    public static Bitmap blurBitmapWithScale(Context context, Bitmap source, float radius, float scale) {
        if (source == null || source.isRecycled()) {
            return null;
        }
        if (scale <= 0) {
            scale = 1f;
        }

        /* 小图按比例缩放后宽高可能变成 0，这里至少保留 1px。 */
        int width = Math.max(1, (int) (source.getWidth() * scale));
        int height = Math.max(1, (int) (source.getHeight() * scale));
        Bitmap scaledBitmap = null;
        Bitmap blurredBitmap = null;
        try {
            scaledBitmap = Bitmap.createScaledBitmap(source, width, height, false);
            blurredBitmap = blurBitmap(context, scaledBitmap, radius);
            if (blurredBitmap == null || blurredBitmap.isRecycled()) {
                return null;
            }
            return Bitmap.createScaledBitmap(
                    blurredBitmap,
                    source.getWidth(),
                    source.getHeight(),
                    false
            );
        } catch (RuntimeException e) {
            return null;
        } finally {
            /* 只回收中间 bitmap；返回给外部的最终 bitmap 不在这里回收。 */
            if (blurredBitmap != null && blurredBitmap != scaledBitmap && !blurredBitmap.isRecycled()) {
                blurredBitmap.recycle();
            }
            if (scaledBitmap != null && scaledBitmap != source && !scaledBitmap.isRecycled()) {
                scaledBitmap.recycle();
            }
        }
    }

    public static Bitmap blurViewBackground(Context context, View view, float radius) {
        if (view == null || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return null;
        }
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        Bitmap blurredBitmap = blurBitmap(context, bitmap, radius);
        if (!bitmap.isRecycled()) {
            bitmap.recycle();
        }
        return blurredBitmap;
    }
    /* RenderScript 模糊工具；失败时返回 null，由调用方降级展示原图。 */
    public static Bitmap blurBitmap(Context context, Bitmap source, float radius) {
        if (context == null || source == null || source.isRecycled()) {
            return null;
        }
        if (radius <= 0) {
            return source;
        }
        if (radius > 25) {
            radius = 25;
        }

        Bitmap inputBitmap = source;
        /* ScriptIntrinsicBlur 使用 Element.U8_4，Glide 的 RGB_565 bitmap 需要先转成 ARGB_8888。 */
        if (source.getConfig() != Bitmap.Config.ARGB_8888) {
            inputBitmap = source.copy(Bitmap.Config.ARGB_8888, false);
            if (inputBitmap == null) {
                return null;
            }
        }

        RenderScript rs = null;
        Allocation input = null;
        Allocation output = null;
        ScriptIntrinsicBlur blurScript = null;
        try {
            rs = RenderScript.create(context);
            input = Allocation.createFromBitmap(rs, inputBitmap);
            output = Allocation.createTyped(rs, input.getType());
            blurScript = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs));
            blurScript.setRadius(radius);
            blurScript.setInput(input);
            blurScript.forEach(output);

            Bitmap blurredBitmap = Bitmap.createBitmap(
                    inputBitmap.getWidth(),
                    inputBitmap.getHeight(),
                    Bitmap.Config.ARGB_8888
            );
            output.copyTo(blurredBitmap);
            return blurredBitmap;
        } catch (RuntimeException e) {
            return null;
        } finally {
            /* 释放 RenderScript 资源和临时 bitmap；source bitmap 由调用方持有，不能在这里回收。 */
            if (input != null) input.destroy();
            if (output != null) output.destroy();
            if (blurScript != null) blurScript.destroy();
            if (rs != null) rs.destroy();
            if (inputBitmap != source && !inputBitmap.isRecycled()) {
                inputBitmap.recycle();
            }
        }
    }

}
