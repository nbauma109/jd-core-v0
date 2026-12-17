package jd.core.test;

/** A long which is decremented in a loop is not incremented (the shape of commons-io CharSequenceInputStream.skip) */
public class LongDecrement {

    private int available = 5;

    public int read() {
        return available--;
    }

    public long skip(long n) {
        long skipped = 0L;
        while (n > 0L && available > 0) {
            read();
            n--;
            skipped++;
        }
        return skipped;
    }

    public long skipTwo(long n) {
        long skipped = 0L;
        while (n > 0L) {
            n -= 2;
            skipped--;
        }
        return skipped;
    }
}
