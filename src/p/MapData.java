package p;

import wad.Wad;

/**
 * Doom map data loaded from a WAD. Fields are flat int/short arrays so we
 * can keep allocation cheap on J2ME (no Vector of vertex_t objects).
 *
 * Each map in Doom consists of the following ordered lumps following the
 * map header (e.g. "E1M1"):
 *   1  THINGS    10 bytes each
 *   2  LINEDEFS  14 bytes each
 *   3  SIDEDEFS  30 bytes each
 *   4  VERTEXES   4 bytes each (x i16 LE, y i16 LE)
 *   5  SEGS      12 bytes each
 *   6  SSECTORS   4 bytes each
 *   7  NODES     28 bytes each
 *   8  SECTORS   26 bytes each
 *   9  REJECT
 *  10  BLOCKMAP
 */
public final class MapData {
    // --- VERTEXES (raw map coords in i16) -----------------------
    public short[] vertX;
    public short[] vertY;
    public int numVerts;

    // --- LINEDEFS -----------------------------------------------
    /** vertex index of start of line */
    public int[] lineV1;
    public int[] lineV2;
    public int[] lineFlags;
    public int[] lineSpecial;
    public int[] lineTag;
    /** sidedef index for front side; -1 if none */
    public int[] lineSideFront;
    public int[] lineSideBack;
    public int numLines;

    // --- SIDEDEFS -----------------------------------------------
    public short[] sideXOff;
    public short[] sideYOff;
    /** 8-char texture names, packed */
    public String[] sideTexTop;
    public String[] sideTexBot;
    public String[] sideTexMid;
    public int[] sideSector;
    public int numSides;

    // --- SECTORS ------------------------------------------------
    public short[] sectFloorH;
    public short[] sectCeilH;
    public String[] sectFloorTex;
    public String[] sectCeilTex;
    public int[] sectLight;
    public int[] sectType;
    public int[] sectTag;
    public int numSects;

    // --- THINGS -------------------------------------------------
    public short[] thingX;
    public short[] thingY;
    public int[] thingAngle;
    public int[] thingType;
    public int[] thingFlags;
    public int numThings;

    // --- SEGS ---------------------------------------------------
    public int[] segV1;
    public int[] segV2;
    /** binary angle (0..65535) */
    public int[] segAngle;
    public int[] segLine;
    /** side (0 front, 1 back) */
    public int[] segSide;
    /** offset along linedef (i16) */
    public int[] segOffset;
    public int numSegs;

    // --- SSECTORS -----------------------------------------------
    /** number of segs in this subsector */
    public int[] ssecCount;
    /** first seg index */
    public int[] ssecFirst;
    public int numSubs;

    // --- NODES (BSP) --------------------------------------------
    public short[] nodeX;
    public short[] nodeY;
    public short[] nodeDx;
    public short[] nodeDy;
    /** child indices; high bit (0x8000) set => subsector ref (mask off to get index) */
    public int[] nodeChildR;
    public int[] nodeChildL;
    /** bbox for each child: [top,bottom,left,right] */
    public short[] nodeBboxR;
    public short[] nodeBboxL;
    public int numNodes;

    /**
     * Load the named map (e.g. "E1M1") from the given WAD.
     */
    public void loadMap(Wad w, String mapName) {
        int mapIdx = w.findLump(mapName);
        if (mapIdx < 0) {
            throw new RuntimeException("map " + mapName + " not in wad");
        }
        loadThings  (w, mapIdx + 1);
        loadLineDefs(w, mapIdx + 2);
        loadSideDefs(w, mapIdx + 3);
        loadVertexes(w, mapIdx + 4);
        loadSegs    (w, mapIdx + 5);
        loadSSectors(w, mapIdx + 6);
        loadNodes   (w, mapIdx + 7);
        loadSectors (w, mapIdx + 8);
    }

