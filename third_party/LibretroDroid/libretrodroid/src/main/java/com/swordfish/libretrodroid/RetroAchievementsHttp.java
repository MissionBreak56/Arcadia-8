package com.swordfish.libretrodroid;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Asynchronous HTTPS transport used by the official rcheevos client. */
final class RetroAchievementsHttp {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread thread = new Thread(r, "arcadia-ra-http");
        thread.setDaemon(true);
        return thread;
    });

    private RetroAchievementsHttp() {}

    static void dispatchRequest(String address, String postData, long callbackHandle) {
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            byte[] response = new byte[0];
            int status = 0;
            try {
                connection = (HttpURLConnection) new URL(address).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(15000);
                connection.setUseCaches(false);
                connection.setRequestProperty("User-Agent", "Arcadia8/1.0 rcheevos");
                if (postData != null && !postData.isEmpty()) {
                    connection.setRequestMethod("POST");
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                    byte[] body = postData.getBytes(StandardCharsets.UTF_8);
                    connection.setFixedLengthStreamingMode(body.length);
                    try (OutputStream output = connection.getOutputStream()) { output.write(body); }
                }
                status = connection.getResponseCode();
                InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
                if (input != null) {
                    try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = stream.read(buffer)) != -1) output.write(buffer, 0, count);
                        response = output.toByteArray();
                    }
                }
            } catch (Exception ignored) {
                status = -1;
            } finally {
                if (connection != null) connection.disconnect();
            }
            LibretroDroid.completeRetroAchievementsRequest(callbackHandle, response, status);
        });
    }
}
