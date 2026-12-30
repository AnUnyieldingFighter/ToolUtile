package tools.library.utile.time;

/**
 * 保存时间文本、毫秒时间戳、时区和 UTC 输出标记。
 */
public class TimeBean {
    public String time;
    public long timeStamp;//时间戳(毫秒级)

    public String zoneId;//时区
    public boolean isUtc;//是否按 UTC 输出：true 为 UTC，false 为本地时间

    @Override
    public String toString() {
        return "TimeBean{" +
                "time='" + time + '\'' +
                ", timeStamp=" + timeStamp +
                ", zoneId='" + zoneId + '\'' +
                '}';
    }
}
