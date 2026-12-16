package tools.library.utile.time;

import android.text.TextUtils;
import android.util.Log;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;


/**
 * 按指定时区格式化时间，时间戳统一使用自 Unix 纪元起的毫秒数。
 */
class DateZoneUtil {
    private static String tag = "DateUtile_";

    // ======================================获取 UTC 时间===============================

    /**
     * 获取utc时间（本地现在时间转utc时间）
     *
     * @param time 日期时间格式，如 yyyy-MM-dd HH:mm:ss
     * @return 手机当前时刻：time 为 UTC 时间文本，timeStamp 为毫秒时间戳，zoneId 为 UTC
     */
    public static TimeBean getLocalToUTCFormat(String time) {
        return getTimeZone("UTC", time);
    }

    /**
     * 将传入的毫秒时间戳，格式化成 UTC 时间文本
     *
     * @param timeLong 不限制时区，毫秒时间戳，不能为 null
     *                 因为 timeLong 是毫秒时间戳，已经确定了一个具体时刻，不需要再指定来源时区。
     *                 例如同一时刻：
     *                 - 北京时间：2026-12-12 08:12:12
     *                 - UTC 时间：2026-12-12 00:12:12
     *                 它们对应的 timeLong 完全相同。
     * @return time 格式为 yyyy-MM-dd HH:mm:ss，timeStamp 与入参相同，zoneId 为 UTC
     */
    public static TimeBean getTimeToUTCDate(Long timeLong) {
        Calendar calendar = getZoneToCalendar("UTC", timeLong);
        String utcTime = redCalendar(calendar);
        TimeBean bean = new TimeBean();
        bean.time = utcTime;
        bean.timeStamp = timeLong;
        bean.zoneId = "UTC";
        bean.isUtc = true;
        return bean;
    }

    /**
     * @param timeStr  时间文本，如 2026-12-12 08:12:12
     * @param timeZone timeStr的文本所属时区，不能为 null：
     *                 上海：TimeZone.getTimeZone("Asia/Shanghai")
     *                 菲律宾：TimeZone.getTimeZone("Asia/Manila")
     *                 美国纽约：TimeZone.getTimeZone("America/New_York")
     *                 UTC：TimeZone.getTimeZone("UTC")
     *                 手机本地：TimeZone.getDefault()
     * @return time 为 UTC 时间文本，timeStamp 为毫秒时间戳，zoneId 为 UTC；时区为空或解析失败返回 null
     */
    public static TimeBean getTimeToUTCDate(String timeStr, TimeZone timeZone) {
        if (timeZone == null) {
            return null;
        }
        Date date = stringToDate(timeStr, null, timeZone);
        if (date == null) {
            return null;
        }
        TimeBean bean = getTimeToUTCDate(date.getTime());
        return bean;
    }

    // ==================UTC 转本地时间===========================================================


