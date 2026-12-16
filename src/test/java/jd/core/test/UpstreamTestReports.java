package jd.core.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Element;
import org.xml.sax.SAXException;

/** Reads the Surefire reports of an upstream build: a successful Maven run is not enough if no test ran. */
final class UpstreamTestReports {

    private UpstreamTestReports() {
    }

    /** The unit tests are run by surefire, the integration tests by failsafe */
    private static final Set<String> REPORT_DIRECTORIES = Set.of("surefire-reports", "failsafe-reports");

    /**
     * @return the number of tests executed (not skipped) below the directory
     * @throws IOException if a test failed or errored, or if no test was executed
     */
    static long verifyExecutedTests(Path directory) throws IOException {
        long executed = 0;
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path report : paths.filter(Files::isRegularFile)
                    .filter(path -> REPORT_DIRECTORIES.contains(path.getParent().getFileName().toString()))
                    .filter(path -> path.getFileName().toString().startsWith("TEST-")
                            && path.toString().endsWith(".xml"))
                    .toList()) {
                executed += executedTests(report);
            }
        }
        if (executed <= 0) {
            throw new IOException("Maven succeeded without executing any tests in " + directory);
        }
        return executed;
    }

    private static long executedTests(Path report) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Element suite = factory.newDocumentBuilder().parse(report.toFile()).getDocumentElement();
            if (Long.parseLong(suite.getAttribute("failures")) != 0
                    || Long.parseLong(suite.getAttribute("errors")) != 0) {
                throw new IOException("Failed tests in " + report);
            }
            long skipped = suite.hasAttribute("skipped") ? Long.parseLong(suite.getAttribute("skipped")) : 0;
            return Long.parseLong(suite.getAttribute("tests")) - skipped;
        } catch (ParserConfigurationException | SAXException | NumberFormatException e) {
            throw new IOException("Cannot verify test report " + report, e);
        }
    }
}
