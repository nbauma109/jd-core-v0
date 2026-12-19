package jd.core.test;

@SuppressWarnings("all") public class OverloadWithWidenedPrimitive {

    double rate;

    /** Calls the overload of double: without the cast the overload of long is called, which is this method. */
    void setRate(long rate) {
        setRate((double) rate);
    }

    void setRate(double rate) {
        if (rate <= 0) {
            throw new IllegalArgumentException("Rate " + rate + " must be > 0.");
        }
        this.rate = rate;
    }
}
