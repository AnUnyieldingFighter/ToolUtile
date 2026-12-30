package tools.library.utile.other;

import android.graphics.Color;
import android.os.Build;
import android.text.TextUtils;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Created by Admin on 2016/8/17.
 */
public class NumberUtile {
    /**
     * String转int
     */
    public static int getStringToInt(String number) {
        return getStringToInt(number, -1);
    }

    /**
     * String转int
     */
    public static int getStringToInt(String number, int defaultInt) {
        if (TextUtils.isEmpty(number)) {
            return defaultInt;
        }
        try {
            number = number.replace(" ", "");
            return Integer.parseInt(number);
        } catch (Exception e) {
            return defaultInt;
        }
    }

    /**
     * String转long
     */
    public static long getStringToLong(String number) {
        return getStringToLong(number, 0);
    }

    /**
     * String转long
     */
    public static long getStringToLong(String number, long defaultInt) {
        if (TextUtils.isEmpty(number)) {
            return defaultInt;
        }
        try {
            return Long.parseLong(number);
        } catch (Exception e) {
            return defaultInt;
        }
    }

    /**
     * String转Float
     */
    public static float getStringToFloat(String number) {
        return getStringToFloat(number, 0);
    }

    /**
     * String转Float
     */
    public static float getStringToFloat(String number, float def) {
        if (TextUtils.isEmpty(number)) {
            return def;
        }
        try {
            return Float.parseFloat(number);
        } catch (Exception e) {
            return def;
        }
    }

    /**
     * String转double
     */
    public static double getStringToDouble(String number) {
        return getStringToDouble(number, -1);
    }

    /**
     * String转String转double
     */
    public static double getStringToDouble(String number, double defaultInt) {
        if (TextUtils.isEmpty(number)) {
            return defaultInt;
        }
        try {
            return Double.parseDouble(number);
        } catch (Exception e) {
            return defaultInt;
        }
    }

    public static Float getDoubleToFloat(double number) {
        BigDecimal bigDecimal = new BigDecimal(String.valueOf(number));
        return bigDecimal.floatValue();
    }

    public static double convertBytesToMB2(long length) {
        //var size = Formatter.formatFileSize(this, fileLength);
        double m = convertBytesToMB(length);
        BigDecimal bigDecimal = new BigDecimal(m);
        bigDecimal = bigDecimal.setScale(2, BigDecimal.ROUND_DOWN);
        return bigDecimal.doubleValue();
    }

