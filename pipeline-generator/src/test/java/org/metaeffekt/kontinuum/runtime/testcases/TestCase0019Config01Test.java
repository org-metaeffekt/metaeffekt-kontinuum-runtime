package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0019 (configuration 01): a vulnerability summary report (VSR) in English for a single asset.
 */
class TestCase0019Config01Test extends AbstractTestCase {

    @Test
    void localPipeline_createsDocument() throws IOException {
        assertCreateDocumentIncluded(generateLocalPipeline(), document(), "VSR", "en");
    }

    @Test
    void gitlabPipeline_createsDocument() throws IOException {
        assertCreateDocumentIncluded(generateGitlabPipeline(), document(), "VSR", "en");
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsVulnerabilitySummaryReport() throws Exception {
        assertMirrorConfigured();
        runLocalPipeline();

        assertDocumentCreated(document());
    }

    private Path document() {
        return getReportFile(getResultProjectWorkspaceDir(), "vsr", "VSR", "en_US");
    }
}
