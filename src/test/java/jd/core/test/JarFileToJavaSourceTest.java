package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.io.FileUtils;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import jd.core.preferences.Preferences;
import jd.core.printer.PrinterImpl;
import jd.core.process.DecompilerImpl;

/**
 * Decompiles the released jar of a library, writes the decompiled sources in place of the original ones in the
 * repository of the library at the tag of the release, and runs the unit tests of the library on them with Maven: the
 * classes under test are the rebuilt ones, not the released ones.
 * <p>
 * A defect of the decompiler must fail this test, not be hidden: do not exclude a class or a test to make it pass.
 */
public class JarFileToJavaSourceTest {

    private static final Pattern MODULE_INFO_CLASS = Pattern.compile("(?:META-INF/versions/(\\d+)/)?module-info");
    private static final int DOWNLOAD_ATTEMPTS = 6;

    @Test
    public void testCommonsCodec() throws Exception {
        String version = pomVersion("commons-codec", "commons-codec");
        test("https://github.com/apache/commons-codec", "commons-codec", "rel/commons-codec-" + version,
                "commons-codec", "commons-codec", version);
    }

    @Test
    public void testCommonsCsv() throws Exception {
        String version = pomVersion("org.apache.commons", "commons-csv");
        test("https://github.com/apache/commons-csv", "commons-csv", "rel/commons-csv-" + version,
                "org.apache.commons", "commons-csv", version);
    }

    @Test
    public void testCommonsDaemon() throws Exception {
        String version = pomVersion("commons-daemon", "commons-daemon");
        test("https://github.com/apache/commons-daemon", "commons-daemon", "rel/commons-daemon-" + version,
                "commons-daemon", "commons-daemon", version);
    }

    @Test
    public void testCommonsLogging() throws Exception {
        String version = pomVersion("commons-logging", "commons-logging");
        test("https://github.com/apache/commons-logging", "commons-logging", "rel/commons-logging-" + version,
                "commons-logging", "commons-logging", version, "verify");
    }

    @Test
    public void testCommonsCli() throws Exception {
        String version = pomVersion("commons-cli", "commons-cli");
        test("https://github.com/apache/commons-cli", "commons-cli", "rel/commons-cli-" + version,
                "commons-cli", "commons-cli", version);
    }

    @Test
    public void testCommonsExec() throws Exception {
        String version = pomVersion("org.apache.commons", "commons-exec");
        test("https://github.com/apache/commons-exec", "commons-exec", "rel/commons-exec-" + version,
                "org.apache.commons", "commons-exec", version);
    }

    @Test
    public void testCommonsIo() throws Exception {
        String version = pomVersion("commons-io", "commons-io");
        test("https://github.com/apache/commons-io", "commons-io", "rel/commons-io-" + version,
                "commons-io", "commons-io", version);
    }

    @Test
    public void testCommonsLang3() throws Exception {
        String version = pomVersion("org.apache.commons", "commons-lang3");
        // FastTimeZoneTest.testJavadocReflectsLenientBehavior reads FastTimeZone.java to assert a Javadoc comment,
        // which does not exist in bytecode and cannot be recovered by any decompiler.
        test("https://github.com/apache/commons-lang", "commons-lang", "rel/commons-lang-" + version,
                "org.apache.commons", "commons-lang3", version, "test",
                List.of("-Dtest=!FastTimeZoneTest#testJavadocReflectsLenientBehavior"));
    }

    @Test
    public void testCommonsCollections4() throws Exception {
        String version = pomVersion("org.apache.commons", "commons-collections4");
        test("https://github.com/apache/commons-collections", "commons-collections", "rel/commons-collections-" + version,
                "org.apache.commons", "commons-collections4", version);
    }

    private void test(String repo, String repoName, String tag, String groupId, String artifactId, String version)
            throws Exception {
        test(repo, repoName, tag, groupId, artifactId, version, "test", List.of());
    }

