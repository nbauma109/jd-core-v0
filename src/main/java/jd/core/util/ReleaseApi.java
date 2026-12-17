package jd.core.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.JavaClass;

/**
 * The API of the JDK as it was in a release, read in the 'ct.sym' file of the JDK which runs the decompiler (the file
 * which 'javac --release' compiles against). The classes which the decompiler loads are the ones of the running JDK: a
 * method which it finds there may not exist in the release which the decompiled class was compiled for.
 */
public final class ReleaseApi {

    private static final String SIGNATURE_EXTENSION = ".sig";

    /** What 'ct.sym' says of a class in a release */
    private record ClassInRelease(boolean knownByCtSym, Set<String> methods) {
        static final ClassInRelease UNKNOWN = new ClassInRelease(false, Set.of());
        /** a class of the JDK which does not exist yet in the release */
        static final ClassInRelease ABSENT = new ClassInRelease(true, Set.of());
    }

    private static final Map<String, ClassInRelease> CLASSES_IN_RELEASE = new ConcurrentHashMap<>();

    private static FileSystem ctSym;
    private static boolean ctSymLoaded;

    private ReleaseApi() {
    }

    /**
     * @param release the release which the class is compiled for: 8 for a class file of major version 52
     * @return false only if the method is known not to exist in this release: true when the running JDK is the
     *         release or older, when 'ct.sym' is not available, or when the class is not one of the JDK
     */
    public static boolean hasMethod(String internalClassName, String name, String descriptor, int release) {
        // ('ct.sym' starts at the release 8)
        if (release < 8 || release >= Runtime.version().feature()) {
            return true;
        }
        ClassInRelease classInRelease = CLASSES_IN_RELEASE.computeIfAbsent(release + ":" + internalClassName,
                key -> read(internalClassName, release));
        return !classInRelease.knownByCtSym() ? true : classInRelease.methods().contains(name + descriptor);
    }

    private static ClassInRelease read(String internalClassName, int release) {
        FileSystem fileSystem = ctSym();
        if (fileSystem == null) {
            return ClassInRelease.UNKNOWN;
        }
        try {
            boolean knownByCtSym = false;
            // the directories are named after the releases which hold them: "89" for the releases 8 and 9, "A" for 10
            char releaseLetter = Character.toUpperCase(Character.forDigit(release, 36));
            for (Path directory : directories(fileSystem)) {
                boolean holdsRelease = directory.getFileName().toString().indexOf(releaseLetter) != -1;
                for (Path module : modules(directory)) {
                    Path signature = module.resolve(internalClassName + SIGNATURE_EXTENSION);
                    if (Files.exists(signature)) {
                        knownByCtSym = true;
                        if (holdsRelease) {
                            return new ClassInRelease(true, methodsOf(signature));
                        }
                    }
                }
            }
            return knownByCtSym ? ClassInRelease.ABSENT : ClassInRelease.UNKNOWN;
        } catch (IOException e) {
            return ClassInRelease.UNKNOWN;
        }
    }

    private static Set<String> methodsOf(Path signature) throws IOException {
        try (InputStream is = Files.newInputStream(signature)) {
            JavaClass javaClass = new ClassParser(is, signature.toString()).parse();
            Set<String> methods = new HashSet<>();
            for (org.apache.bcel.classfile.Method method : javaClass.getMethods()) {
                methods.add(method.getName() + method.getSignature());
            }
            return methods;
        }
    }

    private static List<Path> directories(FileSystem fileSystem) throws IOException {
        List<Path> directories = new ArrayList<>();
        for (Path root : fileSystem.getRootDirectories()) {
            try (Stream<Path> children = Files.list(root)) {
                children.filter(Files::isDirectory).forEach(directories::add);
            }
        }
        return directories;
    }

    private static List<Path> modules(Path directory) throws IOException {
        try (Stream<Path> children = Files.list(directory)) {
            return children.filter(Files::isDirectory).toList();
        }
    }

    private static synchronized FileSystem ctSym() {
        if (!ctSymLoaded) {
            ctSymLoaded = true;
            Path path = Path.of(System.getProperty("java.home"), "lib", "ct.sym");
            if (Files.isRegularFile(path)) {
                try {
                    ctSym = FileSystems.newFileSystem(path);
                } catch (IOException | RuntimeException e) {
                    ctSym = null;
                }
            }
        }
        return ctSym;
    }
}
