package tools.library.utile.img;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Bitmap.Config;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.PorterDuff.Mode;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader.TileMode;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;


/**
 * 本地图片处理工具：文件解码、缩放、旋转、圆角、倒影和编码。
 * <p>尺寸单位均为像素（px），不是 dp；路径参数是本地文件路径，不是网络地址或 content URI。
 * 文件解码不会自动读取 EXIF 方向；需要时调用 getBitDegreeRedress，支持原文件路径或 content Uri。
 * 大图解码、转换和压缩应在后台线程执行。</p>
 * <p>本类不会回收传入的 Bitmap。返回的 Bitmap 由调用方管理，仍被界面或其他对象使用时不可回收。
 * 缩放或旋转没有实际变化时可能返回原实例，不能假定返回值一定是副本。</p>
 * <p>常用入口：decodeBitmap 读取图片，decodeSampledBitmap 采样读取，scaleBitmap 缩放，
 * bitmapToPngBytes 获取 PNG 数据，formatBitmapMemorySize 查看像素内存大小，
 * getBitmapConfigName 查看像素配置，copyBitmapWithConfig 复制并转换配置。</p>
 *
 * @author PanYingYun
 */
public class ImageUtile {
    /**
     * 使用默认解码配置读取本地图片，不做采样缩小。
     * <pre>{@code
     * Bitmap bitmap = ImageUtile.decodeBitmap("/data/user/0/com.app.tes/cache/photo.jpg");
     * if (bitmap != null) {
     *     imageView.setImageBitmap(bitmap);
     * }
     * }</pre>
     *
     * @param filePath 本地图片完整路径；为空时返回 null，例如 /data/user/0/com.app.tes/cache/photo.jpg
     * @return 解码后的位图；文件不存在、无法解码或捕获到内存不足时返回 null
     */
    public static Bitmap decodeBitmap(String filePath) {
        return decodeBitmap(filePath, null);
    }

    /**
     * 按指定配置读取本地图片，方法内部负责关闭文件输入流。
     * <pre>{@code
     * BitmapFactory.Options options = new BitmapFactory.Options();
     * options.inSampleSize = 2; // 宽高各约为原图的一半，像素数约为四分之一
     * Bitmap bitmap = ImageUtile.decodeBitmap("/data/user/0/com.app.tes/cache/photo.jpg", options);
     * }</pre>
     *
     * @param filePath 本地图片完整路径；为空时返回 null
     * @param opts     解码配置，null 表示默认配置；inJustDecodeBounds=true 时仅填充 outWidth、outHeight 等信息
     * @return 解码后的位图；仅查询尺寸、文件读写失败、解码配置无效或捕获到内存不足时返回 null
     */
    public static Bitmap decodeBitmap(String filePath, BitmapFactory.Options opts) {
        if (filePath == null || filePath.trim().isEmpty()) {
            // 文件路径为空，无法读取图片。
            return null;
        }
        try (FileInputStream inputStream = new FileInputStream(filePath)) {
            Bitmap bit = BitmapFactory.decodeStream(inputStream, null, opts);
            return bit;
        } catch (IOException | IllegalArgumentException | SecurityException exception) {
            // 文件无法读取、解码配置无效或没有访问权限。
            return null;
        } catch (OutOfMemoryError error) {
            // 内存不足，无法完成解码。
            return null;
        }
    }


    /**
     * 按目标宽度等比缩放图片，高度自动保持原图比例。
     * 例如原图 400px × 200px，scaleBitmapToWidth(bitmap, 100) 得到约 100px × 50px。
     *
     * @param bitmap   原始位图；为空或已经回收时返回 null
     * @param newWidth 目标宽度，单位 px；不大于 0 时返回 null
     * @return 等比缩放后的位图，高度四舍五入且至少为 1px；参数无效或高度超过 int 范围时返回 null。
     * 无需缩放时可能返回原实例
     */
    public static Bitmap scaleBitmapToWidth(Bitmap bitmap, int newWidth) {
        if (bitmap == null || bitmap.isRecycled() || newWidth <= 0) {
            // 原图为空、已经回收或目标宽度无效，无法等比缩放。
            return null;
        }
        long newHeight = Math.max(1L, Math.round(bitmap.getHeight() * (double) newWidth / bitmap.getWidth()));
        if (newHeight > Integer.MAX_VALUE) {
            // 等比计算后的高度超出位图尺寸范围。
            return null;
        }
        return scaleBitmap(bitmap, newWidth, (int) newHeight);
    }

    /**
     * 按目标高度等比缩放图片，宽度自动保持原图比例。
     * 例如原图 400px × 200px，scaleBitmapToHeight(bitmap, 100) 得到约 200px × 100px。
     *
     * @param bitmap    原始位图；为空或已经回收时返回 null
     * @param newHeight 目标高度，单位 px；不大于 0 时返回 null
     * @return 等比缩放后的位图，宽度四舍五入且至少为 1px；参数无效或宽度超过 int 范围时返回 null。
     * 无需缩放时可能返回原实例
     */
    public static Bitmap scaleBitmapToHeight(Bitmap bitmap, int newHeight) {
        if (bitmap == null || bitmap.isRecycled() || newHeight <= 0) {
            // 原图为空、已经回收或目标高度无效，无法等比缩放。
            return null;
        }
        long newWidth = Math.max(1L, Math.round(bitmap.getWidth() * (double) newHeight / bitmap.getHeight()));
        if (newWidth > Integer.MAX_VALUE) {
            // 等比计算后的宽度超出位图尺寸范围。
            return null;
        }
        return scaleBitmap(bitmap, (int) newWidth, newHeight);
    }

