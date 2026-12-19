package jd.core.test;

import java.io.Closeable;
import java.io.InputStream;
import java.io.FileInputStream;

@SuppressWarnings("all") public class OverloadWithSubtypeParameter {

    /** Calls the overload of the supertype: without a cast the one of the subtype is called, which is this method. */
    static int count(FileInputStream first, FileInputStream second) {
        return count((InputStream) first, second);
    }

    static int count(InputStream first, InputStream second) {
        return first == second ? 1 : 2;
    }
}
