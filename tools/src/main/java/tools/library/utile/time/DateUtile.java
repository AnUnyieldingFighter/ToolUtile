package tools.library.utile.time;

import android.text.TextUtils;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Created by Administrator on 2016/2/27.
 */
public class DateUtile {
    public static String DATA_FORMAT_Y = "yyyy";
    public static String DATA_FORMAT_YMD = "yyyy-MM-dd";
    public static String DATA_FORMAT_DMY = "dd-MM-yyyy";
    public static String DATA_FORMAT_YMD2 = "yy.MM.dd";
    public static String DATA_FORMAT_YMD3 = "yyyy.MM.dd";

    public static String DATA_FORMAT_YMD_1 = "yyyy/MM/dd";
    public static String DATA_FORMAT_YMD_24HM = "yyyy-MM-dd HH:mm";
    public static String DATA_FORMAT_YMD_24HM_1 = "yyyy/MM/dd HH:mm";
    public static String DATA_FORMAT_YMD_24HMS = "yyyy-MM-dd HH:mm:ss";
    public static String DATA_FORMAT_YMD_24HMS_1 = "yyyy/MM/dd HH:mm:ss";
    public static String DATA_FORMAT_dmy_24HMS_1 = "dd/MM/yyyy HH:mm:ss";
    public static String DATA_FORMAT_MDY_24HM = "MM-dd-yyyy HH:mm";
    public static String DATA_FORMAT_MDY_24HM_2 = "MM/dd/yyyy HH:mm:ss";

    public static String DATA_FORMAT_MDY = "MM/dd/yyyy";

    //
    public static String DATA_FORMAT_ZW_YMD = "yyyy年MM月dd日";

    public static String DATA_FORMAT_ZW_YMD_24HMS = "yyyy年MM月dd日 HH:mm:ss";
    //
    public static String DATA_FORMAT_MD = "MM-dd";
    public static String DATA_FORMAT_MD2 = "MM.dd";
    public static String DATA_FORMAT_DM = "dd-MM";
    public static String DATA_FORMAT_MD_1 = "MM/dd";
    public static String DATA_FORMAT_ZW_MD = "MM月dd日";
    //
    public static String DATA_FORMAT_MD_24HM = "MM-dd HH:mm";
    public static String DATA_FORMAT_MD_24HM_1 = "MM月dd日 HH:mm";
    public static String DATA_FORMAT_MD_24HM_2 = "MM/dd HH:mm";
    //
    public static String DATA_FORMAT_24HM = "HH:mm";
    public static String DATA_FORMAT_12HM = "HH:mm";
    public static String DATA_FORMAT_24HMS = "HH:mm:ss";


    //
    public static String getDateFormat(Date time, String type) {
        if (time == null) {
            time = new Date();
        }
        return getFormat(time, type);
    }
    /**
     * 时间格式化
     *
     * @param date
     * @param template
     * @return
     */
    private static String getFormat(Date date, String template) {
        // SimpleDateFormat formatter = new SimpleDateFormat(template, Locale.SIMPLIFIED_CHINESE);
        //getDefault 用于获取系统默认的地区设置， 你需要特定地区（如美国），可以使用Locale.US。
        SimpleDateFormat formatter = new SimpleDateFormat(template, Locale.getDefault());
        String strDate = formatter.format(date);
        return strDate;

    }
    //去秒
    public static String getDateFormatNoS(Date time, String type) {
        if (time == null) {
            time = new Date();
        }
        String timeFormat = getFormat(time, type);
        timeFormat = timeFormat.substring(0, (timeFormat.length() - 3));
        return timeFormat;
    }


//==================string 转Data 开始================================

    /**
     * @param time   支持 yyyy-MM-dd、yyyy-MM-dd HH:mm、yyyy-MM-dd HH:mm:ss、yyyyMMdd、
     *               yyyy年MM月dd日、yyyy年MM月dd日 HH:mm、yyyy年MM月dd日 HH:mm:ss；月日时分秒须补齐两位
     * @param defout 时间为空、格式不支持或日期无效时的返回值
     * @return 按手机本地时区解析的 Date；省略时间补 00:00:00，省略秒补 00
     */
    public static Date stringToDate(String time, Date defout) {
        return stringToDate(time, defout, TimeZone.getDefault());
    }

