package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.PORTFOLIO_DOWNLOAD;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.PORTFOLIO_UPLOAD;

/**
 * Test case 0005: a portfolio manager project is configured, so the prepared inventory of asset {@code app} is
 * uploaded to the portfolio manager and the report inventory of the project is downloaded into the prepare stage.
 * The {@code portfolio-upload} and {@code portfolio-download} invocations are checked in the local and the GitLab
 * pipeline.
 */
class TestCase0005Config01Test extends AbstractTestCase {

    private static final String ASSET_ID = "app";
    private static final String ASSET_NAME = "application";
    private static final String ASSET_VERSION = "1.0.0";
    private static final String PORTFOLIO_PROJECT = "tc-0005-portfolio";

    private static final String PREPARED_INVENTORY = ASSET_ID + "-inventory.xlsx";
    private static final String PORTFOLIO_DIR = "portfolio-manager";
    private static final String REFERENCE_INVENTORY = ASSET_ID + "-pm-reference-inventory.xlsx";

    @Test
    void localPipeline_uploadsInventory() throws IOException {
        assertUpload(generateLocalPipeline().step(Stage.PREPARE, PORTFOLIO_UPLOAD, ASSET_ID));
    }

    @Test
    void localPipeline_downloadsReportInventory() throws IOException {
        PipelineStep download = generateLocalPipeline().step(Stage.PREPARE, PORTFOLIO_DOWNLOAD, ASSET_ID);
        assertDownload(download);
        download.assertContains(moveToReferenceInventory());
    }

    @Test
    void gitlabPipeline_uploadsInventory() throws IOException {
        assertUpload(generateGitlabPipeline().mavenInvocation(PORTFOLIO_UPLOAD));
    }

    @Test
    void gitlabPipeline_downloadsReportInventory() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();
        assertDownload(pipeline.mavenInvocation(PORTFOLIO_DOWNLOAD));

        assertTrue(pipeline.toString().contains(moveToReferenceInventory()),
                "Expected the report inventory to be moved to " + REFERENCE_INVENTORY + ":\n" + pipeline);
    }

    private void assertUpload(PipelineStep upload) {
        upload.assertContains(PORTFOLIO_UPLOAD.getPath());
        upload.assertParameter("input.file", stageFile(Stage.PREPARE, ASSET_ID, PREPARED_INVENTORY));
        upload.assertParameter("param.project.name", PORTFOLIO_PROJECT);
        upload.assertParameter("param.asset.group.id", ASSET_ID + ":" + ASSET_VERSION);
        upload.assertParameter("param.asset.name", ASSET_NAME);
        upload.assertParameter("param.asset.version", ASSET_VERSION);
    }

    private void assertDownload(PipelineStep download) {
        download.assertContains(PORTFOLIO_DOWNLOAD.getPath());
        download.assertParameter("output.inventory.dir", portfolioDir() + "/");
        download.assertParameter("param.project.name", PORTFOLIO_PROJECT);
    }

    /**
     * The script after the download moves the report inventory to the reference inventory of the asset.
     */
    private String moveToReferenceInventory() {
        return "mv \"$extracted_file\" \"" + portfolioDir().resolve(REFERENCE_INVENTORY) + "\"";
    }

    private Path portfolioDir() {
        return stageFile(Stage.PREPARE, ASSET_ID, PORTFOLIO_DIR);
    }
}
