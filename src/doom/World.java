package doom;

import java.util.Random;

/**
 * Tile-based world: walls, doors, pickups, enemies.
 *
 * Layout is a small Doom E1M1-inspired hub: a starting room, corridor,
 * locked door, computer alcove, and a final hall full of monsters. Tile
 * codes:
 *   0  - floor
 *   1  - solid wall (techbase)
 *   2  - solid wall (alt brown)
 *   3  - solid wall (computer)
 *   4  - door (initially closed)
 *   5  - exit pad
 */
public final class World {

    public static final int MAP_W = 24;
    public static final int MAP_H = 24;

    /** Tile size in fixed-point world units. */
    public static final int TILE = Player.UNIT;

    private static final String[] MAP_LAYOUT = {
            "111111111111111111111111",
            "100000010000001000000001",
            "100000010000001000000001",
            "100000040000001000000001",
            "100000010000001000000001",
            "111141111111111400000001",
            "100000010000001100000001",
            "100000010000001100000001",
            "100000010000001100000001",
            "100000000000001144441111",
            "100000010000001000000001",
            "100000010000001000000001",
            "111114111111111000000001",
            "100000000000001000000001",
            "100000000000001111141111",
            "100000000000001000000001",
            "100000000000001000000001",
            "100000010000001000000001",
            "100000010000001000000001",
            "100000010000001000000051",
            "100000010000001000000001",
            "100000010000001000000001",
            "100000010000001000000001",
            "111111111111111111111111"
    };

    public final byte[] tiles = new byte[MAP_W * MAP_H];
    private final byte[] originalTiles = new byte[MAP_W * MAP_H];

    /** Door state: 0 closed, 100 fully open; counts up over time. */
    public final byte[] doorOpenness = new byte[MAP_W * MAP_H];

    public Pickup[] pickups;
    public Enemy[] enemies;

    private int spawnX;
    private int spawnY;
    private int spawnAngle;

    private final Random rng = new Random(0xD00D17BL);

    public World() {
        loadMap();
        spawnEntities();
    }