    private void loadVertexes(Wad w, int li) {
        if (!w.lumpName(li).equals("VERTEXES")) {
            throw new RuntimeException("expected VERTEXES at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 4;
        numVerts = n;
        vertX = new short[n];
        vertY = new short[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 4;
            vertX[i] = (short) Wad.readInt16LE(b, o);
            vertY[i] = (short) Wad.readInt16LE(b, o + 2);
        }
    }

    private void loadLineDefs(Wad w, int li) {
        if (!w.lumpName(li).equals("LINEDEFS")) {
            throw new RuntimeException("expected LINEDEFS at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 14;
        numLines = n;
        lineV1 = new int[n];
        lineV2 = new int[n];
        lineFlags = new int[n];
        lineSpecial = new int[n];
        lineTag = new int[n];
        lineSideFront = new int[n];
        lineSideBack = new int[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 14;
            lineV1[i]      = Wad.readUInt16LE(b, o);
            lineV2[i]      = Wad.readUInt16LE(b, o + 2);
            lineFlags[i]   = Wad.readUInt16LE(b, o + 4);
            lineSpecial[i] = Wad.readUInt16LE(b, o + 6);
            lineTag[i]     = Wad.readUInt16LE(b, o + 8);
            int front      = Wad.readUInt16LE(b, o + 10);
            int back       = Wad.readUInt16LE(b, o + 12);
            lineSideFront[i] = front == 0xFFFF ? -1 : front;
            lineSideBack[i]  = back  == 0xFFFF ? -1 : back;
        }
    }

    private void loadSideDefs(Wad w, int li) {
        if (!w.lumpName(li).equals("SIDEDEFS")) {
            throw new RuntimeException("expected SIDEDEFS at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 30;
        numSides = n;
        sideXOff = new short[n];
        sideYOff = new short[n];
        sideTexTop = new String[n];
        sideTexBot = new String[n];
        sideTexMid = new String[n];
        sideSector = new int[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 30;
            sideXOff[i] = (short) Wad.readInt16LE(b, o);
            sideYOff[i] = (short) Wad.readInt16LE(b, o + 2);
            sideTexTop[i] = readTexName(b, o + 4);
            sideTexBot[i] = readTexName(b, o + 12);
            sideTexMid[i] = readTexName(b, o + 20);
            sideSector[i] = Wad.readUInt16LE(b, o + 28);
        }
    }

    private void loadSectors(Wad w, int li) {
        if (!w.lumpName(li).equals("SECTORS")) {
            throw new RuntimeException("expected SECTORS at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 26;
        numSects = n;
        sectFloorH = new short[n];
        sectCeilH = new short[n];
        sectFloorTex = new String[n];
        sectCeilTex = new String[n];
        sectLight = new int[n];
        sectType = new int[n];
        sectTag = new int[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 26;
            sectFloorH[i]   = (short) Wad.readInt16LE(b, o);
            sectCeilH[i]    = (short) Wad.readInt16LE(b, o + 2);
            sectFloorTex[i] = readTexName(b, o + 4);
            sectCeilTex[i]  = readTexName(b, o + 12);
            sectLight[i]    = Wad.readUInt16LE(b, o + 20);
            sectType[i]     = Wad.readUInt16LE(b, o + 22);
            sectTag[i]      = Wad.readUInt16LE(b, o + 24);
        }
    }

    private void loadThings(Wad w, int li) {
        if (!w.lumpName(li).equals("THINGS")) {
            throw new RuntimeException("expected THINGS at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 10;
        numThings = n;
        thingX = new short[n];
        thingY = new short[n];
        thingAngle = new int[n];
        thingType = new int[n];
        thingFlags = new int[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 10;
            thingX[i]     = (short) Wad.readInt16LE(b, o);
            thingY[i]     = (short) Wad.readInt16LE(b, o + 2);
            thingAngle[i] = Wad.readUInt16LE(b, o + 4);
            thingType[i]  = Wad.readUInt16LE(b, o + 6);
            thingFlags[i] = Wad.readUInt16LE(b, o + 8);
        }
    }

    private void loadSegs(Wad w, int li) {
        if (!w.lumpName(li).equals("SEGS")) {
            throw new RuntimeException("expected SEGS at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 12;
        numSegs = n;
        segV1 = new int[n];
        segV2 = new int[n];
        segAngle = new int[n];
        segLine = new int[n];
        segSide = new int[n];
        segOffset = new int[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 12;
            segV1[i]     = Wad.readUInt16LE(b, o);
            segV2[i]     = Wad.readUInt16LE(b, o + 2);
            segAngle[i]  = Wad.readUInt16LE(b, o + 4);
            segLine[i]   = Wad.readUInt16LE(b, o + 6);
            segSide[i]   = Wad.readUInt16LE(b, o + 8);
            segOffset[i] = (short) Wad.readInt16LE(b, o + 10);
        }
    }

    private void loadSSectors(Wad w, int li) {
        if (!w.lumpName(li).equals("SSECTORS")) {
            throw new RuntimeException("expected SSECTORS at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 4;
        numSubs = n;
        ssecCount = new int[n];
        ssecFirst = new int[n];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 4;
            ssecCount[i] = Wad.readUInt16LE(b, o);
            ssecFirst[i] = Wad.readUInt16LE(b, o + 2);
        }
    }

    private void loadNodes(Wad w, int li) {
        if (!w.lumpName(li).equals("NODES")) {
            throw new RuntimeException("expected NODES at " + li + ", got " + w.lumpName(li));
        }
        int pos = w.lumpPos(li);
        int sz = w.lumpSize(li);
        int n = sz / 28;
        numNodes = n;
        nodeX = new short[n];
        nodeY = new short[n];
        nodeDx = new short[n];
        nodeDy = new short[n];
        nodeChildR = new int[n];
        nodeChildL = new int[n];
        nodeBboxR = new short[n * 4];
        nodeBboxL = new short[n * 4];
        byte[] b = w.rawData();
        for (int i = 0; i < n; i++) {
            int o = pos + i * 28;
            nodeX[i]  = (short) Wad.readInt16LE(b, o);
            nodeY[i]  = (short) Wad.readInt16LE(b, o + 2);
            nodeDx[i] = (short) Wad.readInt16LE(b, o + 4);
            nodeDy[i] = (short) Wad.readInt16LE(b, o + 6);
            // bbox right: top, bot, left, right (i16) at offsets +8..+15
            for (int k = 0; k < 4; k++) {
                nodeBboxR[i * 4 + k] = (short) Wad.readInt16LE(b, o + 8 + k * 2);
            }
            // bbox left: top, bot, left, right at +16..+23
            for (int k = 0; k < 4; k++) {
                nodeBboxL[i * 4 + k] = (short) Wad.readInt16LE(b, o + 16 + k * 2);
            }
            nodeChildR[i] = Wad.readUInt16LE(b, o + 24);
            nodeChildL[i] = Wad.readUInt16LE(b, o + 26);
        }
    }

    private static String readTexName(byte[] b, int o) {
        int n = 0;
        while (n < 8 && b[o + n] != 0) {
            n++;
        }
        return new String(b, o, n);
    }

    /** True if a node child reference is a subsector leaf (high bit set). */
    public static boolean isSubsectorRef(int child) {
        return (child & 0x8000) != 0;
    }

    public static int subsectorIndex(int child) {
        return child & 0x7FFF;
    }
}
