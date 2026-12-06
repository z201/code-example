package cn.z201.example.spring.mybatis.explain.config;

import cn.hutool.db.sql.SqlUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.*;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.util.CollectionUtils;

import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.util.*;
import java.util.regex.Matcher;

/**
 * @author z201.coding@gmail.com
 **/
@Slf4j
@Intercepts({
        @Signature(type = Executor.class, method = "query",
                args = { MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class }),
        @Signature(type = Executor.class, method = "query", args = { MappedStatement.class, Object.class,
                RowBounds.class, ResultHandler.class, CacheKey.class, BoundSql.class }) })
public class MybatisInterceptor implements Interceptor {

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        Long startTime = Clock.systemDefaultZone().millis();
        List<ExplainResultDto> explainResultList = new ArrayList<>();
        try {
            final Object[] args = invocation.getArgs();
            final MappedStatement mappedStatement = (MappedStatement) args[0];
            final Executor executor = (Executor) invocation.getTarget();
            Object entity = args[1];
            if (SqlCommandType.SELECT.name().equalsIgnoreCase(mappedStatement.getSqlCommandType().name())) {
                BoundSql boundSql;
                if (args.length == 4) {
                    boundSql = mappedStatement.getBoundSql(entity);
                }
                else {
                    // 几乎不可能走进这里面,除非使用Executor的代理对象调用query[args[5]]
                    boundSql = (BoundSql) args[5];
                }
                String sql = getSql(boundSql, mappedStatement);
                log.info("EXPLAIN  \n {}", SqlUtil.formatSql(sql));
                try (Statement stmt = executor.getTransaction().getConnection().createStatement()) {
                    stmt.execute("EXPLAIN " + sql);
                    try (ResultSet rs = stmt.getResultSet()) {
                        // DB 无关的 EXPLAIN ResultSet 解析
                        // MySQL EXPLAIN 输出 12 列 (id/select_type/table/.../Extra)
                        // PostgreSQL EXPLAIN 只输出 1 列 QUERY PLAN (文本格式)
                        String productName = executor.getTransaction()
                            .getConnection().getMetaData().getDatabaseProductName();
                        while (rs.next()) {
                            if (productName.contains("PostgreSQL")) {
                                // PG EXPLAIN: 单列 QUERY PLAN，直接记日志
                                String plan = rs.getString(1);
                                log.info("PG EXPLAIN PLAN: {}", plan);
                            } else {
                                // MySQL EXPLAIN: 12 列结构化输出
                                ExplainResultDto dto = new ExplainResultDto();
                                dto.setId(rs.getString("id"));
                                dto.setSelectType(rs.getString("select_type"));
                                dto.setTable(rs.getString("table"));
                                dto.setPartitions(rs.getString("partitions"));
                                dto.setType(rs.getString("type"));
                                dto.setPossibleKeys(rs.getString("possible_keys"));
                                dto.setKey(rs.getString("key"));
                                dto.setKeyLen(rs.getString("key_len"));
                                dto.setRef(rs.getString("ref"));
                                dto.setRows(rs.getString("rows"));
                                dto.setFiltered(rs.getString("filtered"));
                                dto.setExtra(rs.getString("Extra"));
                                explainResultList.add(dto);
                            }
                        }
                    }
                }
            }
            return invocation.proceed();
        }
        finally {
            Long timeConsuming = Clock.systemDefaultZone().millis() - startTime;
            if (!CollectionUtils.isEmpty(explainResultList)) {
                log.info("{}", JsonTool.toString(explainResultList));
            }
            log.info("SQL RunTime {} ms", timeConsuming);
        }
    }

    /**
     * 生成要执行的SQL命令
     * @param boundSql
     * @param ms
     * @return
     */
    private String getSql(BoundSql boundSql, MappedStatement ms) {
        String sql = boundSql.getSql();
        Object parameterObject = boundSql.getParameterObject();
        List<ParameterMapping> parameterMappings = boundSql.getParameterMappings();
        if (!CollectionUtils.isEmpty(parameterMappings) && parameterObject != null) {
            for (int i = 0; i < parameterMappings.size(); i++) {
                ParameterMapping parameterMapping = parameterMappings.get(i);
                if (parameterMapping.getMode() != ParameterMode.OUT) {
                    // 参数值
                    Object value;
                    // 获取参数名称
                    String propertyName = parameterMapping.getProperty();
                    if (boundSql.hasAdditionalParameter(propertyName)) {
                        // 获取参数值
                        value = boundSql.getAdditionalParameter(propertyName);
                    }
                    else if (ms.getConfiguration().getTypeHandlerRegistry()
                            .hasTypeHandler(parameterObject.getClass())) {
                        // 如果是单个值则直接赋值
                        value = parameterObject;
                    }
                    else {
                        MetaObject metaObject = ms.getConfiguration().newMetaObject(parameterObject);
                        value = metaObject.getValue(propertyName);
                    }
                    sql = sql.replaceFirst("\\?", Matcher.quoteReplacement(getParameter(value)));
                }
            }

        }
        return sql;
    }

    public String getParameter(Object parameter) {
        if (parameter instanceof String) {
            return "'" + parameter + "'";
        }
        return parameter.toString();
    }

}