    /**
     * @param timeStr UTC 时间文本，如 2026-12-12 00:12:12
     * @return time 为手机本地时间文本（yyyy-MM-dd HH:mm:ss），
     *              timeStamp 为毫秒时间戳，zoneId 为本地时区；解析失败返回 null
     */
    public static TimeBean getUTCToLocal(String timeStr) {
        Date date = stringToDate(timeStr, null, TimeZone.getTimeZone("UTC"));
        if (date == null) {
            return null;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        TimeBean bean = new TimeBean();
        bean.time = redCalendar(calendar);
        bean.timeStamp = date.getTime();
        bean.zoneId = calendar.getTimeZone().getID();
        bean.isUtc = false;
        return bean;
    }

    /**
     * @param timStamp 毫秒时间戳
     * @param format   日期时间格式，如 yyyy-MM-dd HH:mm:ss
     * @return time 为手机本地时间文本，timeStamp 与入参相同，zoneId 为本地时区
     */
    public static TimeBean getLocalFormat(long timStamp, String format) {
        TimeZone timeZone = TimeZone.getDefault();
        SimpleDateFormat formatter = new SimpleDateFormat(format, Locale.US);
        formatter.setTimeZone(timeZone);
        TimeBean bean = new TimeBean();
        bean.time = formatter.format(new Date(timStamp));
        bean.timeStamp = timStamp;
        bean.zoneId = timeZone.getID();
        bean.isUtc = false;
        return bean;
    }

    // =========================公共方法==============================================

    /**
     * @param zoneId ZoneId 支持的时区 ID，例如 UTC、Asia/Shanghai
     * @param time 日期时间格式，如 yyyy-MM-dd HH:mm:ss
     * @return 手机当前时刻：time 按指定时区格式化，timeStamp 为毫秒时间戳，zoneId 为时区 ID
     */
    private static TimeBean getTimeZone(String zoneId, String time) {
        ZoneId id = ZoneId.of(zoneId);
        ZonedDateTime utcTime = ZonedDateTime.now(id);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(time).withZone(id);
        String timeUTC = utcTime.format(formatter);
        TimeBean bean = new TimeBean();
        bean.time = timeUTC;
        bean.timeStamp = utcTime.toInstant().toEpochMilli();
        bean.zoneId = id.getId();
        bean.isUtc = "UTC".equals(bean.zoneId);
        Log.d(tag , "获取时区时间 time=" + timeUTC + " 时间戳：" + bean.timeStamp + " 时区：" + bean.zoneId);

        return bean;
    }

    /**
     * @param zoneId  TimeZone 支持的时区 ID
     * @param uctTime 毫秒时间戳，不能为 null
     * @return 同一时刻、使用指定时区的 Calendar
     */
    private static Calendar getZoneToCalendar(String zoneId, Long uctTime) {
        long currentTimeMillis = uctTime;
        TimeZone utcTimeZone = TimeZone.getTimeZone(zoneId);
        Calendar calendar = Calendar.getInstance(utcTimeZone);
        calendar.setTimeInMillis(currentTimeMillis);
        return calendar;
    }

    /**
     * @param calendar 要格式化的日历，不能为 null
     * @return 按日历时区生成的 yyyy-MM-dd HH:mm:ss 格式时间文本
     */
    private static String redCalendar(Calendar calendar) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        formatter.setTimeZone(calendar.getTimeZone());
        return formatter.format(calendar.getTime());
    }

    /**
     * @param time 支持 yyyy-MM-dd,yyyy-MM-dd HH:mm,
     *             yyyy-MM-dd HH:mm:ss,yyyyMMdd,
     *             yyyy年MM月dd日,yyyy年MM月dd日 HH:mm,
     *             yyyy年MM月dd日 HH:mm:ss
     *            月日时分秒须补齐两位
     * @param defout 时间为空、格式不支持或日期无效时的返回值
     * @param timeZone 时间文本所属时区，不能为 null
     *                 <pre>{@code
     *                 TimeZone.getDefault();                    // 手机当前默认时区
     *                 TimeZone.getTimeZone("UTC");              // UTC
     *                 TimeZone.getTimeZone("Asia/Shanghai");    // 中国上海
     *                 TimeZone.getTimeZone("Asia/Manila");      // 菲律宾马尼拉
     *                 TimeZone.getTimeZone("America/New_York"); // 美国纽约
     *                 }</pre>
     * @return 按指定时区解析的 Date；省略时间补 00:00:00，省略秒补 00
     */
    public static Date stringToDate(String time, Date defout, TimeZone timeZone) {
        if (TextUtils.isEmpty(time)) {
            return defout;
        }
        try {
            time = time.trim().replace("年", "-").replace("月", "-").replace("日", "");
            if (time.matches("[0-9]{8}")) {
                time = time.substring(0, 4) + "-" + time.substring(4, 6) + "-" + time.substring(6, 8);
            }
            if (time.length() == 10) {
                time += " 00:00:00";
            } else if (time.length() == 16) {
                time += ":00";
            }
            if (!time.matches("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2}")) {
                return defout;
            }
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            formatter.setTimeZone(timeZone);
            formatter.setLenient(false);
            ParsePosition position = new ParsePosition(0);
            Date date = formatter.parse(time, position);
            return date != null && position.getIndex() == time.length() ? date : defout;
        } catch (Exception e) {
            return defout;
        }
    }
}
