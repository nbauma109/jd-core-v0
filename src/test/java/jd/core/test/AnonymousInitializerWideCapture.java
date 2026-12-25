package jd.core.test;

public class AnonymousInitializerWideCapture {
    public Thread create(long id, double ratio, String name, long[] ids, String[][] names) {
        return new Thread() {
            {
                setName(name + id);
                setPriority((int) ratio + ids.length + names.length);
            }
        };
    }
}
