package r;

import m.Fixed;
import m.Tables;
import p.MapData;
import p.Player;

/**
 * Doom-style BSP renderer. This is a simplified but faithful version of
 * Mocha Doom's R_RenderBSPNode / R_AddLine / R_StoreWallRange pipeline:
 *
 *   1. drawBackground()    — fill ceiling and floor with solid colours
 *   2. clearClips()        — reset per-column ceiling/floor clip lists
 *   3. renderNode(numNodes-1)
 *        - traverse BSP from root, front-to-back relative to view point
 *        - leaves are subsectors; for each subsector visit its segs
 *        - each seg is clipped to view frustum and rendered as a vertical
 *          wall strip with simple distance-shading
 *   4. flushWalls()        — drawWalls already happens in-loop
 *
 * Texture mapping, sprite rendering, and visplane (textured floor/ceiling)
 * support are deferred — once this skeleton runs, layers can be added on
 * top of the existing pipeline without restructuring.
 *
 * View math:
 *   The view space is rotated so the camera looks down +x. Then
 *     screenX = halfW + (perpY * projDist) / alongX
 *   with alongX > 0 for points in front of the camera.
 *
 *   Doom uses BAM angles. tan(FOV/2)=halfW/projDist; we precompute projDist
 *   in pixels.
 */
public final class Renderer {
    private final int width;
    private final int height;
    private final int halfW;
    private final int halfH;
    public final int[] frame;
    private final MapData map;

    /** projection distance in pixels (halfW / tan(FOV/2)). */
    private final int projDist;
    /** tan(FOV/2), Q16.16 */
    private final int tanHalfFov;

    /** column-level "drawn solid" flag. If solidCol[x]==true, column already filled. */
    private final boolean[] solidCol;
    /** count of remaining open columns; lets us bail out of the BSP early once full */
    private int openCols;

    /** view variables, set per-frame */
    private int viewX, viewY, viewZ, viewAngle;
    private int viewSin, viewCos;

    /** debug counters (J2SE-side only) */
    public int dbgSubsectorsVisited;
    public int dbgSegsVisited;
    public int dbgSegsDrawn;

    /** FOV is 90 degrees nominal in Doom, but renders look correct at ~60 too. We pick 60. */
    private static final int FOV_BAM = 0x2AAAAAAA; // 60 deg as BAM

    public Renderer(int w, int h, int[] frame, MapData map) {
        this.width = w;
        this.height = h;
        this.halfW = w / 2;
        this.halfH = h / 2;
        this.frame = frame;
        this.map = map;
        this.solidCol = new boolean[w];
        // projDist = halfW / tan(FOV/2)
        int halfFov = FOV_BAM >>> 1;
        int t = Tables.finetangent[((halfFov >>> Tables.ANGLETOFINESHIFT) + Tables.FINEANGLES / 4)
                & (Tables.FINEANGLES / 2 - 1)];
        if (t <= 0) {
            t = Fixed.FRACUNIT;
        }
        this.tanHalfFov = t;
        this.projDist = (int) (((long) halfW << 16) / t);
    }

    public void render(Player p) {
        this.viewX = p.x;
        this.viewY = p.y;
        this.viewZ = p.viewZ;
        this.viewAngle = p.angle;
        this.viewSin = Tables.sin(viewAngle);
        this.viewCos = Tables.cos(viewAngle);
        this.dbgSubsectorsVisited = 0;
        this.dbgSegsVisited = 0;
        this.dbgSegsDrawn = 0;

        drawBackground();
        clearClips();
        renderNode(map.numNodes - 1);
    }

    private void drawBackground() {
        // sky-ish ceiling (dark), brown-ish floor
        int ceil = 0xff202028;
        int floor = 0xff444038;
        int half = halfH;
        int total = width * height;
        for (int i = 0; i < total; i++) {
            frame[i] = (i / width) < half ? ceil : floor;
        }
    }

    private void clearClips() {
        for (int x = 0; x < width; x++) {
            solidCol[x] = false;
        }
        openCols = width;
    }

    /** R_RenderBSPNode. Walks the BSP recursively (depth ~16 on Doom maps, safe stack). */
    private void renderNode(int nodeIdx) {
        if (openCols == 0) return;
        if (MapData.isSubsectorRef(nodeIdx)) {
            renderSubsector(MapData.subsectorIndex(nodeIdx));
            return;
        }
        int side = pointOnSide(viewX, viewY, nodeIdx);
        if (side == 0) {
            renderNode(map.nodeChildR[nodeIdx]);
            // TODO: bbox cull for back side
            renderNode(map.nodeChildL[nodeIdx]);
        } else {
            renderNode(map.nodeChildL[nodeIdx]);
            renderNode(map.nodeChildR[nodeIdx]);
        }
    }