    /**
     * 分别按目标宽、高缩放图片；目标宽高比与原图不同时，图片会被拉伸。
     * 例如 scaleBitmap(bitmap, 200, 100) 将图片缩放到约 200px × 100px。
     *
     * @param bitmap 原始位图；为空或已经回收时返回 null
     * @param w      目标宽度，单位 px；不大于 0 时返回 null
     * @param h      目标高度，单位 px；不大于 0 时返回 null
     * @return 指定宽高的位图；参数无效时返回 null，无需缩放时可能返回原实例
     */
    public static Bitmap scaleBitmap(Bitmap bitmap, int w, int h) {
        if (bitmap == null || bitmap.isRecycled() || w <= 0 || h <= 0) {
            // 原图为空、已经回收或目标宽高无效，无法缩放。
            return null;
        }
        return Bitmap.createScaledBitmap(bitmap, w, h, true);
    }

    /**
     * 将 Drawable 转为 Bitmap，再按目标宽度等比缩放，最后包装为 BitmapDrawable。
     * 例如 scaleDrawableToWidth(context.getResources(), drawable, 120)，位图目标宽度为 120px。
     *
     * @param res      当前应用的 Resources，例如 context.getResources()，用于 BitmapDrawable 的密度处理
     * @param drawable 原始 Drawable，null 时返回 null；无固有尺寸时按 drawableToBitmap 的规则取尺寸
     * @param newWidth 目标位图宽度，单位 px；不大于 0 时返回 null
     * @return 包含缩放位图的 Drawable，其显示尺寸还受资源密度及显示边界影响；转换或缩放失败时返回 null
     */
    public static Drawable scaleDrawableToWidth(Resources res, Drawable drawable, int newWidth) {
        if (drawable == null || newWidth <= 0) {
            // 原始 Drawable 为空或目标宽度无效，无法缩放。
            return null;
        }
        Bitmap bitmap = drawableToBitmap(drawable);
        if (bitmap == null) {
            // Drawable 转换失败，不能继续缩放。
            return null;
        }
        Bitmap scaledBitmap = scaleBitmapToWidth(bitmap, newWidth);
        if (scaledBitmap != bitmap) {
            // 只回收内部创建且不再使用的中间位图。
            bitmap.recycle();
        }
        return scaledBitmap == null ? null : new BitmapDrawable(res, scaledBitmap);
    }

    /**
     * 在原图下方添加白色间隔和逐渐透明的垂直倒影。
     * 当前实现翻转原图下半部分，仅显示其中约原图高度四分之一的区域。
     * 例如原位图为 200px × 100px，输出位图为 200px × 126px（含 1px 间隔）。
     * 转换后的位图只有 1px 高时，直接返回原图的转换结果，不添加倒影和间隔。
     *
     * @param res              当前应用的 Resources，例如 context.getResources()，用于包装输出位图
     * @param originalDrawable 原始 Drawable；为空或转换失败时返回 null
     * @return 包含原图及倒影的 BitmapDrawable；不回收传入 Drawable 所持有的位图，转换失败时返回 null
     */
    public static Drawable createReflectedDrawable(Resources res, Drawable originalDrawable) {
        Bitmap originalBitmap = drawableToBitmap(originalDrawable);
        if (originalBitmap == null) {
            // 原始 Drawable 为空或转换失败，无法创建倒影。
            return null;
        }
        final int reflectionGap = 1;
        int width = originalBitmap.getWidth();
        int height = originalBitmap.getHeight();
        if (height < 2) {
            return new BitmapDrawable(res, originalBitmap);
        }

        Matrix matrix = new Matrix();
        matrix.preScale(1, -1);

        Bitmap reflectionImage = Bitmap.createBitmap(originalBitmap, 0, height / 2, width, height / 2, matrix, false);

        Bitmap bitmapWithReflection = Bitmap.createBitmap(width, (height + height / 4 + reflectionGap), Config.ARGB_8888);

        Canvas canvas = new Canvas(bitmapWithReflection);

        canvas.drawBitmap(originalBitmap, 0, 0, null);

        Paint deafaultPaint = new Paint();
        deafaultPaint.setColor(Color.WHITE);
        canvas.drawRect(0, height, width, height + reflectionGap, deafaultPaint);

        canvas.drawBitmap(reflectionImage, 0, height + reflectionGap, null);

        Paint paint = new Paint();
        LinearGradient shader = new LinearGradient(0, originalBitmap.getHeight(), 0, bitmapWithReflection.getHeight() + reflectionGap, 0x30ffffff, 0x00ffffff, TileMode.CLAMP);

        paint.setShader(shader);

        paint.setXfermode(new PorterDuffXfermode(Mode.DST_IN));

        canvas.drawRect(0, height, width, bitmapWithReflection.getHeight() + reflectionGap, paint);
        reflectionImage.recycle();
        originalBitmap.recycle();
        return new BitmapDrawable(res, bitmapWithReflection);
    }

