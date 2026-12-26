package com.lordniranth.miningpuzzle;

import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Checks the app's self-update against a small local server. Run with tests/updater.sh. */
public class UpdaterTest {
    static final Map<String, byte[]> served = new TreeMap<>();
    static final List<String> asked = new ArrayList<>();

    static String listing(int version, Map<String, byte[]> files) throws Exception {
        StringBuilder s = new StringBuilder("version " + version + "\napp 1\n");
        for (Map.Entry<String, byte[]> f : files.entrySet()) {
            s.append("file ");
            for (byte b : MessageDigest.getInstance("SHA-256").digest(f.getValue())) s.append(String.format("%02x", b & 255));
            s.append(' ').append(f.getKey()).append('\n');
        }
        return s.toString();
    }

    static void publish(int version, String... pairs) throws Exception {
        Map<String, byte[]> files = new TreeMap<>();
        for (int i = 0; i < pairs.length; i += 2) files.put(pairs[i], pairs[i + 1].getBytes("UTF-8"));
        String l = listing(version, files);
        served.clear();
        served.putAll(files);
        served.put("files.txt", l.getBytes("UTF-8"));
        asked.clear();
    }

    static void is(Object got, Object want, String what) {
        if (!want.equals(got)) throw new AssertionError(what + ": got " + got + ", want " + want);
        System.out.println("ok  " + what);
    }

    static String read(Updater u, int v, String path) throws IOException {
        try (InputStream in = u.open(v, path)) {
            return new String(in.readAllBytes(), "UTF-8");
        }
    }

    static String failure(Updater u) {
        try {
            u.check();
            return "none";
        } catch (IOException e) {
            return "failed";
        }
    }

    public static void main(String[] a) throws Exception {
        HttpServer web = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        web.createContext("/", x -> {
            String p = x.getRequestURI().getPath().substring(1);
            asked.add(p);
            byte[] b = served.get(p);
            x.sendResponseHeaders(b == null ? 404 : 200, b == null ? -1 : b.length);
            if (b != null) x.getResponseBody().write(b);
            x.close();
        });
        web.start();
        String source = "http://127.0.0.1:" + web.getAddress().getPort() + "/";

        Path apk = Files.createTempDirectory("apk"), data = Files.createTempDirectory("data");
        publish(3, "index.html", "three", "img/a.png", "A");
        for (Map.Entry<String, byte[]> f : served.entrySet()) {
            Path p = apk.resolve(f.getKey());
            Files.createDirectories(p.getParent());
            Files.write(p, f.getValue());
        }
        Updater u = new Updater(data.toFile(), p -> new FileInputStream(new File(apk.toFile(), p)), source);

        is(u.newest(), 0, "starts with the copy in the app");
        u.check();
        is(u.newest(), 0, "same version: nothing to do");
        is(asked.toString(), "[files.txt]", "same version: only the listing is fetched");

        publish(4, "index.html", "four", "img/a.png", "A", "img/b.png", "B");
        u.check();
        is(u.newest(), 4, "newer version arrives");
        is(asked.toString(), "[files.txt, img/b.png, index.html]", "only changed files are fetched");
        is(read(u, 4, "index.html") + read(u, 4, "img/a.png") + read(u, 4, "img/b.png"), "fourAB", "its files are right");

        publish(5, "index.html", "five", "img/a.png", "A");
        served.put("index.html", "fake".getBytes());
        is(failure(u), "failed", "wrong content is refused");
        is(u.newest(), 4, "and the old version stays");

        publish(5, "index.html", "five", "img/a.png", "A2");
        served.remove("img/a.png");
        is(failure(u), "failed", "a missing file is refused");
        is(u.newest(), 4, "and the old version stays");

        publish(5, "index.html", "five", "img/a.png", "A2");
        u.check();
        is(u.newest(), 5, "the next try gets it");
        u.tidy(5);
        is(String.join(",", data.toFile().list()), "5", "old copies are deleted");

        served.put("files.txt", ("version 6\nfile " + "0".repeat(64) + " ../x\n").getBytes());
        is(failure(u), "failed", "paths outside the folder are refused");
        served.put("files.txt", "<html>".getBytes());
        is(failure(u), "failed", "a page that is not a listing is refused");

        publish(9, "index.html", "nine");
        for (Map.Entry<String, byte[]> f : served.entrySet()) Files.write(apk.resolve(f.getKey()), f.getValue());
        u = new Updater(data.toFile(), p -> new FileInputStream(new File(apk.toFile(), p)), source);
        is(u.newest(), 0, "a newer app wins over an older download");
        web.stop(0);
        is(failure(u), "failed", "offline: the check fails and nothing changes");
        System.out.println("all passed");
        System.exit(0);
    }
}