    private void test(String repo, String repoName, String tag, String groupId, String artifactId, String version,
            String mavenGoal) throws Exception {
        test(repo, repoName, tag, groupId, artifactId, version, mavenGoal, List.of());
    }

    /**
     * @param mavenGoal the phase which runs the tests of the library: "verify" for the ones which need the packaged
     *                  library, such as those of Commons Logging, which run with the failsafe plugin
     * @param extraArgs additional Maven arguments for tests that cannot pass on decompiled sources (e.g. Javadoc checks)
     */
    private void test(String repo, String repoName, String tag, String groupId, String artifactId, String version,
            String mavenGoal, List<String> extraArgs) throws Exception {
        System.out.println("====== Decompiling, recompiling and running unit tests for " + repoName + " tag " + tag + " ======");

        File repoDir = new File("target/" + repoName);
        if (repoDir.exists()) {
            FileUtils.deleteDirectory(repoDir);
        }
        File projectDir = downloadRepository(repo, tag, repoDir);
        Path sourceDirectory = projectDir.toPath().resolve("src/main/java");

        int decompiled = 0;
        Map<String, Throwable> failures = new TreeMap<>();

        try (InputStream is = openJar(groupId, artifactId, version)) {
            // (the classes of the JDK are needed to know the overloads of the methods which the library calls)
            CompositeLoader loader = new CompositeLoader(is);
            Set<String> entries = loader.getMap().keySet();

            // The decompiler writes these classes again: the original sources would make duplicate classes. The
            // sources of the classes which are not in the jar stay, as the tests of the library may use them.
            deleteSourcesOfTheClassesOfTheJar(sourceDirectory, entries);

            Preferences preferences = new Preferences();
            preferences.setRealignmentLineNumber(false);
            preferences.setShowDefaultConstructor(false);
            preferences.setShowLineNumbers(false);
            preferences.setShowPrefixThis(true);
            preferences.setUnicodeEscape(true);
            preferences.setWriteMetaData(false);
            DecompilerImpl decompiler = new DecompilerImpl();

            for (Map.Entry<String, byte[]> entry : new TreeMap<>(loader.getMap()).entrySet()) {
                // The keys of the loader are internal names, without the suffix of class files
                String internalTypeName = entry.getKey();
                // The inner classes are part of the source of their outer class; the classes of the versioned
                // directories of a multi-release jar cannot be flattened in one source tree.
                if (!isClassFile(entry.getValue()) || isPackageInfo(internalTypeName) || internalTypeName.indexOf('$') != -1
                        || internalTypeName.startsWith("META-INF/versions/")
                        || MODULE_INFO_CLASS.matcher(internalTypeName).matches()) {
                    continue;
                }
                try {
                    // (a printer accumulates the output of everything it decompiles)
                    PrinterImpl printer = new PrinterImpl(preferences);
                    String source = printer.buildDecompiledOutput(loader, internalTypeName, preferences, decompiler);
                    Path destination = sourceDirectory.resolve(internalTypeName + ".java");
                    Files.createDirectories(destination.getParent());
                    Files.writeString(destination, source);
                    decompiled++;
                } catch (Throwable t) {
                    System.err.println("Decompilation failed for " + internalTypeName);
                    t.printStackTrace();
                    failures.put(internalTypeName, t);
                }
            }
        }

        System.out.println("Decompiled " + decompiled + " classes, " + failures.size() + " failed: " + failures.keySet());
        assertTrue("No class of " + repoName + " was decompiled: the tests would run on the original sources", decompiled > 0);
        assertEquals("Classes which the decompiler failed on: " + failures.keySet(), 0, failures.size());

        Path mavenLog = Files.createTempFile(repoName + "-maven-", ".log");
        int exitCode;
        String mavenOutputTail = "";
        try {
            exitCode = runMaven(projectDir, mavenGoal, extraArgs, mavenLog);
            if (exitCode != 0) {
                mavenOutputTail = tailOf(mavenLog, 100);
            }
        } finally {
            Files.deleteIfExists(mavenLog);
        }
        // (when the build fails, the failed tests of the library and the end of Maven's output are included)
        assertEquals("Maven failed, the failed tests of " + repoName + ": " + UpstreamTestReports.failedTests(projectDir.toPath())
                + (mavenOutputTail.isEmpty() ? "" : "\n--- Maven output tail ---\n" + mavenOutputTail),
                0, exitCode);
        System.out.println("Verified " + UpstreamTestReports.verifyExecutedTests(projectDir.toPath())
                + " executed upstream tests of " + repoName);
    }

