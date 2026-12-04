package com.genersoft.iot.vmp.utils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipOutputStream;

@Slf4j
public class HttpUtils {

    public static boolean downLoadFile(String url, ZipOutputStream zos) {
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder()
                .url(url)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                log.error("下载失败，HTTP 状态码: {}, URL: {}", response.code(), MediaServerUtils.maskSecret(url));
                return false;
            }

            // 获取响应体的输入流
            InputStream inputStream = null;
            if (response.body() != null) {
                inputStream = response.body().byteStream();
            }
            if (inputStream == null) {
                log.error("响应体为空，无法下载文件: {}", MediaServerUtils.maskSecret(url));
                return false;
            }

            // 将输入流写入zip文件
            byte[] buffer = new byte[8192]; // 8KB 缓冲区，提高性能
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                zos.write(buffer, 0, bytesRead);
            }

            log.debug("成功下载文件: {}, 大小: {} bytes", MediaServerUtils.maskSecret(url), response.body().contentLength());
            return true;
        } catch (IOException e) {
            log.error("下载过程中出错: {}, URL: {}", e.getMessage(), MediaServerUtils.maskSecret(url));
            return false;
        }
    }

    /**
     * 转发远程文件流，支持 Range 请求
     */
    public static void forwardFile(String url, HttpServletRequest request, HttpServletResponse response) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build();
        Request.Builder requestBuilder = new Request.Builder().url(url);
        String range = request.getHeader("Range");
        if (range != null && !range.isEmpty()) {
            requestBuilder.header("Range", range);
        }

        try (Response upstream = client.newCall(requestBuilder.build()).execute()) {
            response.setStatus(upstream.code());
            if (!upstream.isSuccessful() || upstream.body() == null) {
                log.error("转发文件失败，HTTP 状态码: {}, URL: {}", upstream.code(), MediaServerUtils.maskSecret(url));
                return;
            }
            copyHeader(upstream, response, "Content-Type");
            copyHeader(upstream, response, "Content-Length");
            copyHeader(upstream, response, "Content-Range");
            copyHeader(upstream, response, "Accept-Ranges");
            copyHeader(upstream, response, "Last-Modified");
            copyHeader(upstream, response, "ETag");
            if (response.getHeader("Accept-Ranges") == null) {
                response.setHeader("Accept-Ranges", "bytes");
            }
            if (response.getContentType() == null) {
                response.setContentType("video/mp4");
            }

            try (InputStream inputStream = upstream.body().byteStream();
                 OutputStream outputStream = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            }
        } catch (IOException e) {
            log.error("转发文件失败: {}, URL: {}", e.getMessage(), MediaServerUtils.maskSecret(url));
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
            }
        }
    }

    private static void copyHeader(Response upstream, HttpServletResponse response, String name) {
        String value = upstream.header(name);
        if (value != null) {
            response.setHeader(name, value);
        }
    }
}
