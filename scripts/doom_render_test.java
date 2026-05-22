import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import javax.imageio.ImageIO;
import p.MapData;
import p.Player;
import r.Renderer;
import wad.Wad;

/**
 * Loads doom1.wad, picks E1M1, spawns player at player-1-start, renders one
 * frame to a PNG. Lets me iterate on the renderer without touching the J2ME
 * MIDP layer at all.
 */
public final class doom_render_test {
    public static void main(String[] args) throws Exception {
        String wadPath = args.length > 0 ? args[0] : "/home/ubuntu/wads/doom1.wad";
        String mapName = args.length > 1 ? args[1] : "E1M1";

        FileInputStream fin = new FileInputStream(wadPath);
        Wad w = new Wad(fin);
        fin.close();

        MapData m = new MapData();
        m.loadMap(w, mapName);

        // find player-1 spawn (thing type 1)
        int spawnX = 0, spawnY = 0, spawnAngle = 0;
        for (int i = 0; i < m.numThings; i++) {
            if (m.thingType[i] == 1) {
                spawnX = m.thingX[i];
                spawnY = m.thingY[i];
                spawnAngle = m.thingAngle[i];
                break;
            }
        }

        // find the sector that contains the spawn by BSP traversal
        int sect = sectorAt(m, spawnX, spawnY);
        int floorH = m.sectFloorH[sect];

        Player p = new Player();
        p.spawnAt(spawnX, spawnY, spawnAngle, floorH);
        System.out.println("spawn at (" + spawnX + ", " + spawnY + ") sector " + sect
                + " floorH=" + floorH + " ceilH=" + m.sectCeilH[sect]
                + " viewZ_world=" + (p.viewZ >> 16));

        int W = 240, H = 200;
        int[] frame = new int[W * H];
        Renderer r = new Renderer(W, H, frame, m);
        r.render(p);
        System.out.println("subsectors=" + r.dbgSubsectorsVisited
                + " segs=" + r.dbgSegsVisited
                + " drawn=" + r.dbgSegsDrawn);
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, W, H, frame, 0, W);
        File out = new File("build/" + mapName + "_view.png");
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);

        // also render a top-down map for sanity
        renderTopDown(m, p);
    }

    /** Walk the BSP tree to find the subsector / sector at the given world point. */
    private static int sectorAt(MapData m, int x, int y) {
        int node = m.numNodes - 1;
        while (!MapData.isSubsectorRef(node)) {
            // R_PointOnSide
            int nx = m.nodeX[node];
            int ny = m.nodeY[node];
            int ndx = m.nodeDx[node];
            int ndy = m.nodeDy[node];
            long cross = (long) (x - nx) * ndy - (long) (y - ny) * ndx;
            node = cross < 0 ? m.nodeChildR[node] : m.nodeChildL[node];
        }
        int sub = MapData.subsectorIndex(node);
        // pick first seg's sector
        int seg0 = m.ssecFirst[sub];
        int line = m.segLine[seg0];
        int sideIdx = m.segSide[seg0] == 0 ? m.lineSideFront[line] : m.lineSideBack[line];
        return m.sideSector[sideIdx];
    }

    /** Top-down map dump as a 512x512 PNG. */
    private static void renderTopDown(MapData m, Player p) throws Exception {
        int W = 512, H = 512;
        int[] frame = new int[W * H];
        for (int i = 0; i < frame.length; i++) frame[i] = 0xff101010;

        // find map bounds
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (int i = 0; i < m.numVerts; i++) {
            int x = m.vertX[i], y = m.vertY[i];
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
        int rangeX = maxX - minX;
        int rangeY = maxY - minY;
        int range = Math.max(rangeX, rangeY);
        // padding
        int pad = 20;
        // draw linedefs
        for (int i = 0; i < m.numLines; i++) {
            int v1 = m.lineV1[i];
            int v2 = m.lineV2[i];
            int x1 = (m.vertX[v1] - minX) * (W - 2 * pad) / range + pad;
            int y1 = H - 1 - ((m.vertY[v1] - minY) * (H - 2 * pad) / range + pad);
            int x2 = (m.vertX[v2] - minX) * (W - 2 * pad) / range + pad;
            int y2 = H - 1 - ((m.vertY[v2] - minY) * (H - 2 * pad) / range + pad);
            int color = m.lineSideBack[i] < 0 ? 0xffe0e0e0 : 0xff606060;
            line(frame, W, H, x1, y1, x2, y2, color);
        }
        // player as red plus
        int px = ((p.x >> 16) - minX) * (W - 2 * pad) / range + pad;
        int py = H - 1 - (((p.y >> 16) - minY) * (H - 2 * pad) / range + pad);
        for (int d = -3; d <= 3; d++) {
            put(frame, W, H, px + d, py, 0xffff4040);
            put(frame, W, H, px, py + d, 0xffff4040);
        }
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, W, H, frame, 0, W);
        File out = new File("build/automap.png");
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
    }

    private static void put(int[] f, int W, int H, int x, int y, int c) {
        if (x < 0 || x >= W || y < 0 || y >= H) return;
        f[y * W + x] = c;
    }

    private static void line(int[] f, int W, int H, int x0, int y0, int x1, int y1, int c) {
        int dx = Math.abs(x1 - x0), sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0), sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true) {
            put(f, W, H, x0, y0, c);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }
}