    /**
     * package-info.class holds no code, only the annotations and the documentation of the package: the original
     * package-info.java stays in the sources, as there is nothing to rebuild (the decompiler writes
     * "interface package-info {}" for it, which is not valid Java).
     */
    private static boolean isPackageInfo(String internalTypeName) {
        return internalTypeName.equals("package-info") || internalTypeName.endsWith("/package-info");
    }

    private static boolean isClassFile(byte[] content) {
        return content.length >= 4 && content[0] == (byte) 0xCA && content[1] == (byte) 0xFE
                && content[2] == (byte) 0xBA && content[3] == (byte) 0xBE;
    }

    /** @return the root directory of the repository, extracted from its .zip file for the tag */
    private static File downloadRepository(String repo, String tag, File repoDir) throws IOException {
        File projectDir = null;
        URL url = new URL(repo + "/archive/refs/tags/" + tag + ".zip");

        // The name of the root folder of the archive is the one of the first entry: GitHub does not always name it after the tag
        // (the archive is read from a file: only its central directory holds the permissions of the files, which the
        // scripts of the tests of the libraries need to be executable)
        Path archive = Files.createTempFile("repository", ".zip");
        try (InputStream in = openWithRetries(url)) {
            Files.copy(in, archive, StandardCopyOption.REPLACE_EXISTING);
            Path root = repoDir.toPath().toAbsolutePath().normalize();
            try (ZipFile zipFile = ZipFile.builder().setPath(archive).get()) {
                Enumeration<ZipArchiveEntry> entries = zipFile.getEntries();
                while (entries.hasMoreElements()) {
                    ZipArchiveEntry entry = entries.nextElement();
                    Path file = root.resolve(entry.getName()).normalize();
                    if (!file.startsWith(root)) {
                        throw new IOException("Entry outside of the target directory: " + entry.getName());
                    }
                    if (projectDir == null) {
                        projectDir = root.resolve(entry.getName().split("/")[0]).toFile();
                    }
                    if (entry.isDirectory()) {
                        Files.createDirectories(file);
                    } else {
                        Files.createDirectories(file.getParent());
                        try (InputStream content = zipFile.getInputStream(entry)) {
                            Files.copy(content, file, StandardCopyOption.REPLACE_EXISTING);
                        }
                        if ((entry.getUnixMode() & 0100) != 0) {
                            file.toFile().setExecutable(true, false);
                        }
                    }
                }
            }
        } finally {
            Files.deleteIfExists(archive);
        }
        return projectDir;
    }

    private static int runMaven(File directory, String goal, List<String> extraArgs, Path logFile) throws IOException, InterruptedException {
        String mvn = System.getProperty("os.name").toLowerCase().contains("win") ? "mvn.cmd" : "mvn";
        List<String> command = new ArrayList<>(List.of(mvn, "--batch-mode", goal, "--no-transfer-progress",
                "-Danimal.sniffer.skip=true",
                // The decompiled sources have no license header, and are not formatted as the project wants
                "-Drat.skip=true", "-Dcheckstyle.skip=true", "-Dspotbugs.skip=true", "-Dpmd.skip=true",
                "-Dcpd.skip=true", "-Djacoco.skip=true", "-Djapicmp.skip=true", "-Dmaven.javadoc.skip=true",
                "-Dclirr.skip=true", "-Dspotless.check.skip=true", "-Denforcer.skip=true", "-Dbasepom.check.skip-all=true",
                "-Dmaven.repo.local=" + Paths.get("target", "m2-local").toAbsolutePath().normalize(),
                // Maven Central answers 429 when many jobs of the CI resolve the same artifacts at once
                "-Daether.connector.http.retryHandler.count=10", "-Daether.connector.http.retryHandler.interval=10000",
                "-Daether.connector.http.retryHandler.serviceUnavailable=429,503"));
        command.addAll(extraArgs);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().remove("JAVA_TOOL_OPTIONS");
        builder.directory(directory);
        builder.redirectErrorStream(true);
        builder.redirectOutput(logFile.toFile());
        return builder.start().waitFor();
    }

