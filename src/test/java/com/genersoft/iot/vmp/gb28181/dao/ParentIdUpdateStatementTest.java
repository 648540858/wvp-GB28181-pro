package com.genersoft.iot.vmp.gb28181.dao;

import com.genersoft.iot.vmp.gb28181.bean.Group;
import com.genersoft.iot.vmp.gb28181.bean.Region;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MySQL 1093 回归：更新 parent_id 的语句不能在被更新表的子查询里读同一张表，
 * 同时不能漏掉达梦、H2 等数据库的默认分支，否则 Mapper 解析阶段就会失败。
 */
class ParentIdUpdateStatementTest {

    private static final List<String> DATABASE_IDS =
            Arrays.asList(null, "mysql", "postgresql", "kingbase", "dm", "h2");

    @Test
    void updateParentIdShouldResolveForEveryDatabase() {
        for (String databaseId : DATABASE_IDS) {
            Configuration configuration = configuration(databaseId);

            String regionSql = sql(configuration, RegionMapper.class, "updateParentId", regionParams());
            String groupSql = sql(configuration, GroupMapper.class, "updateParentId", groupParams());
            String businessGroupSql = sql(configuration, GroupMapper.class, "updateParentIdWithBusinessGroup", groupParams());
            String fixParentIdSql = sql(configuration, GroupMapper.class, "fixParentId", null);

            if ("mysql".equals(databaseId)) {
                assertMultiTableUpdate(regionSql, "wvp_common_region");
                assertMultiTableUpdate(groupSql, "wvp_common_group");
                assertMultiTableUpdate(businessGroupSql, "wvp_common_group");
                assertMultiTableUpdate(fixParentIdSql, "wvp_common_group");
            } else if ("postgresql".equals(databaseId) || "kingbase".equals(databaseId)) {
                assertUpdateFrom(regionSql, "wvp_common_region");
                assertUpdateFrom(groupSql, "wvp_common_group");
                assertUpdateFrom(businessGroupSql, "wvp_common_group");
                assertUpdateFrom(fixParentIdSql, "wvp_common_group");
            } else {
                // 默认分支（达梦、H2、未配置 databaseId）使用相关子查询
                assertTrue(regionSql.contains("(select w2.id from wvp_common_region w2"),
                        databaseId + " 应命中区域默认语句");
                assertTrue(groupSql.contains("(select w2.id from wvp_common_group w2"),
                        databaseId + " 应命中分组默认语句");
                assertTrue(businessGroupSql.contains("(select w2.id from wvp_common_group w2"),
                        databaseId + " 应命中业务分组默认语句");
                assertTrue(fixParentIdSql.contains("(select g2.id from wvp_common_group g2"),
                        databaseId + " 应命中别名默认语句");
                // 达梦/Oracle 不允许 SET 列带表别名
                assertFalse(fixParentIdSql.contains("set g1.parent_id"),
                        databaseId + " 的 SET 列不能带表别名");
            }
        }
    }

    private static Configuration configuration(String databaseId) {
        Configuration configuration = new Configuration();
        if (databaseId != null) {
            configuration.setDatabaseId(databaseId);
        }
        configuration.addMapper(RegionMapper.class);
        configuration.addMapper(GroupMapper.class);
        return configuration;
    }

    private static String sql(Configuration configuration, Class<?> mapper, String method, Object parameter) {
        MappedStatement statement = configuration.getMappedStatement(mapper.getName() + "." + method);
        return statement.getBoundSql(parameter).getSql().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static void assertMultiTableUpdate(String sql, String table) {
        assertTrue(sql.contains("inner join") || sql.contains(" join "), "应使用多表更新: " + sql);
        assertFalse(sql.contains("(select w2.id from " + table + " w2"),
                "MySQL 不能在子查询里读取被更新的表: " + sql);
    }

    private static void assertUpdateFrom(String sql, String table) {
        assertTrue(sql.contains(" from " + table + " "), "应使用 UPDATE ... FROM: " + sql);
    }

    private static Map<String, Object> regionParams() {
        Region region = new Region();
        region.setId(1);
        List<Region> regions = Collections.singletonList(region);
        Map<String, Object> params = new HashMap<>();
        params.put("list", regions);
        params.put("collection", regions);
        params.put("regionListForAdd", regions);
        return params;
    }

    private static Map<String, Object> groupParams() {
        Group group = new Group();
        group.setId(1);
        List<Group> groups = Collections.singletonList(group);
        Map<String, Object> params = new HashMap<>();
        params.put("list", groups);
        params.put("collection", groups);
        params.put("groupListForAdd", groups);
        return params;
    }
}
