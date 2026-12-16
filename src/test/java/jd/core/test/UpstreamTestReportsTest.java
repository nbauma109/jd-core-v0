package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class UpstreamTestReportsTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private Path report(String directory, String name, String content) throws Exception {
        Path reports = folder.getRoot().toPath().resolve(directory);
        Files.createDirectories(reports);
        Path file = reports.resolve(name);
        Files.writeString(file, content);
        return file;
    }

    @Test
    public void failedAndErroredTestsAreNamed() throws Exception {
        report("project/target/surefire-reports", "TEST-a.AlphaTest.xml",
                "<testsuite tests=\"3\" failures=\"1\" errors=\"1\">"
                + "<testcase classname=\"a.AlphaTest\" name=\"passes\"/>"
                + "<testcase classname=\"a.AlphaTest\" name=\"fails\"><failure message=\"Expected X&#10;second line\"/></testcase>"
                + "<testcase classname=\"a.AlphaTest\" name=\"errors\"><error message=\"boom\"/></testcase>"
                + "</testsuite>");
        report("project/target/failsafe-reports", "TEST-b.BetaIT.xml",
                "<testsuite tests=\"1\" failures=\"1\" errors=\"0\">"
                + "<testcase classname=\"b.BetaIT\" name=\"integration\"><failure message=\"nothing thrown\"/></testcase>"
                + "</testsuite>");
        report("project/target/other", "TEST-c.GammaTest.xml",
                "<testsuite><testcase classname=\"c.GammaTest\" name=\"ignored\"><failure message=\"not a report\"/></testcase></testsuite>");

        List<String> failed = UpstreamTestReports.failedTests(folder.getRoot().toPath());

        assertEquals(failed.toString(), 3, failed.size());
        assertTrue(failed.toString(), failed.contains("a.AlphaTest.fails: Expected X"));
        assertTrue(failed.toString(), failed.contains("a.AlphaTest.errors: boom"));
        assertTrue(failed.toString(), failed.contains("b.BetaIT.integration: nothing thrown"));
    }

    @Test
    public void noFailedTest() throws Exception {
        report("project/target/surefire-reports", "TEST-a.AlphaTest.xml",
                "<testsuite tests=\"1\" failures=\"0\" errors=\"0\"><testcase classname=\"a.AlphaTest\" name=\"passes\"/></testsuite>");

        assertTrue(UpstreamTestReports.failedTests(folder.getRoot().toPath()).isEmpty());
    }
}
