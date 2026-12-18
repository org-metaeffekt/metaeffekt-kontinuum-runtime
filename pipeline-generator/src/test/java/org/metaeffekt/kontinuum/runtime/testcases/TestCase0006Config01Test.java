package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.AGGREGATE_SOURCES;

/**
 * Test case 0006: the license documentation {@code ld} aggregates the sources of the artifacts in the merged
 * inventory of its report group. The {@code aggregate-sources} invocation is checked in the local and the GitLab
 * pipeline, and the system test checks that the source archive of the single artifact {@code cyclonedx-core-java} is
 * downloaded.
 */
class TestCase0006Config01Test extends AbstractTestCase {

    private static final String REPORT_ID = "ld";
    private static final String REPORT_GROUP = REPORT_ID + "-LD";

    private static final String MERGED_INVENTORY = REPORT_ID + "-merged-inventory.xlsx";
    private static final String SOURCES_DIR = "sources";
    private static final String PROTOCOL_FILE = "source-aggregation.log";
    private static final String CONFIG_FILE = "config/source-aggregation/config.yaml";

    /**
     * The source archive of the artifact in the input inventory. The processor sorts the archives into the folder
     * {@code sources} or {@code retained-sources} below the target directory.
     */
    private static final String SOURCE_ARCHIVE = "sources/cyclonedx-core-java-10.2.1-sources.jar";

    /**
     * Uses the workbench of the test case even if {@code ae.workbench.dir} is set. The folder of the source archive
     * depends on the source aggregation config of the workbench, and the steps up to the aggregation require no other
     * resources of a workbench checkout.
     *
     * @return the workbench directory of the test case
     */
    @Override
    protected Path getWorkbenchDir() {
        return getTestCaseWorkbenchDir();
    }

    @Test
    void localPipeline_aggregatesSources() throws IOException {
        PipelineStep aggregation = generateLocalPipeline().step(Stage.REPORT, AGGREGATE_SOURCES, REPORT_GROUP);
        aggregation.assertContains(AGGREGATE_SOURCES.getPath());
        assertSourceAggregation(aggregation);
    }

    @Test
    void gitlabPipeline_aggregatesSources() throws IOException {
        assertSourceAggregation(generateGitlabPipeline().mavenInvocation(AGGREGATE_SOURCES));
    }

    @Test
    @Tag(SYSTEM)
    void execution_aggregatesSources() throws Exception {
        assertTmdConfigured();
        // the document generation after the aggregation requires the report templates of a workbench
        runLocalPipelineUntil(Stage.REPORT, AGGREGATE_SOURCES, REPORT_GROUP);

        assertFileExists(reportFile(REPORT_ID, SOURCES_DIR).resolve(SOURCE_ARCHIVE));
        assertFileExists(reportFile(REPORT_ID, PROTOCOL_FILE));
    }

    private void assertSourceAggregation(PipelineStep aggregation) {
        aggregation.assertParameter("input.inventory.file", reportFile(REPORT_ID, MERGED_INVENTORY));
        aggregation.assertParameter("output.target.dir", reportFile(REPORT_ID, SOURCES_DIR) + "/");
        aggregation.assertParameter("param.config.file", getWorkbenchDir().resolve(CONFIG_FILE));
        aggregation.assertParameter("param.protocol.file", reportFile(REPORT_ID, PROTOCOL_FILE));
        aggregation.assertParameter("param.fail.on.missing.sources", false);
    }
}
