package vip.eladmin.common.api;

/**
 * 系统参数配置跨模块 SPI 接口（定义在 eladmin-common，由 eladmin-system 实现）
 */
public interface ConfigApi {

    /**
     * 根据参数键名查询参数键值
     *
     * @param configKey 参数键名
     * @return 参数键值，不存在时返回 null
     */
    String getValue(String configKey);

    /**
     * 根据参数键名查询参数键值，不存在或为空白时返回默认值
     *
     * @param configKey 参数键名
     * @param defaultValue 默认键值
     * @return 参数键值或默认值
     */
    String getValue(String configKey, String defaultValue);

    /**
     * 读取布尔类型参数值（支持 true/false、1/0、yes/no，忽略大小写）
     *
     * @param configKey 参数键名
     * @param defaultValue 解析失败或缺失时的默认值
     * @return 布尔值
     */
    boolean getBoolean(String configKey, boolean defaultValue);

    /**
     * 读取整型参数值
     *
     * @param configKey 参数键名
     * @param defaultValue 解析失败或缺失时的默认值
     * @return 整型值
     */
    int getInt(String configKey, int defaultValue);
}
