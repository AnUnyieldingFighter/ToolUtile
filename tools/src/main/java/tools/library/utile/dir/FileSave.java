package tools.library.utile.dir;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.MimeTypeMap;

import androidx.annotation.WorkerThread;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;

/**
 * 将图片、视频保存到调用方指定且有写入权限的本地目录，成功返回文件完整路径。
 * 不自动添加到系统相册；保存到相册应使用 MediaStoreUtile。
 * Android 分区存储规则仍然适用，传入公共目录路径并不代表能够写入。
 */
public class FileSave {

    private static final String TAG = "FileSave";

    /**
     * 按源图片的 MIME 类型将 Bitmap 保存到指定的已有目录，使用指定名称，不覆盖已有文件。
     * 质量固定为 100，不修改或回收传入的 Bitmap，应在后台线程调用。
     * 仅支持 JPEG、PNG、WebP；PNG 保留透明通道，JPEG 不保留透明通道，质量 100 仍为有损编码。
     * 不复制源文件的 EXIF 等元数据，也不保留动画多帧；保存大小取决于位图内容及编码格式。
     * <pre>{@code
     * // 以下代码在后台线程中执行。
     * String sourcePath = "/data/user/0/com.app.tes/cache/photo.jpg";
     * BitmapFactory.Options options = new BitmapFactory.Options();
     * options.inJustDecodeBounds = true;
     * BitmapFactory.decodeFile(sourcePath, options); // 读取源图片格式，填充 outMimeType。
     * Bitmap bitmap = ImageUtile.decodeSampledBitmap(sourcePath, 10); // 按目标 10M 估算采样。
     * String savedPath = FileSave.saveBit(bitmap, options,
     *         "/data/user/0/com.app.tes/cache/images", "photo_compressed");
     * // images 目录须已存在；成功路径为 /data/user/0/com.app.tes/cache/images/photo_compressed.jpg。
     * // savedPath 为 null 表示未保存成功，包括目标同名文件已存在的情况。
     * }</pre>
     *
     * @param bit     要保存的 Bitmap；null 或已回收时返回 null，调用期间不能修改或回收
     * @param options 已读取源图片信息的解码配置，使用其中的 outMimeType 选择编码格式：
     *                image/jpeg 保存为 .jpg，image/png 保存为 .png，image/webp 保存为 .webp；
     *                null、未填充 outMimeType 或不支持的格式返回 null；其他解码参数不用于保存
     * @param dirs    已有本地目录的路径，例如 /data/user/0/com.app.tes/cache/images；
     *                不能传图片完整路径、网络地址或 content Uri；不存在或不是目录时返回 null
     * @param imgName 保存后的图片名称，不包含后缀，例如 photo_compressed；只追加格式后缀，不加随机编号，
     *                名称不能为空或含路径分隔符；同名文件已存在时返回 null
     * @return 输出流成功关闭后的图片完整路径；
     * 参数无效、编码失败或发生 IOException 时返回 null，
     * IOException 记录日志；权限等运行时异常向外传递
     */
    @WorkerThread
    @SuppressWarnings("deprecation")
    public static String saveBit(Bitmap bit, BitmapFactory.Options options, String dirs, String imgName) {
        if (bit == null || bit.isRecycled() || options == null
                || dirs == null || dirs.trim().isEmpty()) {
            // 位图、源图片信息和目标目录必须有效。
            return null;
        }
        Bitmap.CompressFormat format;
        if ("image/jpeg".equals(options.outMimeType)) {
            format = Bitmap.CompressFormat.JPEG;
        } else if ("image/png".equals(options.outMimeType)) {
            format = Bitmap.CompressFormat.PNG;
        } else if ("image/webp".equals(options.outMimeType)) {
            format = Bitmap.CompressFormat.WEBP;
        } else {
            // 无法确定源格式或编码器不支持该格式，不擅自改为其他格式。
            return null;
        }
        return saveBit(bit, format, dirs, imgName);
    }


    /**
     * 按指定编码格式保存 Bitmap，质量固定为 100，目录必须已存在，不覆盖同名文件。
     * 应在后台线程调用，不修改或回收传入的 Bitmap。
     * <pre>{@code
     * String savedPath = FileSave.saveBit(bitmap, Bitmap.CompressFormat.PNG,
     *         "/data/user/0/com.app.tes/cache/images", "photo_compressed");
     * // images 目录须已存在；成功路径为 /data/user/0/com.app.tes/cache/images/photo_compressed.png。
     * }</pre>
     *
     * @param bit     要保存的 Bitmap；null 或已回收时返回 null，调用期间不能修改或回收
     * @param format  编码格式 JPEG、PNG 或 WEBP，分别追加 .jpg、.png 或 .webp；null 或不支持的格式返回 null
     * @param dirs    已有本地目录的路径，例如 /data/user/0/com.app.tes/cache/images；不存在或不是目录时返回 null
     * @param imgName 不包含后缀的单个图片名称，例如 photo_compressed；不能为空或含路径分隔符，不追加随机编号
     * @return 保存后的完整路径；参数无效、同名文件已存在、编码失败或发生 IOException 时返回 null；
     * IOException 记录日志，权限等运行时异常向外传递
     */
    @WorkerThread
    @SuppressWarnings("deprecation")
    public static String saveBit(Bitmap bit, Bitmap.CompressFormat format, String dirs, String imgName) {
        if (bit == null || bit.isRecycled()) {
            // 位图为空或已回收，无法编码保存。
            return null;
        }
        if (format == null) {
            return null;
        }
        if (TextUtils.isEmpty(dirs)) {
            return null;
        }
        if (!isValidName(imgName)) {
            return null;
        }
        String extension;
        if (format == Bitmap.CompressFormat.JPEG) {
            extension = ".jpg";
        } else if (format == Bitmap.CompressFormat.PNG) {
            extension = ".png";
        } else if (format == Bitmap.CompressFormat.WEBP) {
            extension = ".webp";
        } else {
            // 无法确定源格式或编码器不支持该格式，不擅自改为其他格式。
            return null;
        }
        File directory = new File(dirs);
        if (!directory.isDirectory()) {
            directory.mkdirs();
        }
        File outputFile = null;
        boolean saved = false;
        try {
            File targetFile = new File(directory, imgName + extension);
            if (!targetFile.createNewFile()) {
                // 同名文件已存在时直接返回，不覆盖，也不交给失败清理删除。
                return null;
            }
            outputFile = targetFile;
            try (FileOutputStream output = new FileOutputStream(outputFile)) {
                if (!bit.compress(format, 100, output)) {
                    return null;
                }
            }
            if (outputFile.length() == 0) {
                return null;
            }
            saved = true;
            return outputFile.getAbsolutePath();
        } catch (IOException e) {
            Log.e(TAG, "保存图片到指定目录失败", e);
            return null;
        } finally {
            if (!saved && outputFile != null) {
                try {
                    // 只删除本次创建的未完成图片，不删除目录、源文件或任何已有文件。
                    Files.deleteIfExists(outputFile.toPath());
                } catch (IOException | SecurityException e) {
                    // 清理失败记录日志，保留保存操作原本的返回值或异常。
                    Log.e(TAG, "删除未完成的图片失败：" + outputFile.getAbsolutePath(), e);
                }
            }
        }
    }

