package doom;

/**
 * Procedural textures and sprites.
 *
 * Generating textures in code keeps the JAR small and avoids any PNG decode
 * cost on phones with weak Image I/O. The textures are deliberately tiny
 * (32x32) so the Q16 texture step in the renderer is cheap.
 */
public final class Textures {

    public static final int TEX_SIZE = 32;
    public static final int GUN_SIZE = 64;

    private static Textures INSTANCE;

    public static Textures instance() {
        if (INSTANCE == null) {
            INSTANCE = new Textures();
        }
        return INSTANCE;
    }

    private final int[][] walls = new int[5][];
    private final int[][] enemies = new int[2][];
    private final int[][] pickups = new int[3][];
    private int[] weapon;

    private Textures() {
        walls[1] = buildTechBase();
        walls[2] = buildBrown();
        walls[3] = buildComputer();
        walls[4] = buildDoor();
        enemies[0] = buildZombie();
        enemies[1] = buildImp();
        pickups[0] = buildHealth();
        pickups[1] = buildAmmo();
        pickups[2] = buildArmor();
        weapon = buildPistol();
    }

    public int[] wallTexture(int id) {
        if (id < 1 || id >= walls.length || walls[id] == null) {
            return walls[1];
        }
        return walls[id];
    }

    public int[] enemySprite(int kind) {
        if (kind < 0 || kind >= enemies.length) {
            kind = 0;
        }
        return enemies[kind];
    }

    public int[] pickupSprite(int kind) {
        if (kind < 0 || kind >= pickups.length) {
            kind = 0;
        }
        return pickups[kind];
    }

    public int[] weapon() {
        return weapon;
    }

