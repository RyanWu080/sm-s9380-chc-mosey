package io.github.ryanwu080.sharelivecoexist;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Resolves obfuscated names from the installed, signature-checked ShareLive base APK. */
final class ShareLiveDex {
    static final class Targets {
        final String capabilityClass;
        final String nearby;
        final String mosey;
        final String prefixClass;
        final String prefix;

        Targets(String capabilityClass, String nearby, String mosey, String prefixClass, String prefix) {
            this.capabilityClass = capabilityClass;
            this.nearby = nearby;
            this.mosey = mosey;
            this.prefixClass = prefixClass;
            this.prefix = prefix;
        }
    }

    static Targets resolve(String apk) throws IOException {
        Targets result = null;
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
                Targets match = new ShareLiveDex(bytes).scan();
                if (match != null) {
                    if (result != null) throw new IOException("Multiple matching DEX files");
                    result = match;
                }
            }
        }
        return result;
    }

    // DEX header and class_data_item are documented at source.android.com/docs/core/runtime/dex-format.
    private final byte[] data;
    private final int strings;
    private final int types;
    private final int protos;
    private final int methods;
    private int cursor;

    private ShareLiveDex(byte[] data) throws IOException {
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

    private Targets scan() throws IOException {
        int china = indexOf("sepChinaPublic");
        int global = indexOf("sepGlobal");
        int nearbyLog = indexOf("nearbyShareSupported=");
        int moseyLog = indexOf("isMoseySupported : ");
        int gms = indexOf("com.google.android.gms");
        int bool = indexOf("Z");
        if (china < 0 || global < 0 || nearbyLog < 0 || moseyLog < 0 || gms < 0 || bool < 0) {
            return null;
        }
        Targets result = null;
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
            for (int d = 0; d < direct; d++) {
                nextUleb();
                nextUleb();
                nextUleb();
            }
            int method = 0;
            int nearby = -1;
            int mosey = -1;
            int prefix = -1;
            int moseyCode = 0;
            for (int v = 0; v < virtual; v++) {
                method += nextUleb();
                nextUleb();
                int code = nextUleb();
                // A shorty of Z means zero arguments and a boolean return value.
                if (code == 0 || word(proto(method)) != bool) continue;
                int start = code + 16;
                int end = start + 2 * word(code + 12);
                if (hasString(start, end, moseyLog)) {
                    if (mosey != -1) throw new IOException("Ambiguous Mosey method");
                    mosey = method;
                    moseyCode = code;
                }
                if (!hasString(start, end, nearbyLog) || !hasString(start, end, gms)) continue;
                int call = firstRegionCall(start, end, china, global);
                if (call < 0) continue;
                if (nearby != -1) throw new IOException("Ambiguous Nearby method");
                nearby = method;
                prefix = call;
            }
            if (nearby < 0 || mosey < 0 || !callsNearby(moseyCode, nearby)) continue;
            if (result != null) throw new IOException("Multiple matching capability classes");
            result = new Targets(owner(nearby), name(nearby), name(mosey), owner(prefix), name(prefix));
        }
        return result;
    }

    private boolean hasString(int start, int end, int id) {
        for (int p = start; p + 4 <= end; p += 2) {
            if (data[p] == 0x1a && half(p + 2) == id) return true;
            if (data[p] == 0x1b && p + 6 <= end && word(p + 2) == id) return true;
        }
        return false;
    }

    private boolean callsNearby(int code, int nearby) {
        int start = code + 16;
        int end = Math.min(start + 64, start + 2 * word(code + 12));
        for (int p = start; p + 8 <= end; p += 2) {
            if ((data[p] == 0x6e || data[p] == 0x74) && half(p + 2) == nearby
                    && data[p + 6] == 0x0a) return true;
        }
        return false;
    }

    // Decode only the straight-line prologue. Reject unfamiliar instructions before the call.
    private int firstRegionCall(int start, int end, int china, int global) {
        int[] registers = new int[16];
        for (int p = start; p + 8 <= end && p < start + 64;) {
            int opcode = data[p] & 255;
            int operand = data[p + 1] & 255;
            if (opcode == 0x54) { // iget-object
                registers[operand & 15] = 0;
                p += 4;
            } else if (opcode == 0x1a || opcode == 0x1b) { // const-string[/jumbo]
                if (operand >= 16) return -1;
                registers[operand] = 1 + (opcode == 0x1a ? half(p + 2) : word(p + 2));
                p += opcode == 0x1a ? 4 : 6;
            } else if (opcode == 0x12) { // const/4
                registers[operand & 15] = (operand >> 4) == 0 ? -1 : 0;
                p += 2;
            } else if (opcode == 0x71 && operand == 0x30 && data[p + 6] == 0x0a) {
                int args = half(p + 4);
                int prefix = half(p + 2);
                if (registers[args & 15] == china + 1 && registers[(args >> 4) & 15] == global + 1
                        && registers[(args >> 8) & 15] == -1
                        && "ZLLZ".equals(string(word(proto(prefix))))) return prefix;
                return -1;
            } else {
                return -1;
            }
        }
        return -1;
    }
}
