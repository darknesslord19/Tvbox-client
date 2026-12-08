package com.tvyonet.server;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** Android'e bagimli olmayan kucuk HTTP sunucusu. */
public class Hub {
    private static class Device {
        JsonObject info = new JsonObject();
        JsonArray apps = new JsonArray();
        final LinkedList<String> log = new LinkedList<>();
        JsonArray queue = new JsonArray();
        long seen;
    }

    private final String admin, key;
    private final byte[] panel;
    private final File apks;
    private final Map<String, Device> devices = new LinkedHashMap<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(32);
    private ServerSocket socket;
    private int nextId;

    public Hub(String admin, String key, byte[] panel, File apks) {
        this.admin = admin;
        this.key = key;
        this.panel = panel;
        this.apks = apks;
        apks.mkdirs();
    }

    public void start(int port) throws IOException {
        socket = new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress(port));
        new Thread(() -> {
            while (!socket.isClosed()) {
                try {
                    Socket s = socket.accept();
                    pool.execute(() -> handle(s));
                } catch (IOException ignored) { }
            }
        }).start();
    }

    public void stop() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        pool.shutdownNow();
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0 || b.size() > 8192) throw new IOException("bozuk istek");
            if (c != '\r') b.write(c);
        }
        return b.toString("UTF-8");
    }

    private void handle(Socket s) {
        try (Socket sock = s) {
            sock.setSoTimeout(60000);
            InputStream in = new BufferedInputStream(sock.getInputStream());
            OutputStream out = new BufferedOutputStream(sock.getOutputStream());
            String[] req = line(in).split(" ");
            Map<String, String> h = new HashMap<>();
            for (String l; !(l = line(in)).isEmpty(); ) {
                int i = l.indexOf(':');
                if (i > 0) h.put(l.substring(0, i).toLowerCase(Locale.ROOT), l.substring(i + 1).trim());
                if (h.size() > 100) throw new IOException("cok fazla baslik");
            }
            try {
                route(req[0], req[1], h, in, out);
            } catch (RuntimeException e) {
                error(out, 400, "gecersiz istek");
            }
            out.flush();
        } catch (Exception ignored) { }
    }

    private static void head(OutputStream out, int code, String type, long len) throws IOException {
        out.write(("HTTP/1.1 " + code + " X\r\nContent-Type: " + type + "\r\nContent-Length: " + len
                + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
    }

    private static void json(OutputStream out, int code, JsonElement j) throws IOException {
        byte[] b = j.toString().getBytes(StandardCharsets.UTF_8);
        head(out, code, "application/json", b.length);
        out.write(b);
    }

    private static void error(OutputStream out, int code, String msg) throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("error", msg);
        json(out, code, o);
    }

    private static boolean same(String a, String b) {
        return a != null && MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private static void pipe(InputStream in, OutputStream out, long left) throws IOException {
        byte[] b = new byte[65536];
        while (left > 0) {
            int n = in.read(b, 0, (int) Math.min(b.length, left));
            if (n < 0) throw new EOFException();
            out.write(b, 0, n);
            left -= n;
        }
    }

    private static JsonObject body(InputStream in, long len) throws IOException {
        if (len > 5_000_000) throw new IllegalArgumentException();
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        pipe(in, b, len);
        return JsonParser.parseString(b.toString("UTF-8")).getAsJsonObject();
    }

    private static String safe(String name) {
        return new File(name).getName().replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private void route(String method, String url, Map<String, String> h, InputStream in, OutputStream out)
            throws Exception {
        long len = Long.parseLong(h.containsKey("content-length") ? h.get("content-length") : "0");
        int q = url.indexOf('?');
        String path = q < 0 ? url : url.substring(0, q);
        if (path.equals("/")) {
            head(out, 200, "text/html; charset=utf-8", panel.length);
            out.write(panel);
            return;
        }
        boolean device = path.startsWith("/apk/") || path.equals("/api/device/poll");
        if (!device && !path.startsWith("/api/admin/")) { error(out, 404, "yok"); return; }
        if (!same(h.get(device ? "x-device-key" : "x-admin-token"), device ? key : admin)) {
            error(out, 401, "yetkisiz");
            return;
        }
        if (method.equals("GET") && path.startsWith("/apk/")) {
            File f = new File(apks, safe(URLDecoder.decode(path.substring(5), "UTF-8")));
            if (!f.isFile()) { error(out, 404, "yok"); return; }
            head(out, 200, "application/vnd.android.package-archive", f.length());
            try (InputStream file = new FileInputStream(f)) { pipe(file, out, f.length()); }
        } else if (method.equals("GET") && path.equals("/api/admin/state")) {
            json(out, 200, state());
        } else if (method.equals("POST") && path.equals("/api/device/poll")) {
            json(out, 200, poll(body(in, len)));
        } else if (method.equals("POST") && path.equals("/api/admin/command")) {
            command(body(in, len));
            json(out, 200, new JsonObject());
        } else if (method.equals("POST") && path.equals("/api/admin/upload")) {
            String name = q < 0 ? "" : safe(URLDecoder.decode(url.substring(q + 6), "UTF-8"));
            if (!name.toLowerCase(Locale.ROOT).endsWith(".apk") || len <= 0 || len > 1_000_000_000L)
                throw new IllegalArgumentException();
            File tmp = File.createTempFile("upload", null, apks.getParentFile());
            try {
                try (OutputStream f = new FileOutputStream(tmp)) { pipe(in, f, len); }
                if (!tmp.renameTo(new File(apks, name))) throw new IOException("kaydedilemedi");
            } finally {
                tmp.delete();
            }
            json(out, 200, new JsonObject());
        } else error(out, 404, "yok");
    }

    private synchronized JsonObject state() {
        JsonArray list = new JsonArray();
        for (Map.Entry<String, Device> e : devices.entrySet()) {
            Device d = e.getValue();
            JsonObject o = d.info.deepCopy();
            o.addProperty("id", e.getKey());
            o.addProperty("online", System.currentTimeMillis() - d.seen < 40000);
            o.add("apps", d.apps);
            JsonArray log = new JsonArray();
            for (String l : d.log) log.add(l);
            o.add("log", log);
            list.add(o);
        }
        JsonArray files = new JsonArray();
        String[] names = apks.list();
        if (names != null) {
            Arrays.sort(names);
            for (String n : names) files.add(n);
        }
        JsonObject r = new JsonObject();
        r.add("devices", list);
        r.add("apks", files);
        return r;
    }

    private synchronized JsonObject poll(JsonObject b) throws InterruptedException {
        String id = b.get("id").getAsString();
        Device d = devices.get(id);
        if (d == null) devices.put(id, d = new Device());
        d.seen = System.currentTimeMillis();
        d.info = new JsonObject();
        for (String k : new String[]{"name", "model", "sdk", "owner", "accessibility"})
            if (b.has(k)) d.info.add(k, b.get(k));
        if (b.has("apps")) d.apps = b.getAsJsonArray("apps");
        boolean news = b.has("apps");
        if (b.has("results"))
            for (JsonElement r : b.getAsJsonArray("results")) {
                d.log.addFirst(new SimpleDateFormat("HH:mm:ss ", Locale.ROOT).format(new Date()) + r.getAsString());
                if (d.log.size() > 30) d.log.removeLast();
                news = true;
            }
        // yeni veri yoksa komut gelene kadar bekle (long poll)
        long end = System.currentTimeMillis() + 20000;
        while (!news && d.queue.size() == 0 && System.currentTimeMillis() < end)
            wait(Math.max(1, end - System.currentTimeMillis()));
        JsonObject r = new JsonObject();
        r.add("commands", d.queue);
        d.queue = new JsonArray();
        d.seen = System.currentTimeMillis();
        return r;
    }

    private synchronized void command(JsonObject b) {
        String type = b.get("type").getAsString();
        if (!Arrays.asList("apps", "open", "uninstall", "install", "key").contains(type))
            throw new IllegalArgumentException();
        Device d = devices.get(b.get("device").getAsString());
        JsonObject c = new JsonObject();
        c.addProperty("id", ++nextId);
        c.addProperty("type", type);
        c.addProperty("arg", b.has("arg") ? b.get("arg").getAsString() : "");
        d.queue.add(c);
        notifyAll();
    }
}
