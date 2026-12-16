package tools.library.utile.dir;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.webkit.MimeTypeMap;

import androidx.annotation.WorkerThread;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Locale;

/**
 * 将图片、Bitmap、视频保存到系统相册，返回可通过 ContentResolver 访问的 content Uri。
 * <p>图片保存到主共享存储卷的 Pictures/相册名，视频保存到 Movies/相册名。
 * 相册名传 null 或空字符串时直接放在 Pictures 或 Movies 下。
 * 同名文件会生成新名称，不覆盖已有文件；不删除源文件、不回收传入的 Bitmap。</p>
 * <p>Android 10（API 29）及以上使用分区存储，保存本应用提供的媒体不需要存储权限，
 * 也不需要 READ_MEDIA_IMAGES、READ_MEDIA_VIDEO 或 MANAGE_EXTERNAL_STORAGE。
 * Android 8、9（API 26～28）需要调用方先动态申请 WRITE_EXTERNAL_STORAGE，清单已声明该权限。
 * 源文件仍须由应用自行取得读取权限，不能凭此接口读取其他应用的私有文件。</p>
 * <p>所有保存方法都应在后台线程调用，返回时已完成写入。
 * 参数无效、发生 IOException 或系统未完成保存时返回 null；IOException 会记录到 Logcat。
 * SecurityException 等运行时异常仍交给调用方处理，不会将没有权限等问题伪装成普通保存失败。
 * 写入失败会尝试清理本次新建的相册记录及文件，不切换到其他目录保存。
 * 已有异常时，清理异常通过 suppressed 附加到原异常，保留最初的失败原因。</p>
 * <p>
 * Android 8、9 的媒体信息扫描及相册应用刷新可能稍后完成。</p>
 * <pre>{@code
 * // 以下代码在后台线程中执行，检查返回值是否为 null；API 26～28 须先取得写存储权限。
 * // 源图片：/data/user/0/com.app.tes/cache/photo.jpg
 * // 保存位置示例：/storage/emulated/0/Pictures/nbc/photo.jpg
 * Uri imageUri = MediaStoreUtile.saveImage(context,
 *         new File("/data/user/0/com.app.tes/cache/photo.jpg"), "nbc");
 *
 * // 源视频：/data/user/0/com.app.tes/cache/video.mp4
 * // 保存位置示例：/storage/emulated/0/Movies/nbc/video.mp4
 * Uri videoUri = MediaStoreUtile.saveVideo(context,
 *         new File("/data/user/0/com.app.tes/cache/video.mp4"), "nbc");
 *
 * // 将已有 Bitmap 编码为 JPG；PNG 使用 photo.png 和 Bitmap.CompressFormat.PNG。
 * Uri bitmapUri = MediaStoreUtile.saveImage(context, bitmap,
 *         "photo.jpg", Bitmap.CompressFormat.JPEG, 90, "nbc");
 * // 返回的 Uri 才是访问入口，不要根据示例路径拼接实际路径；null 表示未保存成功。
 * }</pre>
 */
public class MediaStoreUtile {

    private static final String TAG = "MediaStoreUtile";

    /**
     * 原样复制图片文件到相册，不解码、不重新压缩，保留源文件中的 EXIF 等信息。
     *
     * @param context   上下文；null 时返回 null
     * @param imageFile 可读取的本地图片文件，例如 /data/user/0/com.app.tes/cache/photo.jpg；
     *                  使用其文件名保存，扩展名须能识别为 image/*，例如 jpg、png、webp、gif
     * @param albumName Pictures 下的单层相册名称，例如 nbc；null 或空字符串表示 Pictures 根目录
     * @return 保存后的 content Uri；源文件不存在、为空、名称或类型无效、发生 IOException 或保存未完成时返回 null
     */
    @WorkerThread
    public static Uri saveImage(Context context, File imageFile, String albumName) {
        try {
            return saveFile(context, imageFile, albumName, false);
        } catch (IOException e) {
            Log.d(TAG, "保存图片文件到相册失败", e);
            return null;
        }
    }

    //保存图片
    public static Uri saveImage(Context context, Bitmap bitmap, String displayName, String albumName) {
        return saveImage(context, bitmap, displayName, Bitmap.CompressFormat.PNG, 100, albumName);
    }