    public void reset() {
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = originalTiles[i];
            doorOpenness[i] = 0;
        }
        spawnEntities();
    }

    private void loadMap() {
        for (int y = 0; y < MAP_H; y++) {
            String row = MAP_LAYOUT[y];
            for (int x = 0; x < MAP_W; x++) {
                tiles[y * MAP_W + x] = (byte) (row.charAt(x) - '0');
            }
        }
        System.arraycopy(tiles, 0, originalTiles, 0, tiles.length);
        spawnX = 3 * TILE + TILE / 2;
        spawnY = 3 * TILE + TILE / 2;
        spawnAngle = 0;
    }

    private void spawnEntities() {
        pickups = new Pickup[] {
                new Pickup(Pickup.HEALTH, 5, 7),
                new Pickup(Pickup.AMMO, 9, 4),
                new Pickup(Pickup.ARMOR, 19, 5),
                new Pickup(Pickup.HEALTH, 4, 18),
                new Pickup(Pickup.AMMO, 8, 22),
                new Pickup(Pickup.HEALTH, 19, 21),
                new Pickup(Pickup.AMMO, 10, 13),
        };
        enemies = new Enemy[] {
                new Enemy(Enemy.ZOMBIE, 11, 7),
                new Enemy(Enemy.IMP, 10, 9),
                new Enemy(Enemy.ZOMBIE, 10, 16),
                new Enemy(Enemy.IMP, 5, 21),
                new Enemy(Enemy.ZOMBIE, 18, 19),
                new Enemy(Enemy.IMP, 21, 22),
        };
    }

    public int spawnX() {
        return spawnX;
    }

    public int spawnY() {
        return spawnY;
    }

    public int spawnAngle() {
        return spawnAngle;
    }

    public byte tile(int tx, int ty) {
        if (tx < 0 || tx >= MAP_W || ty < 0 || ty >= MAP_H) {
            return 1;
        }
        return tiles[ty * MAP_W + tx];
    }

    public boolean solidAt(int worldX, int worldY) {
        int tx = worldX / TILE;
        int ty = worldY / TILE;
        byte t = tile(tx, ty);
        if (t == 0 || t == 5) {
            return false;
        }
        if (t == 4) {
            return doorOpenness[ty * MAP_W + tx] < 80;
        }
        return true;
    }

    public boolean blocksRay(int tx, int ty) {
        byte t = tile(tx, ty);
        if (t == 0 || t == 5) {
            return false;
        }
        if (t == 4) {
            return doorOpenness[ty * MAP_W + tx] < 80;
        }
        return true;
    }

    public int doorOpenness(int tx, int ty) {
        if (tx < 0 || tx >= MAP_W || ty < 0 || ty >= MAP_H) {
            return 0;
        }
        return doorOpenness[ty * MAP_W + tx] & 0xFF;
    }

    public void tryOpenDoor(Player p) {
        int tx = (p.x + Trig.mul(Trig.cos(p.angle), TILE)) / TILE;
        int ty = (p.y + Trig.mul(Trig.sin(p.angle), TILE)) / TILE;
        if (tile(tx, ty) == 4) {
            int idx = ty * MAP_W + tx;
            if (doorOpenness[idx] == 0) {
                doorOpenness[idx] = 1;
            }
        }
    }

    public void update(int dtMs, Player player) {
        for (int i = 0; i < tiles.length; i++) {
            int o = doorOpenness[i] & 0xFF;
            if (o > 0 && o < 100) {
                int next = o + dtMs / 10;
                if (next > 100) {
                    next = 100;
                }
                doorOpenness[i] = (byte) next;
            }
        }
        if (enemies != null) {
            for (int i = 0; i < enemies.length; i++) {
                Enemy e = enemies[i];
                if (e != null && e.alive) {
                    e.update(dtMs, player, this, rng);
                }
            }
        }
    }

    public void pickupCheck(Player p) {
        if (pickups == null) {
            return;
        }
        int px = p.x;
        int py = p.y;
        int rr = (TILE * 6 / 10);
        rr = (int) (((long) rr * rr) >> 16);
        for (int i = 0; i < pickups.length; i++) {
            Pickup pk = pickups[i];
            if (pk == null || pk.taken) {
                continue;
            }
            int dx = (pk.tileX * TILE + TILE / 2) - px;
            int dy = (pk.tileY * TILE + TILE / 2) - py;
            int dist = (int) (((long) dx * dx + (long) dy * dy) >> 16);
            if (dist < rr) {
                pk.taken = true;
                if (pk.kind == Pickup.HEALTH) {
                    p.heal(25);
                } else if (pk.kind == Pickup.AMMO) {
                    p.addAmmo(15);
                } else if (pk.kind == Pickup.ARMOR) {
                    p.addArmor(25);
                }
                p.items++;
            }
        }
    }

    public void hitscan(Player p) {
        int angle = p.angle;
        int dx = Trig.cos(angle);
        int dy = Trig.sin(angle);
        int maxRange = TILE * 20;
        int bestDist = Integer.MAX_VALUE;
        Enemy bestEnemy = null;
        if (enemies != null) {
            for (int i = 0; i < enemies.length; i++) {
                Enemy e = enemies[i];
                if (e == null || !e.alive) {
                    continue;
                }
                int rx = e.x - p.x;
                int ry = e.y - p.y;
                int along = Trig.mul(rx, dx) + Trig.mul(ry, dy);
                if (along <= 0 || along > maxRange) {
                    continue;
                }
                int perp = Trig.mul(rx, -dy) + Trig.mul(ry, dx);
                if (perp < 0) {
                    perp = -perp;
                }
                if (perp < TILE / 3 && along < bestDist) {
                    if (!wallBetween(p.x, p.y, e.x, e.y)) {
                        bestDist = along;
                        bestEnemy = e;
                    }
                }
            }
        }
        if (bestEnemy != null) {
            bestEnemy.hp -= 25;
            if (bestEnemy.hp <= 0) {
                bestEnemy.alive = false;
                p.kills++;
            } else {
                bestEnemy.painMs = 200;
            }
        }
    }

    private boolean wallBetween(int x0, int y0, int x1, int y1) {
        int steps = 24;
        int sx = (x1 - x0) / steps;
        int sy = (y1 - y0) / steps;
        int cx = x0;
        int cy = y0;
        for (int i = 0; i < steps; i++) {
            cx += sx;
            cy += sy;
            if (solidAt(cx, cy)) {
                return true;
            }
        }
        return false;
    }
}
