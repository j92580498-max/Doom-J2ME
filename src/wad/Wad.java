package wad;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Read-only loader for Doom WAD files. Targets CLDC 1.1 — only uses
 * java.io.{InputStream,DataInputStream,ByteArrayInputStream}.
 *
 * WAD layout:
 *   12-byte header (magic[4], numlumps int32 LE, infotableofs int32 LE)
 *   lump directory at infotableofs: numlumps * (filepos i32 LE, size i32 LE, name char[8])
 *   lump data at each filepos
 *
 * Lump names are 0-terminated within 8 bytes, ASCII, upper-case by convention.
 *
 * We load the entire WAD into memory as a byte[] because:
 *   - InputStream backing the WAD on J2ME (FileConnection) does not
 *     reliably support seek/skip across an entire 4 MB file efficiently;
 *   - we need random access to lumps for rendering;
 *   - 4 MB fits in j2me-loader's heap (Android backed). On a real S500i
 *     this is the main resource constraint and the user will need to
 *     supply a stripped WAD.
 */
public final class Wad {
    public static final int LUMP_NAME_LEN = 8;

    private final byte[] data;
    /** lump filepos, parallel to size/name arrays */
    private final int[] lumpPos;
    private final int[] lumpSize;
    private final String[] lumpName;

    public Wad(InputStream in) throws IOException {
        data = readAllBytes(in);
        if (data.length < 12) {
            throw new IOException("WAD too small: " + data.length);
        }
        String magic = new String(data, 0, 4);
        if (!magic.equals("IWAD") && !magic.equals("PWAD")) {
            throw new IOException("not a WAD (magic=" + magic + ")");
        }
        int numLumps = readInt32LE(data, 4);
        int infoOfs = readInt32LE(data, 8);
        if (numLumps < 0 || numLumps > 65536) {
            throw new IOException("crazy numLumps " + numLumps);
        }
        if (infoOfs < 12 || infoOfs + numLumps * 16L > data.length) {
            throw new IOException("infoOfs out of range " + infoOfs);
        }
        lumpPos = new int[numLumps];
        lumpSize = new int[numLumps];
        lumpName = new String[numLumps];
        for (int i = 0; i < numLumps; i++) {
            int o = infoOfs + i * 16;
            lumpPos[i] = readInt32LE(data, o);
            lumpSize[i] = readInt32LE(data, o + 4);
            lumpName[i] = readLumpName(data, o + 8);
        }
    }

    public int numLumps() {
        return lumpPos.length;
    }

    public String lumpName(int i) {
        return lumpName[i];
    }

    public int lumpSize(int i) {
        return lumpSize[i];
    }

    public int lumpPos(int i) {
        return lumpPos[i];
    }

    /** Find the index of the first lump whose name matches; -1 if missing. */
    public int findLump(String name) {
        for (int i = 0; i < lumpName.length; i++) {
            if (lumpName[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /** Find lump by name, searching from after-the-given-start index. */
    public int findLumpAfter(int start, String name) {
        for (int i = start + 1; i < lumpName.length; i++) {
            if (lumpName[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Copy the raw bytes of a lump into a freshly allocated array.
     * Try to avoid this for big lumps — prefer the offset-based reads.
     */
    public byte[] readLump(int index) {
        int p = lumpPos[index];
        int s = lumpSize[index];
        byte[] out = new byte[s];
        System.arraycopy(data, p, out, 0, s);
        return out;
    }

    /** DataInputStream over a lump's bytes (still big-endian — use the LE helpers below). */
    public DataInputStream openLump(int index) {
        return new DataInputStream(new ByteArrayInputStream(data, lumpPos[index], lumpSize[index]));
    }

    /** Random access into the WAD blob for fixed-offset readers. */
    public byte[] rawData() {
        return data;
    }

    // --- low-level readers (little-endian, signed) ------------------

    public static int readInt32LE(byte[] b, int o) {
        return (b[o] & 0xff)
                | ((b[o + 1] & 0xff) << 8)
                | ((b[o + 2] & 0xff) << 16)
                | ((b[o + 3] & 0xff) << 24);
    }

    public static int readInt16LE(byte[] b, int o) {
        int v = (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8);
        if ((v & 0x8000) != 0) {
            v |= 0xffff0000;
        }
        return v;
    }

    public static int readUInt16LE(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8);
    }

    private static String readLumpName(byte[] b, int o) {
        int n = 0;
        while (n < LUMP_NAME_LEN && b[o + n] != 0) {
            n++;
        }
        return new String(b, o, n);
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        // CLDC has no ByteArrayOutputStream.toByteArray? It does, actually.
        // Grow-as-needed buffer.
        byte[] buf = new byte[64 * 1024];
        int total = 0;
        for (;;) {
            int n = in.read(buf, total, buf.length - total);
            if (n < 0) {
                break;
            }
            total += n;
            if (total == buf.length) {
                byte[] grown = new byte[buf.length * 2];
                System.arraycopy(buf, 0, grown, 0, buf.length);
                buf = grown;
            }
        }
        if (total == buf.length) {
            return buf;
        }
        byte[] out = new byte[total];
        System.arraycopy(buf, 0, out, 0, total);
        return out;
    }
}
