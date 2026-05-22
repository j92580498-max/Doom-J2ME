package doom;

import java.io.InputStream;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.game.GameCanvas;
import p.MapData;
import p.Player;
import r.Renderer;
import wad.Wad;

/**
 * Main game canvas. Loads the bundled doom1.wad, parses E1M1, drives the
 * BSP renderer at the canvas's native resolution.
 *
 * Keyboard mapping (Sony Ericsson S500i / standard keypad):
 *   2 / UP    : forward
 *   8 / DOWN  : backward
 *   4 / LEFT  : turn left
 *   6 / RIGHT : turn right
 *   1         : strafe left
 *   3         : strafe right
 *   5 / FIRE  : fire (placeholder)
 *   0         : use / open
 *   #         : quit
 */
public final class DoomCanvas extends GameCanvas implements Runnable {
    private static final boolean SUPPRESS_KEY_EVENTS = false;

    private final DoomMIDlet midlet;
    private Thread thread;
    private volatile boolean running;
    private long lastFrameMs;

    private MapData map;
    private Player player;
    private Renderer renderer;
    private int[] frame;
    private int rWidth;
    private int rHeight;
    private String errorMsg;
    private boolean inMenu = true;
    private int menuItem;
    private static final String[] MENU = {
            "NEW GAME",
            "QUIT",
    };

