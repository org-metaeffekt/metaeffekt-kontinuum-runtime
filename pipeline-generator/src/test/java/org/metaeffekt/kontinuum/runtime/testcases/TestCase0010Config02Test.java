package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.INVENTORY_TO_CYCLONEDX;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.INVENTORY_TO_SPDX;

/**
 * Test case 0010 (configuration 02): SPDX generation is disabled, CycloneDX generation is enabled. The pipeline must
 * contain the CycloneDX conversions, but no SPDX conversion. Nothing is executed.
 */
class TestCase0010Config02Test extends AbstractTestCase {

    @Test
    void localPipeline_hasNoSpdxConversion() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertFalse(pipeline.toString().contains(INVENTORY_TO_SPDX.getId()), pipeline.toString());
        assertFalse(pipeline.toString().contains(INVENTORY_TO_SPDX.getPath()), pipeline.toString());

        // the rest of the pipeline is still generated
        pipeline.step(Stage.PREPARE, INVENTORY_TO_CYCLONEDX, "a");
        pipeline.step(Stage.SUMMARIZE, INVENTORY_TO_CYCLONEDX, "b");
    }

    @Test
    void gitlabPipeline_hasNoSpdxConversion() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertTrue(pipeline.mavenInvocations().stream()
                           .noneMatch(lines -> lines.get(0).contains(INVENTORY_TO_SPDX.getPath())),
                pipeline.toString());
        assertTrue(pipeline.mavenInvocations().stream()
                           .anyMatch(lines -> lines.get(0).contains(INVENTORY_TO_CYCLONEDX.getPath())),
                pipeline.toString());
    }
}
