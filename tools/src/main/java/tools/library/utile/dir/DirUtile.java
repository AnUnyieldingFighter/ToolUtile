package tools.library.utile.dir;

import android.content.Context;
import android.os.Environment;

import java.io.File;

/**
 * 获取不同存储位置下的业务根目录，统一追加 root_name，不主动创建该业务文件夹。
 * Context 的目录接口可能由系统创建基础目录，例如 files 或 cache。
 * root_name 是业务文件夹名称，不是 Android 文件系统的根目录 /。
 * 返回 File 不代表目录已存在或一定可写；需要写入时由调用方检查并创建目录。
 * 示例路径中的包名、用户编号和存储卷路径因设备而异，应使用接口返回值，不要硬编码。
 */
public class DirUtile {
    // 各存储位置下统一使用的业务根目录名，例如 files/nbc、cache/nbc。
    private static String root_name = "nbc";

    /**
     * 获取内部文件根目录，适合长期保存应用私有数据；卸载时删除，通常参与应用备份。
     * 用法：File directory = DirUtile.getInternalFilesRoot(context);
     *
     * @param context 应用或组件上下文；null 时返回 null
     * @return 例如 /data/user/0/com.app.tes/files/nbc
     */
    public static File getInternalFilesRoot(Context context) {
        if (context == null) {
            return null;
        }
        File directory = context.getFilesDir();
        return directory == null ? null : new File(directory, root_name);
    }

    /**
     * 获取内部缓存根目录；系统可清理，卸载时删除，不应用于唯一一份重要数据。
     * 不需要存储权限，不参与应用备份。
     * 用法：File directory = DirUtile.getInternalCacheRoot(context);
     *
     * @param context 应用或组件上下文；null 时返回 null
     * @return 例如 /data/user/0/com.app.tes/cache/nbc
     */
    public static File getInternalCacheRoot(Context context) {
        if (context == null) {
            return null;
        }
        File directory = context.getCacheDir();
        return directory == null ? null : new File(directory, root_name);
    }

    /**
     * 获取内部免备份根目录；应用私有、卸载时删除，但不纳入系统自动备份。
     * 用法：File directory = DirUtile.getNoBackupRoot(context);
     *
     * @param context 应用或组件上下文；null 时返回 null
     * @return 例如 /data/user/0/com.app.tes/no_backup/nbc
     */
    public static File getNoBackupRoot(Context context) {
        if (context == null) {
            return null;
        }
        File directory = context.getNoBackupFilesDir();
        return directory == null ? null : new File(directory, root_name);
    }

    /**
     * 获取主外部存储卷上的应用专属文件根目录，不需要存储权限，卸载时删除。
     * 外部存储不一定是可拔出的 SD 卡，也可能是手机内置的共享存储卷。
     * 用法：File directory = DirUtile.getExternalFilesRoot(context);
     *
     * @param context 应用或组件上下文；null 时返回 null
     * @return 例如 /storage/emulated/0/Android/data/com.app.tes/files/nbc；存储不可用时返回 null
     */
    public static File getExternalFilesRoot(Context context) {
        if (context == null) {
            return null;
        }
        File directory = context.getExternalFilesDir(null);
        return directory == null ? null : new File(directory, root_name);
    }

    /**
     * 获取外部应用专属文件目录中的分类根目录，适合按图片、下载等用途分开保存。
     * 用法：File directory = DirUtile.getExternalFilesRoot(context, Environment.DIRECTORY_PICTURES);
     *
     * @param context 应用或组件上下文；null 时返回 null
     * @param type 系统目录类型，例如 Environment.DIRECTORY_PICTURES 或 DIRECTORY_DOWNLOADS；
     *             null 表示不增加分类目录，不应传任意路径
     * @return 例如 /storage/emulated/0/Android/data/com.app.tes/files/Pictures/nbc；存储不可用时返回 null
     */
    public static File getExternalFilesRoot(Context context, String type) {
        if (context == null) {
            return null;
        }
        File directory = context.getExternalFilesDir(type);
        return directory == null ? null : new File(directory, root_name);
    }

    /**
     * 获取主外部存储卷上的应用专属缓存根目录，不需要存储权限。
     * 缓存可被清理，卸载时删除；存储不可用时不会改用内部缓存。
     * 用法：File directory = DirUtile.getExternalCacheRoot(context);
     *
     * @param context 应用或组件上下文；null 时返回 null
     * @return 例如 /storage/emulated/0/Android/data/com.app.tes/cache/nbc；存储不可用时返回 null
     */
    public static File getExternalCacheRoot(Context context) {
        if (context == null) {
            return null;
        }
        File directory = context.getExternalCacheDir();
        return directory == null ? null : new File(directory, root_name);
    }

    /**
     * 获取主共享存储卷公共目录下的业务路径，只用于描述位置，不保证可以通过 File 读写。
     * 公共文件通常不会随应用卸载删除；Android 10 起受分区存储限制，不能靠存储权限绕过。
     * 当前项目应通过 MediaStore 保存公共媒体/下载文件，或通过系统文件选择器（SAF）获得目录 Uri。
     * 用法：File directory = DirUtile.getPublicRoot(Environment.DIRECTORY_DOWNLOADS);
     *
     * @param type 系统公共目录类型，例如 Environment.DIRECTORY_DOWNLOADS、DIRECTORY_PICTURES；
     *             null 或空字符串时返回 null，不应传任意路径
     * @return 例如 /storage/emulated/0/Download/nbc；返回路径不代表存储已挂载或应用具有访问权限
     */
    @SuppressWarnings("deprecation")
    public static File getPublicRoot(String type) {
        if (type == null || type.trim().isEmpty()) {
            // 没有指定公共目录类型，不能确定业务目录位置。
            return null;
        }
        File directory = Environment.getExternalStoragePublicDirectory(type);
        return directory == null ? null : new File(directory, root_name);
    }
}