    /**
     * Drawable 转为 Bitmap，优先使用固有尺寸，其次使用当前边界尺寸，仍无尺寸时使用 1px。
     * 绘制完成后恢复 Drawable 原来的边界，不影响它在其他位置的显示。
     * 对于没有固有尺寸的 Drawable，可先通过 setBounds(0, 0, 200, 100) 指定绘制尺寸。
     * 只转换当前显示状态，不保留动画帧或状态切换能力。
     * BitmapDrawable 及 InsetDrawable、LayerDrawable 等容器使用矩形目标区域绘制硬件位图时，
     * 由内部 Canvas 临时转换像素，保留原 Drawable 的密度、重力、tint 和容器布局。
     * 使用硬件位图平铺着色器等软件 Canvas 不支持的绘制方式时，返回 null。
     *
     * @param drawable 要转换的 Drawable；为空时返回 null
     * @return 新创建的 ARGB_8888 位图；位图无效、绘制失败或硬件像素转换失败时返回 null
     */
    public static Bitmap drawableToBitmap(Drawable drawable) {
        if (drawable == null) {
            // 没有可绘制的 Drawable。
            return null;
        }
        Rect originalBounds = new Rect(drawable.getBounds());
        int width = drawable.getIntrinsicWidth();
        int height = drawable.getIntrinsicHeight();
        if (width <= 0) {
            width = Math.max(1, originalBounds.width());
        }
        if (height <= 0) {
            height = Math.max(1, originalBounds.height());
        }
        if (drawable instanceof BitmapDrawable) {
            BitmapDrawable bitmapDrawable = (BitmapDrawable) drawable;
            Bitmap sourceBitmap = bitmapDrawable.getBitmap();
            if (sourceBitmap == null || sourceBitmap.isRecycled()) {
                // Drawable 中的位图为空或已经回收，无法绘制。
                return null;
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Config.ARGB_8888);
        try {
            SoftwareBitmapCanvas canvas = new SoftwareBitmapCanvas(bitmap);
            drawable.setBounds(0, 0, width, height);
            drawable.draw(canvas);
            if (canvas.conversionFailed) {
                // 部分硬件像素转换失败，不返回只绘制了一部分的图片。
                bitmap.recycle();
                return null;
            }
            return bitmap;
        } catch (RuntimeException exception) {
            // 包含已回收位图、不支持的软件着色器等内容，无法完成绘制。
            bitmap.recycle();
            return null;
        } finally {
            drawable.setBounds(originalBounds);
        }
    }


    /**
     * 按指定角度旋转位图，输出边界扩展到能容纳旋转后的内容。
     * 例如 rotateBitmap(bitmap, 90) 顺时针旋转 90 度，宽高互换。
     *
     * @param bm                原始位图；为空或已经回收时返回 null
     * @param orientationDegree 旋转角度，单位为度；正数顺时针，负数逆时针；不是 EXIF 方向编号
     * @return 旋转后的位图；原图无效时返回 null，没有实际旋转时可能返回原实例
     */
    public static Bitmap rotateBitmap(Bitmap bm, final int orientationDegree) {
        if (bm == null || bm.isRecycled()) {
            // 原图为空或已经回收，无法旋转。
            return null;
        }
        // 定义矩阵对象
        Matrix matrix = new Matrix();
        // 参数为正则向右旋转
        matrix.postRotate(orientationDegree);
        // 使用原图完整区域作为旋转输入，由矩阵决定输出尺寸。
        Bitmap dstbmp = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), matrix, true);

