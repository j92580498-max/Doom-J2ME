package doom;

/**
 * Wolfenstein-style raycaster with Doom-flavoured colour palette.
 *
 * Walls are rendered as vertical column slabs into an int[] pixel buffer.
 * Sprites (pickups, enemies) are billboarded after the wall pass and
 * occluded with a per-column wall-distance buffer.
 *
 * The renderer was tuned for the Sony Ericsson S500i (Java Platform 8,
 * 240x320, MIDP 2.0). To save CPU, the world is raycast at 120 columns
 * and each wall slice is drawn twice horizontally; sprite scaling and
 * shading use integer math throughout.
 */
public final class Engine {

    private static final int FOV = Trig.ANGLE_60;
    private static final int RAYS = 120;
    private static final int WALL_HEIGHT = 96;

    private static final int CEIL_COLOR = 0x222226;
    private static final int FLOOR_COLOR = 0x554433;

    private final int width;
    private final int height;
    private final int[] frame;
    private final World world;

    private final int[] wallDist;
    private final int[] wallTexX;
    private final int[] wallSide;
    private final int[] wallType;

    private final Textures textures;

    public Engine(int width, int height, int[] frame, World world) {
        this.width = width;
        this.height = height;
        this.frame = frame;
        this.world = world;
        this.wallDist = new int[width];
        this.wallTexX = new int[width];
        this.wallSide = new int[width];
        this.wallType = new int[width];
        this.textures = Textures.instance();
    }

    public void render(Player p) {
        drawBackground(p);
        castWalls(p);
        drawSprites(p);
        drawWeapon(p);
        drawDamageFlash(p);
    }

    private void drawBackground(Player p) {
        int half = height / 2;
        int ceil = CEIL_COLOR;
        int floor = FLOOR_COLOR;
        for (int y = 0; y < half; y++) {
            // ceiling: dark at top of view, brighter at horizon
            int shade = 40 + (y * 72) / half;
            int c = applyShade(ceil, shade);
            int off = y * width;
            for (int x = 0; x < width; x++) {
                frame[off + x] = c;
            }
        }
        for (int y = half; y < height; y++) {
            // floor: dark at horizon, brighter near player
            int shade = 40 + ((y - half) * 80) / half;
            int c = applyShade(floor, shade);
            int off = y * width;
            for (int x = 0; x < width; x++) {
                frame[off + x] = c;
            }
        }
    }

    private void castWalls(Player p) {
        int rayCount = RAYS;
        int colWidth = width / rayCount;
        int wallH = WALL_HEIGHT;
        int halfH = height / 2;

        int startAngle = p.angle - FOV / 2;
        int angleStep = FOV / rayCount;

        for (int r = 0; r < rayCount; r++) {
            int rayAngle = Trig.normalize(startAngle + r * angleStep);
            long[] hit = castRay(p.x, p.y, rayAngle);
            int dist = (int) hit[0];
            int tx = (int) hit[1];
            int side = (int) hit[2];
            int wallId = (int) hit[3];
            int texU = (int) hit[4];

            int cosDelta = Trig.cos(rayAngle - p.angle);
            int corrected = Trig.mul(dist, cosDelta);
            if (corrected < World.TILE / 16) {
                corrected = World.TILE / 16;
            }

            int lineHeightFx = (int) (((long) wallH * World.TILE * 4) / corrected);
            int lineHeight = lineHeightFx;
            if (lineHeight < 1) {
                lineHeight = 1;
            }
            if (lineHeight > height * 3) {
                lineHeight = height * 3;
            }
            int drawStart = halfH - lineHeight / 2;
            int drawEnd = halfH + lineHeight / 2;

            int shade = 120 - (corrected >> 13);
            if (side == 1) {
                shade -= 20;
            }
            if (shade < 40) {
                shade = 40;
            }
            if (shade > 128) {
                shade = 128;
            }

            int colStart = r * colWidth;
            for (int dx2 = 0; dx2 < colWidth; dx2++) {
                int x = colStart + dx2;
                drawWallColumn(x, drawStart, drawEnd, lineHeight, wallId, texU, shade);
                wallDist[x] = corrected;
                wallTexX[x] = texU;
                wallSide[x] = side;
                wallType[x] = wallId;
            }
            tx++;
        }
    }

    private void drawWallColumn(int x, int drawStart, int drawEnd, int lineHeight,
                                int wallId, int texU, int shade) {
        int tex = wallId;
        if (tex < 1) {
            tex = 1;
        }
        if (tex > 4) {
            tex = 4;
        }
        int[] pal = textures.wallTexture(tex);
        int texSize = Textures.TEX_SIZE;
        int top = drawStart < 0 ? 0 : drawStart;
        int bot = drawEnd > height ? height : drawEnd;
        if (lineHeight <= 0) {
            return;
        }
        int stepFx = (texSize * 65536) / lineHeight;
        int texPosFx = (top - (drawStart)) * stepFx;
        for (int y = top; y < bot; y++) {
            int v = (texPosFx >> 16) & (texSize - 1);
            int c = pal[v * texSize + (texU & (texSize - 1))];
            frame[y * width + x] = applyShade(c, shade);
            texPosFx += stepFx;
        }
    }

