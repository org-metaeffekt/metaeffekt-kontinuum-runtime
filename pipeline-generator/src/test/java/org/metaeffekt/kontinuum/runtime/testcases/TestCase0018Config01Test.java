package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.ENV_VULNERABILITY_MIRROR_DIR;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.AGGREGATE_LICENSES;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.AGGREGATE_SOURCES;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.CREATE_ANNEX_ARCHIVE;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.MERGE_INVENTORIES;
import static org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.parameter;
import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0018 (configuration 01): software distribution annex (SDA) for a single asset in English and German, and
 * for two assets in English. The execution needs the license database (Kosmos or Universe), accessed with
 * {@code tmd.password} and {@code tmd.userkeys.file} of the {@code .local.properties}. Each report entry creates the
 * merge, the source and the license aggregation once, one document per locale and an annex archive per locale.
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
    void localPipeline_skipsVulnerabilityMirror() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.assertNoSteps(Stage.PRE);
        String mirrorDir = ENV_VULNERABILITY_MIRROR_DIR.getKey();
        createDocumentInvocation(pipeline, document("sda-a", "en_US")).assertHasParameter(mirrorDir);
        createDocumentInvocation(pipeline, document("sda-a", "de_DE")).assertHasParameter(mirrorDir);
        createDocumentInvocation(pipeline, document("sda-ab", "en_US")).assertHasParameter(mirrorDir);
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

        assertEquals(3, pipeline.mavenInvocations(CREATE_ANNEX_ARCHIVE).size(), pipeline.toString());
        pipeline.mavenInvocation(CREATE_ANNEX_ARCHIVE,
                parameter("output.annex.archive.file", annexArchive("sda-a", "de_DE")));
    }

    private Path document(String reportId, String locale) {
        return reportDocument(reportId, "SDA", locale);
    }

    private Path annexArchive(String reportId, String locale) {
        return reportFile(reportId, reportId + "-" + locale + "-annex-archive.zip");
    }
}