    private static double convertBytesToMB(long length) {
        //在 Android O 后，存储单位的进制是 1000 ，Android N 之前单位进制是 1024 。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            //26
            return length / 1000.0 / 1000.0;
        }
        return length / 1024.0 / 1024.0;
    }

    public static int getColor(String color, int defColor) {
        int colorNum = getColor(color);
        if (colorNum == -100) {
            colorNum = defColor;
        }
        return colorNum;
    }

    public static int getColor(String color) {
        if (TextUtils.isEmpty(color)) {
            return -100;
        }
        int colorNum = -100;
        try {
            colorNum = Color.parseColor(color);
        } catch (Exception e) {
            colorNum = -100;
        }
        return colorNum;
    }

    /**
     * 保留1位小数，按十进制数值四舍五入 HALF_UP。
     *
     * @param number 输入Double，null、NaN、无穷值按0处理
     * @return 始终1位小数的字符串，使用小数点，不随地区变化
     */
    public static String setDecimal1(Double number) {
        if (number == null || Double.isNaN(number) || Double.isInfinite(number)) {
            number = 0.0;
        }
        BigDecimal decimal = BigDecimal.valueOf(number);
        BigDecimal result = decimal.setScale(1, RoundingMode.HALF_UP);
        return result.toPlainString();
    }

    /**
     * 保留2位小数，按十进制数值四舍五入 HALF_UP。
     *
     * @param number 输入Double，null、NaN、无穷值按0处理
     * @return 始终2位小数的字符串，使用小数点，不随地区变化
     */
    public static String setDecimal2(Double number) {
        if (number == null || Double.isNaN(number) || Double.isInfinite(number)) {
            number = 0.0;
        }
        BigDecimal decimal = BigDecimal.valueOf(number);
        BigDecimal result = decimal.setScale(2, RoundingMode.HALF_UP);
        return result.toPlainString();
    }

    /**
     * 保留4位小数，按十进制数值四舍五入 HALF_UP。
     * 例如 setDecimal4(1.2) 返回 "1.2000"，setDecimal4(0.16665) 返回 "0.1667"。
     *
     * @param value 输入Double，null、NaN、无穷值按0处理
     * @return 始终4位小数的字符串，使用小数点，不使用科学计数法，不随地区变化
     */
    public static String setDecimal4(Double value) {
        if (value == null || Double.isNaN(value) || Double.isInfinite(value)) {
            value = 0.0;
        }
        BigDecimal decimal = BigDecimal.valueOf(value);
        BigDecimal result = decimal.setScale(4, RoundingMode.HALF_UP);
        return result.toPlainString();
    }

    /**
     * 删除小数末尾多余的0，至少保留 keep 位小数；不足时补0，不截断有效数字、不四舍五入。
     * 例如 setDel0("12.3400", 1) 返回 "12.34"，setDel0("12.0000", 1) 返回 "12.0"，
     * setDel0("12.0000", 0) 返回 "12"，setDel0("12.3", 2) 返回 "12.30"。
     *
     * @param num  数字字符串，允许首尾空白及科学计数法；通过 BigDecimal 处理，不转换成 double
     * @param keep 至少保留的小数位数；0 表示可以删除全部小数末尾的0，整数不带小数点；负数返回 null
     * @return 删除多余末尾0后的普通十进制字符串；null、空白、非数字或 keep 无效时返回 null；
     * 整数前多余的0及正号也会被规范化，负零按0输出
     */
    public static String setDel0(String num, int keep) {
        if (num == null || num.trim().isEmpty() || keep < 0) {
            // 数字为空或要求保留的小数位数无效。
            return "";
        }
        try {
            BigDecimal decimal = new BigDecimal(num.trim()).stripTrailingZeros();
            // 有效小数位全部保留，只有不足 keep 位时才补0。
            decimal = decimal.setScale(Math.max(keep, decimal.scale()));
            String str = decimal.toPlainString();
            return str;
        } catch (NumberFormatException e) {
            // 非法数字（包括 NaN、Infinity）不能处理。
            return "";
        }
    }

    /**
     * 将两个 Double 按其十进制字符串表示相加，再返回 Double，例如 add(0.1, 0.2) 返回 0.3。
     * BigDecimal 加法本身不舍入，但以下情况仍可能丢失精度：
     * 1. 参数在传入前已丢失精度，例如 9007199254740993 转为 double 后已变成 9007199254740992，无法恢复。
     * 2. 结果转回 Double 时，不能精确表示的十进制小数或超出约15～17位有效数字的结果会舍入。
     * 例如 add(9007199254740992.0, 1.0) 仍返回 9007199254740992.0。
     * 3. 非零结果极小时，可能舍入为次正规数或0；需要保留精确十进制结果时应全程使用 BigDecimal。
     *
     * @param first  第一个加数；null 按0处理
     * @param second 第二个加数；null 按0处理
     * @return 和；不保证十进制精确性或固定小数位，溢出时返回正或负无穷
     * @throws NumberFormatException 任一参数为 NaN 或无穷值，无法转换为 BigDecimal
     */
    public static Double add(Double first, Double second) {
        if (first == null) {
            first = 0.0;
        }
        if (second == null) {
            second = 0.0;
        }
        // valueOf(double) 根据 Double.toString() 构造，与 new BigDecimal(first.toString()) 数值等价。
        // 不使用 new BigDecimal(double)，避免直接展开二进制浮点近似值；传入前的精度损失仍无法恢复。
        BigDecimal firstBD = BigDecimal.valueOf(first);
        BigDecimal secondBD = BigDecimal.valueOf(second);
        BigDecimal result = firstBD.add(secondBD);
        double res = result.doubleValue();
        return res;
    }

    /**
     * 将两个 Double 按其十进制字符串表示相减，再返回 Double，例如 subtract(0.3, 0.1) 返回 0.2。
     * BigDecimal 减法本身不舍入；参数传入前已丢失的精度无法恢复，两个已经接近且被舍入为相同值的参数
     * 相减会得到0。例如 subtract(9007199254740993.0, 9007199254740992.0) 返回0，
     * 因为第一个参数在调用之前已无法表示原整数。
     * 结果转为 Double 时，不能精确表示的小数、超过约15～17位有效数字或极小的非零结果仍可能舍入、归零。
     *
     * @param first  被减数；null 按0处理
     * @param second 减数；null 按0处理
     * @return 差；不保证十进制精确性或固定小数位，溢出时返回正或负无穷
     * @throws NumberFormatException 任一参数为 NaN 或无穷值，无法转换为 BigDecimal
     */
    public static Double subtract(Double first, Double second) {
        if (first == null) {
            first = 0.0;
        }
        if (second == null) {
            second = 0.0;
        }
        // valueOf(double) 根据 Double.toString() 构造，与 new BigDecimal(first.toString()) 数值等价。
        // 不使用 new BigDecimal(double)，避免直接展开二进制浮点近似值；传入前的精度损失仍无法恢复。
        BigDecimal firstBD = BigDecimal.valueOf(first);
        BigDecimal secondBD = BigDecimal.valueOf(second);
        BigDecimal result = firstBD.subtract(secondBD);
        double res = result.doubleValue();
        return res;
    }

    /**
     * 将两个 Double 按其十进制字符串表示相乘，再返回 Double，例如 multiply(0.1, 0.2) 返回 0.02。
     * BigDecimal 乘法本身不舍入，但不能恢复参数传入前已丢失的精度。
     * 乘积转为 Double 时，不能精确表示的小数或超过约15～17位有效数字的结果仍会舍入；
     * 极小乘积可能丢失有效数字或归零，例如 multiply(1e-200, 1e-200) 返回0。
     *
     * @param first  第一个乘数；null 按0处理
     * @param second 第二个乘数；null 按0处理
     * @return 积；不保证十进制精确性或固定小数位，溢出时返回正或负无穷
     * @throws NumberFormatException 任一参数为 NaN 或无穷值，无法转换为 BigDecimal
     */
    public static Double multiply(Double first, Double second) {
        if (first == null) {
            first = 0.0;
        }
        if (second == null) {
            second = 0.0;
        }
        // valueOf(double) 根据 Double.toString() 构造，与 new BigDecimal(first.toString()) 数值等价。
        // 不使用 new BigDecimal(double)，避免直接展开二进制浮点近似值；传入前的精度损失仍无法恢复。
        BigDecimal firstBD = BigDecimal.valueOf(first);
        BigDecimal secondBD = BigDecimal.valueOf(second);
        BigDecimal result = firstBD.multiply(secondBD);
        double res = result.doubleValue();
        return res;
    }

    /**
     * 将两个 Double 按其十进制字符串表示相除，再返回 Double，例如 divide(0.3, 0.1) 返回 3.0。
     * 除法最多保留34位有效数字（不是小数点后34位），超出时按 HALF_UP 舍入，避免无限小数无法结束。
     * 精度可能在三处损失：参数传入前已舍入；无限小数或超过34位有效数字的商在除法时舍入；
     * 商转回 Double 时再次舍入到二进制可表示的数，通常只有约15～17位十进制有效数字。
     * 例如 divide(1.0, 3.0) 返回约0.3333333333333333，不能精确表示1/3；
     * 极小的非零商还可能丢失有效数字或归零，例如 divide(1e-200, 1e200) 返回0。
     *
     * @param first  被除数；null 按0处理
     * @param second 除数；null 按1处理，不能为正0或负0
     * @return 商；不保证十进制精确性或固定小数位，溢出时返回正或负无穷
     * @throws NumberFormatException 任一参数为 NaN 或无穷值，无法转换为 BigDecimal
     * @throws ArithmeticException 除数为正0或负0
     */
    public static Double divide(Double first, Double second) {
        if (first == null) {
            first = 0.0;
        }
        if (second == null) {
            second = 1.0;
        }
        // valueOf(double) 根据 Double.toString() 构造，与 new BigDecimal(first.toString()) 数值等价。
        // 不使用 new BigDecimal(double)，避免直接展开二进制浮点近似值；传入前的精度损失仍无法恢复。
        BigDecimal firstBD = BigDecimal.valueOf(first);
        BigDecimal secondBD = BigDecimal.valueOf(second);
        //34：最多保留 34 位有效数字，不是小数点后 34 位。有效数字从第一个非零数字开始计算。
        //HALF_UP：四舍五入，恰好为 5 时向远离零的方向进位。
        BigDecimal result = firstBD.divide(secondBD,
                new MathContext(34, RoundingMode.HALF_UP));
        double res = result.doubleValue();
        return res;
    }
}
