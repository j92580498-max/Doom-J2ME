package doom;

import javax.microedition.lcdui.game.GameCanvas;

/**
 * Player state: position, orientation, stats, weapon timing.
 *
 * Position is expressed in fixed-point world units; one tile = 65536.
 */
public final class Player {

    public static final int UNIT = 65536;
    public static final int MOVE_SPEED = UNIT * 3;   // per second
    public static final int TURN_SPEED = Trig.ANGLE_180 * 2 / 3; // per second
    public static final int RADIUS = UNIT / 4;

    public int x;
    public int y;
    public int angle;
    public int health = 100;
    public int armor;
    public int ammo = 50;
    public int kills;
    public int items;
    public int weapon = 1;

    public int fireCooldown;
    public int painFlashMs;
    public int pickupFlashMs;
    public int muzzleMs;

    public Player(int spawnX, int spawnY, int spawnAngle) {
        reset(spawnX, spawnY, spawnAngle);
    }

    public void reset(int spawnX, int spawnY, int spawnAngle) {
        this.x = spawnX;
        this.y = spawnY;
        this.angle = spawnAngle;
        this.health = 100;
        this.armor = 0;
        this.ammo = 50;
        this.kills = 0;
        this.items = 0;
        this.weapon = 1;
        this.fireCooldown = 0;
        this.painFlashMs = 0;
        this.pickupFlashMs = 0;
        this.muzzleMs = 0;
    }

    public void update(int dtMs, int keyStates, World world) {
        if (fireCooldown > 0) {
            fireCooldown -= dtMs;
        }
        if (painFlashMs > 0) {
            painFlashMs -= dtMs;
        }
        if (pickupFlashMs > 0) {
            pickupFlashMs -= dtMs;
        }
        if (muzzleMs > 0) {
            muzzleMs -= dtMs;
        }

        int turn = (int) ((long) TURN_SPEED * dtMs / 1000L);
        int move = (int) ((long) MOVE_SPEED * dtMs / 1000L);

        if ((keyStates & GameCanvas.LEFT_PRESSED) != 0) {
            angle = Trig.normalize(angle - turn);
        }
        if ((keyStates & GameCanvas.RIGHT_PRESSED) != 0) {
            angle = Trig.normalize(angle + turn);
        }

        int dx = 0;
        int dy = 0;
        if ((keyStates & GameCanvas.UP_PRESSED) != 0) {
            dx += Trig.mul(Trig.cos(angle), move);
            dy += Trig.mul(Trig.sin(angle), move);
        }
        if ((keyStates & GameCanvas.DOWN_PRESSED) != 0) {
            dx -= Trig.mul(Trig.cos(angle), move);
            dy -= Trig.mul(Trig.sin(angle), move);
        }
        moveBy(dx, dy, world);
    }

    public void strafeStep(World world, boolean right) {
        int strafe = MOVE_SPEED / 6;
        if (!right) {
            strafe = -strafe;
        }
        int dx = Trig.mul(Trig.cos(angle + Trig.ANGLE_90), strafe);
        int dy = Trig.mul(Trig.sin(angle + Trig.ANGLE_90), strafe);
        moveBy(dx, dy, world);
    }

    private void moveBy(int dx, int dy, World world) {
        int nx = x + dx;
        if (!world.solidAt(nx + (dx >= 0 ? RADIUS : -RADIUS), y)) {
            x = nx;
        }
        int ny = y + dy;
        if (!world.solidAt(x, ny + (dy >= 0 ? RADIUS : -RADIUS))) {
            y = ny;
        }
        world.pickupCheck(this);
    }

    public void fire(World world) {
        if (fireCooldown > 0) {
            return;
        }
        if (ammo <= 0) {
            return;
        }
        ammo--;
        fireCooldown = 280;
        muzzleMs = 80;
        world.hitscan(this);
    }

    public void useDoor(World world) {
        world.tryOpenDoor(this);
    }

    public void takeDamage(int dmg) {
        int blocked = armor > 0 ? dmg / 3 : 0;
        if (blocked > armor) {
            blocked = armor;
        }
        armor -= blocked;
        health -= (dmg - blocked);
        painFlashMs = 220;
        if (health < 0) {
            health = 0;
        }
    }

    public void heal(int amount) {
        health += amount;
        if (health > 100) {
            health = 100;
        }
        pickupFlashMs = 180;
    }

    public void addArmor(int amount) {
        armor += amount;
        if (armor > 100) {
            armor = 100;
        }
        pickupFlashMs = 180;
    }

    public void addAmmo(int amount) {
        ammo += amount;
        if (ammo > 200) {
            ammo = 200;
        }
        pickupFlashMs = 180;
    }
}
