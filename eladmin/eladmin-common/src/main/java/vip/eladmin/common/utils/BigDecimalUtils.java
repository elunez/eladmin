/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.common.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 高精度数值与金额计算工具类
 *
 * @author Zheng Jie
 * @date 2024-12-27
 */
public class BigDecimalUtils {

    /**
     * 将常见数值或数字字符串安全转换为 BigDecimal
     *
     * @param obj 输入对象（支持 BigDecimal、Long、Integer、Short、Byte、Double、Float、数字 String）
     * @return 转换后的 BigDecimal
     */
    private static BigDecimal toBigDecimal(Object obj) {
        if (obj == null) {
            throw new IllegalArgumentException("计算参数不能为空");
        }
        if (obj instanceof BigDecimal) {
            return (BigDecimal) obj;
        }
        if (obj instanceof Long) {
            return BigDecimal.valueOf((Long) obj);
        }
        if (obj instanceof Integer) {
            return BigDecimal.valueOf((Integer) obj);
        }
        if (obj instanceof Short || obj instanceof Byte) {
            return BigDecimal.valueOf(((Number) obj).longValue());
        }
        if (obj instanceof Double) {
            double val = (Double) obj;
            if (Double.isNaN(val) || Double.isInfinite(val)) {
                throw new IllegalArgumentException("不支持非有限浮点数: " + obj);
            }
            return BigDecimal.valueOf(val);
        }
        if (obj instanceof Float) {
            float val = (Float) obj;
            if (Float.isNaN(val) || Float.isInfinite(val)) {
                throw new IllegalArgumentException("不支持非有限浮点数: " + obj);
            }
            return new BigDecimal(Float.toString(val));
        }
        if (obj instanceof String) {
            String text = ((String) obj).trim();
            if (text.isEmpty()) {
                throw new IllegalArgumentException("数值字符串不能为空");
            }
            return new BigDecimal(text);
        }
        throw new IllegalArgumentException("不支持的计算参数类型: " + obj.getClass().getName());
    }

    /**
     * 加法运算，结果保留两位小数（四舍五入）
     *
     * @param a 加数
     * @param b 加数
     * @return 两个加数的和，保留两位小数
     */
    public static BigDecimal add(Object a, Object b) {
        BigDecimal bdA = toBigDecimal(a);
        BigDecimal bdB = toBigDecimal(b);
        return bdA.add(bdB).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 减法运算，结果保留两位小数（四舍五入）
     *
     * @param a 被减数
     * @param b 减数
     * @return 两数的差，保留两位小数
     */
    public static BigDecimal subtract(Object a, Object b) {
        BigDecimal bdA = toBigDecimal(a);
        BigDecimal bdB = toBigDecimal(b);
        return bdA.subtract(bdB).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 乘法运算，结果保留两位小数（四舍五入）
     *
     * @param a 乘数
     * @param b 乘数
     * @return 两个乘数的积，保留两位小数
     */
    public static BigDecimal multiply(Object a, Object b) {
        BigDecimal bdA = toBigDecimal(a);
        BigDecimal bdB = toBigDecimal(b);
        return bdA.multiply(bdB).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 除法运算，结果保留两位小数（四舍五入）
     *
     * @param a 被除数
     * @param b 除数（不能为 0）
     * @return 两数的商，保留两位小数
     */
    public static BigDecimal divide(Object a, Object b) {
        return divide(a, b, 2);
    }

    /**
     * 除法运算，按指定小数位数四舍五入
     *
     * @param a     被除数
     * @param b     除数（不能为 0）
     * @param scale 保留小数位数（不能小于 0）
     * @return 两数的商
     */
    public static BigDecimal divide(Object a, Object b, int scale) {
        if (scale < 0) {
            throw new IllegalArgumentException("保留小数位数不能小于 0");
        }
        BigDecimal bdA = toBigDecimal(a);
        BigDecimal bdB = toBigDecimal(b);
        if (bdB.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("除数不能为 0");
        }
        return bdA.divide(bdB, scale, RoundingMode.HALF_UP);
    }

    /**
     * 金额分转元，保留两位小数
     *
     * @param obj 金额（分）
     * @return 转换后的元，保留两位小数
     */
    public static BigDecimal centsToYuan(Object obj) {
        BigDecimal cents = toBigDecimal(obj);
        return cents.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /**
     * 金额元转分，四舍五入取整
     *
     * @param obj 金额（元）
     * @return 转换后的分
     */
    public static Long yuanToCents(Object obj) {
        BigDecimal yuan = toBigDecimal(obj);
        return yuan.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
