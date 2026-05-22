package doom;

import javax.microedition.lcdui.Display;
import javax.microedition.midlet.MIDlet;

public final class DoomMIDlet extends MIDlet {
    private DoomCanvas canvas;

    protected void startApp() {
        if (canvas == null) {
            canvas = new DoomCanvas(this);
        }
        Display.getDisplay(this).setCurrent(canvas);
        canvas.start();
    }

    protected void pauseApp() {
        if (canvas != null) {
            canvas.stop();
        }
    }

    protected void destroyApp(boolean unconditional) {
        if (canvas != null) {
            canvas.stop();
            canvas = null;
        }
        notifyDestroyed();
    }

    public void quit() {
        destroyApp(true);
    }
}
