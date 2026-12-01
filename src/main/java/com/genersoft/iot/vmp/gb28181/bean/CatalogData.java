package com.genersoft.iot.vmp.gb28181.bean;

import lombok.Data;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author lin
 */
@Data
public class CatalogData {
    /**
     * 命令序列号
     */
    private int sn;
    private Integer total;
    private Instant time;
    private Device device;
    private String errorMsg;
    private boolean complete;
    // 并发 put（同一条目录响应可能被重复投递）会并发写入，必须使用线程安全集合
    private Set<String> redisKeysForChannel = ConcurrentHashMap.newKeySet();
    private Set<String> redisKeysForRegion = ConcurrentHashMap.newKeySet();
    private Set<String> redisKeysForGroup = ConcurrentHashMap.newKeySet();

    public enum CatalogDataStatus{
        ready, runIng, end
    }
    private CatalogDataStatus status;

}
