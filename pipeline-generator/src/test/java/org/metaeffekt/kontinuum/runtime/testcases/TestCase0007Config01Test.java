package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test case 0007: the initial license documentation {@code ild} aggregates the licenses and components of the
 * artifacts in the merged inventory of its report group. The {@code aggregate-licenses} invocation is checked in the
 * local and the GitLab pipeline, and the roundtrip checks that the license of the single artifact
 * {@code cyclonedx-core-java} is aggregated.
 */
class TestCase0007Config01Test extends AbstractTestCase {

    private static final String PROCESSOR = "aggregate-licenses";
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
        PipelineStep aggregation = generateLocalPipeline().step(Stage.REPORT, PROCESSOR, REPORT_GROUP);
        aggregation.assertContains(POM);
        assertLicenseAggregation(aggregation);
    }

    @Test
    void gitlabPipeline_aggregatesLicenses() throws IOException {
        assertLicenseAggregation(generateGitlabPipeline().mavenInvocation(POM));
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_aggregatesLicenses() throws Exception {
        assumeTmdConfigured();
        // the document generation after the aggregation requires the report templates of a workbench
        runLocalPipelineUntil(Stage.REPORT, PROCESSOR, REPORT_GROUP);

        Path licenseFolder = reportFile(LICENSES_DIR).resolve(LICENSE_FOLDER);
        assertTrue(Files.isDirectory(licenseFolder), "License was not aggregated: " + licenseFolder);
    }

    private void assertLicenseAggregation(PipelineStep aggregation) {
        aggregation.assertParameter("input.inventory.file", reportFile(MERGED_INVENTORY));
        aggregation.assertParameter("param.reference.licenses.dir", workbenchDir(LICENSES_DIR));
        aggregation.assertParameter("param.reference.components.dir", workbenchDir(COMPONENTS_DIR));
        aggregation.assertParameter("param.reference.inventory.dir",
                getSharedWorkbenchDir().resolve(REFERENCE_INVENTORY_DIR) + "/");
        aggregation.assertParameter("param.target.licenses.dir", reportFile(LICENSES_DIR) + "/");
        aggregation.assertParameter("param.target.components.dir", reportFile(COMPONENTS_DIR) + "/");
        aggregation.assertParameter("env.tmd.source", TMD_SOURCE);
    }

    private Path reportFile(String fileName) {
        return stageFile(Stage.REPORT, REPORT_ID, fileName);
    }

    private String workbenchDir(String dirName) {
        return getTestCaseWorkbenchDir().resolve(dirName) + "/";
    }
}