    /** Returns [dist, _, side, wallId, texU]. dist is in fixed-point world units. */
    private long[] castRay(int px, int py, int rayAngle) {
        int cosA = Trig.cos(rayAngle);
        int sinA = Trig.sin(rayAngle);

        int tileX = px / World.TILE;
        int tileY = py / World.TILE;

        int stepX = cosA >= 0 ? 1 : -1;
        int stepY = sinA >= 0 ? 1 : -1;

        // distances to next tile boundary; expressed in t along the ray.
        int absCos = cosA >= 0 ? cosA : -cosA;
        int absSin = sinA >= 0 ? sinA : -sinA;

        long deltaX = absCos == 0 ? Long.MAX_VALUE >> 16 : ((long) World.TILE << 16) / absCos;
        long deltaY = absSin == 0 ? Long.MAX_VALUE >> 16 : ((long) World.TILE << 16) / absSin;

        long tMaxX;
        long tMaxY;
        if (cosA >= 0) {
            tMaxX = ((long) ((tileX + 1) * World.TILE - px) << 16) / (absCos == 0 ? 1 : absCos);
        } else {
            tMaxX = ((long) (px - tileX * World.TILE) << 16) / (absCos == 0 ? 1 : absCos);
        }
        if (sinA >= 0) {
            tMaxY = ((long) ((tileY + 1) * World.TILE - py) << 16) / (absSin == 0 ? 1 : absSin);
        } else {
            tMaxY = ((long) (py - tileY * World.TILE) << 16) / (absSin == 0 ? 1 : absSin);
        }

        int side = 0;
        int wallId = 1;
        long tHit = 0;
        for (int iter = 0; iter < 64; iter++) {
            if (tMaxX < tMaxY) {
                tileX += stepX;
                tHit = tMaxX;
                tMaxX += deltaX;
                side = 0;
            } else {
                tileY += stepY;
                tHit = tMaxY;
                tMaxY += deltaY;
                side = 1;
            }
            byte t = world.tile(tileX, tileY);
            if (t == 0 || t == 5) {
                continue;
            }
            if (t == 4) {
                int op = world.doorOpenness(tileX, tileY);
                if (op >= 80) {
                    continue;
                }
            }
            wallId = t;
            break;
        }

        long dist = tHit;
        int hitX = px + (int) (((long) cosA * dist) >> 16);
        int hitY = py + (int) (((long) sinA * dist) >> 16);
        int texU;
        if (side == 0) {
            texU = hitY & (World.TILE - 1);
        } else {
            texU = hitX & (World.TILE - 1);
        }
        texU = (texU * Textures.TEX_SIZE) / World.TILE;

        long[] out = new long[5];
        out[0] = dist;
        out[1] = 0;
        out[2] = side;
        out[3] = wallId;
        out[4] = texU;
        return out;
    }

    private void drawSprites(Player p) {
        int count = 0;
        if (world.enemies != null) {
            count += world.enemies.length;
        }
        if (world.pickups != null) {
            count += world.pickups.length;
        }
        if (count == 0) {
            return;
        }

        int[] order = new int[count];
        int[] dist = new int[count];
        int[] sx = new int[count];
        int[] sy = new int[count];
        int[] kind = new int[count]; // bit0: 1=enemy 0=pickup, upper bits: type
        int n = 0;

        if (world.enemies != null) {
            for (int i = 0; i < world.enemies.length; i++) {
                Enemy e = world.enemies[i];
                if (e == null || !e.alive) {
                    continue;
                }
                sx[n] = e.x;
                sy[n] = e.y;
                kind[n] = (e.kind << 2) | 1;
                order[n] = n;
                n++;
            }
        }
        if (world.pickups != null) {
            for (int i = 0; i < world.pickups.length; i++) {
                Pickup pk = world.pickups[i];
                if (pk == null || pk.taken) {
                    continue;
                }
                sx[n] = pk.x();
                sy[n] = pk.y();
                kind[n] = (pk.kind << 2);
                order[n] = n;
                n++;
            }
        }

        int cosA = Trig.cos(p.angle);
        int sinA = Trig.sin(p.angle);
        for (int i = 0; i < n; i++) {
            int dx = sx[i] - p.x;
            int dy = sy[i] - p.y;
            int along = Trig.mul(dx, cosA) + Trig.mul(dy, sinA);
            int perp = Trig.mul(dx, -sinA) + Trig.mul(dy, cosA);
            sx[i] = along;
            sy[i] = perp;
            dist[i] = along;
        }

        // simple insertion sort by descending distance
        for (int i = 1; i < n; i++) {
            int j = i;
            while (j > 0 && dist[order[j]] > dist[order[j - 1]]) {
                int tmp = order[j];
                order[j] = order[j - 1];
                order[j - 1] = tmp;
                j--;
            }
        }

        int halfW = width / 2;
        int halfH = height / 2;
        // projection distance in pixels (Q0): d = halfW / tan(FOV/2)
        int projDist = (halfW << 16) / Trig.tan(FOV / 2);
        if (projDist <= 0) {
            projDist = halfW;
        }

        for (int oi = 0; oi < n; oi++) {
            int i = order[oi];
            int along = sx[i];
            int perp = sy[i];
            if (along < World.TILE / 8) {
                continue;
            }
            int screenX = halfW + (int) (((long) perp * projDist) / along);
            int spriteH = (int) (((long) WALL_HEIGHT * World.TILE * 4) / along);
            if (spriteH < 2) {
                continue;
            }
            int spriteW = spriteH;
            int sxStart = screenX - spriteW / 2;
            int syStart = halfH - spriteH / 2;
            int isEnemy = kind[i] & 1;
            int subtype = kind[i] >> 2;
            int[] sprite = isEnemy != 0
                    ? textures.enemySprite(subtype)
                    : textures.pickupSprite(subtype);
            int shade = 120 - (along >> 13);
            if (shade < 50) {
                shade = 50;
            }
            if (shade > 128) {
                shade = 128;
            }
            blitSprite(sprite, Textures.TEX_SIZE, sxStart, syStart, spriteW, spriteH, along, shade);
        }
    }