    /** Doom-style tech base wall: grey panels with bolts. */
    private int[] buildTechBase() {
        int[] t = new int[TEX_SIZE * TEX_SIZE];
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int base = 80 + ((x + y) & 1) * 8;
                int r = base + 4;
                int g = base + 6;
                int b = base + 12;
                if (y == 0 || y == TEX_SIZE / 2) {
                    r = 30; g = 30; b = 40;
                }
                if (y == TEX_SIZE - 1) {
                    r = 20; g = 20; b = 30;
                }
                if ((x == 2 || x == TEX_SIZE - 3) && (y == 4 || y == TEX_SIZE - 5)) {
                    r = 200; g = 200; b = 210;
                }
                if (((x + y * 3) % 17) == 0) {
                    r -= 20; g -= 20; b -= 20;
                }
                t[y * TEX_SIZE + x] = pack(r, g, b);
            }
        }
        return t;
    }

    /** Brown rocky wall. */
    private int[] buildBrown() {
        int[] t = new int[TEX_SIZE * TEX_SIZE];
        long seed = 0x12345L;
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                int n = (int) ((seed >>> 56) & 0x3F);
                int r = 100 + n;
                int g = 60 + n / 2;
                int b = 30 + n / 3;
                t[y * TEX_SIZE + x] = pack(r, g, b);
            }
        }
        return t;
    }

    /** Computer wall texture with red 'screens'. */
    private int[] buildComputer() {
        int[] t = new int[TEX_SIZE * TEX_SIZE];
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int r = 40, g = 50, b = 70;
                int cx = x % 8;
                int cy = y % 8;
                if (cx > 1 && cx < 7 && cy > 1 && cy < 7) {
                    int v = ((x * 37 + y * 91) & 0x3F);
                    r = 180 + v / 4; g = 30 + v / 2; b = 30;
                }
                if (cx == 0 || cy == 0) {
                    r = 20; g = 24; b = 30;
                }
                t[y * TEX_SIZE + x] = pack(r, g, b);
            }
        }
        return t;
    }

    /** Door texture: dark with metal bands. */
    private int[] buildDoor() {
        int[] t = new int[TEX_SIZE * TEX_SIZE];
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int r = 70, g = 55, b = 30;
                if ((y & 7) == 0) {
                    r = 30; g = 25; b = 15;
                }
                if (x == 0 || x == TEX_SIZE - 1) {
                    r = 30; g = 25; b = 15;
                }
                if (y > TEX_SIZE / 3 && y < TEX_SIZE / 3 + 4 && x > TEX_SIZE / 2 - 4 && x < TEX_SIZE / 2 + 4) {
                    r = 220; g = 220; b = 30;
                }
                t[y * TEX_SIZE + x] = pack(r, g, b);
            }
        }
        return t;
    }

    private int[] buildZombie() {
        int[] s = new int[TEX_SIZE * TEX_SIZE];
        int cx = TEX_SIZE / 2;
        int top = 4;
        int bottom = TEX_SIZE - 2;
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int idx = y * TEX_SIZE + x;
                int dx = x - cx;
                if (y < top || y > bottom) {
                    continue;
                }
                if (y < 11) {
                    // head: brown
                    if (dx * dx + (y - 8) * (y - 8) < 16) {
                        s[idx] = 0xFFCEA888;
                    }
                    if ((y == 7 || y == 8) && (dx == -2 || dx == 2)) {
                        s[idx] = 0xFF330000;
                    }
                } else if (y < 22) {
                    // torso: olive shirt
                    if (dx >= -7 && dx <= 7) {
                        s[idx] = 0xFF556B2F;
                    }
                    if (y == 14 && (dx == -4 || dx == 4)) {
                        s[idx] = 0xFF222222;
                    }
                    if (y > 14 && y < 18 && dx > 6 && dx < 13) {
                        s[idx] = 0xFF222222; // gun arm
                    }
                } else {
                    // legs: dark pants
                    if (dx >= -6 && dx <= -1) {
                        s[idx] = 0xFF333344;
                    } else if (dx >= 1 && dx <= 6) {
                        s[idx] = 0xFF333344;
                    }
                }
            }
        }
        return s;
    }

    private int[] buildImp() {
        int[] s = new int[TEX_SIZE * TEX_SIZE];
        int cx = TEX_SIZE / 2;
        for (int y = 0; y < TEX_SIZE; y++) {
            for (int x = 0; x < TEX_SIZE; x++) {
                int idx = y * TEX_SIZE + x;
                int dx = x - cx;
                if (y < 4 || y > TEX_SIZE - 2) {
                    continue;
                }
                if (y < 12) {
                    // head with horns
                    if (dx * dx + (y - 8) * (y - 8) < 20) {
                        s[idx] = 0xFF884422;
                    }
                    if ((y == 4 || y == 5) && (dx == -4 || dx == 4)) {
                        s[idx] = 0xFF332211; // horns
                    }
                    if ((y == 7 || y == 8) && (dx == -2 || dx == 2)) {
                        s[idx] = 0xFFFFAA00; // eyes
                    }
                } else if (y < 24) {
                    if (dx >= -9 && dx <= 9) {
                        s[idx] = 0xFFA85A33;
                    }
                    if (y > 13 && y < 17 && (dx >= -13 && dx <= -8)) {
                        s[idx] = 0xFFA85A33;
                    }
                    if (y > 13 && y < 17 && (dx >= 8 && dx <= 13)) {
                        s[idx] = 0xFFA85A33;
                    }
                    if (y == 16 && (dx == -12 || dx == 12)) {
                        s[idx] = 0xFFFF4400; // fireball
                    }
                } else {
                    if (dx >= -7 && dx <= -2) {
                        s[idx] = 0xFF7A3322;
                    } else if (dx >= 2 && dx <= 7) {
                        s[idx] = 0xFF7A3322;
                    }
                }
            }
        }
        return s;
    }

    private int[] buildHealth() {
        int[] s = new int[TEX_SIZE * TEX_SIZE];
        for (int y = TEX_SIZE / 3; y < TEX_SIZE; y++) {
            for (int x = 6; x < TEX_SIZE - 6; x++) {
                s[y * TEX_SIZE + x] = 0xFFFFFFFF;
            }
        }
        // red cross
        for (int y = TEX_SIZE / 2 - 4; y < TEX_SIZE / 2 + 4; y++) {
            for (int x = 8; x < TEX_SIZE - 8; x++) {
                s[y * TEX_SIZE + x] = 0xFFCC1111;
            }
        }
        for (int y = TEX_SIZE / 3 + 4; y < TEX_SIZE - 4; y++) {
            for (int x = TEX_SIZE / 2 - 4; x < TEX_SIZE / 2 + 4; x++) {
                s[y * TEX_SIZE + x] = 0xFFCC1111;
            }
        }
        return s;
    }

    private int[] buildAmmo() {
        int[] s = new int[TEX_SIZE * TEX_SIZE];
        for (int y = TEX_SIZE / 2; y < TEX_SIZE - 2; y++) {
            for (int x = 8; x < TEX_SIZE - 8; x++) {
                s[y * TEX_SIZE + x] = 0xFF222222;
            }
        }
        for (int y = TEX_SIZE / 2 + 2; y < TEX_SIZE - 4; y += 4) {
            for (int x = 10; x < TEX_SIZE - 10; x += 4) {
                s[y * TEX_SIZE + x] = 0xFFCCAA22;
            }
        }
        return s;
    }

    private int[] buildArmor() {
        int[] s = new int[TEX_SIZE * TEX_SIZE];
        for (int y = TEX_SIZE / 4; y < TEX_SIZE - 4; y++) {
            int w = (y - TEX_SIZE / 4) / 2 + 4;
            for (int x = TEX_SIZE / 2 - w; x < TEX_SIZE / 2 + w; x++) {
                s[y * TEX_SIZE + x] = 0xFF229966;
            }
        }
        return s;
    }

    private int[] buildPistol() {
        int[] s = new int[GUN_SIZE * GUN_SIZE];
        int cx = GUN_SIZE / 2;
        for (int y = 0; y < GUN_SIZE; y++) {
            for (int x = 0; x < GUN_SIZE; x++) {
                int idx = y * GUN_SIZE + x;
                int dx = x - cx;
                // hand
                if (y > GUN_SIZE * 5 / 8) {
                    if (dx >= -8 && dx <= 8) {
                        s[idx] = 0xFFCC9966;
                    }
                }
                // gun body
                if (y > GUN_SIZE / 2 && y < GUN_SIZE * 7 / 8) {
                    if (dx >= -3 && dx <= 3) {
                        s[idx] = 0xFF333333;
                    }
                }
                if (y > GUN_SIZE / 4 && y < GUN_SIZE / 2 && dx >= -2 && dx <= 2) {
                    s[idx] = 0xFF555555;
                }
                if (y > GUN_SIZE / 3 && y < GUN_SIZE / 2 + 2 && (dx == -3 || dx == 3)) {
                    s[idx] = 0xFF222222;
                }
            }
        }
        return s;
    }

    private static int pack(int r, int g, int b) {
        if (r < 0) r = 0;
        if (g < 0) g = 0;
        if (b < 0) b = 0;
        if (r > 255) r = 255;
        if (g > 255) g = 255;
        if (b > 255) b = 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