    public DoomCanvas(DoomMIDlet m) {
        super(SUPPRESS_KEY_EVENTS);
        this.midlet = m;
        setFullScreenMode(true);
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this);
        thread.start();
    }

    public void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try {
                t.join();
            } catch (InterruptedException ignored) {
            }
        }
    }

    public void run() {
        try {
            loadWad();
        } catch (Throwable t) {
            errorMsg = "wad: " + t.getMessage();
        }
        lastFrameMs = System.currentTimeMillis();
        while (running) {
            long now = System.currentTimeMillis();
            int dt = (int) (now - lastFrameMs);
            if (dt < 1) dt = 1;
            if (dt > 100) dt = 100;
            lastFrameMs = now;
            try {
                if (errorMsg != null) {
                    drawError();
                } else if (inMenu) {
                    handleMenuKeys();
                    drawMenu();
                } else {
                    int keys = pollKeys();
                    player.update(dt, keys, map);
                    renderer.render(player);
                    blit();
                }
            } catch (Throwable t) {
                errorMsg = "render: " + t.getMessage();
            }
            sleepFor(15);
        }
    }

    private void sleepFor(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private void loadWad() throws Exception {
        InputStream in = getClass().getResourceAsStream("/doom1.wad");
        if (in == null) {
            throw new RuntimeException("doom1.wad not found in jar");
        }
        Wad w = new Wad(in);
        in.close();
        map = new MapData();
        map.loadMap(w, "E1M1");
        // find player1 spawn
        int sx = 0, sy = 0, sang = 0;
        for (int i = 0; i < map.numThings; i++) {
            if (map.thingType[i] == 1) {
                sx = map.thingX[i];
                sy = map.thingY[i];
                sang = map.thingAngle[i];
                break;
            }
        }
        int sect = sectorAt(map, sx, sy);
        int floorH = map.sectFloorH[sect];
        player = new Player();
        player.spawnAt(sx, sy, sang, floorH);
        // size the render buffer to the canvas
        rWidth = getWidth();
        rHeight = getHeight() - 24; // leave room for HUD strip
        if (rWidth < 32) rWidth = 32;
        if (rHeight < 32) rHeight = 32;
        frame = new int[rWidth * rHeight];
        renderer = new Renderer(rWidth, rHeight, frame, map);
    }

    private static int sectorAt(MapData m, int x, int y) {
        int node = m.numNodes - 1;
        while (!MapData.isSubsectorRef(node)) {
            int nx = m.nodeX[node];
            int ny = m.nodeY[node];
            int ndx = m.nodeDx[node];
            int ndy = m.nodeDy[node];
            long cross = (long) (x - nx) * ndy - (long) (y - ny) * ndx;
            node = cross < 0 ? m.nodeChildR[node] : m.nodeChildL[node];
        }
        int sub = MapData.subsectorIndex(node);
        int seg0 = m.ssecFirst[sub];
        int line = m.segLine[seg0];
        int sideIdx = m.segSide[seg0] == 0 ? m.lineSideFront[line] : m.lineSideBack[line];
        return m.sideSector[sideIdx];
    }

    private int pollKeys() {
        int g = getKeyStates();
        int out = 0;
        if ((g & GameCanvas.UP_PRESSED) != 0)    out |= Player.KEY_UP;
        if ((g & GameCanvas.DOWN_PRESSED) != 0)  out |= Player.KEY_DOWN;
        if ((g & GameCanvas.LEFT_PRESSED) != 0)  out |= Player.KEY_LEFT;
        if ((g & GameCanvas.RIGHT_PRESSED) != 0) out |= Player.KEY_RIGHT;
        if ((g & GameCanvas.FIRE_PRESSED) != 0)  out |= Player.KEY_FIRE;
        return out;
    }

    private void handleMenuKeys() {
        int g = getKeyStates();
        if ((g & GameCanvas.UP_PRESSED) != 0) {
            if (menuItem > 0) menuItem--;
            sleepFor(120);
        } else if ((g & GameCanvas.DOWN_PRESSED) != 0) {
            if (menuItem < MENU.length - 1) menuItem++;
            sleepFor(120);
        } else if ((g & GameCanvas.FIRE_PRESSED) != 0) {
            if (menuItem == 0) {
                inMenu = false;
            } else {
                midlet.quit();
            }
            sleepFor(150);
        }
    }

    private void blit() {
        Graphics g = getGraphics();
        // 3D view
        g.drawRGB(frame, 0, rWidth, 0, 0, rWidth, rHeight, false);
        // simple HUD strip (placeholder until we have STBAR from WAD)
        int h = getHeight();
        int w = getWidth();
        g.setColor(0x202020);
        g.fillRect(0, rHeight, w, h - rHeight);
        g.setColor(0xC0C0C0);
        g.setFont(Font.getFont(Font.FACE_MONOSPACE, Font.STYLE_BOLD, Font.SIZE_SMALL));
        g.drawString("HEALTH 100   AMMO 50", 2, rHeight + 2, Graphics.TOP | Graphics.LEFT);
        flushGraphics();
    }

    private void drawMenu() {
        Graphics g = getGraphics();
        int w = getWidth();
        int h = getHeight();
        g.setColor(0x000000);
        g.fillRect(0, 0, w, h);
        g.setColor(0xC00000);
        g.setFont(Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_LARGE));
        String title = "DOOM";
        Font f = g.getFont();
        g.drawString(title, (w - f.stringWidth(title)) / 2, 16,
                Graphics.TOP | Graphics.LEFT);
        g.setFont(Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
        f = g.getFont();
        int y = h / 2;
        for (int i = 0; i < MENU.length; i++) {
            String s = MENU[i];
            if (i == menuItem) {
                s = "> " + s + " <";
            }
            g.setColor(i == menuItem ? 0xffffff : 0x808080);
            g.drawString(s, (w - f.stringWidth(s)) / 2, y + i * 18,
                    Graphics.TOP | Graphics.LEFT);
        }
        g.setColor(0x606060);
        g.setFont(Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        f = g.getFont();
        String hint = "FIRE = select";
        g.drawString(hint, (w - f.stringWidth(hint)) / 2, h - 18,
                Graphics.TOP | Graphics.LEFT);
        flushGraphics();
    }

    private void drawError() {
        Graphics g = getGraphics();
        int w = getWidth();
        int h = getHeight();
        g.setColor(0x000000);
        g.fillRect(0, 0, w, h);
        g.setColor(0xff0000);
        g.setFont(Font.getFont(Font.FACE_MONOSPACE, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        g.drawString("ERROR", 4, 4, Graphics.TOP | Graphics.LEFT);
        g.setColor(0xffffff);
        g.drawString(errorMsg, 4, 24, Graphics.TOP | Graphics.LEFT);
        flushGraphics();
    }
}