    /**
     * Returns 0 if the point is on the front side of node's partition line,
     * 1 if on the back. Mirrors R_PointOnSide in Mocha Doom.
     */
    private int pointOnSide(int px, int py, int nodeIdx) {
        // node has partition line at (x,y) with direction (dx,dy), in i16 map coords
        int nx = (int) map.nodeX[nodeIdx];
        int ny = (int) map.nodeY[nodeIdx];
        int ndx = (int) map.nodeDx[nodeIdx];
        int ndy = (int) map.nodeDy[nodeIdx];
        // px/py are Q16.16 fixed; convert to map units for the side test
        int pxm = px >> Fixed.FRACBITS;
        int pym = py >> Fixed.FRACBITS;
        // cross product
        long dx = pxm - nx;
        long dy = pym - ny;
        long cross = dx * ndy - dy * ndx;
        return cross < 0 ? 0 : 1;
    }

    private void renderSubsector(int sub) {
        dbgSubsectorsVisited++;
        int first = map.ssecFirst[sub];
        int count = map.ssecCount[sub];
        for (int i = 0; i < count; i++) {
            dbgSegsVisited++;
            renderSeg(first + i);
        }
    }

    /**
     * Project a seg's two endpoints to camera space, clip to near plane,
     * project to screen x columns, and draw a vertical wall slab.
     */
    private void renderSeg(int seg) {
        int v1 = map.segV1[seg];
        int v2 = map.segV2[seg];
        int line = map.segLine[seg];
        int sideNo = map.segSide[seg];
        int sideIdx = sideNo == 0 ? map.lineSideFront[line] : map.lineSideBack[line];
        if (sideIdx < 0) {
            return;
        }
        int frontSector = map.sideSector[sideIdx];
        int frontFloor = map.sectFloorH[frontSector];
        int frontCeil = map.sectCeilH[frontSector];

        int x1m = map.vertX[v1];
        int y1m = map.vertY[v1];
        int x2m = map.vertX[v2];
        int y2m = map.vertY[v2];

        // Translate to view-relative
        int rx1 = (x1m << 16) - viewX;
        int ry1 = (y1m << 16) - viewY;
        int rx2 = (x2m << 16) - viewX;
        int ry2 = (y2m << 16) - viewY;

        // Rotate world point into view space:
        //   along (depth) = rx*cos(theta) + ry*sin(theta)
        //   perp  (right) = rx*sin(theta) - ry*cos(theta)
        // (view-forward = (cos,sin), view-right = (sin,-cos) -- 90° CW of forward)
        int along1 = Fixed.mul(rx1,  viewCos) + Fixed.mul(ry1,  viewSin);
        int perp1  = Fixed.mul(rx1,  viewSin) - Fixed.mul(ry1,  viewCos);
        int along2 = Fixed.mul(rx2,  viewCos) + Fixed.mul(ry2,  viewSin);
        int perp2  = Fixed.mul(rx2,  viewSin) - Fixed.mul(ry2,  viewCos);

        // Both endpoints behind camera? skip
        if (along1 <= 0 && along2 <= 0) {
            return;
        }

        // Clip to near plane (~4 map units in front; matches Doom)
        int near = 4 * Fixed.FRACUNIT;
        if (along1 < near) {
            int t = Fixed.div(near - along1, along2 - along1);
            perp1  += Fixed.mul(perp2  - perp1,  t);
            along1 = near;
        }
        if (along2 < near) {
            int t = Fixed.div(near - along2, along1 - along2);
            perp2  += Fixed.mul(perp1  - perp2,  t);
            along2 = near;
        }

        // Frustum clipping in view space.
        //   left frustum line:  perp = -along * tanHalfFov   => signed dist  c = perp + along*tan
        //   right frustum line: perp =  along * tanHalfFov   => signed dist  c = perp - along*tan
        // Points with c<0 are outside left; c>0 are outside right. We need
        // both endpoints to end up with c1Left >= 0 and c2Left >= 0 (inside
        // left frustum) and c1Right <= 0, c2Right <= 0 (inside right).
        // Returns false if seg fully outside.
        long tan = tanHalfFov;
        // --- LEFT clip ---
        long c1 = (long) perp1 + (long) Fixed.mul((int) tan, along1);
        long c2 = (long) perp2 + (long) Fixed.mul((int) tan, along2);
        if (c1 < 0 && c2 < 0) {
            return;
        }
        if (c1 < 0) {
            // first endpoint outside left, clip
            long denom = c2 - c1;
            int t = (int) (((-c1) << 16) / denom);
            along1 = along1 + Fixed.mul(along2 - along1, t);
            perp1  = perp1  + Fixed.mul(perp2  - perp1,  t);
        } else if (c2 < 0) {
            long denom = c1 - c2;
            int t = (int) (((-c2) << 16) / denom);
            along2 = along2 + Fixed.mul(along1 - along2, t);
            perp2  = perp2  + Fixed.mul(perp1  - perp2,  t);
        }
        // --- RIGHT clip ---
        long d1 = (long) perp1 - (long) Fixed.mul((int) tan, along1);
        long d2 = (long) perp2 - (long) Fixed.mul((int) tan, along2);
        if (d1 > 0 && d2 > 0) {
            return;
        }
        if (d1 > 0) {
            long denom = d1 - d2;
            int t = (int) ((d1 << 16) / denom);
            along1 = along1 + Fixed.mul(along2 - along1, t);
            perp1  = perp1  + Fixed.mul(perp2  - perp1,  t);
        } else if (d2 > 0) {
            long denom = d2 - d1;
            int t = (int) ((d2 << 16) / denom);
            along2 = along2 + Fixed.mul(along1 - along2, t);
            perp2  = perp2  + Fixed.mul(perp1  - perp2,  t);
        }
        if (along1 < near) along1 = near;
        if (along2 < near) along2 = near;

        // Project to screen
        int sx1 = halfW + (int) (((long) perp1 * projDist) / along1);
        int sx2 = halfW + (int) (((long) perp2 * projDist) / along2);

        // Doom segs are oriented; reject backfacing
        if (sx1 >= sx2) {
            return;
        }
        dbgSegsDrawn++;
        // Only solid (one-sided) walls block columns. Two-sided walls are
        // portals and need split top/bottom rendering — TODO.
        boolean solid = map.lineSideBack[line] < 0;
        // Off-screen culling
        if (sx2 <= 0 || sx1 >= width) {
            return;
        }
        // Clamp
        int xStart = sx1 < 0 ? 0 : sx1;
        int xEnd   = sx2 > width ? width : sx2;

        // Wall heights based on sector floor/ceiling relative to viewZ
        // top of wall at y_screen = halfH - (ceilH - viewZ/FRAC) * projDist / along
        int ceilZ = frontCeil * Fixed.FRACUNIT - viewZ;
        int floorZ = viewZ - frontFloor * Fixed.FRACUNIT;

        // Interpolate along1..along2 linearly across x columns
        for (int x = xStart; x < xEnd; x++) {
            // t in [0,1]
            int span = sx2 - sx1;
            int t = ((x - sx1) << 16) / span;
            // 1/along is what we want, but linear-in-x is 1/(perspective-corrected)
            int oneOverAlong = Fixed.div(Fixed.FRACUNIT, along1)
                    + Fixed.mul(t, Fixed.div(Fixed.FRACUNIT, along2)
                                     - Fixed.div(Fixed.FRACUNIT, along1));
            if (oneOverAlong <= 0) {
                continue;
            }
            int topY = halfH - (int) (((long) ceilZ * projDist * oneOverAlong) >> 32);
            int botY = halfH + (int) (((long) floorZ * projDist * oneOverAlong) >> 32);
            if (topY < 0) topY = 0;
            if (botY > height) botY = height;
            if (topY >= botY) continue;
            // shade: simple distance fog from oneOverAlong; oneOverAlong is
            // Q16.16 with value FRACUNIT/dist_world. Brighter when bigger.
            int shade = 60 + (oneOverAlong >> 5);
            if (shade < 40) shade = 40;
            if (shade > 220) shade = 220;
            // side darkening (Doom: lit-by-X walls brighter than lit-by-Y)
            // approximate using line orientation: if line dx is dominant, darker
            // For simplicity, alternate by seg side.
            int color = makeWallColor(sideIdx, shade, sideNo == 1);
            if (solidCol[x]) {
                continue;
            }
            int off = topY * width + x;
            int step = width;
            for (int y = topY; y < botY; y++) {
                frame[off] = color;
                off += step;
            }
            if (solid) {
                solidCol[x] = true;
                openCols--;
            }
        }
    }

    private static int makeWallColor(int sideIdx, int shade, boolean back) {
        // synthesize a colour from the sidedef index so different walls differ
        int hue = (sideIdx * 1664525 + 1013904223) & 0x7FFFFFFF;
        int r = ((hue       ) & 0xff);
        int g = ((hue >>>  8) & 0xff);
        int b = ((hue >>> 16) & 0xff);
        // average toward a tech-base brown
        r = (r + 128 + 100) / 3;
        g = (g + 100 +  80) / 3;
        b = (b +  80 +  60) / 3;
        r = (r * shade) >> 7;
        g = (g * shade) >> 7;
        b = (b * shade) >> 7;
        if (back) {
            r = (r * 7) >> 3;
            g = (g * 7) >> 3;
            b = (b * 7) >> 3;
        }
        if (r > 255) r = 255;
        if (g > 255) g = 255;
        if (b > 255) b = 255;
        return 0xff000000 | (r << 16) | (g << 8) | b;
    }
}
