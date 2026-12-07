package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Test case 0006: the license documentation {@code ld} aggregates the sources of the artifacts in the merged
 * inventory of its report group. The {@code aggregate-sources} invocation is checked in the local and the GitLab
 * pipeline, and the roundtrip checks that the source archive of the single artifact {@code cyclonedx-core-java} is
 * downloaded.
 */
class TestCase0006Config01Test extends AbstractTestCase {

    private static final String PROCESSOR = "aggregate-sources";
    private static final String POM = "util/util_aggregate-sources.xml";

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

    @Test
    void localPipeline_aggregatesSources() throws IOException {
        PipelineStep aggregation = generateLocalPipeline().step(Stage.REPORT, PROCESSOR, REPORT_GROUP);
        aggregation.assertContains(POM);
        assertSourceAggregation(aggregation);
    }

    @Test
    void gitlabPipeline_aggregatesSources() throws IOException {
        assertSourceAggregation(generateGitlabPipeline().mavenInvocation(POM));
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_aggregatesSources() throws Exception {
        assumeTmdConfigured();
        // the document generation after the aggregation requires the report templates of a workbench
        runLocalPipelineUntil(Stage.REPORT, PROCESSOR, REPORT_GROUP);

        assertFileExists(reportFile(SOURCES_DIR).resolve(SOURCE_ARCHIVE));
        assertFileExists(reportFile(PROTOCOL_FILE));
    }

    private void assertSourceAggregation(PipelineStep aggregation) {
        aggregation.assertParameter("input.inventory.file", reportFile(MERGED_INVENTORY));
        aggregation.assertParameter("output.target.dir", reportFile(SOURCES_DIR) + "/");
        aggregation.assertParameter("param.config.file", getTestCaseWorkbenchDir().resolve(CONFIG_FILE));
        aggregation.assertParameter("param.protocol.file", reportFile(PROTOCOL_FILE));
        aggregation.assertParameter("param.fail.on.missing.sources", false);
    }

    private Path reportFile(String fileName) {
        return stageFile(Stage.REPORT, REPORT_ID, fileName);
    }
}
