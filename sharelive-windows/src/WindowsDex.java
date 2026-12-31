package io.github.ryanwu080.sharelivewindows.global;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Find a unique Samsung Windows status read in a global ShareLive base APK. */
final class WindowsDex {
    static final String KEY = "ltw_connected";

    static final class Target {
        final String owner;
        final String method;

        Target(String owner, String method) {
            this.owner = owner;
            this.method = method;
        }
    }

    static Target resolve(String apk) throws IOException {
        Target result = null;
        boolean global = false;
        try (ZipFile zip = new ZipFile(apk)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.getName().matches("classes[0-9]*[.]dex")) continue;
                if (entry.getSize() < 112 || entry.getSize() > 48L * 1024 * 1024) {
                    throw new IOException("Unexpected DEX size");
                }
                byte[] bytes = new byte[(int) entry.getSize()];
                try (DataInputStream in = new DataInputStream(zip.getInputStream(entry))) {
                    in.readFully(bytes);
                }
                WindowsDex dex = new WindowsDex(bytes);
                if (dex.indexOf("sepChinaPublic") >= 0) return null;
                global |= dex.indexOf("sepGlobalPrivacy") >= 0 || dex.indexOf("sepGlobal") >= 0;
                Target hit = dex.findRead();
                if (hit == null) continue;
                if (result != null) throw new IOException("Ambiguous Windows check across DEX files");
                result = hit;
            }
        }
        return global ? result : null;
    }

    private final byte[] data;
    private final int strings;
    private final int types;
    private final int protos;
    private final int methods;
    private int cursor;

    private WindowsDex(byte[] data) throws IOException {
        this.data = data;
        if (word(0) != 0x0a786564 || word(36) != 112 || word(32) != data.length) {
            throw new IOException("Unsupported DEX format");
        }
        strings = word(60);
        types = word(68);
        protos = word(76);
        methods = word(92);
    }

    private int half(int at) {
        return (data[at] & 255) | ((data[at + 1] & 255) << 8);
    }

    private int word(int at) {
        return half(at) | (half(at + 2) << 16);
    }

    private int nextUleb() throws IOException {
        int value = 0;
        for (int shift = 0; shift <= 28; shift += 7) {
            int b = data[cursor++] & 255;
            value |= (b & 127) << shift;
            if (b < 128) return value;
        }
        throw new IOException("Invalid DEX integer");
    }

    // Only ASCII literals and R8 identifiers are needed. Keep the class-data cursor independent.
    private String string(int id) {
        int start = word(strings + id * 4);
        while (data[start++] < 0) { /* skip ULEB128 length */ }
        int end = start;
        while (data[end] != 0) end++;
        return new String(data, start, end - start, StandardCharsets.UTF_8);
    }

    private int indexOf(String value) {
        int low = 0;
        int high = word(56) - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            int cmp = string(mid).compareTo(value);
            if (cmp == 0) return mid;
            if (cmp < 0) low = mid + 1;
            else high = mid - 1;
        }
        return -1;
    }

    private String owner(int method) {
        String type = string(word(types + 4 * half(methods + 8 * method)));
        return type.substring(1, type.length() - 1).replace('/', '.');
    }

    private String name(int method) {
        return string(word(methods + 8 * method + 4));
    }

    private int proto(int method) {
        return protos + 12 * half(methods + 8 * method + 2);
    }

    // Only match a literal passed as the second argument of the three-argument
    // Settings.System.getInt call, followed by the Samsung Windows status log.
    private boolean matches(int code, int key, int log) {
        int start = code + 16;
        int end = start + 2 * word(code + 12);
        for (int p = start; p + 12 <= end; p += 2) {
            int call;
            if (data[p] == 0x1a && half(p + 2) == key) call = p + 4;
            else if (data[p] == 0x1b && word(p + 2) == key) call = p + 6;
            else continue;
            if (call + 8 > end || data[call] != 0x71 || data[call + 1] != 0x30
                    || (half(call + 4) >> 4 & 15) != (data[p + 1] & 255)
                    || data[call + 6] != 0x0a) continue;
            int invoked = half(call + 2);
            if (!"android.provider.Settings$System".equals(owner(invoked))
                    || !"getInt".equals(name(invoked))
                    || !"ILLI".equals(string(word(proto(invoked))))) continue;
            for (int q = call + 8; q + 4 <= end && q < call + 192; q += 2) {
                if (data[q] == 0x1a && half(q + 2) == log) return true;
                if (data[q] == 0x1b && q + 6 <= end && word(q + 2) == log) return true;
            }
        }
        return false;
    }

    private Target findRead() throws IOException {
        int key = indexOf(KEY);
        int log = indexOf("isLinkToWindowRunning: ");
        if (key < 0 || log < 0) return null;
        Target result = null;
        int classes = word(100);
        for (int i = 0; i < word(96); i++) {
            cursor = word(classes + 32 * i + 24);
            if (cursor == 0) continue;
            int fields = nextUleb() + nextUleb();
            int direct = nextUleb();
            int virtual = nextUleb();
            for (int f = 0; f < fields; f++) {
                nextUleb();
                nextUleb();
            }
            int method = 0;
            for (int v = 0; v < direct + virtual; v++) {
                if (v == direct) method = 0;
                method += nextUleb();
                nextUleb();
                int code = nextUleb();
                if (code == 0 || word(proto(method) + 8) != 0 || !matches(code, key, log)) continue;
                if (result != null) throw new IOException("Ambiguous Windows check");
                result = new Target(owner(method), name(method));
            }
        }
        return result;
    }
}
