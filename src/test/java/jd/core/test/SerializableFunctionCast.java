package jd.core.test;

import java.io.Serializable;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.regex.Pattern;

/** The method reference is cast to the parameterized function which the constructor takes (the shape of commons-io RegexFileFilter) */
public class SerializableFunctionCast {

    private final Pattern pattern;

    private final transient Function<Path, String> pathToString;

    public SerializableFunctionCast(Pattern pattern) {
        this(pattern, (Function<Path, String> & Serializable) SerializableFunctionCast::fileName);
    }

    public SerializableFunctionCast(Pattern pattern, Function<Path, String> pathToString) {
        this.pattern = pattern;
        this.pathToString = pathToString;
    }

    static String fileName(Path path) {
        return path.getFileName().toString();
    }

    public boolean accept(Path path) {
        return pattern.matcher(pathToString.apply(path)).matches();
    }
}
