package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.ENV_VULNERABILITY_MIRROR_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.DOWNLOAD_INDEX;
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
    void localPipeline_passesMirrorToEachDocument() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.PRE, DOWNLOAD_INDEX, "pipeline");
        assertMirrorForEachDocument(pipeline);
    }

    @Test
    void gitlabPipeline_passesMirrorToEachDocument() throws IOException {
        assertMirrorForEachDocument(generateGitlabPipeline());
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsReports() throws Exception {
        assertMirrorConfigured();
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

    private void assertMirrorForEachDocument(GeneratedPipeline pipeline) {
        String mirrorDir = ENV_VULNERABILITY_MIRROR_DIR.getKey();
        createDocumentInvocation(pipeline, document("cr", "CR", "en_US")).assertHasParameter(mirrorDir);
        createDocumentInvocation(pipeline, document("vr", "VR", "en_US")).assertHasParameter(mirrorDir);
        createDocumentInvocation(pipeline, document("vr", "VR", "de_DE")).assertHasParameter(mirrorDir);
    }

    private Path document(String reportId, String type, String locale) {
        return getReportFile(getResultProjectWorkspaceDir(), reportId, type, locale);
    }
}
