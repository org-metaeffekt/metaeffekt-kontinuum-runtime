package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0016 (Configuration 01): VR (English and German) and CR for a single asset, checked in both pipelines and executed.
 */
class TestCase0016Config01Test extends AbstractTestCase {

    @Test
    void localPipeline_createsOneDocumentPerTypeAndLocale() throws IOException {
        assertCreateDocuments(generateLocalPipeline());
    }

    @Test
    void gitlabPipeline_createsOneDocumentPerTypeAndLocale() throws IOException {
        assertCreateDocuments(generateGitlabPipeline());
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsReports() throws Exception {
        runLocalPipeline();

        assertDocumentCreated(document("vr", "VR", "en_US"));
        assertDocumentCreated(document("vr", "VR", "de_DE"));
        assertDocumentCreated(document("cr", "CR", "en_US"));
    }

    private void assertCreateDocuments(GeneratedPipeline pipeline) {
        assertCreateDocumentIncluded(pipeline, document("vr", "VR", "en_US"), "VR", "en");
        assertCreateDocumentIncluded(pipeline, document("vr", "VR", "de_DE"), "VR", "de");
        assertCreateDocumentIncluded(pipeline, document("cr", "CR", "en_US"), "CR", "en");
        assertCreateDocumentCount(pipeline, 3);
    }

    private Path document(String reportId, String type, String locale) {
        return getReportFile(getResultProjectWorkspaceDir(), reportId, type, locale);
    }
}
