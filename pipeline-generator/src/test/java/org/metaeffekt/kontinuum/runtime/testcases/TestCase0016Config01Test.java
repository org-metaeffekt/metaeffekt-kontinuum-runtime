package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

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
    @Tag(ROUNDTRIP)
    void execution_createsReports() throws Exception {
        runLocalPipeline();

        assertDocumentCreated(document("vr", "VR", "en_US"));
        assertDocumentCreated(document("vr", "VR", "de_DE"));
        assertDocumentCreated(document("cr", "CR", "en_US"));
    }

    private void assertCreateDocuments(GeneratedPipeline pipeline) {
        assertCreateDocument(pipeline, document("vr", "VR", "en_US"), "VR", "en");
        assertCreateDocument(pipeline, document("vr", "VR", "de_DE"), "VR", "de");
        assertCreateDocument(pipeline, document("cr", "CR", "en_US"), "CR", "en");
        assertCreateDocumentCount(pipeline, 3);
    }

    private Path document(String reportId, String type, String locale) {
        return reportFile(getResultProjectWorkspaceDir(), reportId, type, locale);
    }
}
