package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.core.inventory.processor.model.Artifact;
import org.metaeffekt.core.inventory.processor.model.Inventory;
import org.metaeffekt.core.inventory.processor.reader.InventoryReader;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.CYCLONEDX_TO_INVENTORY;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.*;

/**
 * Test case 0013 (configuration 03): the {@code params} of an asset of type {@code cyclonedx} are passed to the
 * converter, which applies them to the inventory. One name is written with and one without the suffix {@code Enabled}.
 */
class TestCase0013Config03Test extends AbstractTestCase {

    private static final String POM = "convert/convert_cyclonedx-to-inventory.xml";

    @Test
    void localPipeline_passesParamsToConverter() throws IOException {
        PipelineStep conversion = generateLocalPipeline().step(Stage.EXTRACT, CYCLONEDX_TO_INVENTORY.getValue(), "sbom");

        conversion.assertParameter(PARAM_INCLUDE_METADATA_COMPONENT_ENABLED.getKey(), false);
        conversion.assertParameter(PARAM_INCLUDE_LICENSES_ENABLED.getKey(), true);
    }

    @Test
    void gitlabPipeline_passesParamsToConverter() throws IOException {
        List<String> lines = generateGitlabPipeline().mavenInvocations().stream()
                .filter(invocation -> invocation.get(0).contains(POM))
                .findFirst()
                .orElseThrow();

        String metadataArg = String.format("-D%s='false'", PARAM_INCLUDE_METADATA_COMPONENT_ENABLED.getKey());
        String licenseArg = String.format("-D%s='true'", PARAM_INCLUDE_LICENSES_ENABLED.getKey());

        assertTrue(lines.contains(metadataArg), lines.toString());
        assertTrue(lines.contains(licenseArg), lines.toString());
    }

    @Test
    @Tag(SYSTEM)
    void execution_converterAppliesParams() throws Exception {
        runLocalPipeline();

        Inventory inventory = new InventoryReader()
                .readInventory(stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx").toFile());

        // includeMetadataComponent=false: the component described by the document is not taken over
        assertTrue(inventory.getAssetMetaData().isEmpty(), inventory.getAssetMetaData().toString());

        // includeLicensesEnabled=true: the licenses of the components are taken over
        Artifact log4j = inventory.getArtifacts().stream()
                .filter(artifact -> "log4j-core-2.14.1".equals(artifact.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("log4j-core 2.14.1 expected"));
        assertEquals("Apache-2.0", log4j.get("Component Specified License"));
    }
}
