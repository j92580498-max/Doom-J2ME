import doom.Engine;
import doom.Player;
import doom.Trig;
import doom.World;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Headless smoke test that runs the J2ME-style raycaster in plain JSE,
 * writing a PNG so we can visually confirm the engine works without
 * needing to drive MicroEmulator's GUI.
 */
public final class render_test {
    public static void main(String[] args) throws Exception {
        World w = new World();
        Player p = new Player(w.spawnX(), w.spawnY(), w.spawnAngle());
        int W = 240;
        int H = 200;
        int[] frame = new int[W * H];
        Engine e = new Engine(W, H, frame, w);
        e.render(p);

        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, W, H, frame, 0, W);
        File out = new File("build/render_test.png");
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);

        // also turn 30deg right and render again
        p.angle = Trig.normalize(p.angle + Trig.ANGLE_30);
        e.render(p);
        img.setRGB(0, 0, W, H, frame, 0, W);
        out = new File("build/render_test_rot30.png");
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
    }
}
