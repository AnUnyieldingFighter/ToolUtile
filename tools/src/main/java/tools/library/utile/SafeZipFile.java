package tools.library.utile;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;


/**
 * ZIP 文件读取与解压工具，遍历时检查条目名称，按目录解压时检查目标路径。
 * 使用完毕后需要关闭，推荐通过 try-with-resources 自动释放文件资源。
 *
 * <p>入口与调用顺序：</p>
 * <ol>
 *     <li>{@link #SafeZipFile(File)}：通过 new SafeZipFile(file) 打开已有 ZIP 文件。</li>
 *     <li>{@link #entries()}：遍历压缩包中的文件和目录条目。</li>
 *     <li>{@link #unzipToPath(ZipEntry, File)}：保留包内相对路径，解压单个条目到指定目录；
 *         或使用 {@link #unzipToFile(ZipEntry, File)}，把单个文件条目写入指定文件，可重命名。</li>
 * </ol>
 * <p>本类没有一键解压整个 ZIP 的方法，需要遍历 entries() 逐个解压。
 * 解压文件前需确保其父目录存在；unzipToPath 只会为目录条目尝试创建目录。</p>
 */
public class SafeZipFile extends ZipFile {


    public SafeZipFile(File file) throws IOException {
        super(file);
    }

    private static final int BUFFER_SIZE = 8192;


    @Override
    public Enumeration<? extends ZipEntry> entries() {
        return new SafeZipEntryIterator(super.entries());
    }

    private static class SafeZipEntryIterator implements Enumeration<ZipEntry> {

        final private Enumeration<? extends ZipEntry> delegate;

        /**
         * 包装原始枚举，在取出条目时检查名称。
         *
         * @param delegate 来自 ZipFile.entries() 的原始枚举，不能为 null
         */
        private SafeZipEntryIterator(Enumeration<? extends ZipEntry> delegate) {
            this.delegate = delegate;
        }

        /**
         * 查询是否还有条目；本方法不取出条目，也不检查条目名称。
         *
         * @return true 表示还可以调用 nextElement 获取下一个条目
         */
        @Override
        public boolean hasMoreElements() {
            return delegate.hasMoreElements();
        }

        /**
         * 获取下一个条目，并拒绝名称中包含 ../ 或 ..\ 的条目。
         * 名称检查不能代替目标路径检查，按目录解压时仍应使用 unzipToPath。
         *
         * @return 下一个文件或目录条目
         * @throws java.util.NoSuchElementException 已经没有可读取的条目
         * @throws SecurityException                条目名称包含上级目录跳转片段
         */
        @Override
        public ZipEntry nextElement() {
            ZipEntry entry = delegate.nextElement();
            if (null != entry) {
                String name = entry.getName();
                /**
                 * avoid ZipperDown
                 */
                if (null != name && (name.contains("../") || name.contains("..\\"))) {
                    throw new SecurityException("illegal entry: " + name);
                }
            }
            return entry;
        }
    }

    /**
     * 按压缩包内的相对路径解压单个条目，并检查输出位置是否在目标目录内。
     *
     * @param ze         要解压的 ZIP 条目，从当前压缩包的 entries() 或 getEntry(name) 获取，不能为 null；
     *                   可以是文件或目录，例如条目名称为 docs/readme.txt
     * @param targetPath 解压根目录，不能为 null，例如 new File(context.getCacheDir(), "unzip")；
     *                   方法会自动拼接条目名称，最终输出为该目录下的 docs/readme.txt，不能传入最终文件路径。
     *                   解压文件时，其父目录需提前创建；解压目录条目时会尝试创建对应目录。
     *                   同名文件已存在时会覆盖
     * @throws IOException       路径解析或文件读写失败
     * @throws SecurityException 输出路径不在解压根目录内
     */
    public void unzipToPath(ZipEntry ze, File targetPath) throws IOException {
        String name = ze.getName();
        File target = new File(targetPath, name);

        // Fixing a Zip Path Traversal Vulnerability
        // https://support.google.com/faqs/answer/9294009
        String canonicalPath = target.getCanonicalPath();
        if (!canonicalPath.startsWith(targetPath.getCanonicalPath() + File.separator)) {
            throw new SecurityException("Illegal name: " + name);
        }


        if (ze.isDirectory()) {
            target.mkdirs();
            return;
        }
        unzipToFile(ze, target);
    }

