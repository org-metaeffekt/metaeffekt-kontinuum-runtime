package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test case 0011 (configuration 02): the configuration has no {@code options} section at all. BOM generation is off
 * by default, so the pipeline must contain neither a CycloneDX nor an SPDX conversion, and the configuration must be
 * accepted without a BOM organization. Nothing is executed.
 */
class TestCase0011Config02Test extends AbstractTestCase {

    private static final String CYCLONEDX_POM = "convert/convert_inventory-to-cyclonedx.xml";
    private static final String SPDX_POM = "convert/convert_inventory-to-spdx.xml";

    @Test
    void localPipeline_hasNoBomConversion() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertFalse(pipeline.toString().contains("inventory-to-cyclonedx"), pipeline.toString());
        assertFalse(pipeline.toString().contains("inventory-to-spdx"), pipeline.toString());

        // the rest of the pipeline is still generated
        pipeline.step(Stage.PREPARE, "enrich-with-reference", "a");
        pipeline.step(Stage.PREPARE, "enrich-with-reference", "b");
    }

    @Test
    void gitlabPipeline_hasNoBomConversion() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertTrue(pipeline.mavenInvocations().stream()
                           .noneMatch(lines -> lines.get(0).contains(CYCLONEDX_POM) || lines.get(0).contains(SPDX_POM)),
                pipeline.toString());
        assertFalse(pipeline.mavenInvocations().isEmpty(), pipeline.toString());
    }
}
