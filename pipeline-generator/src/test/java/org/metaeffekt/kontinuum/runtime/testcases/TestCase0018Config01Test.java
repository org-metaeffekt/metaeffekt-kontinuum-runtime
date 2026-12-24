package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.AGGREGATE_LICENSES;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.AGGREGATE_SOURCES;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.MERGE_INVENTORIES;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.OUTPUT_ANNEX_ARCHIVE_FILE;
import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0018 (configuration 01): software distribution annex (SDA) for a single asset in English and German, and
 * for two assets in English. The execution needs the license database (Kosmos or Universe), accessed with
 * {@code tmd.password} and {@code tmd.userkeys.file} of the {@code .local.properties}. Each report entry creates the merge, the source and the license aggregation once, one document per locale
 * and an annex archive per locale.
 */
class TestCase0018Config01Test extends AbstractTestCase {

    @Test
    void localPipeline_createsAnnexForEachLocale() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.REPORT, MERGE_INVENTORIES, "sda-a-SDA");
        pipeline.step(Stage.REPORT, AGGREGATE_SOURCES, "sda-a-SDA");
        pipeline.step(Stage.REPORT, AGGREGATE_LICENSES, "sda-a-SDA");
        pipeline.step(Stage.REPORT, MERGE_INVENTORIES, "sda-ab-SDA");
        pipeline.step(Stage.REPORT, AGGREGATE_SOURCES, "sda-ab-SDA");
        pipeline.step(Stage.REPORT, AGGREGATE_LICENSES, "sda-ab-SDA");

        assertAnnex(pipeline);
    }

    @Test
    void gitlabPipeline_createsAnnexForEachLocale() throws IOException {
        assertAnnex(generateGitlabPipeline());
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsAnnexForEachLocale() throws Exception {
        runLocalPipeline();

        assertDocumentCreated(document("sda-a", "en_US"));
        assertDocumentCreated(document("sda-a", "de_DE"));
        assertDocumentCreated(document("sda-ab", "en_US"));
        assertDocumentCreated(annexArchive("sda-a", "en_US"));
        assertDocumentCreated(annexArchive("sda-a", "de_DE"));
        assertDocumentCreated(annexArchive("sda-ab", "en_US"));
    }

    private void assertAnnex(GeneratedPipeline pipeline) {
        assertCreateDocumentIncluded(pipeline, document("sda-a", "en_US"), "SDA", "en");
        assertCreateDocumentIncluded(pipeline, document("sda-a", "de_DE"), "SDA", "de");
        assertCreateDocumentIncluded(pipeline, document("sda-ab", "en_US"), "SDA", "en");
        assertCreateDocumentCount(pipeline, 3);

        List<PipelineStep> archives = pipeline.findMavenInvocationsOfPom("report/report_create-annex-archive.xml");
        assertEquals(3, archives.size(), pipeline.toString());
        pipeline.mavenInvocation("report/report_create-annex-archive.xml",
                OUTPUT_ANNEX_ARCHIVE_FILE, annexArchive("sda-a", "de_DE"));
    }

    private Path document(String reportId, String locale) {
        return getReportFile(getResultProjectWorkspaceDir(), reportId, "SDA", locale);
    }

    private Path annexArchive(String reportId, String locale) {
        return getResultProjectWorkspaceDir().resolve(Stage.REPORT.getStageDirectory()).resolve(reportId)
                .resolve(reportId + "-" + locale + "-annex-archive.zip");
    }
}