    /**
     * 将本地视频原样复制到指定的已有目录，使用指定名称并保留源扩展名，不覆盖已有文件。
     * 不压缩、不转码、不删除源视频，应在后台线程调用。
     * 按扩展名判断视频类型，不检查视频内容是否有效；播放能力取决于设备支持的编码格式。
     * <pre>{@code
     * String savedPath = FileSave.saveVideo(
     *         "/data/user/0/com.app.tes/cache/video.mp4",
     *         "/data/user/0/com.app.tes/files/videos", "holiday");
     * // videos 目录须已存在；成功路径为 /data/user/0/com.app.tes/files/videos/holiday.mp4。
     * // savedPath 为 null 表示未保存成功，包括目标同名文件已存在的情况。
     * }</pre>
     *
     * @param sourcePath 源视频的本地绝对路径，例如 /data/user/0/com.app.tes/cache/video.mp4；
     *                   必须是存在的非空普通文件，扩展名须能识别为 video/*，例如 mp4、3gp、webm；
     *                   调用方须有读取权限，复制期间不能修改或删除源文件，不能传网络地址或 content Uri
     * @param dirs       已有本地目录的路径，例如 /data/user/0/com.app.tes/files/videos；
     *                   不能传视频完整路径、网络地址或 content Uri；不存在或不是目录时返回 null
     * @param videoName  不包含后缀的单个视频名称，例如 holiday；不能为空或含路径分隔符，
     *                   只追加源文件扩展名，不追加随机编号
     * @return 完整复制并关闭输出流后的视频绝对路径；参数无效、同名文件已存在、类型无法识别或发生 IOException 时返回 null，
     * IOException 记录日志；权限等运行时异常向外传递，不自动添加到系统相册
     */
    @WorkerThread
    public static String saveVideo(String sourcePath, String dirs, String videoName) {
        if (sourcePath == null || sourcePath.trim().isEmpty()
                || dirs == null || dirs.trim().isEmpty() || !isValidName(videoName)) {
            return null;
        }
        File sourceFile = new File(sourcePath);
        File directory = new File(dirs);
        if (!sourceFile.isFile()) {
            return null;
        }
        if (!directory.isDirectory()) {
            directory.mkdirs();
        }
        String sourceName = sourceFile.getName();
        int dotIndex = sourceName.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex == sourceName.length() - 1) {
            return null;
        }
        String extension = sourceName.substring(dotIndex);
        String mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                extension.substring(1).toLowerCase(Locale.ROOT));
        if (mimeType == null || !mimeType.startsWith("video/")) {
            // 不识别的视频扩展名不猜测格式，不改成默认 MP4。
            return null;
        }
        File outputFile = null;
        boolean saved = false;
        try {
            File targetFile = new File(directory, videoName + extension);
            if (!targetFile.createNewFile()) {
                // 同名文件已存在时直接返回，保留原文件。
                return null;
            }
            outputFile = targetFile;
            try (FileOutputStream output = new FileOutputStream(outputFile)) {
                // 按流复制，不把整个视频加载到内存中，可复制超过 2GB 的文件。
                Files.copy(sourceFile.toPath(), output);
            }
            if (outputFile.length() == 0) {
                return null;
            }
            saved = true;
            return outputFile.getAbsolutePath();
        } catch (IOException e) {
            Log.e(TAG, "保存视频到指定目录失败", e);
            return null;
        } finally {
            if (!saved && outputFile != null) {
                try {
                    // 仅清理本次创建的未完成视频，源文件始终保留。
                    Files.deleteIfExists(outputFile.toPath());
                } catch (IOException | SecurityException e) {
                    Log.e(TAG, "删除未完成的视频失败：" + outputFile.getAbsolutePath(), e);
                }
            }
        }
    }

    /**
     * 名称只能是单个文件名，允许一两个字符，不接受空白名称、路径分隔符或空字符。
     */
    private static boolean isValidName(String name) {
        return name != null && !name.trim().isEmpty() && !".".equals(name) && !"..".equals(name)
                && name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf('\0') < 0;
    }
}