    /**
     * 将 Bitmap 编码后保存到相册，不修改、不回收原 Bitmap。
     * JPG 不保留透明通道；PNG 为无损格式；Bitmap 中不包含原文件的 EXIF 信息。
     *
     * @param context     上下文；null 时返回 null
     * @param bitmap      要保存的图片；null 或已回收时返回 null，调用期间不可被回收或修改
     * @param displayName 包含扩展名的文件名，例如 photo.jpg、photo.png、photo.webp，须与 format 对应
     * @param format      编码格式：JPEG、PNG、WEBP；WEBP_LOSSY 和 WEBP_LOSSLESS 仅限 API 30 及以上
     * @param quality     0～100；JPEG/有损 WEBP 表示质量，PNG 忽略该值，WEBP_LOSSLESS 表示压缩耗时程度
     * @param albumName   Pictures 下的单层相册名称，例如 nbc；null 或空字符串表示 Pictures 根目录
     * @return 保存后的 content Uri；参数无效、编码失败、发生 IOException 或保存未完成时返回 null
     */
    @WorkerThread
    @SuppressWarnings("deprecation")
    public static Uri saveImage(Context context, Bitmap bitmap, String displayName,
                                Bitmap.CompressFormat format, int quality, String albumName) {
        if (bitmap == null || bitmap.isRecycled() || format == null || quality < 0 || quality > 100) {
            // 图片、编码格式或质量无效，不创建相册记录。
            return null;
        }
        String mimeType;
        if (format == Bitmap.CompressFormat.JPEG) {
            mimeType = "image/jpeg";
        } else if (format == Bitmap.CompressFormat.PNG) {
            mimeType = "image/png";
        } else if (format == Bitmap.CompressFormat.WEBP
                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                && (format == Bitmap.CompressFormat.WEBP_LOSSY
                || format == Bitmap.CompressFormat.WEBP_LOSSLESS))) {
            mimeType = "image/webp";
        } else {
            // 当前系统不支持指定的编码格式。
            return null;
        }
        if (!mimeType.equals(getMimeType(displayName))) {
            // 文件扩展名必须与实际编码格式一致，例如 JPEG 对应 .jpg 或 .jpeg。
            return null;
        }
        try {
            return saveMedia(context, displayName, mimeType, albumName, false,
                    output -> bitmap.compress(format, quality, output));
        } catch (IOException e) {
            Log.d(TAG, "保存 Bitmap 到相册失败", e);
            return null;
        }
    }

    /**
     * 原样复制视频文件到相册，不转码、不压缩；是否能播放取决于设备支持的编码格式。
     *
     * @param context   上下文；null 时返回 null
     * @param videoFile 可读取的本地视频文件，例如 /data/user/0/com.app.tes/cache/video.mp4；
     *                  使用其文件名保存，扩展名须能识别为 video/*，例如 mp4、3gp、webm
     * @param albumName Movies 下的单层相册名称，例如 nbc；null 或空字符串表示 Movies 根目录
     * @return 保存后的 content Uri；源文件不存在、为空、名称或类型无效、发生 IOException 或保存未完成时返回 null
     */
    @WorkerThread
    public static Uri saveVideo(Context context, File videoFile, String albumName) {
        try {
            return saveFile(context, videoFile, albumName, true);
        } catch (IOException e) {
            Log.d(TAG, "保存视频文件到相册失败", e);
            return null;
        }
    }

    //=================== 文件复制与类型判断 ===================

    /**
     * 按扩展名判断媒体类型；只复制文件内容，不校验内容是否真的是对应格式。
     * 应在后台线程调用，不解码、不压缩、不转码，也不删除或修改源文件。
     *
     * @param context    上下文，用于操作系统媒体库；null 时返回 null
     * @param sourceFile 要复制的非空本地文件，例如图片 /data/user/0/com.app.tes/cache/photo.jpg，
     *                   或视频 /data/user/0/com.app.tes/cache/video.mp4；调用方须具有读取权限，
     *                   使用 sourceFile.getName() 作为保存文件名，扩展名须能识别且与 video 指定的类别一致
     * @param albumName  单层相册名称，例如 nbc，不能传完整路径或多层目录；
     *                   图片保存到 Pictures/nbc，视频保存到 Movies/nbc；
     *                   null 或空字符串表示 Pictures 或 Movies 根目录，纯空白名称无效
     * @param video      true 表示复制视频到视频媒体库及 Movies 目录，文件类型须为 video/*；
     *                   false 表示复制图片到图片媒体库及 Pictures 目录，文件类型须为 image/*
     * @return 保存后的 content Uri；源文件不存在、不是普通文件、为空、名称或类型无效、
     * context 或相册名无效、相册记录未完成保存时返回 null；同名时生成新名称，不覆盖已有文件
     * @throws IOException 读取源文件、创建目录、写入或关闭流、删除未完成文件失败；
     *                     本方法向外传递，由公开保存入口记录日志并转换为 null
     */
    private static Uri saveFile(Context context, File sourceFile, String albumName, boolean video)
            throws IOException {
        if (sourceFile == null || !sourceFile.isFile() || sourceFile.length() == 0) {
            // 源文件必须是存在的非空普通文件。
            return null;
        }
        String mimeType = getMimeType(sourceFile.getName());
        if (mimeType == null || !mimeType.startsWith(video ? "video/" : "image/")) {
            // 不识别的扩展名或图片/视频类型不匹配，不猜测文件格式。
            return null;
        }
        return saveMedia(context, sourceFile.getName(), mimeType, albumName, video, output -> {
            Files.copy(sourceFile.toPath(), output);
            return true;
        });
    }

    /**
     * 根据文件扩展名获取 MIME 类型，不读取文件内容，也不检查文件是否存在；扩展名不区分大小写。
     * <pre>{@code
     * getMimeType("photo.JPG");  // 返回 image/jpeg
     * getMimeType("photo.png");  // 返回 image/png
     * getMimeType("video.mp4");  // 返回 video/mp4
     *
     * File file = new File("/data/user/0/com.app.tes/cache/photo.jpg");
     * getMimeType(file.getName());      // 传 photo.jpg，返回 image/jpeg
     * getMimeType(file.getAbsolutePath()); // 完整路径不符合名称要求，返回 null
     * }</pre>
     *
     * @param displayName 带扩展名的单个文件名，例如 photo.jpg、video.mp4；不能传完整路径或 content Uri
     * @return 系统识别的 MIME 类型；名称无效、没有扩展名或扩展名无法识别时返回 null
     */
    private static String getMimeType(String displayName) {
        if (!isValidName(displayName)) {
            return null;
        }
        int dotIndex = displayName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == displayName.length() - 1) {
            return null;
        }
        String extension = displayName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
    }

    /**
     * 文件名和相册名均只允许单层名称，不接受路径、空白名称或以点开头的隐藏名称。
     */
    private static boolean isValidName(String name) {
        return name != null && !name.trim().isEmpty() && !name.startsWith(".")
                && name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf('\0') < 0;
    }

    //=================== 相册记录创建、写入与发布 ===================

    /**
     * 共用保存流程：创建记录 → 写入并关闭输出流 → 发布；失败时清理本次创建的内容。
     * 应在后台线程调用，由图片、Bitmap 和视频保存入口共用。
     *
     * @param context     上下文，用于获取 ContentResolver 操作系统媒体库；null 时返回 null
     * @param displayName 带扩展名的单个文件名，例如 photo.jpg、video.mp4，不能传完整路径；
     *                    同名时生成新名称，不覆盖已有文件
     * @param mimeType    实际写入内容的 MIME 类型，例如 image/jpeg、image/png、video/mp4；
     *                    由调用入口确定，必须与文件扩展名、内容及 video 指定的媒体类别一致
     * @param albumName   单层相册名称，例如 nbc，不能传路径或多层目录；
     *                    图片保存到 Pictures/nbc，视频保存到 Movies/nbc；
     *                    null 或空字符串表示直接保存到 Pictures 或 Movies 根目录，纯空白名称无效
     * @param video       true 表示保存视频，使用视频媒体库及 Movies 目录；
     *                    false 表示保存图片，使用图片媒体库及 Pictures 目录
     * @param writer      非 null 的内容写入回调，将文件内容或 Bitmap 编码数据写入提供的输出流；
     *                    写入成功返回 true，编码失败返回 false；输出流由本方法关闭，回调不要关闭它
     * @return 完成写入和发布后的 content Uri；参数校验不通过、插入记录失败、
     * 无法取得输出流、回调返回 false 或更新记录失败时返回 null
     * @throws IOException 创建目录、读写或关闭流、删除未完成文件失败；
     *                     本方法向外传递，由公开保存入口记录日志并转换为 null
     */
    @SuppressWarnings("deprecation")
    private static Uri saveMedia(Context context, String displayName, String mimeType,
                                 String albumName, boolean video, MediaWriter writer) throws IOException {
        if (context == null || !isValidName(displayName)
                || (albumName != null && !albumName.isEmpty() && !isValidName(albumName))) {
            // context 和文件名必须有效；相册名允许 null 或空字符串，指定时只能传单层名称。
            return null;
        }
        ContentResolver resolver = context.getContentResolver();
        String directoryType = video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES;
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);

        Uri collection;
        Uri mediaUri = null;
        File legacyFile = null;
        boolean saved = false;
        Throwable saveFailure = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                collection = video
                        ? MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        : MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                String relativePath = directoryType + "/";
                if (albumName != null && !albumName.isEmpty()) {
                    relativePath += albumName + "/";
                }
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);
                // 写入期间不对其他应用公开，完整写入后再发布，避免相册看到半成品。
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            } else {
                collection = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                File directory = Environment.getExternalStoragePublicDirectory(directoryType);
                if (albumName != null && !albumName.isEmpty()) {
                    directory = new File(directory, albumName);
                }
                Files.createDirectories(directory.toPath());
                File outputFile = new File(directory, displayName);
                int dotIndex = displayName.lastIndexOf('.');
                int suffix = 1;
                // API 26～28 自行申请新文件名；createNewFile 原子检查，绝不覆盖已有文件。
                while (!outputFile.createNewFile()) {
                    outputFile = new File(directory, displayName.substring(0, dotIndex)
                            + "_" + suffix++ + displayName.substring(dotIndex));
                }
                legacyFile = outputFile;
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, legacyFile.getName());
                values.put(MediaStore.MediaColumns.DATA, legacyFile.getAbsolutePath());
            }

            mediaUri = resolver.insert(collection, values);
            if (mediaUri == null) {
                return null;
            }
            try (OutputStream output = resolver.openOutputStream(mediaUri, "w")) {
                if (output == null || !writer.write(output)) {
                    return null;
                }
            }
            // 输出流成功关闭后才发布，关闭失败仍按未完成保存处理。
            values.clear();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            } else {
                values.put(MediaStore.MediaColumns.SIZE, legacyFile.length());
            }
            if (resolver.update(mediaUri, values, null, null) != 1) {
                return null;
            }
            if (legacyFile != null) {
                // 旧系统补扫宽高、时长等媒体信息；扫描异步进行，不用于生成返回的 Uri。
                MediaScannerConnection.scanFile(context,
                        new String[]{legacyFile.getAbsolutePath()}, new String[]{mimeType}, null);
            }
            saved = true;
            return mediaUri;
        } catch (IOException | RuntimeException | Error e) {
            saveFailure = e;
            throw e;
        } finally {
            if (!saved) {
                deleteIncompleteMedia(resolver, mediaUri, legacyFile, saveFailure);
            }
        }
    }

    /**
     * 分别清理新建记录和旧系统文件；即使记录删除失败，也继续尝试删除文件。
     * 已有保存异常时只附加清理异常；没有保存异常时，向外传递首个清理异常。
     */
    private static void deleteIncompleteMedia(ContentResolver resolver, Uri mediaUri,
                                              File legacyFile, Throwable saveFailure) throws IOException {
        Throwable failure = saveFailure;
        try {
            if (mediaUri != null) {
                resolver.delete(mediaUri, null, null);
            }
        } catch (RuntimeException | Error e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        try {
            if (legacyFile != null) {
                Files.deleteIfExists(legacyFile.toPath());
            }
        } catch (IOException | RuntimeException | Error e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        if (saveFailure == null && failure != null) {
            if (failure instanceof IOException) {
                throw (IOException) failure;
            }
            if (failure instanceof RuntimeException) {
                throw (RuntimeException) failure;
            }
            throw (Error) failure;
        }
    }

    /**
     * 向相册输出流写入文件或 Bitmap；false 表示编码未成功，异常直接交给调用方。
     */
    private interface MediaWriter {
        boolean write(OutputStream output) throws IOException;
    }
}
