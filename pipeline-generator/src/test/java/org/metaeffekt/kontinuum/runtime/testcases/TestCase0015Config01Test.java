package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;

import static java.nio.file.Files.size;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.ENRICH_INVENTORY;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_ACTIVATE_OSV_PROVIDERS;

/**
 * Test case 0015 (configuration 01): a vulnerability report (VR) in English for a single asset.
 */
class TestCase0015Config01Test extends AbstractTestCase {

    @Test
    void localPipeline_doesNotPassUnsetOsvProviders() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        // an unset value must not be passed as the text "null", it would override the default of the processor
        PipelineStep enrichment = pipeline.step(Stage.ADVISE, ENRICH_INVENTORY, "a");
        assertFalse(enrichment.hasProperty(PARAM_ACTIVATE_OSV_PROVIDERS), enrichment.toString());
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsVulnerabilityReport() throws Exception {

        assertReportTemplateAvailable();

        runLocalPipeline();

        Path report = getResultProjectWorkspaceDir().resolve(Stage.REPORT.getStageDirectory())
                .resolve("report-a").resolve("report-a-VR-en_US.pdf");
        assertFileExists(report);
        assertTrue(size(report) > 0, "Report expected to be not empty: " + report);
    }

}
