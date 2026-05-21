package doom;

public final class Pickup {
    public static final int HEALTH = 0;
    public static final int AMMO = 1;
    public static final int ARMOR = 2;

    public final int kind;
    public final int tileX;
    public final int tileY;
    public boolean taken;

    public Pickup(int kind, int tileX, int tileY) {
        this.kind = kind;
        this.tileX = tileX;
        this.tileY = tileY;
    }

    public int x() {
        return tileX * World.TILE + World.TILE / 2;
    }

    public int y() {
        return tileY * World.TILE + World.TILE / 2;
    }
}
