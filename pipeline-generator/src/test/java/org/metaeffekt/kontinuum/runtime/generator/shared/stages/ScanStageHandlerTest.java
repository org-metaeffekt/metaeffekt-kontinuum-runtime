package org.metaeffekt.kontinuum.runtime.generator.shared.stages;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.TestUtils;
import org.metaeffekt.kontinuum.runtime.generator.shared.Pipeline;
import org.metaeffekt.kontinuum.runtime.generator.shared.PipelineExecution;
import org.metaeffekt.kontinuum.runtime.models.local.LocalConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.OverwriteOptions;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.Processors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanStageHandlerTest {

    private static PipelineConfiguration pipelineConfiguration;
    private static LocalConfiguration localConfiguration;

    @BeforeAll
    public static void setUp() {
        pipelineConfiguration = TestUtils.buildMinimalPipelineConfiguration();
        localConfiguration = TestUtils.buildMinimalLocalConfiguration();
    }

    @Test
    public void testLocalScanEnabled() {
        OverwriteOptions overwriteOptions = new OverwriteOptions();
        overwriteOptions.setForceEnableLocalScan(true);
        LocalConfiguration localConfiguration = ScanStageHandlerTest.localConfiguration.toBuilder()
                .overwriteOptions(overwriteOptions)
                .build();
        Pipeline pipeline = new Pipeline(pipelineConfiguration, localConfiguration);
        PipelineExecution pipelineExecution = pipeline.generatePipeline();
        boolean containsScanProcessor = pipelineExecution.getAllProcessors()
                .stream()
                .anyMatch(p -> p.getId().equals(Processors.SCAN_INVENTORY.getId()));
        assertTrue(containsScanProcessor);
    }

    @Test
    public void testLocalScanDisabled() {
        Pipeline pipeline = new Pipeline(pipelineConfiguration, localConfiguration);
        PipelineExecution pipelineExecution = pipeline.generatePipeline();
        boolean containsScanProcessor = pipelineExecution.getAllProcessors()
                .stream()
                .anyMatch(p -> p.getId().equals(Processors.SCAN_INVENTORY.getId()));
        assertFalse(containsScanProcessor);
    }
}
