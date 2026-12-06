package com.cinimixi.addadi;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** طلبات يوتيوب للويدجت (بالـ API Key، بلا تسجيل دخول) */
public class Yt {

    public static class Channel {
        public String id, title, thumb;
        public long subs;
        public boolean hidden;
    }

    public static class YtException extends Exception {
        public YtException(String msg) { super(msg); }
    }

    /** بيقبل: @handle أو handle أو لينك الشانل أو ID بيبلّش بـ UC */
    public static Channel fetch(Context ctx, String query) throws Exception {
        String key = ctx.getString(R.string.yt_api_key);
        if (key.isEmpty() || key.startsWith("PASTE")) throw new YtException("ما في API Key بالأبليكيشن");

        String q = query.trim();
        String param;
        if (q.contains("youtube.com/") || q.contains("youtu.be/")) {
            Uri u = Uri.parse(q.startsWith("http") ? q : "https://" + q);
            java.util.List<String> seg = u.getPathSegments();
            if (seg.size() >= 2 && seg.get(0).equals("channel")) q = seg.get(1);
            else if (seg.size() >= 1 && seg.get(0).startsWith("@")) q = seg.get(0);
        }
        if (q.startsWith("UC") && q.length() == 24) {
            param = "id=" + URLEncoder.encode(q, "UTF-8");
        } else {
            if (!q.startsWith("@")) q = "@" + q;
            param = "forHandle=" + URLEncoder.encode(q, "UTF-8");
        }

        String url = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&" + param
                + "&key=" + URLEncoder.encode(key, "UTF-8");
        JSONObject json = getJson(url);

        if (json.has("error")) {
            JSONObject err = json.getJSONObject("error");
            String reason = "";
            JSONArray errs = err.optJSONArray("errors");
            if (errs != null && errs.length() > 0) reason = errs.getJSONObject(0).optString("reason");
            if (reason.contains("quota") || reason.contains("dailyLimit"))
                throw new YtException("خلص الحدّ اليومي، بيرجع بكرا");
            throw new YtException("خطأ من يوتيوب: " + err.optString("message"));
        }
        JSONArray items = json.optJSONArray("items");
        if (items == null || items.length() == 0) throw new YtException("ما لقيت هالشانل");

        JSONObject it = items.getJSONObject(0);
        JSONObject sn = it.getJSONObject("snippet");
        JSONObject st = it.getJSONObject("statistics");
        Channel c = new Channel();
        c.id = it.getString("id");
        c.title = sn.optString("title");
        JSONObject th = sn.optJSONObject("thumbnails");
        if (th != null) {
            JSONObject t = th.optJSONObject("default");
            if (t == null) t = th.optJSONObject("medium");
            if (t != null) c.thumb = t.optString("url");
        }
        c.hidden = st.optBoolean("hiddenSubscriberCount", false);
        c.subs = Long.parseLong(st.optString("subscriberCount", "0"));
        return c;
    }

    private static JSONObject getJson(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(15000);
        int code = con.getResponseCode();
        InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
        }
        con.disconnect();
        if (sb.length() == 0) throw new YtException("ما في جواب من يوتيوب (" + code + ")");
        return new JSONObject(sb.toString());
    }

    /** بينزّل صورة الشانل وبيعملها دايرة */
    public static void saveAvatar(Context ctx, Channel c) {
        if (c.thumb == null || c.thumb.isEmpty()) return;
        try {
            HttpURLConnection con = (HttpURLConnection) new URL(c.thumb).openConnection();
            con.setConnectTimeout(15000);
            con.setReadTimeout(15000);
            Bitmap src = BitmapFactory.decodeStream(con.getInputStream());
            con.disconnect();
            if (src == null) return;
            int s = Math.min(src.getWidth(), src.getHeight());
            Bitmap sq = Bitmap.createScaledBitmap(Bitmap.createBitmap(src, 0, 0, s, s), 120, 120, true);
            Bitmap out = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new BitmapShader(sq, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            cv.drawCircle(60, 60, 60, p);
            FileOutputStream fo = new FileOutputStream(avatarFile(ctx, c.id));
            out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.close();
        } catch (Exception ignored) { }
    }

    public static File avatarFile(Context ctx, String channelId) {
        return new File(ctx.getFilesDir(), "avatar_" + channelId + ".png");
    }
}
