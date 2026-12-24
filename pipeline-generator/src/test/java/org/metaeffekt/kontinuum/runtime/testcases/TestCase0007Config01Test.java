package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.AGGREGATE_LICENSES;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.ENV_TMD_SOURCE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.INPUT_INVENTORY_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_REFERENCE_COMPONENTS_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_REFERENCE_INVENTORY_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_REFERENCE_LICENSES_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_TARGET_COMPONENTS_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_TARGET_LICENSES_DIR;

/**
 * Test case 0007: the initial license documentation {@code ild} aggregates the licenses and components of the
 * artifacts in the merged inventory of its report group. The {@code aggregate-licenses} invocation is checked in the
 * local and the GitLab pipeline, and the system test checks that the license of the single artifact
 * {@code cyclonedx-core-java} is aggregated.
 */
class TestCase0007Config01Test extends AbstractTestCase {
    private static final String POM = "util/util_aggregate-licenses.xml";

    private static final String REPORT_ID = "ild";
    private static final String REPORT_GROUP = REPORT_ID + "-ILD";

    private static final String MERGED_INVENTORY = REPORT_ID + "-merged-inventory.xlsx";
    private static final String LICENSES_DIR = "licenses";
    private static final String COMPONENTS_DIR = "components";
    private static final String REFERENCE_INVENTORY_DIR = "inventories/reference-inventory/inventory";
    private static final String TMD_SOURCE = "ae-kosmos";

    /** The folder of the license {@code Apache License 2.0} of the artifact in the input inventory. */
    private static final String LICENSE_FOLDER = "Apache-License-2.0";

    @Test
    void localPipeline_aggregatesLicenses() throws IOException {
        PipelineStep aggregation = generateLocalPipeline().step(Stage.REPORT, AGGREGATE_LICENSES, REPORT_GROUP);
        aggregation.assertContains(POM);
        assertLicenseAggregation(aggregation);
    }

    @Test
    void gitlabPipeline_aggregatesLicenses() throws IOException {
        assertLicenseAggregation(generateGitlabPipeline().mavenInvocation(POM));
    }

    @Test
    @Tag(SYSTEM)
    void execution_aggregatesLicenses() throws Exception {
        assertTmdConfigured();
        // the document generation after the aggregation requires the report templates of a workbench
        runLocalPipelineUntil(Stage.REPORT, AGGREGATE_LICENSES, REPORT_GROUP);

        Path licenseFolder = reportFile(LICENSES_DIR).resolve(LICENSE_FOLDER);
        assertTrue(Files.isDirectory(licenseFolder), "License was not aggregated: " + licenseFolder);
    }

    private void assertLicenseAggregation(PipelineStep aggregation) {
        aggregation.assertParameter(INPUT_INVENTORY_FILE, reportFile(MERGED_INVENTORY));
        aggregation.assertParameter(PARAM_REFERENCE_LICENSES_DIR, workbenchDir(LICENSES_DIR));
        aggregation.assertParameter(PARAM_REFERENCE_COMPONENTS_DIR, workbenchDir(COMPONENTS_DIR));
        aggregation.assertParameter(PARAM_REFERENCE_INVENTORY_DIR,
                getSharedWorkbenchDir().resolve(REFERENCE_INVENTORY_DIR) + "/");
        aggregation.assertParameter(PARAM_TARGET_LICENSES_DIR, reportFile(LICENSES_DIR) + "/");
        aggregation.assertParameter(PARAM_TARGET_COMPONENTS_DIR, reportFile(COMPONENTS_DIR) + "/");
        aggregation.assertParameter(ENV_TMD_SOURCE, TMD_SOURCE);
    }

    private Path reportFile(String fileName) {
        return stageFile(Stage.REPORT, REPORT_ID, fileName);
    }

    private String workbenchDir(String dirName) {
        return getWorkbenchDir().resolve(dirName) + "/";
    }
}
