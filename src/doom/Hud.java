package doom;

import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;

/**
 * Status bar drawn underneath the 3D view: health, armour, ammo, weapon
 * indicator, face, and optional automap overlay.
 */
public final class Hud {

    private final int width;
    private final int height;
    private boolean showMap;

    public Hud(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public void toggleMap() {
        showMap = !showMap;
    }

    public void draw(Graphics g, int x, int y, Player p, World world) {
        // status bar background
        g.setColor(0x222222);
        g.fillRect(x, y, width, height);
        g.setColor(0x444444);
        g.drawLine(x, y, x + width - 1, y);
        g.setColor(0x111111);
        g.drawLine(x, y + height - 1, x + width - 1, y + height - 1);

        Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(small);

        int row1 = y + 8;
        int row2 = y + 24;
        int row3 = y + 44;

        // Health
        g.setColor(0xCC2222);
        g.drawString("HEALTH", x + 8, row1, Graphics.TOP | Graphics.LEFT);
        g.setColor(0xFFFFFF);
        g.drawString(pad3(p.health) + "%", x + 8, row1 + 12, Graphics.TOP | Graphics.LEFT);

        // Armor
        g.setColor(0x22AA66);
        g.drawString("ARMOR", x + 70, row1, Graphics.TOP | Graphics.LEFT);
        g.setColor(0xFFFFFF);
        g.drawString(pad3(p.armor) + "%", x + 70, row1 + 12, Graphics.TOP | Graphics.LEFT);

        // Ammo
        g.setColor(0xCC9911);
        g.drawString("AMMO", x + 130, row1, Graphics.TOP | Graphics.LEFT);
        g.setColor(0xFFFFFF);
        g.drawString(pad3(p.ammo), x + 130, row1 + 12, Graphics.TOP | Graphics.LEFT);

        // Weapon
        g.setColor(0xAAAACC);
        g.drawString("WPN", x + 188, row1, Graphics.TOP | Graphics.LEFT);
        g.setColor(0xFFFFFF);
        g.drawString("PISTOL", x + 188, row1 + 12, Graphics.TOP | Graphics.LEFT);

        // Face indicator
        drawFace(g, x + width / 2 - 14, row3 + 4, p);

        // Score
        g.setColor(0x999999);
        g.drawString("KILLS " + p.kills, x + 8, row3 + 12, Graphics.TOP | Graphics.LEFT);
        g.drawString("ITEMS " + p.items, x + 8, row3 + 28, Graphics.TOP | Graphics.LEFT);

        // Automap
        if (showMap) {
            drawMap(g, x, y, p, world);
        }
    }

    private static String pad3(int v) {
        if (v >= 100) {
            return String.valueOf(v);
        }
        if (v >= 10) {
            return "0" + v;
        }
        if (v < 0) {
            return "000";
        }
        return "00" + v;
    }

    private void drawFace(Graphics g, int fx, int fy, Player p) {
        int color = 0xCEA888;
        if (p.painFlashMs > 0) {
            color = 0xFF6644;
        } else if (p.health < 30) {
            color = 0xAA5555;
        } else if (p.health < 60) {
            color = 0xCC8866;
        }
        g.setColor(color);
        g.fillRect(fx, fy, 28, 30);
        // eyes
        g.setColor(0x222222);
        g.fillRect(fx + 6, fy + 8, 4, 4);
        g.fillRect(fx + 18, fy + 8, 4, 4);
        // mouth
        if (p.health > 50) {
            g.setColor(0x661122);
            g.fillRect(fx + 10, fy + 22, 8, 2);
        } else {
            g.setColor(0x441122);
            g.fillRect(fx + 8, fy + 22, 12, 4);
        }
        g.setColor(0x111111);
        g.drawRect(fx, fy, 28, 30);
    }

    private void drawMap(Graphics g, int sx, int sy, Player p, World world) {
        int scale = 4;
        int mapW = World.MAP_W * scale;
        int mapH = World.MAP_H * scale;
        int x0 = sx + (width - mapW) / 2;
        int y0 = sy + 4;
        g.setColor(0x111111);
        g.fillRect(x0 - 2, y0 - 2, mapW + 4, mapH + 4);
        for (int ty = 0; ty < World.MAP_H; ty++) {
            for (int tx = 0; tx < World.MAP_W; tx++) {
                byte t = world.tile(tx, ty);
                int color = 0x000000;
                if (t == 0) {
                    color = 0x222244;
                } else if (t == 4) {
                    color = 0xAA8822;
                } else if (t == 5) {
                    color = 0xAA22AA;
                } else {
                    color = 0x999999;
                }
                g.setColor(color);
                g.fillRect(x0 + tx * scale, y0 + ty * scale, scale, scale);
            }
        }
        // player marker
        int px = x0 + p.x / (World.TILE / scale);
        int py = y0 + p.y / (World.TILE / scale);
        g.setColor(0xFFCC22);
        g.fillRect(px - 1, py - 1, 3, 3);
        int dx = (Trig.cos(p.angle) * 6) >> 16;
        int dy = (Trig.sin(p.angle) * 6) >> 16;
        g.drawLine(px, py, px + dx, py + dy);
    }
}
