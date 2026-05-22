package m;

/**
 * Doom fixed-point math. Q16.16 signed integers.
 *
 *   FRACUNIT = 65536 (1.0 in fixed point)
 *   FRACBITS = 16
 *
 * Mocha Doom's m.fixed_t has many static helpers; we inline the ones the
 * renderer actually uses so we don't need to import unused code.
 */
public final class Fixed {
    public static final int FRACBITS = 16;
    public static final int FRACUNIT = 1 << FRACBITS;

    private Fixed() {
    }

    public static int mul(int a, int b) {
        return (int) (((long) a * (long) b) >> FRACBITS);
    }

    public static int div(int a, int b) {
        if ((Math.abs(a) >> 14) >= Math.abs(b)) {
            return ((a ^ b) < 0) ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        }
        long result = ((long) a << FRACBITS) / b;
        return (int) result;
    }

    public static int abs(int v) {
        return v < 0 ? -v : v;
    }
}
