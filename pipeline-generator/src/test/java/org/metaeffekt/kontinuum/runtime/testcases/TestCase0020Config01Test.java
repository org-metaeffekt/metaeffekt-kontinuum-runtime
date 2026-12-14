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

    @Test
    void localPipeline_includesMergedAndPerAssetDocuments() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertCreateDocumentIncludedWithName(pipeline, getMergedReportFile(), "VR", "en", MERGED_REPORT_NAME);

        assertCreateDocumentIncludedWithName(pipeline, getAssetReportFile("a"), "VR", "en", PER_ASSET_REPORT_NAME);
        assertCreateDocumentIncludedWithName(pipeline, getAssetReportFile("b"), "VR", "en", PER_ASSET_REPORT_NAME);
        assertCreateDocumentCount(pipeline, 3);
    }

    @Test
    void gitlabPipeline_includesMergedAndPerAssetDocuments() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertCreateDocumentIncludedWithName(pipeline, getMergedReportFile(), "VR", "en", MERGED_REPORT_NAME);
        assertCreateDocumentIncludedWithName(pipeline, getAssetReportFile("a"), "VR", "en", PER_ASSET_REPORT_NAME);
        assertCreateDocumentIncludedWithName(pipeline, getAssetReportFile("b"), "VR", "en", PER_ASSET_REPORT_NAME);
        assertCreateDocumentCount(pipeline, 3);
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_createsMergedAndPerAssetReports() throws Exception {
        runLocalPipeline();

        assertDocumentCreated(getMergedReportFile());
        assertVulnerabilityReportInputs(getResultProjectWorkspaceDir(), "merged", "a-inventory.xlsx", "b-inventory.xlsx");

        assertDocumentCreated(getAssetReportFile("a"));
        assertVulnerabilityReportInputs(getResultProjectWorkspaceDir(), "split/a", "a-inventory.xlsx");

        assertDocumentCreated(getAssetReportFile("b"));
        assertVulnerabilityReportInputs(getResultProjectWorkspaceDir(), "split/b", "b-inventory.xlsx");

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
