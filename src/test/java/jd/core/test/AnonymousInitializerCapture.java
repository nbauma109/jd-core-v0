package jd.core.test;

public class AnonymousInitializerCapture {
    public Thread create(long id, double ratio, String name, long[] ids, String[][] names) {
        return new Thread() {
            {
                setName(name + id);
                setPriority((int) ratio + ids.length + names.length);
            }
        };
    }

    public Thread createAlsoUsedByMethod(long id, int priority) {
        return new Thread() {
            {
                setPriority(priority + (int) id);
            }

            @Override
            public void run() {
                setPriority(priority);
            }
        };
    }

    public Thread createNested(int priority, String name) {
        return new Thread() {
            {
                setContextClassLoader(new ClassLoader() {
                    {
                        setDefaultAssertionStatus(name.isEmpty());
                        clearAssertionStatus();
                        setPackageAssertionStatus(name, priority > 0);
                    }
                });
            }
        };
    }
}