    /**
     * 将单个文件条目的内容解压到指定文件，可指定与包内不同的文件名。
     *
     * @param ze     要解压的 ZIP 文件条目，从当前压缩包的 entries() 或 getEntry(name) 获取，不能为 null；
     *               不能是目录，例如压缩包中的 docs/readme.txt
     * @param target 最终输出文件的完整路径，不能为 null，例如 new File(context.getCacheDir(), "copy.txt")；
     *               方法直接写入 copy.txt，不会再拼接条目名称，不能只传入目录。
     *               父目录需提前创建；同名文件已存在时会覆盖。
     *               本方法不检查目标是否位于某个解压根目录内，输出位置由调用方确定
     * @throws IOException 输出文件无法创建或文件读写失败
     */
    public void unzipToFile(ZipEntry ze, File target) throws IOException {
        try (InputStream inputStream = getInputStream(ze)) {
            try (BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(target));
                 BufferedInputStream input = new BufferedInputStream(inputStream)) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int n;
                while ((n = input.read(buffer, 0, BUFFER_SIZE)) >= 0) {
                    output.write(buffer, 0, n);
                }
            }
        }
    }

    /**
     * 用法示例：将指定 ZIP 中的全部文件和目录解压到指定目录，保留包内相对路径。
     * 压缩包：/data/user/0/com.app.tes/cache/zip/test.zip，需提前存在。
     * 解压目录：/data/user/0/com.app.tes/cache/unzip/test，不存在时自动创建。
     * 例如包内 documents/readme.txt 最终输出为：
     * /data/user/0/com.app.tes/cache/unzip/test/documents/readme.txt。
     * 同名文件会覆盖；本方法不会清空解压目录中已有的其他文件。
     *
     * @throws IOException       压缩包无法打开、目录创建或解压读写失败
     * @throws SecurityException 条目名称非法，或输出路径不在解压目录内
     */
    public void test() throws IOException {
        //zip目录：/data/user/0/com.app.tes/cache/zip/test.zip
        // 解压目录：/data/user/0/com.app.tes/cache/unzip/test
        // 压缩包的完整文件路径，不是 zip 目录。
        File zipFile = new File("/data/user/0/com.app.tes/cache/zip/test.zip");
        // 全部条目都解压到此根目录下，不会再额外创建一层 test 目录。
        File unzipDirectory = new File("/data/user/0/com.app.tes/cache/unzip/test");

        try {
            SafeZipFile safeZipFile = new SafeZipFile(zipFile);
            //创建解压目录 getCanonicalPath 会去掉末尾发 /
            Files.createDirectories(unzipDirectory.toPath());
            //解压根目录的规范路径前缀 File.separator：补上目录分隔符，Android 中是 /
            String rootDirectory = unzipDirectory.getCanonicalPath() + File.separator;
            //获取 ZIP 中所有文件和目录的遍历对象， ZipEntry  代表 ZIP 中的一个文件或目录。 比如
            //documents/
            //documents/readme.txt
            //photo.jpg
            Enumeration<? extends ZipEntry> zipEntries = safeZipFile.entries();
            while (zipEntries.hasMoreElements()) {
                ZipEntry zipEntry = zipEntries.nextElement();
                // 条目名称，例如 documents/readme.txt
                String name = zipEntry.getName();
                //创建输出文件
                File outputFile = new File(unzipDirectory, name).getCanonicalFile();
                // 是否为目录
                boolean isDirectory = zipEntry.isDirectory();
                File requiredDirectory;
                if (isDirectory) {
                    //如果当前条目是目录，就创建这个目录：
                    requiredDirectory = outputFile;
                } else {
                    //如果当前条目是文件，就创建它的父目录：
                    requiredDirectory = outputFile.getParentFile();
                }
                //创建目录
                Files.createDirectories(requiredDirectory.toPath());
                //把当前条目 zipEntry 解压到 unzipDirectory 下，保留压缩包里的相对路径
                safeZipFile.unzipToPath(zipEntry, unzipDirectory);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (SecurityException e) {
            throw new RuntimeException(e);
        }
        System.out.println("全部解压完成：" + unzipDirectory.getAbsolutePath());
    }
}
