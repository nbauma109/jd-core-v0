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

    public Runnable createFromMethod(String label, int size) {
        return new Thread() {
            @Override
            public void run() {
                new Thread() {
                    {
                        setName(label);
                        setPriority(size);
                    }
                }.start();
            }
        };
    }

    public Thread createUsingEnclosingInstance() {
        return new Thread() {
            {
                setName(describe());
                setPriority(rank);
            }
        };
    }

    private int rank;

    private String describe() {
        return "enclosing";
    }

    public Thread createWithSuperArgumentAndCapture(ThreadGroup group, long id, int priority) {
        return new Thread(group, "worker") {
            {
                join(describe(), 0);
                setPriority(priority + (int) id);
            }

            private void join(String text, int unused) {
                setName(text);
            }
        };
    }

    public void createInLoops(String[] names, java.util.List<Object> sink) {
        for (int i = 0; i < names.length; i++) {
            String first = names[i];
            sink.add(new Thread() {
                {
                    setName(first);
                }
            });
        }
        for (long i = 0; i < names.length; i++) {
            long second = i;
            sink.add(new Thread() {
                {
                    setName("" + second);
                }
            });
        }
    }
}
