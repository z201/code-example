package cn.z201.example.spring.dynamic.data.manager;

/**
 * 动态数据源 JDBC URL 构建工具
 * 
 * ⚠️ 无硬编码 host/port — 全部由调用方传 address 参数
 * 调用方（如 DynamicDataSourceConfig）通过 @Value 或 System.getProperty 注入
 */
public class DynamicRoutingDataSourceTool {

    private static final String URL = "jdbc:mysql://%s/%s";

    private static final String URL_PARAMETER = "?useSSL=false&useUnicode=true&autoReconnect=true&failOverReadOnly=false&characterEncoding=utf-8";

    /**
     * 构造 MySQL JDBC URL
     * @param address  host:port（如 127.0.0.1:3307 / dev.mysql.z201.cn:3306）
     * @param dataBase 数据库名
     */
    public static String buildUrl(String address, String dataBase) {
        return String.format(URL, address, dataBase) + URL_PARAMETER;
    }

}
