package com.lordniranth.miningpuzzle;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Keeps the newest copy of the game's files. The app starts with the copy inside the APK.
 * A newer one is downloaded next to it, checked file by file, and only then used.
 */
final class Updater {
    /** Reads a file of the copy inside the APK. */
    interface Bundled {
        InputStream open(String path) throws IOException;
    }

    /** What files.txt says: the game's version, the app version it asks for, and each file's hash. */
    static final class Listing {
        int version;
        int app;
        final Map<String, String> files = new LinkedHashMap<>();

        static Listing parse(String text) throws IOException {
            Listing l = new Listing();
            for (String line : text.split("\n")) {
                String[] w = line.trim().split(" ");
                try {
                    if (w.length == 2 && w[0].equals("version")) l.version = Integer.parseInt(w[1]);
                    else if (w.length == 2 && w[0].equals("app")) l.app = Integer.parseInt(w[1]);
                    else if (w.length == 3 && w[0].equals("file")) {
                        if (!safe(w[2]) || !w[1].matches("[0-9a-f]{64}")) throw new IOException("bad line: " + line);
                        l.files.put(w[2], w[1]);
                    }
                } catch (NumberFormatException e) {
                    throw new IOException("bad line: " + line);
                }
            }
            if (l.version < 1 || !l.files.containsKey("index.html")) throw new IOException("not a listing");
            return l;
        }
    }

    static final String LISTING = "files.txt";
    private static final int MAX_FILE = 16 * 1024 * 1024;

    private final File root;
    private final Bundled bundled;
    private final String source;
    private final Listing inApk;

    /** @param source address of the published game folder, ending in a slash */
    Updater(File root, Bundled bundled, String source) throws IOException {
        this.root = root;
        this.bundled = bundled;
        this.source = source;
        this.inApk = Listing.parse(text(bundled.open(LISTING)));
    }

    /** The newest complete downloaded version, or 0 when the copy in the APK is the newest. */
    int newest() {
        int best = 0;
        String[] names = root.list();
        if (names != null) for (String n : names) if (n.matches("[0-9]{1,9}")) best = Math.max(best, Integer.parseInt(n));
        return best > inApk.version ? best : 0;
    }

    /** Opens a file of a version that newest() returned. */
    InputStream open(int version, String path) throws IOException {
        if (!safe(path)) throw new IOException("bad path");
        return version == 0 ? bundled.open(path) : new FileInputStream(new File(folder(version), path));
    }

    /** Deletes every downloaded copy but the one in use. */
    void tidy(int keep) {
        File[] all = root.listFiles();
        if (all != null) for (File f : all) if (!f.getName().equals(String.valueOf(keep))) delete(f);
    }

    /** Looks for a newer game and downloads it. Returns the published listing. Call off the main thread. */
    synchronized Listing check() throws IOException {
        byte[] raw = download(source + LISTING + "?t=" + System.currentTimeMillis());
        Listing next = Listing.parse(new String(raw, "UTF-8"));
        int now = newest();
        if (next.version <= Math.max(now, inApk.version)) return next;

        Listing old = now == 0 ? inApk : Listing.parse(text(open(now, LISTING)));
        File part = new File(root, next.version + ".part");
        delete(part);
        for (Map.Entry<String, String> f : next.files.entrySet()) {
            String path = f.getKey(), hash = f.getValue();
            byte[] data = null;
            if (hash.equals(old.files.get(path))) {
                data = bytes(open(now, path));
                if (!hash.equals(sha256(data))) data = null;
            }
            if (data == null) data = download(source + path + "?h=" + hash);
            if (!hash.equals(sha256(data))) throw new IOException("wrong content: " + path);
            write(new File(part, path), data);
        }
        write(new File(part, LISTING), raw);
        if (!part.renameTo(folder(next.version))) throw new IOException("could not finish the update");
        return next;
    }

    private File folder(int version) {
        return new File(root, String.valueOf(version));
    }

    static boolean safe(String path) {
        return path.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]*(/[A-Za-z0-9_-][A-Za-z0-9_.-]*)*");
    }

    private static byte[] download(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        c.setUseCaches(false);
        try {
            if (c.getResponseCode() != 200) throw new IOException("answer " + c.getResponseCode() + " for " + address);
            return bytes(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static String text(InputStream in) throws IOException {
        return new String(bytes(in), "UTF-8");
    }

    private static byte[] bytes(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > MAX_FILE) throw new IOException("too big");
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static void write(File f, byte[] data) throws IOException {
        File dir = f.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no folder " + dir);
        FileOutputStream out = new FileOutputStream(f);
        try {
            out.write(data);
            out.getFD().sync();
        } finally {
            out.close();
        }
    }

    private static String sha256(byte[] data) throws IOException {
        try {
            StringBuilder s = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) s.append(String.format("%02x", b & 255));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static void delete(File f) {
        File[] inside = f.listFiles();
        if (inside != null) for (File x : inside) delete(x);
        f.delete();
    }
}
