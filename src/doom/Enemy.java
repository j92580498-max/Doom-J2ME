package doom;

import java.util.Random;

public final class Enemy {

    public static final int ZOMBIE = 0;
    public static final int IMP = 1;

    public final int kind;
    public int x;
    public int y;
    public int hp;
    public boolean alive = true;

    public int painMs;
    public int attackCooldownMs;
    public int frameMs;

    public Enemy(int kind, int tileX, int tileY) {
        this.kind = kind;
        this.x = tileX * World.TILE + World.TILE / 2;
        this.y = tileY * World.TILE + World.TILE / 2;
        this.hp = kind == ZOMBIE ? 50 : 80;
    }

    public void update(int dtMs, Player player, World world, Random rng) {
        if (painMs > 0) {
            painMs -= dtMs;
        }
        if (attackCooldownMs > 0) {
            attackCooldownMs -= dtMs;
        }
        frameMs += dtMs;

        int dx = player.x - x;
        int dy = player.y - y;
        int dist2 = (int) (((long) dx * dx + (long) dy * dy) >> 16);
        int range2 = World.TILE * 12;
        range2 = (int) (((long) range2 * range2) >> 16);
        if (dist2 > range2) {
            return;
        }

        int speed = (kind == ZOMBIE ? Player.MOVE_SPEED / 2 : Player.MOVE_SPEED * 3 / 5);
        int step = (int) ((long) speed * dtMs / 1000L);
        int len = isqrtFx(dist2);
        if (len > 0) {
            int nx = Trig.div(dx, len);
            int ny = Trig.div(dy, len);
            int mx = Trig.mul(nx, step);
            int my = Trig.mul(ny, step);
            if (!world.solidAt(x + mx, y)) {
                x += mx;
            }
            if (!world.solidAt(x, y + my)) {
                y += my;
            }
        }

        int closeAttack = World.TILE * 3 / 4;
        int rangeAttack = World.TILE * 6;
        int rangeAttack2 = (int) (((long) rangeAttack * rangeAttack) >> 16);

        if (attackCooldownMs <= 0) {
            if (kind == ZOMBIE && dist2 < ((long) closeAttack * closeAttack >> 16)) {
                player.takeDamage(8);
                attackCooldownMs = 800;
            } else if (kind == IMP && dist2 < rangeAttack2) {
                player.takeDamage(5 + rng.nextInt(6));
                attackCooldownMs = 1200;
            }
        }
    }

    /** Integer square root of a fixed-point Q16.16 value, returning Q16.16. */
    private static int isqrtFx(int x) {
        if (x <= 0) {
            return 0;
        }
        long v = ((long) x) << 16;
        long r = (long) Math.sqrt(v);
        return (int) r;
    }
}
