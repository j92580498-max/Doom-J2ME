import java.io.FileInputStream;
import p.MapData;
import wad.Wad;

/** JSE-side smoke test: read a WAD and print summary + load E1M1. */
public final class wad_test {
    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "/home/ubuntu/wads/doom1.wad";
        FileInputStream fin = new FileInputStream(path);
        Wad w = new Wad(fin);
        fin.close();
        System.out.println("WAD: " + path);
        System.out.println("  lumps: " + w.numLumps());
        // print first 16 lump entries
        int show = Math.min(16, w.numLumps());
        for (int i = 0; i < show; i++) {
            System.out.println(String.format("    %4d  %-8s  %7d bytes @ %d",
                    i, w.lumpName(i), w.lumpSize(i), w.lumpPos(i)));
        }
        // search for map markers
        System.out.println("Maps present (E?M?):");
        for (int i = 0; i < w.numLumps(); i++) {
            String n = w.lumpName(i);
            if (n.length() == 4 && n.charAt(0) == 'E' && n.charAt(2) == 'M') {
                System.out.println("    " + n);
            }
        }

        MapData m = new MapData();
        m.loadMap(w, "E1M1");
        System.out.println("E1M1:");
        System.out.println("    things=" + m.numThings);
        System.out.println("    lines=" + m.numLines);
        System.out.println("    sides=" + m.numSides);
        System.out.println("    verts=" + m.numVerts);
        System.out.println("    segs=" + m.numSegs);
        System.out.println("    ssectors=" + m.numSubs);
        System.out.println("    nodes=" + m.numNodes);
        System.out.println("    sectors=" + m.numSects);
        // find player1 start (thing type 1)
        for (int i = 0; i < m.numThings; i++) {
            if (m.thingType[i] == 1) {
                System.out.println("    player1 spawn: (" + m.thingX[i] + ", " + m.thingY[i]
                        + ") angle=" + m.thingAngle[i]);
            }
        }
        // sector heights summary
        int minF = Integer.MAX_VALUE, maxF = Integer.MIN_VALUE;
        int minC = Integer.MAX_VALUE, maxC = Integer.MIN_VALUE;
        for (int i = 0; i < m.numSects; i++) {
            if (m.sectFloorH[i] < minF) minF = m.sectFloorH[i];
            if (m.sectFloorH[i] > maxF) maxF = m.sectFloorH[i];
            if (m.sectCeilH[i] < minC) minC = m.sectCeilH[i];
            if (m.sectCeilH[i] > maxC) maxC = m.sectCeilH[i];
        }
        System.out.println("    floor heights: " + minF + ".." + maxF);
        System.out.println("    ceil heights:  " + minC + ".." + maxC);
    }
}
