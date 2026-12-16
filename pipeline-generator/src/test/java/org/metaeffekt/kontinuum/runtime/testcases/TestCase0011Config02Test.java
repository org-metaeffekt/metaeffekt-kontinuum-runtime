package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.ENRICH_WITH_REFERENCE;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.INVENTORY_TO_CYCLONEDX;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.INVENTORY_TO_SPDX;

/**
 * Test case 0011 (configuration 02): the configuration has no {@code options} section at all. BOM generation is off
 * by default, so the pipeline must contain neither a CycloneDX nor an SPDX conversion, and the configuration must be
 * accepted without a BOM organization. Nothing is executed.
 */
class TestCase0011Config02Test extends AbstractTestCase {

    @Test
    void localPipeline_hasNoBomConversion() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertFalse(pipeline.toString().contains(INVENTORY_TO_CYCLONEDX.getId()), pipeline.toString());
        assertFalse(pipeline.toString().contains(INVENTORY_TO_SPDX.getId()), pipeline.toString());

        // the rest of the pipeline is still generated
        pipeline.step(Stage.PREPARE, ENRICH_WITH_REFERENCE, "a");
        pipeline.step(Stage.PREPARE, ENRICH_WITH_REFERENCE, "b");
    }

    @Test
    void gitlabPipeline_hasNoBomConversion() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertTrue(pipeline.mavenInvocations().stream()
                           .noneMatch(lines -> lines.get(0).contains(INVENTORY_TO_CYCLONEDX.getPath())
                                            || lines.get(0).contains(INVENTORY_TO_SPDX.getPath())),
                pipeline.toString());
        assertFalse(pipeline.mavenInvocations().isEmpty(), pipeline.toString());
    }
}
