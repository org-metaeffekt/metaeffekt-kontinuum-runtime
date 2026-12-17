package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.ENRICH_INVENTORY;
import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.assertDocumentCreated;

/**
 * Test case 0015 (configuration 01): a vulnerability report (VR) in English for a single asset.
 */
class TestCase0015Config01Test extends AbstractTestCase {

    @Test
    void localPipeline_doesNotPassUnsetOsvProviders() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        // an unset value must not be passed as the text "null", it would override the default of the processor
        pipeline.step(Stage.ADVISE, ENRICH_INVENTORY, "a").assertNoParameter("param.activate.osv.providers");
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsVulnerabilityReport() throws Exception {

        assertReportTemplateAvailable();
        assertMirrorConfigured();

        runLocalPipeline();

        assertDocumentCreated(reportDocument("report-a", "VR", "en_US"));
    }

}
