package m;

/**
 * Doom angle/sine/cosine tables.
 *
 * Doom uses a 32-bit "binary angle" where 2pi == 1<<32. Practically the
 * renderer indexes finesine[ang>>ANGLETOFINESHIFT]. ANGLETOFINESHIFT = 19, so
 * the table is 8192 entries (1<<13). Mocha Doom's finesine has 10240 entries
 * including a 90-degree overlap so cos(x) = sin(x + ANG90) can be done with
 * a constant offset. We replicate the layout faithfully.
 *
 * Bhaskara I's approximation:
 *   sin(x) ~ 16 x (pi - x) / (5 pi^2 - 4 x (pi - x)),  x in [0, pi]
 *   sin(-x) = -sin(x), sin(x + pi) = -sin(x)
 *
 * Precision is about ~1.5% which is enough for Doom's gameplay tables. We
 * use it because CLDC 1.1 lacks Math.sin/cos.
 */
public final class Tables {
    public static final int ANGLE_MAX = 0xFFFFFFFF;
    public static final int ANGLE_90  = 0x40000000;
    public static final int ANGLE_180 = 0x80000000;
    public static final int ANGLE_270 = 0xC0000000;
    public static final int ANGLETOFINESHIFT = 19;
    public static final int FINEMASK = 8191;   // table is 1<<13 entries
    public static final int FINEANGLES = 8192;

    /** sin table, fixed point Q16.16, 0..FINEANGLES-1 covers 0..2pi */
    public static final int[] finesine = new int[FINEANGLES + (FINEANGLES / 4)];

    /** angle-to-tangent table, fixed Q16.16, indexed 0..4095 spanning -pi/4..pi/4 (the FOV range). */
    public static final int[] finetangent = new int[FINEANGLES / 2];

    static {
        // PI in Q16.16: ~205887
        final long PI_FX = 205887L;
        final long FIVE_PI2_FX = (5L * PI_FX * PI_FX) >> 16;
        final long TWO_PI_FX = 2L * PI_FX;
        for (int i = 0; i < FINEANGLES; i++) {
            long x = (TWO_PI_FX * (long) i) / FINEANGLES;
            boolean negate = false;
            if (x > PI_FX) {
                x -= PI_FX;
                negate = true;
            }
            // sin(x) ~ 16 x (pi - x) / (5 pi^2 - 4 x (pi - x))
            long oneMinus = PI_FX - x;
            long numerator = 16L * x * oneMinus;          // up to ~3.4e9, fits in long
            long fourx = (4L * x * oneMinus) >> 16;       // bring back to Q16.16
            long denom = FIVE_PI2_FX - fourx;
            if (denom < 1) {
                denom = 1;
            }
            long val = numerator / denom;
            if (negate) {
                val = -val;
            }
            finesine[i] = (int) val;
        }
        // cosine overlap: finesine[i + 8192/4] = sin(i + pi/2) = cos(i)... but we want cos table separately
        // We instead alias: cosine(a) = finesine[(a + ANG90 >> ANGLETOFINESHIFT) & FINEMASK]
        // The overlap at the end of finesine is purely an optimization Mocha uses; we provide it as well.
        for (int i = 0; i < FINEANGLES / 4; i++) {
            finesine[FINEANGLES + i] = finesine[i];
        }
        // finetangent[i] = tan((i - 2048) * pi / 4096) approximated as sin/cos for i in [0..4096)
        // Indices in [0..2048) are -pi/2..0; [2048..4096) are 0..pi/2.
        for (int i = 0; i < FINEANGLES / 2; i++) {
            int angle = (i + FINEANGLES / 4) & FINEMASK; // shift so middle = pi/2 (where tan blows up)
            int s = finesine[angle];
            int c = finesine[(angle + FINEANGLES / 4) & FINEMASK];
            if (Fixed.abs(c) < 4) {
                finetangent[i] = s < 0 ? Integer.MIN_VALUE : Integer.MAX_VALUE;
            } else {
                finetangent[i] = Fixed.div(s, c);
            }
        }
    }

    /** sin of a 32-bit binary angle (Doom's `angle_t`). */
    public static int sin(int angle) {
        return finesine[(angle >>> ANGLETOFINESHIFT) & FINEMASK];
    }

    /** cos of a 32-bit binary angle. */
    public static int cos(int angle) {
        return finesine[((angle >>> ANGLETOFINESHIFT) + (FINEANGLES / 4)) & FINEMASK];
    }
}
