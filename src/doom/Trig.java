package doom;

/**
 * Fixed-point trig tables.
 *
 * Angles are stored as integers in the range [0, ANGLE_TABLE) so we can
 * index the tables directly. sin/cos return values in [-65536, 65536].
 *
 * CLDC 1.1 only ships sqrt/abs/min/max/ceil/floor on java.lang.Math, so the
 * tables are computed at class-load time using Bhaskara I's approximation
 * (max error ~0.0016) — accurate enough for a raycaster.
 */
public final class Trig {

    public static final int ANGLE_TABLE = 1024;
    public static final int ANGLE_360 = ANGLE_TABLE;
    public static final int ANGLE_180 = ANGLE_TABLE / 2;
    public static final int ANGLE_90 = ANGLE_TABLE / 4;
    public static final int ANGLE_60 = ANGLE_TABLE / 6;
    public static final int ANGLE_45 = ANGLE_TABLE / 8;
    public static final int ANGLE_30 = ANGLE_TABLE / 12;

    public static final int ONE = 65536;

    private static final int[] SIN = new int[ANGLE_TABLE];
    private static final int[] COS = new int[ANGLE_TABLE];
    private static final int[] TAN = new int[ANGLE_TABLE];

    static {
        // Bhaskara I's sine approximation:
        //   sin(x) ~= 16 x (pi - x) / (5 pi^2 - 4 x (pi - x))   for x in [0, pi]
        // expressed in Q16.16 fixed-point so we avoid double-precision math.
        // (CLDC 1.1's java.lang.Math does not provide sin/cos/tan.)
        long PI_FX = 205887L;      // round(pi * 65536)
        long FIVE_PI2_FX = ((5L * PI_FX * PI_FX) >> 16);
        long TWO_PI_FX = 2L * PI_FX;
        for (int i = 0; i < ANGLE_TABLE; i++) {
            long x = (TWO_PI_FX * i) / ANGLE_TABLE;
            boolean negate = false;
            if (x > PI_FX) {
                x = TWO_PI_FX - x;
                negate = true;
            }
            long numerator = 16L * x * (PI_FX - x);
            long product = (4L * x * (PI_FX - x)) >> 16;
            long denominator = FIVE_PI2_FX - product;
            if (denominator < 1) {
                denominator = 1;
            }
            long val = numerator / denominator;
            if (negate) {
                val = -val;
            }
            SIN[i] = (int) val;
        }
        for (int i = 0; i < ANGLE_TABLE; i++) {
            COS[i] = SIN[(i + ANGLE_90) & (ANGLE_TABLE - 1)];
        }
        for (int i = 0; i < ANGLE_TABLE; i++) {
            int c = COS[i];
            if (c == 0) {
                TAN[i] = SIN[i] >= 0 ? Integer.MAX_VALUE : Integer.MIN_VALUE;
            } else {
                TAN[i] = (int) (((long) SIN[i] << 16) / c);
            }
        }
    }

    private Trig() {
    }

    public static int normalize(int a) {
        int m = a & (ANGLE_TABLE - 1);
        if (m < 0) {
            m += ANGLE_TABLE;
        }
        return m;
    }

    public static int sin(int a) {
        return SIN[normalize(a)];
    }

    public static int cos(int a) {
        return COS[normalize(a)];
    }

    public static int tan(int a) {
        return TAN[normalize(a)];
    }

    /** Fixed-point multiply: (a * b) >> 16. */
    public static int mul(int a, int b) {
        return (int) (((long) a * b) >> 16);
    }

    /** Fixed-point divide: (a << 16) / b. */
    public static int div(int a, int b) {
        if (b == 0) {
            return a >= 0 ? Integer.MAX_VALUE : Integer.MIN_VALUE;
        }
        return (int) (((long) a << 16) / b);
    }
}