    private void blitSprite(int[] sprite, int src, int sxStart, int syStart, int sw, int sh,
                            int along, int shade) {
        int xStart = sxStart < 0 ? 0 : sxStart;
        int yStart = syStart < 0 ? 0 : syStart;
        int xEnd = sxStart + sw;
        if (xEnd > width) {
            xEnd = width;
        }
        int yEnd = syStart + sh;
        if (yEnd > height) {
            yEnd = height;
        }
        int stepX = (src * 65536) / sw;
        int stepY = (src * 65536) / sh;
        for (int x = xStart; x < xEnd; x++) {
            if (wallDist[x] < along) {
                continue;
            }
            int u = ((x - sxStart) * stepX) >> 16;
            if (u < 0 || u >= src) {
                continue;
            }
            int uOff = u;
            for (int y = yStart; y < yEnd; y++) {
                int v = ((y - syStart) * stepY) >> 16;
                int c = sprite[v * src + uOff];
                if ((c & 0xFF000000) == 0) {
                    continue;
                }
                frame[y * width + x] = applyShade(c, shade);
            }
        }
    }

    private void drawWeapon(Player p) {
        int[] gun = textures.weapon();
        int gunSize = Textures.GUN_SIZE;
        int dstW = width / 2;
        int dstH = dstW;
        int x0 = (width - dstW) / 2;
        int y0 = height - dstH;
        // mild head-bob using our fixed-point sine table
        long t = System.currentTimeMillis() >> 5; // ~30 Hz
        int bob = (Trig.sin((int) (t & (Trig.ANGLE_TABLE - 1))) * 4) >> 16;
        y0 += bob;
        int stepX = (gunSize * 65536) / dstW;
        int stepY = (gunSize * 65536) / dstH;
        boolean muzzle = p.muzzleMs > 0;
        for (int y = 0; y < dstH; y++) {
            int dy = y0 + y;
            if (dy < 0 || dy >= height) {
                continue;
            }
            int v = (y * stepY) >> 16;
            for (int x = 0; x < dstW; x++) {
                int dx = x0 + x;
                if (dx < 0 || dx >= width) {
                    continue;
                }
                int u = (x * stepX) >> 16;
                int c = gun[v * gunSize + u];
                if ((c & 0xFF000000) == 0) {
                    continue;
                }
                if (muzzle && y < gunSize / 4 && Math.abs(u - gunSize / 2) < gunSize / 6) {
                    c = 0xFFFFE066;
                }
                frame[dy * width + dx] = c;
            }
        }
    }

    private void drawDamageFlash(Player p) {
        if (p.painFlashMs > 0) {
            int alpha = p.painFlashMs;
            if (alpha > 200) {
                alpha = 200;
            }
            blend(0xCC0000, alpha / 4);
        } else if (p.pickupFlashMs > 0) {
            blend(0xFFCC44, p.pickupFlashMs / 6);
        }
    }

    private void blend(int color, int strength) {
        if (strength <= 0) {
            return;
        }
        if (strength > 64) {
            strength = 64;
        }
        int inv = 64 - strength;
        int cr = (color >> 16) & 0xFF;
        int cg = (color >> 8) & 0xFF;
        int cb = color & 0xFF;
        for (int i = 0; i < frame.length; i++) {
            int p = frame[i];
            int r = (((p >> 16) & 0xFF) * inv + cr * strength) >> 6;
            int g = (((p >> 8) & 0xFF) * inv + cg * strength) >> 6;
            int b = ((p & 0xFF) * inv + cb * strength) >> 6;
            frame[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    static int applyShade(int color, int shade) {
        int r = ((color >> 16) & 0xFF) * shade >> 7;
        int g = ((color >> 8) & 0xFF) * shade >> 7;
        int b = (color & 0xFF) * shade >> 7;
        if (r > 255) r = 255;
        if (g > 255) g = 255;
        if (b > 255) b = 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