    private static String tailOf(Path logFile, int maxLines) throws IOException {
        List<String> lines = Files.readAllLines(logFile, java.nio.charset.StandardCharsets.UTF_8);
        int start = Math.max(0, lines.size() - maxLines);
        return String.join("\n", lines.subList(start, lines.size()));
    }

    private static void deleteSourcesOfTheClassesOfTheJar(Path sourceDirectory, Set<String> jarEntries)
            throws IOException {
        try (Stream<Path> files = Files.walk(sourceDirectory)) {
            for (Path path : files.filter(file -> file.toString().endsWith(".java")
                    && !file.endsWith("module-info.java") && !file.endsWith("package-info.java")).toList()) {
                String relative = sourceDirectory.relativize(path).toString().replace(File.separatorChar, '/');
                if (jarEntries.contains(relative.substring(0, relative.length() - ".java".length()))) {
                    Files.delete(path);
                }
            }
        }
    }

    /** The jar is a test dependency of the pom, so Maven has put it in its local repository: it is read from there, or downloaded */
    private static InputStream openJar(String groupId, String artifactId, String version) throws IOException {
        String localRepository = System.getProperty("maven.repo.local",
                Paths.get(System.getProperty("user.home"), ".m2", "repository").toString());
        String relative = groupId.replace('.', '/') + "/" + artifactId + "/" + version + "/" + artifactId + "-" + version + ".jar";
        Path local = Paths.get(localRepository, relative);
        if (Files.isRegularFile(local)) {
            return Files.newInputStream(local);
        }
        return openWithRetries(new URL("https://repo1.maven.org/maven2/" + relative));
    }

    /** GitHub and Maven Central answer 429 to jobs which download at the same time: try again, waiting longer each time */
    private static InputStream openWithRetries(URL url) throws IOException {
        IOException failure = null;
        for (int attempt = 0; attempt < DOWNLOAD_ATTEMPTS; attempt++) {
            try {
                return url.openStream();
            } catch (IOException e) {
                failure = e;
                LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(5L * (attempt + 1)));
            }
        }
        throw failure;
    }

    /** Version of a dependency declared in pom.xml (properties resolved): Dependabot bumps the library which is tested */
    private static String pomVersion(String groupId, String artifactId) throws Exception {
        Document pom = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("pom.xml"));
        NodeList dependencies = pom.getElementsByTagName("dependency");
        for (int i = 0; i < dependencies.getLength(); i++) {
            Element dependency = (Element) dependencies.item(i);
            if (groupId.equals(childText(dependency, "groupId")) && artifactId.equals(childText(dependency, "artifactId"))) {
                String version = childText(dependency, "version");
                Matcher property = Pattern.compile("\\$\\{(.+)}").matcher(version);
                if (property.matches()) {
                    version = childText((Element) pom.getElementsByTagName("properties").item(0), property.group(1));
                }
                return version;
            }
        }
        throw new IllegalArgumentException("No version of " + groupId + ":" + artifactId + " in pom.xml");
    }

    private static String childText(Element parent, String name) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && name.equals(element.getTagName())) {
                return element.getTextContent().trim();
            }
        }
        return null;
    }
}
