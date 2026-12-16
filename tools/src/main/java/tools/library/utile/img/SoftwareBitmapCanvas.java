package tools.library.utile.img;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
/** 在 BitmapDrawable 实际绘制像素时转换硬件位图，避免重建 Drawable 而丢失密度和着色设置。 */

class SoftwareBitmapCanvas extends Canvas {
    public boolean conversionFailed;

    public SoftwareBitmapCanvas(Bitmap targetBitmap) {
        super(targetBitmap);
    }

    @Override
    public void drawBitmap(Bitmap bitmap, Rect source, Rect destination, Paint paint) {
        if (bitmap == null || bitmap.isRecycled()) {
            // 待绘制的位图为空或已经回收，本次转换失败。
            conversionFailed = true;
            return;
        }
        if (bitmap.getConfig() != Bitmap.Config.HARDWARE) {
            super.drawBitmap(bitmap, source, destination, paint);
            return;
        }
        Bitmap softwareBitmap = ImageUtile.copyBitmapAsArgb8888(bitmap);
        if (softwareBitmap == null) {
            // 硬件位图无法转换为软件像素，本次转换失败。
            conversionFailed = true;
            return;
        }
        try {
            super.drawBitmap(softwareBitmap, source, destination, paint);
        } finally {
            softwareBitmap.recycle();
        }
    }
}
