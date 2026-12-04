package com.genersoft.iot.vmp.utils;

import org.springframework.util.ObjectUtils;

import java.util.HashMap;
import java.util.Map;

public class MediaServerUtils {

    public static Map<String, String> urlParamToMap(String params) {
        HashMap<String, String> map = new HashMap<>();
        if (ObjectUtils.isEmpty(params)) {
            return map;
        }
        String[] paramsArray = params.split("&");
        if (paramsArray.length == 0) {
            return map;
        }
        for (String param : paramsArray) {
            String[] paramArray = param.split("=", 2);
            if (paramArray.length == 2) {
                map.put(paramArray[0], paramArray[1]);
            }
        }
        return map;
    }

    /**
     * 移除地址中的 secret 参数，避免流媒体 secret 返回给前端
     */
    public static String removeSecret(String url) {
        if (ObjectUtils.isEmpty(url)) {
            return url;
        }
        String result = url.replaceAll("([?&])secret=[^&]*", "$1");
        result = result.replace("?&", "?").replace("&&", "&");
        if (result.endsWith("?") || result.endsWith("&")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    /**
     * 日志中隐藏地址里的 secret 参数
     */
    public static String maskSecret(String url) {
        if (ObjectUtils.isEmpty(url)) {
            return url;
        }
        return url.replaceAll("([?&]secret=)[^&]*", "$1******");
    }
}
