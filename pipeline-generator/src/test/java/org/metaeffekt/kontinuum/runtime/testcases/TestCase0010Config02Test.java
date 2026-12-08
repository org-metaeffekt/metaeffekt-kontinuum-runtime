package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test case 0010 (configuration 02): SPDX generation is disabled, CycloneDX generation is enabled. The pipeline must
 * contain the CycloneDX conversions, but no SPDX conversion. Nothing is executed.
 */
class TestCase0010Config02Test extends AbstractTestCase {

    private static final String SPDX_PROCESSOR = "inventory-to-spdx";
    private static final String SPDX_POM = "convert/convert_inventory-to-spdx.xml";

    @Test
    void localPipeline_hasNoSpdxConversion() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertFalse(pipeline.toString().contains(SPDX_PROCESSOR), pipeline.toString());
        assertFalse(pipeline.toString().contains(SPDX_POM), pipeline.toString());

        // the rest of the pipeline is still generated
        pipeline.step(Stage.PREPARE, "inventory-to-cyclonedx", "a");
        pipeline.step(Stage.SUMMARIZE, "inventory-to-cyclonedx", "b");
    }

    @Test
    void gitlabPipeline_hasNoSpdxConversion() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertTrue(pipeline.mavenInvocations().stream().noneMatch(lines -> lines.get(0).contains(SPDX_POM)),
                pipeline.toString());
        assertTrue(pipeline.mavenInvocations().stream()
                           .anyMatch(lines -> lines.get(0).contains("convert/convert_inventory-to-cyclonedx.xml")),
                pipeline.toString());
    }
}
