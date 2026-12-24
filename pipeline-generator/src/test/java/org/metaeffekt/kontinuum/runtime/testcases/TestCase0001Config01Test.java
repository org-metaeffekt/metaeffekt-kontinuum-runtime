package org.metaeffekt.kontinuum.runtime.testcases;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;

import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.DOWNLOAD_ASSET;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.ENRICH_WITH_REFERENCE;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.EXECUTE_KOTLIN_SCRIPT;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.INPUT_KOTLIN_SCRIPT_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_ASSET_URL;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_REFERENCE_INVENTORY_DIR;

/**
 * Test case 0001: the already prepared inventory of asset {@code app} is fetched, and the extraction script of the
 * nested asset {@code a} selects the inventory of the single artifact matching {@code a-.*} from the inventories of
 * the workbench.
 */
@Slf4j
class TestCase0001Config01Test extends AbstractTestCase {

    @Test
    void localPipeline_resolvesAbsolutePaths() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.FETCH, DOWNLOAD_ASSET, "app")
                .assertParameter(PARAM_ASSET_URL, "file:" + getTestCaseWorkspaceDir().resolve("02_prepared/app/app-inventory.xlsx"));

        PipelineStep selection = pipeline.step(Stage.EXTRACT, EXECUTE_KOTLIN_SCRIPT, "a");
        selection.assertParameter(INPUT_KOTLIN_SCRIPT_FILE, getTestCaseWorkbenchDir().resolve("scripts/select-inventory.kts"));
        selection.assertContains("\"inventoriesDir\":\"" + getTestCaseWorkbenchDir() + "/inventories\"");
        selection.assertContains("\"artifactIdPattern\":\"a-.*\"");

        pipeline.step(Stage.PREPARE, ENRICH_WITH_REFERENCE, "app")
                // the generator writes directories with a trailing slash
                .assertParameter(PARAM_REFERENCE_INVENTORY_DIR, getSharedWorkbenchDir().resolve("inventories/reference-inventory/inventory") + "/");

        // Mirror step is not required for this test case
        pipeline.assertNoSteps(Stage.PRE);
    }

    @Test
    @Tag(SYSTEM)
    void execution_copiesMatchingInventory() throws Exception {
        runLocalPipeline();

        assertSameContent(getTestCaseWorkbenchDir().resolve("inventories/a-1.15-inventory.xlsx"),
                stageFile(Stage.EXTRACT, "a", "a-inventory.xlsx"));
    }

}