        return dstbmp;
    }

    /**
     * 从原图片的 content Uri 读取 EXIF，纠正传入 Bitmap 的旋转和镜像；不修改原图、不回收 Bitmap。
     * Bitmap 必须来自该 Uri，且仍保持原始像素方向；可以已采样或缩小，不能已自动纠正方向。
     * 通过 ContentResolver 打开原图流并自动关闭，不需要将 Uri 转换为文件路径。
     * 两个开关及方向变换规则与文件路径重载一致，应在后台线程调用。
     * <pre>{@code
     * // uri 为系统图片选择器返回的原图片 Uri，bitmap 为尚未校正方向的解码结果。
     * Bitmap corrected = ImageUtile.getBitDegreeRedress(context, uri, bitmap, true, true);
     * }</pre>
     *
     * @param context 用于访问 ContentResolver 的上下文，两个开关任一开启时不能为 null
     * @param uri 原图片的 content Uri，调用方须持有读取权限；不接收网络地址
     * @param bitmap 要纠正的有效位图，不会重新解码；null 或已回收时返回 null
     * @param isDegree true 表示执行 EXIF 要求的角度纠正，false 表示不旋转
     * @param isJX true 表示执行 EXIF 要求的镜像纠正，false 表示不翻转
     * @return 纠正后的位图；无需变换时返回原实例；参数无效、无法打开流、没有有效方向标签或
     *         读取/变换失败时返回 null；两个开关都关闭时直接返回有效原图，不访问 Uri
     */
    public static Bitmap getBitDegreeRedress(Context context, Uri uri, Bitmap bitmap,
                                             boolean isDegree, boolean isJX) {
        if (bitmap == null || bitmap.isRecycled()) {
            return null;
        }
        if (!isDegree && !isJX) {
            return bitmap;
        }
        if (context == null || uri == null || !"content".equals(uri.getScheme())) {
            return null;
        }
        try {
            int orientation;
            try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                if (input == null) {
                    return null;
                }
                ExifInterface exif = new ExifInterface(input);
                orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED);
            }
            return applyExifOrientation(bitmap, orientation, isDegree, isJX);
        } catch (IOException | RuntimeException e) {
            Log.e("ImageUtile", "从 Uri 读取 EXIF 并纠正图片方向失败", e);
            return null;
        }
    }

    /**
     * 根据原图片的 EXIF 方向纠正传入 Bitmap，分别控制旋转和镜像；不修改文件、不回收原 Bitmap。
     * 传入的 Bitmap 必须仍保持文件中像素的方向，可以已采样或缩小，但不能已自动纠正方向。
     * 两个开关都开启时处理 EXIF 全部八种方向；只开启一个时仅执行对应部分。
     * 水平/垂直镜像按标签对应轴翻转；对角线镜像拆为先旋转（TRANSPOSE 为 90°、TRANSVERSE 为 270°），
     * 再水平翻转，两个开关分别控制这两步。应在后台线程调用。
     * <pre>{@code
     * String path = "/data/user/0/com.app.tes/cache/photo.jpg";
     * Bitmap source = ImageUtile.decodeBitmap(path);
     * Bitmap corrected = ImageUtile.getBitDegreeRedress(path, source, true, true);
     * // corrected 可能就是 source；由调用方管理两者的回收，仍在显示时不要回收。
     * }</pre>
     *
     * @param path 原图片的本地完整路径，用于读取 EXIF，不是网络地址或 content Uri
     * @param bitmap 要纠正的有效位图，不会重新从 path 解码；null 或已回收时返回 null
     * @param isDegree true 表示执行 EXIF 要求的角度纠正，false 表示不旋转
     * @param isJX true 表示执行 EXIF 要求的镜像纠正，false 表示不翻转
     * @return 纠正后的位图；两个开关都关闭或无需执行变换时返回传入实例；路径无效、读取/变换失败、
     *         缺少有效方向标签或方向未知时返回 null；两个开关都关闭时不读取路径或 EXIF
     */
    public static Bitmap getBitDegreeRedress(String path, Bitmap bitmap, boolean isDegree, boolean isJX) {
        if (bitmap == null || bitmap.isRecycled()) {
            return null;
        }
        if (!isDegree && !isJX) {
            return bitmap;
        }
        if (path == null || path.trim().isEmpty()) {
            return null;
        }
        try {
            File file = new File(path);
            if (!file.isFile() || file.length() <= 0) {
                return null;
            }
            ExifInterface exif = new ExifInterface(path);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED);
            return applyExifOrientation(bitmap, orientation, isDegree, isJX);
        } catch (IOException | RuntimeException e) {
            Log.e("ImageUtile", "按 EXIF 纠正图片方向失败", e);
            return null;
        }
    }

    private static Bitmap applyExifOrientation(Bitmap bitmap, int orientation,
                                                boolean isDegree, boolean isJX) {
        //=================== 角度纠正 ===================
        int degree = 0;
        switch (orientation) {
            case ExifInterface.ORIENTATION_NORMAL:
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                // 正常方向及单纯水平/垂直镜像无需旋转。
                break;
            case ExifInterface.ORIENTATION_ROTATE_180: // 顺时针旋转 180°。
                degree = 180;
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
            case ExifInterface.ORIENTATION_ROTATE_90:
                // TRANSPOSE 的镜像部分在下方单独判断。
                degree = 90;
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
            case ExifInterface.ORIENTATION_ROTATE_270:
                // TRANSVERSE 的镜像部分在下方单独判断。
                degree = 270;
                break;
            default:
                // 未定义、缺少标签或无效方向，不猜测纠正方式。
                return null;
        }
        Matrix matrix = new Matrix();
        if (isDegree && degree != 0) {
            matrix.postRotate(degree);
        }

        //=================== 镜像纠正 ===================
        boolean flipHorizontal = false;
        boolean flipVertical = false;
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
            case ExifInterface.ORIENTATION_TRANSPOSE:
            case ExifInterface.ORIENTATION_TRANSVERSE:
                // 水平镜像；对角线镜像按先旋转、再水平翻转的方式组合。
                flipHorizontal = true;
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                flipVertical = true;
                break;
            default:
                // 其他已验证的有效方向无需镜像纠正。
                break;
        }
        if (isJX && (flipHorizontal || flipVertical)) {
            // postScale 在旋转之后执行，保证对角线镜像的变换顺序正确。
            matrix.postScale(flipHorizontal ? -1f : 1f, flipVertical ? -1f : 1f);
        }
        if (matrix.isIdentity()) {
            return bitmap;
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    /**
     * 读取图片 EXIF 中记录的顺时针纠正角度，只读取信息，不修改文件、不自动旋转图片。
     * 镜像方向不能只用旋转角度表示，因此返回 -1，不将其当作正常方向。
     * <pre>{@code
     * int degree = ImageUtile.readPictureDegree("/data/user/0/com.app.tes/cache/photo.jpg");
     * if (degree > 0) {
     *     Bitmap rotated = ImageUtile.rotateBitmap(bitmap, degree);
     * }
     * // 0 表示方向正常；-1 表示无法取得纯旋转角度，不要把 -1 传给 rotateBitmap。
     * }</pre>
     *
     * @param path 本地图片完整路径，不是网络地址或 content Uri；应在后台线程读取
     * @return 正常方向返回 0，纯旋转方向返回 90、180 或 270；路径无效、文件不存在或为空、
     * 读取失败、无读取权限、没有有效方向标签、方向未知或涉及镜像时均返回 -1
     */
    public static int readPictureDegree(String path) {
        if (path == null || path.trim().isEmpty()) {
            return -1;
        }
        try {
            File file = new File(path);
            if (!file.isFile() || file.length() <= 0) {
                return -1;
            }

            return readPictureDegree(new ExifInterface(path));
        } catch (IOException | RuntimeException e) {
            Log.d("ImageUtile", "读取图片 EXIF 方向失败", e);
            return -1;
        }
    }

    /**
     * 从已读取的 EXIF 对象获取纯旋转纠正角度，避免调用方重复打开文件。
     *
     * @param exifInterface 已读取的 EXIF 对象；null 时返回 -1
     * @return 正常方向返回 0，纯旋转返回 90、180、270；镜像、缺少有效方向标签或读取异常时返回 -1
     */
    public static int readPictureDegree(ExifInterface exifInterface) {
        if (exifInterface == null) {
            return -1;
        }
        try {
            int orientation = exifInterface.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED);
            switch (orientation) {
                case ExifInterface.ORIENTATION_NORMAL:
                    return 0;
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    // 镜像、缺少方向标签、未定义或无效方向，不能给出可靠的纯旋转角度。
                    return -1;
            }
        } catch (RuntimeException e) {
            Log.d("ImageUtile", "读取图片 EXIF 方向失败", e);
            return -1;
        }
    }

    /**
     * 将 Bitmap 编码为 PNG 字节数组，可直接写入 .png 文件或继续进行 Base64 编码。
     * PNG 无损且保留透明通道，compress 的质量参数 100 对 PNG 不起质量调节作用。
     * 返回的是编码后的文件数据，不是原始像素数组。
     *
     * @param bm 要编码的位图；为空或已经回收时返回 null
     * @return 编码成功后的 PNG 数据；编码失败或没有生成数据时返回 null
     */
    public static byte[] bitmapToPngBytes(Bitmap bm) {
        if (bm == null || bm.isRecycled()) {
            // 位图为空或已经回收，无法进行 PNG 编码。
            return null;
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        if (!bm.compress(Bitmap.CompressFormat.PNG, 100, baos) || baos.size() == 0) {
            // PNG 编码失败，或没有生成有效数据。
            return null;
        }
        return baos.toByteArray();
    }

    /**
     * 实际进行 PNG 编码并统计字节数，不保存文件，也不缓存完整编码数据。
     * 需要遍历图片像素，应在后台线程调用；不会修改或回收原图。
     * 用法：long bytes = ImageUtile.getPngEncodedSize(bitmap);
     *
     * @param bitmap 待编码的位图；为空或已回收时返回 -1
     * @return PNG 编码后的字节数；编码失败时返回 -1，底层异常直接向外传递
     */
    public static long getPngEncodedSize(Bitmap bitmap) {
        return getEncodedSize(bitmap, Bitmap.CompressFormat.PNG, 100);
    }

    /**
     * 按指定质量实际进行 JPG 编码并统计字节数，不保存文件，也不缓存完整编码数据。
     * JPG 不保留透明通道；只有使用同一格式和质量保存时，大小才具有可比性。
     * 应在后台线程调用；用法：long bytes = ImageUtile.getJpegEncodedSize(bitmap, 90);
     *
     * @param bitmap  待编码的位图；为空或已回收时返回 -1
     * @param quality JPG 质量，范围 0..100；超出范围返回 -1，不自动修正
     * @return JPG 编码后的字节数；编码失败时返回 -1，底层异常直接向外传递
     */
    public static long getJpegEncodedSize(Bitmap bitmap, int quality) {
        return getEncodedSize(bitmap, Bitmap.CompressFormat.JPEG, quality);
    }

    private static long getEncodedSize(Bitmap bitmap, Bitmap.CompressFormat format, int quality) {
        if (bitmap == null || bitmap.isRecycled() || quality < 0 || quality > 100) {
            // 位图或编码质量无效，不能计算大小。
            return -1;
        }
        EncodedSizeStream output = new EncodedSizeStream();
        if (!bitmap.compress(format, quality, output) || output.byteCount == 0) {
            // 编码失败或没有生成数据，不使用像素内存大小代替编码大小。
            return -1;
        }
        return output.byteCount;
    }


    /**
     * 先读取本地图片尺寸，再以 480px × 800px 为参考计算采样值并重新解码。
     * 减少解码后的像素数和内存占用，不改写源文件，也不保证输出恰好为 480px × 800px。
     * 例如 decodeSampledBitmap("/data/user/0/com.app.tes/cache/photo.jpg")。
     *
     * @param filePath 本地图片完整路径，不是网络地址或 content URI；为空时返回 null
     * @return 采样解码后的位图；文件无法解码或捕获到内存不足时返回 null
     */
    public static Bitmap decodeSampledBitmap(String filePath) {
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        decodeBitmap(filePath, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            // 文件无法读取或图片尺寸无效，不能继续解码。
            return null;
        }
        options.inSampleSize = calculateInSampleSize(options, 480, 800);
        options.inJustDecodeBounds = false;
        return decodeBitmap(filePath, options);
    }

    /**
     * 按原文件大小与目标大小的比例估算采样值，解码后调用 resizeBitmapToSize 微调尺寸。
     * 原文件不大于目标时使用 1，超过目标时通过 if 选择 2、4、8、16，最大采样值为 16。
     * inSampleSize 同时缩小宽和高，因此像素数量约变为原来的 1 / 采样值平方。
     * 例如原文件 100MiB、目标 10MiB，比例为 10，选择采样值 4，像素数量约为原来的 1/16。
     * <p>采样后按原格式、质量 100 实际编码并统计字节数，超限时计算比例并等比缩小一次。
     * 缩小后再编码检查一次，仍超限则返回 null，不循环重试。
     * 采样值最大为 16，后续微调不受此限制；不放大图片，不保证恰好等于目标大小。
     * 仅支持 JPEG、PNG、WebP；Bitmap 不携带文件格式，保存时必须使用原格式、质量 100，
     * 并保持像素不变，才能与测量结果一致。JPEG 质量 100 仍是有损编码，PNG 忽略质量值。
     * 不修改源文件，不保留 EXIF 等元数据及动画多帧，应在后台线程调用。</p>
     * <pre>{@code
     * Bitmap bitmap = ImageUtile.decodeSampledBitmap(
     *         "/data/user/0/com.app.tes/cache/photo.jpg", 10); // 目标 10MiB，直接传 10
     * // 源文件是 JPG，保存时也用 JPEG、质量 100；PNG/WebP 须使用各自原格式。
     * // 保存示例使用 tools.library.utile.dir.FileSave：
     * String savedPath = FileSave.saveBit(bitmap, Bitmap.CompressFormat.JPEG,
     *         "/data/user/0/com.app.tes/cache/images", "photo_compressed");
     * }</pre>
     *
     * @param filePath  本地图片完整路径，例如 /data/user/0/com.app.tes/cache/photo.jpg，不能传网络地址或 content Uri
     * @param size      目标文件大小，单位 M，按 1M = 1024 × 1024 字节计算；不大于 0 时返回 null
     * @param isPrecise true  更精确
     * @return 经编码测量达标的 Bitmap；按原格式、质量 100 保存时不超过 size M，像素内存不受此限制；
     * 参数无效、文件不存在或为空、格式不支持、解码/编码失败或一次微调后仍超限时返回 null
     */
    @SuppressWarnings("deprecation")
    public static Bitmap decodeSampledBitmap(String filePath, int size, boolean isPrecise) {
        if (filePath == null || filePath.trim().isEmpty() || size <= 0) {
            // 文件路径和以 M 为单位的目标大小必须有效。
            return null;
        }
        File file = new File(filePath);
        long sourceBytes = file.length();
        if (!file.isFile() || sourceBytes <= 0) {
            return null;
        }
        // 先转为 long 再计算字节数，避免较大的 M 数值发生 int 溢出。
        long targetBytes = (long) size * 1024 * 1024;
        double sizeRatio = sourceBytes / (double) targetBytes;
        BitmapFactory.Options options = new BitmapFactory.Options();
        // 按像素数量与采样值平方的关系选择档位；比例超过 256 时仍最多采样 16。
        if (sizeRatio > 64) {
            options.inSampleSize = 16;
        } else if (sizeRatio > 16) {
            options.inSampleSize = 8;
        } else if (sizeRatio > 4) {
            options.inSampleSize = 4;
        } else if (sizeRatio > 1) {
            options.inSampleSize = 2;
        } else {
            options.inSampleSize = 1;
        }
        Bitmap bit = decodeBitmap(filePath, options);
        if (!isPrecise) {
            return bit;
        }
        if (bit == null) {
            return null;
        }
        Bitmap result = null;
        try {
            Bitmap.CompressFormat format;
            if ("image/jpeg".equals(options.outMimeType)) {
                format = Bitmap.CompressFormat.JPEG;
            } else if ("image/png".equals(options.outMimeType)) {
                format = Bitmap.CompressFormat.PNG;
            } else if ("image/webp".equals(options.outMimeType)) {
                format = Bitmap.CompressFormat.WEBP;
            } else {
                // 无法按原格式编码时不改用其他格式。
                return null;
            }
            result = resizeBitmapToSize(bit, format, size);
            return result;
        } finally {
            if (result != bit) {
                // 只回收本方法解码且未交给调用方的位图。
                bit.recycle();
            }
        }
    }

    /**
     * 对采样后的 Bitmap 微调尺寸，由 decodeSampledBitmap(filePath, size) 内部调用。
     * 按指定格式、质量 100 实际编码；超限时按 sqrt(目标字节数 / 实际字节数) × 0.95 缩小一次。
     * 例如编码为 20M、目标 10M，宽高各约缩小到 67%；0.95 用于预留少量体积余量。
     * 缩放比例是估算，缩小后再编码检查一次；仍超限则返回 null，不循环重试。
     * 不修改或回收传入的 Bitmap。
     * 仅统计编码字节数，不缓存整份文件数据、不写入磁盘；异常直接向外传递。
     *
     * @param bitmap 本次采样解码得到的有效位图，由外层方法负责其回收
     * @param format 原图片对应的编码格式，由外层方法确定为 JPEG、PNG 或 WEBP，质量固定为 100
     * @param size   编码大小上限，单位 M，1M = 1024 × 1024 字节，必须大于 0
     * @return 编码大小达标的位图，可能是传入实例；编码失败、无法继续缩小或一次微调后仍超限时返回 null；
     * 内部生成且未返回的中间位图由本方法回收
     */
    private static Bitmap resizeBitmapToSize(Bitmap bitmap, Bitmap.CompressFormat format, int size) {
        long maxBytes = (long) size * 1024 * 1024;
        long encodedBytes = getEncodedSize(bitmap, format, 100);
        if (encodedBytes <= 0) {
            return null;
        }
        if (encodedBytes <= maxBytes) {
            return bitmap;
        }
        if (bitmap.getWidth() == 1 && bitmap.getHeight() == 1) {
            // 最小尺寸仍超限，无法继续缩小。
            return null;
        }
        // 编码体积约随像素数变化，宽高按字节比例的平方根缩小一次。
        double scale = Math.sqrt(maxBytes / (double) encodedBytes);
        int width = Math.max(1, (int) (bitmap.getWidth() * scale));
        int height = Math.max(1, (int) (bitmap.getHeight() * scale));
        Bitmap resized = scaleBitmap(bitmap, width, height);
        if (resized == null) {
            return null;
        }
        boolean returned = false;
        try {
            long resizedBytes = getEncodedSize(resized, format, 100);
            if (resizedBytes <= 0 || resizedBytes > maxBytes) {
                // 不返回超限结果，也不继续缩放重试。
                return null;
            }
            returned = true;
            return resized;
        } finally {
            if (!returned && resized != bitmap) {
                resized.recycle();
            }
        }
    }

    /**
     * 根据原图尺寸和目标尺寸计算解码采样值，本方法自身不读取或修改图片。
     * 取宽、高整数缩放比例中的较小值，通过 if 选择 1、2、4、8、16，最大采样值为 16。
     * 比例不足 1 时返回 1；其余情况选择不超过该比例的最大档位，避免采样后任一边小于目标。
     * 例如原图 500px × 800px、目标 480px × 800px，返回 1；
     * 原图 4000px × 3000px、目标 1000px × 1000px，返回 2，解码尺寸约为 2000px × 1500px。
     * 此算法优先保留足够像素，不保证输出落在目标宽高以内；需要精确尺寸时解码后再缩放。
     *
     * @param options   已通过 inJustDecodeBounds=true 解码填充的配置；为空或原图尺寸无效时返回 1
     * @param reqWidth  期望宽度，单位 px；不大于 0 时返回 1
     * @param reqHeight 期望高度，单位 px；不大于 0 时返回 1
     * @return 解码时赋给 options.inSampleSize 的采样值，仅为 1、2、4、8 或 16；无需采样或参数无效时为 1
     */
    public static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        if (options == null || reqWidth <= 0 || reqHeight <= 0) {
            // 解码配置为空或目标宽高无效，使用默认采样值，不缩小图片。
            return 1;
        }
        int height = options.outHeight;
        int width = options.outWidth;
        if (width <= 0 || height <= 0) {
            return 1;
        }
        // 取较小比例，避免其中一边因采样过大而小于目标；比例不足 1 时不缩小。
        int scaleRatio = Math.min(width / reqWidth, height / reqHeight);
        // 从大到小直接判断，比例达到 16 或更大时统一返回 16。
        if (scaleRatio >= 16) {
            return 16;
        }
        if (scaleRatio >= 8) {
            return 8;
        }
        if (scaleRatio >= 4) {
            return 4;
        }
        if (scaleRatio >= 2) {
            return 2;
        }
        return 1;
    }

    /**
     * 创建相同宽高的圆角图片，圆角外的像素透明，不修改原图。
     * 例如 createRoundedBitmap(bitmap, 10f)，圆角半径为图片短边的 10%；保存时使用 PNG 保留透明区域。
     * HARDWARE 位图先转为软件副本再绘制，原图不会被修改或回收。
     *
     * @param bit 原始位图；为空或已经回收时返回 null
     * @param pr  圆角半径占图片短边的百分比，范围 0..50；例如短边 200px、pr=10，半径为 20px；
     *            超出范围或不是有限数值时返回 null
     * @return 新的 ARGB_8888 圆角位图；pr=0 时不裁剪圆角，参数无效或软件副本创建失败时返回 null
     */
    public static Bitmap createRoundedBitmap(Bitmap bit, float pr) {
        if (Float.isNaN(pr) || pr < 0 || pr > 50 || bit == null || bit.isRecycled()) {
            // 圆角比例无效，或位图为空、已经回收，无法生成圆角图片。
            return null;
        }
        Bitmap sourceBitmap = bit;
        if (bit.getConfig() == Config.HARDWARE) {
            sourceBitmap = copyBitmapAsArgb8888(bit);
            if (sourceBitmap == null) {
                // 硬件位图转换失败，软件 Canvas 无法直接绘制它。
                return null;
            }
        }
        try {
            Bitmap bitmap = Bitmap.createBitmap(bit.getWidth(), bit.getHeight(), Config.ARGB_8888);
            bitmap.setDensity(bit.getDensity());
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            paint.setShader(new BitmapShader(sourceBitmap, TileMode.CLAMP, TileMode.CLAMP));
            float radius = Math.min(bit.getWidth(), bit.getHeight()) * (pr / 100f);
            canvas.drawRoundRect(new RectF(0, 0, bit.getWidth(), bit.getHeight()), radius, radius, paint);
            return bitmap;
        } finally {
            if (sourceBitmap != bit) {
                sourceBitmap.recycle();
            }
        }

    }

    /**
     * 获取 Bitmap 当前像素数据的内存大小，按 1024 进制转换为带单位的文本。
     * 不进行图片编码，不代表原始 JPG/PNG 文件大小，也不代表位图分配缓冲区的总容量。
     * 按每行字节数乘以高度计算，在乘法前转为 long，避免 2GB 以上的结果发生 int 溢出。
     * 例如 1024px × 1024px 的 ARGB_8888 位图通常返回 "4.0M"，约 2.3GiB 显示为 "2.3G"。
     * long 计算仅避免数值溢出，不代表设备一定能够创建或持有超过 2GB 的位图。
     * 用法：String size = ImageUtile.formatBitmapMemorySize(bitmap);
     *
     * @param bit 要查询的位图；为空或已经回收时返回 "0B"
     * @return 带 B、K、M 或 G 单位的大小文本，无空格；非字节单位保留一位小数，按 1024 进制换算
     */
    public static String formatBitmapMemorySize(Bitmap bit) {
        if (bit == null || bit.isRecycled()) {
            // 位图为空或已经回收，使用默认大小。
            return "0B";
        }
        long byteCount = (long) bit.getRowBytes() * bit.getHeight();
        return formatByteSize(byteCount);
    }

    /**
     * 按 1024 进制格式化字节数，例如 512B、25.3K、5.9M、2.3G。
     * 可用于 getPngEncodedSize、getJpegEncodedSize 的结果，不执行图片编码。
     *
     * @param byteCount 大小，单位为字节；负数表示查询失败
     * @return 带单位的文本，非字节单位保留一位小数；负数返回 "UNKNOWN"
     */
    public static String formatByteSize(long byteCount) {
        if (byteCount < 0) {
            // 大小查询失败，不能显示为 0 字节。
            return "UNKNOWN";
        }
        if (byteCount < 1024) {
            return byteCount + "B";
        }
        String[] units = {"B", "K", "M", "G"};
        double size = byteCount;
        int unitIndex = 0;
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        return String.format(Locale.US, "%.1f%s", size, units[unitIndex]);
    }

    /**
     * 获取 Bitmap 的像素配置名称，例如 ARGB_8888、RGB_565、RGBA_F16 或 HARDWARE。
     * ARGB_8888 通常每像素 4 字节，RGB_565 为 2 字节，RGBA_F16 为 8 字节；
     * HARDWARE 表示像素数据保存在图形内存中，不能据此名称确定每像素字节数。
     * 返回的是像素配置，不是 JPG、PNG 等原始文件格式，也不表示图片一定包含透明像素。
     * <pre>{@code
     * String bitmapType = ImageUtile.getBitmapConfigName(bitmap);
     * if ("ARGB_8888".equals(bitmapType)) {
     *     // 当前位图采用 ARGB_8888 像素配置。
     * }
     * }</pre>
     *
     * @param bit 要查询的位图；为空或已经回收时返回 "UNKNOWN"
     * @return Bitmap.Config 的枚举名称；位图为空、已回收或 getConfig() 返回 null 时为 "UNKNOWN"
     */
    public static String getBitmapConfigName(Bitmap bit) {
        if (bit == null) {
            // 没有可查询的位图，返回未知类型。
            return "UNKNOWN";
        }
        if (bit.isRecycled()) {
            // 位图已经回收，无法查询像素配置。
            return "UNKNOWN";
        }
        Config config = bit.getConfig();
        return config == null ? "UNKNOWN" : config.name();
    }

    /**
     * 将位图复制为可修改的 ARGB_8888 软件位图，宽高保持不变。
     * 不会修改或回收原图，即使原图已经是 ARGB_8888，也会创建副本。
     * <pre>{@code
     * Bitmap convertedBitmap = ImageUtile.copyBitmapAsArgb8888(bitmap);
     * }</pre>
     *
     * @param bit 原始位图；为空或已经回收时返回 null
     * @return 新的可修改 ARGB_8888 位图；原图为空、已回收或复制失败时返回 null
     */
    public static Bitmap copyBitmapAsArgb8888(Bitmap bit) {
        return copyBitmapWithConfig(bit, Config.ARGB_8888);
    }

    /**
     * 按目标像素配置复制位图，返回新的可修改软件位图，宽高保持不变。
     * 转为 RGB_565 时不保留透明通道，颜色精度也会降低；转换不能恢复原图已经丢失的精度。
     * 大图转换需要额外分配内存，应在后台线程执行；本方法不回收原图。
     * <pre>{@code
     * Bitmap convertedBitmap = ImageUtile.copyBitmapWithConfig(bitmap, Bitmap.Config.RGB_565);
     * String bitmapType = ImageUtile.getBitmapConfigName(convertedBitmap);
     * }</pre>
     *
     * @param bit          原始位图；为空或已经回收时返回 null；可以传入 HARDWARE 位图作为转换来源
     * @param targetConfig 目标像素配置，例如 ARGB_8888、RGB_565、ALPHA_8 或 RGBA_F16；
     *                     为空或为 HARDWARE 时返回 null（硬件位图不可修改）。
     *                     旧配置 ARGB_4444 在当前 Android 版本会使用 ARGB_8888 代替
     * @return 新的可修改位图；参数无效或复制失败时返回 null，不修改原图
     */
    public static Bitmap copyBitmapWithConfig(Bitmap bit, Config targetConfig) {
        if (targetConfig == null || targetConfig == Config.HARDWARE) {
            // 目标配置必须是非空的软件位图配置，HARDWARE 不能创建可修改的位图。
            return null;
        }
        if (bit == null || bit.isRecycled()) {
            // 原始位图为空或已经回收，无法转换配置。
            return null;
        }
        // 复制失败时由 copy 返回 null。
        return bit.copy(targetConfig, true);
    }

}
