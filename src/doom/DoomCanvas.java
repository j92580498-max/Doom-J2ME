package doom;

import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.game.GameCanvas;

/**
 * GameCanvas that hosts the renderer, the input poller, and the game thread.
 *
 * The render area is fixed at 240x320 (S500i native resolution). The 3D
 * viewport occupies the top portion of the screen and the HUD draws the
 * status bar on the bottom.
 */
public final class DoomCanvas extends GameCanvas implements Runnable {

    private static final int VIEW_W = 240;
    private static final int VIEW_H = 200;
    private static final int SCREEN_H = 320;
    private static final int HUD_H = SCREEN_H - VIEW_H;

    private final DoomMIDlet midlet;
    private final Engine engine;
    private final World world;
    private final Player player;
    private final Hud hud;
    private final int[] frame;

    private Thread thread;
    private volatile boolean running;
    private long lastFrameNanos;

    private int menuIndex;
    private boolean inMenu = true;
    private boolean gameOver;

    public DoomCanvas(DoomMIDlet midletRef) {
        super(false);
        this.midlet = midletRef;
        setFullScreenMode(true);

        this.world = new World();
        this.player = new Player(world.spawnX(), world.spawnY(), world.spawnAngle());
        this.frame = new int[VIEW_W * VIEW_H];
        this.engine = new Engine(VIEW_W, VIEW_H, frame, world);
        this.hud = new Hud(VIEW_W, HUD_H);
    }

    public void start() {
        if (thread != null) {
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
        lastFrameNanos = System.currentTimeMillis();
        while (running) {
            long now = System.currentTimeMillis();
            int dtMs = (int) (now - lastFrameNanos);
            if (dtMs < 1) {
                dtMs = 1;
            }
            if (dtMs > 100) {
                dtMs = 100;
            }
            lastFrameNanos = now;

            if (inMenu) {
                handleMenuInput();
                drawMenu();
            } else if (gameOver) {
                handleGameOverInput();
                drawGameOver();
            } else {
                int keys = getKeyStates();
                player.update(dtMs, keys, world);
                world.update(dtMs, player);
                if (player.health <= 0) {
                    gameOver = true;
                }
                engine.render(player);
                blit();
            }

            long elapsed = System.currentTimeMillis() - now;
            long sleep = 33L - elapsed;
            if (sleep > 0) {
                try {
                    Thread.sleep(sleep);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    private void blit() {
        Graphics g = getGraphics();
        g.drawRGB(frame, 0, VIEW_W, 0, 0, VIEW_W, VIEW_H, false);
        hud.draw(g, 0, VIEW_H, player, world);
        flushGraphics();
    }

    private void handleMenuInput() {
        int keys = getKeyStates();
        if ((keys & UP_PRESSED) != 0) {
            menuIndex = (menuIndex + 2) % 3;
        } else if ((keys & DOWN_PRESSED) != 0) {
            menuIndex = (menuIndex + 1) % 3;
        }
        if ((keys & FIRE_PRESSED) != 0) {
            if (menuIndex == 0) {
                inMenu = false;
            } else if (menuIndex == 1) {
                player.reset(world.spawnX(), world.spawnY(), world.spawnAngle());
                world.reset();
                inMenu = false;
            } else {
                midlet.quit();
                return;
            }
            try {
                Thread.sleep(180);
            } catch (InterruptedException ignored) {
            }
        }
    }

    private void handleGameOverInput() {
        int keys = getKeyStates();
        if ((keys & FIRE_PRESSED) != 0) {
            player.reset(world.spawnX(), world.spawnY(), world.spawnAngle());
            world.reset();
            gameOver = false;
            try {
                Thread.sleep(180);
            } catch (InterruptedException ignored) {
            }
        }
    }

    private void drawMenu() {
        Graphics g = getGraphics();
        g.setColor(0x000000);
        g.fillRect(0, 0, VIEW_W, SCREEN_H);

        Font big = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE);
        Font med = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);

        g.setColor(0xCC1111);
        g.setFont(big);
        g.drawString("DOOM", VIEW_W / 2, 30, Graphics.TOP | Graphics.HCENTER);
        g.setColor(0x888888);
        g.setFont(small);
        g.drawString("J2ME port for S500i", VIEW_W / 2, 60, Graphics.TOP | Graphics.HCENTER);

        String[] items = { "CONTINUE", "NEW GAME", "QUIT" };
        g.setFont(med);
        for (int i = 0; i < items.length; i++) {
            g.setColor(i == menuIndex ? 0xFFCC00 : 0xCCCCCC);
            String label = (i == menuIndex ? "> " : "  ") + items[i];
            g.drawString(label, VIEW_W / 2, 130 + i * 25, Graphics.TOP | Graphics.HCENTER);
        }

        g.setColor(0x555555);
        g.setFont(small);
        g.drawString("2/8 move  4/6 turn", VIEW_W / 2, 240, Graphics.TOP | Graphics.HCENTER);
        g.drawString("*/# strafe   5 shoot", VIEW_W / 2, 258, Graphics.TOP | Graphics.HCENTER);
        g.drawString("0 open door  7 map", VIEW_W / 2, 276, Graphics.TOP | Graphics.HCENTER);
        flushGraphics();
    }

    private void drawGameOver() {
        Graphics g = getGraphics();
        g.setColor(0);
        g.fillRect(0, 0, VIEW_W, SCREEN_H);
        Font big = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE);
        Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        g.setColor(0xCC0000);
        g.setFont(big);
        g.drawString("YOU DIED", VIEW_W / 2, SCREEN_H / 2 - 30, Graphics.TOP | Graphics.HCENTER);
        g.setColor(0xAAAAAA);
        g.setFont(small);
        g.drawString("press 5 to restart", VIEW_W / 2, SCREEN_H / 2 + 10, Graphics.TOP | Graphics.HCENTER);
        flushGraphics();
    }

    protected void keyPressed(int keyCode) {
        int game = -1;
        try {
            game = getGameAction(keyCode);
        } catch (IllegalArgumentException ignored) {
        }

        if (inMenu) {
            if (game == UP) {
                menuIndex = (menuIndex + 2) % 3;
            } else if (game == DOWN) {
                menuIndex = (menuIndex + 1) % 3;
            } else if (game == FIRE || keyCode == KEY_NUM5) {
                if (menuIndex == 0) {
                    inMenu = false;
                } else if (menuIndex == 1) {
                    player.reset(world.spawnX(), world.spawnY(), world.spawnAngle());
                    world.reset();
                    inMenu = false;
                } else {
                    midlet.quit();
                }
            }
            return;
        }

        if (gameOver) {
            if (game == FIRE || keyCode == KEY_NUM5) {
                player.reset(world.spawnX(), world.spawnY(), world.spawnAngle());
                world.reset();
                gameOver = false;
            }
            return;
        }

        if (game == FIRE || keyCode == KEY_NUM5) {
            player.fire(world);
        } else if (keyCode == KEY_NUM0) {
            player.useDoor(world);
        } else if (keyCode == KEY_NUM7) {
            hud.toggleMap();
        } else if (keyCode == KEY_STAR) {
            player.strafeStep(world, false);
        } else if (keyCode == KEY_POUND) {
            player.strafeStep(world, true);
        }
    }
}