    /**
     * @param time     支持 yyyy-MM-dd、yyyy-MM-dd HH:mm、yyyy-MM-dd HH:mm:ss、yyyyMMdd、
     *                 yyyy年MM月dd日、yyyy年MM月dd日 HH:mm、yyyy年MM月dd日 HH:mm:ss；月日时分秒须补齐两位
     * @param defout   时间为空、格式不支持或日期无效时的返回值
     * @param timeZone 时间文本所属时区，不能为 null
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
            SimpleDateFormat formatter = new SimpleDateFormat(DATA_FORMAT_YMD_24HMS, Locale.US);
            formatter.setTimeZone(timeZone);
            formatter.setLenient(false);
            ParsePosition position = new ParsePosition(0);
            Date date = formatter.parse(time, position);
            return date != null && position.getIndex() == time.length() ? date : defout;
        } catch (Exception e) {
            return defout;
        }
    }
    //==================string 转结束================================
    private static String tag = "DateUtile_";

    /**
     * @param date 当前时间
     * @return 1：上午  2：下午
     */
    public static int getAmOrPm(Date date) {
        int state = 1;
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        // 获取小时（24小时制）
        int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
        // 判断是上午还是下午
        if (hourOfDay >= 12) {
            //下午
            state = 2;
        } else {
            //上午
        }
        return state;
    }

    public static String getAmOrPmStr(Date date) {
        String state = "AM";
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        // 获取小时（24小时制）
        int hourOfDay = calendar.get(Calendar.HOUR_OF_DAY);
        // 判断是上午还是下午
        if (hourOfDay >= 12) {
            //下午
            state = "PM";
        } else {
            //上午
        }
        return state;
    }

    //time 毫秒  转化为  08:59:19
    public static String getTimeStr(long time) {
        long second = 1000;
        long minute1 = 60 * second;
        long hour1 = 60 * minute1;
        long h = time / hour1;
        long m = (time % hour1) / minute1;
        long s = (time % minute1) / second;
        String strH = "";
        if (h > 9) {
            strH = "" + h + ":";
        } else {
            strH = "0" + h + ":";
        }
        String strM = "";
        if (m > 9) {
            strM = m + ":";
        } else {
            strM = "0" + m + ":";
        }
        String strS = "";
        if (s > 9) {
            strS = s + "";
        } else {
            strS = "0" + s;
        }
        return strH + strM + strS;
    }


    /**
     *
     * @param time 倒计时时间  s
     * @return 天，时，分，秒
     */
    public static String[] getTimeDown(long time) {
        if (time < 0) {
            return new String[]{"0", "00", "00", "00"};
        }
        final long secMin = 60L;
        final long secHour = secMin * 60;
        final long secDay = secHour * 24;

        long dayNum = time / secDay;
        long remain = time % secDay;

        long hourNum = remain / secHour;
        remain = remain % secHour;

        long minNum = remain / secMin;
        long secNum = remain % secMin;

        String[] res = new String[4];
        // 天数不强制两位，时分秒固定两位补0
        res[0] = String.valueOf(dayNum);
        res[1] = String.format("%02d", hourNum);
        res[2] = String.format("%02d", minNum);
        res[3] = String.format("%02d", secNum);
        return res;
    }

    /**
     *
     * @param time 倒计时时间  s
     * @return 时，分，秒
     */
    public static String[] getTimeDown2(long time) {
        if (time < 0) {
            return new String[]{"00", "00", "00"};
        }
        final long secMin = 60L;
        final long secHour = secMin * 60;
        final long secDay = secHour * 24;

        long dayNum = time / secDay;
        long remain = time % secDay;

        long hourNum = remain / secHour;
        remain = remain % secHour;

        long minNum = remain / secMin;
        long secNum = remain % secMin;

        String[] res = new String[4];
        // 天数不强制两位，时分秒固定两位补0
        res[0] = String.format("%02d", (dayNum * 24) + hourNum);
        res[1] = String.format("%02d", minNum);
        res[2] = String.format("%02d", secNum);
        return res;
    }

}
