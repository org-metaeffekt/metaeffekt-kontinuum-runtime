package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0020 (configuration 01): merged and per asset reports for the same two assets. The report entry
 * {@code merged} creates one document for both assets. The report entry {@code split} sets {@code perAsset} and
 * creates one document for each asset in {@code 08_reported/split/<assetId>/}. All documents get the {@code name} of
 * their report entry.
 */
class TestCase0020Config01Test extends AbstractTestCase {

    private static final String MERGED_REPORT_NAME = "Sample Product";
    private static final String PER_ASSET_REPORT_NAME = "Sample Product Report";
    private static final String PRODUCT_NAME = "Sample Product";

    @Test
    void localPipeline_createsOneMergedDocumentAndOnePerAsset() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertCreateDocumentIncluded(pipeline, getMergedReportFile(), "VR", "en");
        assertCreateDocumentIncluded(pipeline, getAssetReportFile("a"), "VR", "en");
        assertCreateDocumentIncluded(pipeline, getAssetReportFile("b"), "VR", "en");
        assertCreateDocumentCount(pipeline, 3);
    }

    @Test
    void localPipeline_passesReportIdAsAssetId() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertAssetId(pipeline, getMergedReportFile(), "merged");
        assertAssetId(pipeline, getAssetReportFile("a"), "split-a");
        assertAssetId(pipeline, getAssetReportFile("b"), "split-b");
    }

    @Test
    void localPipeline_passesReportNameAsAssetName() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertAssetName(pipeline, getMergedReportFile(), MERGED_REPORT_NAME);
        assertAssetName(pipeline, getAssetReportFile("a"), PER_ASSET_REPORT_NAME);
        assertAssetName(pipeline, getAssetReportFile("b"), PER_ASSET_REPORT_NAME);
    }

    @Test
    void localPipeline_passesProductName() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertProductName(pipeline, getMergedReportFile(), PRODUCT_NAME);
        assertProductName(pipeline, getAssetReportFile("a"), PRODUCT_NAME);
        assertProductName(pipeline, getAssetReportFile("b"), PRODUCT_NAME);
    }

    @Test
    void gitlabPipeline_createsOneMergedDocumentAndOnePerAsset() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertCreateDocumentIncluded(pipeline, getMergedReportFile(), "VR", "en");
        assertCreateDocumentIncluded(pipeline, getAssetReportFile("a"), "VR", "en");
        assertCreateDocumentIncluded(pipeline, getAssetReportFile("b"), "VR", "en");
        assertCreateDocumentCount(pipeline, 3);
    }

    @Test
    void gitlabPipeline_passesReportIdAsAssetId() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertAssetId(pipeline, getMergedReportFile(), "merged");
        assertAssetId(pipeline, getAssetReportFile("a"), "split-a");
        assertAssetId(pipeline, getAssetReportFile("b"), "split-b");
    }

    @Test
    void gitlabPipeline_passesReportNameAsAssetName() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertAssetName(pipeline, getMergedReportFile(), MERGED_REPORT_NAME);
        assertAssetName(pipeline, getAssetReportFile("a"), PER_ASSET_REPORT_NAME);
        assertAssetName(pipeline, getAssetReportFile("b"), PER_ASSET_REPORT_NAME);
    }

    @Test
    void gitlabPipeline_passesProductName() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertProductName(pipeline, getMergedReportFile(), PRODUCT_NAME);
        assertProductName(pipeline, getAssetReportFile("a"), PRODUCT_NAME);
        assertProductName(pipeline, getAssetReportFile("b"), PRODUCT_NAME);
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsMergedAndPerAssetReports() throws Exception {
        runLocalPipeline();

        assertDocumentCreated(getMergedReportFile());
        assertVulnerabilityReportInputInventories(getResultProjectWorkspaceDir(), "merged", "a-inventory.xlsx", "b-inventory.xlsx");

        assertDocumentCreated(getAssetReportFile("a"));
        assertVulnerabilityReportInputInventories(getResultProjectWorkspaceDir(), "split/a", "a-inventory.xlsx");

        assertDocumentCreated(getAssetReportFile("b"));
        assertVulnerabilityReportInputInventories(getResultProjectWorkspaceDir(), "split/b", "b-inventory.xlsx");

        // the per asset entry must not create a merged document as well
        assertDocumentNotCreated(getReportFile(getResultProjectWorkspaceDir(), "split", "VR", "en_US"));
    }

    private Path getMergedReportFile() {
        return getReportFile(getResultProjectWorkspaceDir(), "merged", "VR", "en_US");
    }

    private Path getAssetReportFile(String assetId) {
        return getPerAssetReportFile(getResultProjectWorkspaceDir(), "split", assetId, "VR", "en_US");
    }
}
