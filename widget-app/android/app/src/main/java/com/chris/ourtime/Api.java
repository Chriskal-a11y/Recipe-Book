package com.chris.ourtime;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Talks to the shared database (two small functions: put and get). */
public class Api {
    static String rpc(String fn, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(Store.SUPABASE_URL + "/rest/v1/rpc/" + fn).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("apikey", Store.SUPABASE_KEY);
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream o = c.getOutputStream()) { o.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        int code = c.getResponseCode();
        InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
        String text = "";
        if (in != null) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            text = bo.toString("UTF-8");
        }
        if (code >= 400) throw new Exception("Server said " + code + ": " + text);
        return text;
    }

    public static void put(String pair, String who, JSONObject data) throws Exception {
        rpc("widget_put", new JSONObject().put("p_code", pair).put("p_who", who).put("p_data", data));
    }

    public static JSONObject get(String pair) throws Exception {
        String t = rpc("widget_get", new JSONObject().put("p_code", pair)).trim();
        if (t.isEmpty() || t.equals("null")) return new JSONObject();
        return new JSONObject(t);
    }
}
