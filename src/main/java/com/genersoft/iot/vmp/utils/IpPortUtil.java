package com.genersoft.iot.vmp.utils;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

public class IpPortUtil {

    /**
     * 拼接IP和端口
     * @param ip IP地址字符串
     * @param port 端口号字符串
     * @return 拼接后的字符串
     * @throws IllegalArgumentException 如果IP地址无效或端口无效
     */
    public static String concatenateIpAndPort(String ip, String port) {
        if (ip == null || ip.trim().isEmpty()) {
            throw new IllegalArgumentException("IP地址不能为空");
        }
        if (port == null || port.isEmpty()) {
            throw new IllegalArgumentException("端口号不能为空");
        }

        // 验证端口是否为有效数字
        try {
            int portNum = Integer.parseInt(port);
            if (portNum < 0 || portNum > 65535) {
                throw new IllegalArgumentException("端口号必须在0-65535范围内");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("端口号必须是有效数字", e);
        }

        try {
            String host = ip.trim();
            // 部分设备（如大华）会给 IPv4 地址额外添加方括号，这里统一去掉，避免被当作 IPv6 字面量解析
            if (host.length() > 1 && host.startsWith("[") && host.endsWith("]")) {
                host = host.substring(1, host.length() - 1);
            }
            InetAddress inetAddress = InetAddress.getByName(host);

            if (inetAddress instanceof Inet6Address) {
                // IPv6地址需要加上方括号
                return "[" + host + "]:" + port;
            } else {
                // IPv4地址直接拼接
                return host + ":" + port;
            }
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("无效的IP地址: " + ip, e);
        }
    }
}
