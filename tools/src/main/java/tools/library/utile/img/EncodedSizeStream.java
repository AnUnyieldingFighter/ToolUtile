package tools.library.utile.img;

import java.io.OutputStream;
/** 仅累计编码器写入的字节数，避免为查询大小额外持有整份 PNG/JPG 数据。 */
class EncodedSizeStream extends OutputStream {
    public long byteCount;

    @Override
    public void write(int value) {
        byteCount++;
    }

    @Override
    public void write(byte[] buffer, int offset, int length) {
        byteCount += length;
    }
}
