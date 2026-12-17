package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.ENV_VULNERABILITY_MIRROR_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.DOWNLOAD_INDEX;
import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0016 (configuration 01): reports of the vulnerability types for a single asset, a vulnerability report
 * (VR) in English and German and a cert report (CR) in English. The pipeline downloads the vulnerability index once,
 * and each {@code create-document} invocation receives the directory of the vulnerability mirror.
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

        assertDocumentCreated(reportDocument("vr", "VR", "en_US"));
        assertDocumentCreated(reportDocument("vr", "VR", "de_DE"));
        assertDocumentCreated(reportDocument("cr", "CR", "en_US"));
    }

    private void assertCreateDocuments(GeneratedPipeline pipeline) {
        assertCreateDocumentIncluded(pipeline, reportDocument("vr", "VR", "en_US"), "VR", "en");
        assertCreateDocumentIncluded(pipeline, reportDocument("vr", "VR", "de_DE"), "VR", "de");
        assertCreateDocumentIncluded(pipeline, reportDocument("cr", "CR", "en_US"), "CR", "en");
        assertCreateDocumentCount(pipeline, 3);
    }

    private void assertMirrorForEachDocument(GeneratedPipeline pipeline) {
        String mirrorDir = ENV_VULNERABILITY_MIRROR_DIR.getKey();
        createDocumentInvocation(pipeline, reportDocument("cr", "CR", "en_US")).assertHasParameter(mirrorDir);
        createDocumentInvocation(pipeline, reportDocument("vr", "VR", "en_US")).assertHasParameter(mirrorDir);
        createDocumentInvocation(pipeline, reportDocument("vr", "VR", "de_DE")).assertHasParameter(mirrorDir);
    }
}
