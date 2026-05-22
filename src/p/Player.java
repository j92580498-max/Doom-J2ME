package p;

import m.Fixed;
import m.Tables;

/**
 * Minimal player state. Mocha Doom's `player_t` has dozens of fields for
 * weapons, inventory, viewbob etc — we only carry what the renderer and
 * movement code need.
 *
 * Position is in Doom map units (Q16.16 fixed point). The map editor stores
 * vertex coordinates as i16, so map coords range +/-32768. We multiply by
 * FRACUNIT (65536) to get the in-game fixed-point position.
 */
public final class Player {
    public int x;
    public int y;
    public int z;             // height of feet above sector floor (mocha uses sector floor + 41)
    public int viewZ;         // eye height (z + viewHeight)
    public int angle;         // BAM

    public int momX;
    public int momY;

    public int health = 100;

    public static final int VIEW_HEIGHT = 41 * Fixed.FRACUNIT;

    /** Spawn from a THING entry, type 1. */
    public void spawnAt(int mapX, int mapY, int mapAngleDeg, int sectorFloorH) {
        this.x = mapX * Fixed.FRACUNIT;
        this.y = mapY * Fixed.FRACUNIT;
        // Doom map angle is degrees in [0,360); convert to BAM.
        long bam = ((long) mapAngleDeg * (1L << 32)) / 360L;
        this.angle = (int) bam;
        this.z = sectorFloorH * Fixed.FRACUNIT;
        this.viewZ = this.z + VIEW_HEIGHT;
    }

    /** dt is in 1/35 sec ticks (Doom's tick rate); we accept ms and convert. */
    public void update(int dtMs, int keys, MapData map) {
        // 35 Hz = 1000/35 ms/tick = ~28.57 ms/tick
        // Move speed: Doom walks 50 units/tic forward (SPEED). We aim for that.
        int forward = 0, side = 0, turn = 0;
        if ((keys & KEY_UP) != 0) {
            forward += 50;
        }
        if ((keys & KEY_DOWN) != 0) {
            forward -= 50;
        }
        if ((keys & KEY_STRAFE_L) != 0) {
            side -= 40;
        }
        if ((keys & KEY_STRAFE_R) != 0) {
            side += 40;
        }
        if ((keys & KEY_LEFT) != 0) {
            turn -= 0x0C000000;
        }
        if ((keys & KEY_RIGHT) != 0) {
            turn += 0x0C000000;
        }
        // scale by dt vs nominal tick rate
        long scale = dtMs;
        angle += (int) ((long) turn * scale / 28L);
        int s = Tables.sin(angle);
        int c = Tables.cos(angle);
        // mov = forward * (cos, sin) + side * (sin, -cos)
        // scaled to fixed-point units per ms
        int fMs = (int) ((long) forward * scale / 28L);
        int sMs = (int) ((long) side    * scale / 28L);
        int dx = Fixed.mul(c, fMs * Fixed.FRACUNIT) + Fixed.mul(s, sMs * Fixed.FRACUNIT);
        int dy = Fixed.mul(s, fMs * Fixed.FRACUNIT) - Fixed.mul(c, sMs * Fixed.FRACUNIT);
        // no collision for now
        x += dx;
        y += dy;
        viewZ = z + VIEW_HEIGHT;
    }

    public static final int KEY_UP       = 1;
    public static final int KEY_DOWN     = 2;
    public static final int KEY_LEFT     = 4;
    public static final int KEY_RIGHT    = 8;
    public static final int KEY_STRAFE_L = 16;
    public static final int KEY_STRAFE_R = 32;
    public static final int KEY_FIRE     = 64;
    public static final int KEY_USE      = 128;
}
