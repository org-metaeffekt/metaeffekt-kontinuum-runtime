package org.metaeffekt.kontinuum.runtime.testcases;

import lombok.NoArgsConstructor;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static java.nio.file.Files.size;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.*;

/**
 * Checks shared by the test cases of reports: the {@code create-document} invocations of a generated pipeline and the
 * created documents.
 */
@NoArgsConstructor
final class ReportAssertions {

    static final String CREATE_DOCUMENT_POM = "report/report_create-document.xml";

    /**
     * Returns the document of a report in the project workspace, e.g. {@code 08_reported/vr/vr-VR-en_US.pdf}.
     *
     * @param projectWorkspaceDir the workspace directory of the project
     * @param reportId            the id of the report entry, which names the report directory and the file
     * @param type                the key of the report type, e.g. {@code VR}
     * @param locale              the identifier of the locale, e.g. {@code en_US}
     *
     * @return the report document
     */
    static Path getReportFile(Path projectWorkspaceDir, String reportId, String type, String locale) {
        return projectWorkspaceDir.resolve(Stage.REPORT.getStageDirectory()).resolve(reportId)
                .resolve(reportId + "-" + type + "-" + locale + ".pdf");
    }

    /**
     * Returns the document of one asset of a per asset report, e.g. {@code 08_reported/vr/a/vr-a-VR-en_US.pdf}.
     *
     * @param projectWorkspaceDir the workspace directory of the project
     * @param reportId            the id of the report entry
     * @param assetId             the asset of the document
     * @param type                the key of the report type, e.g. {@code VR}
     * @param locale              the identifier of the locale, e.g. {@code en_US}
     *
     * @return the report document of the asset
     */
    static Path getPerAssetReportFile(Path projectWorkspaceDir, String reportId, String assetId, String type,
                                      String locale) {
        return projectWorkspaceDir.resolve(Stage.REPORT.getStageDirectory()).resolve(reportId).resolve(assetId)
                .resolve(reportId + "-" + assetId + "-" + type + "-" + locale + ".pdf");
    }

    /**
     * Checks that the pipeline has exactly one {@code create-document} invocation writing the document, and that the
     * invocation passes the type and the language of the document.
     *
     * @param pipeline the local or GitLab pipeline
     * @param document the document the invocation writes
     * @param type     the key of the report type, e.g. {@code VR}
     * @param language the language, e.g. {@code de}
     */
    static void assertCreateDocumentIncluded(GeneratedPipeline pipeline, Path document, String type, String language) {
        List<String> lines = getDocumentInvocation(pipeline, document);
        assertTrue(lines.contains("-Dparam.document.type='" + type + "'"), lines.toString());
        assertTrue(lines.contains("-Dparam.document.language='" + language + "'"), lines.toString());
    }

    /**
     * Checks the asset id of a document. The report templates show it on the cover, e.g. {@code vr VR-REPORT}.
     *
     * @param pipeline the local or GitLab pipeline
     * @param document the document the invocation writes
     * @param assetId  the expected asset id
     */
    static void assertAssetId(GeneratedPipeline pipeline, Path document, String assetId) {
        assertDocumentParameter(pipeline, document, PARAM_ASSET_ID.getKey(), assetId);
    }

    /**
     * Checks the asset name of a document, which is the name of the report entry.
     *
     * @param pipeline  the local or GitLab pipeline
     * @param document  the document the invocation writes
     * @param assetName the expected asset name
     */
    static void assertAssetName(GeneratedPipeline pipeline, Path document, String assetName) {
        assertDocumentParameter(pipeline, document, PARAM_ASSET_NAME.getKey(), assetName);
    }

    /**
     * Checks the product name of a document, which the report templates show as the title on the cover.
     *
     * @param pipeline    the local or GitLab pipeline
     * @param document    the document the invocation writes
     * @param productName the expected product name
     */
    static void assertProductName(GeneratedPipeline pipeline, Path document, String productName) {
        assertDocumentParameter(pipeline, document, PARAM_PRODUCT_NAME.getKey(), productName);
    }

    private static void assertDocumentParameter(GeneratedPipeline pipeline, Path document, String key, String value) {
        List<String> lines = getDocumentInvocation(pipeline, document);
        assertTrue(lines.contains("-D" + key + "='" + value + "'"),
                "Expected " + key + " '" + value + "' for " + document + ": " + lines);
    }

    /**
     * Checks the number of {@code create-document} invocations of the pipeline, to find documents that were not
     * expected.
     */
    static void assertCreateDocumentCount(GeneratedPipeline pipeline, int expected) {
        assertEquals(expected, extractDocumentInvocations(pipeline).size(), pipeline.toString());
    }

    static void assertDocumentCreated(Path document) throws java.io.IOException {
        assertTrue(Files.isRegularFile(document), "File was not created: " + document);
        assertTrue(size(document) > 0, "Document expected to be not empty: " + document);

    }

    static void assertDocumentNotCreated(Path document) {
        assertFalse(Files.exists(document), "File was not expected: " + document);
    }

    /**
     * Checks that the inventories a report was created from are exactly the expected ones. They are collected in the
     * group stage, e.g. {@code 07_grouped/vr/vulnerability-report/en_US/}.
     *
     * @param projectWorkspaceDir the workspace directory of the project
     * @param groupId             the report id, or {@code <reportId>/<assetId>} for a per asset report
     * @param inventoryFileNames  the expected file names in alphabetical order
     */
    static void assertVulnerabilityReportInputInventories(Path projectWorkspaceDir, String groupId,
                                                          String... inventoryFileNames) throws java.io.IOException {
        Path dir = projectWorkspaceDir.resolve(Stage.GROUP.getStageDirectory())
                .resolve(groupId).resolve("vulnerability-report").resolve("en_US");
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(inventoryFileNames),
                    files.map(file -> file.getFileName().toString()).sorted().toList(),
                    "Unexpected input inventories in " + dir);
        }
    }

    /**
     * Returns the lines of the single {@code create-document} invocation writing the document. Fails the test if there
     * is none or more than one.
     */
    private static List<String> getDocumentInvocation(GeneratedPipeline pipeline, Path document) {
        List<List<String>> invocations = extractDocumentInvocations(pipeline).stream()
                .filter(lines -> lines.contains("-Doutput.document.file='" + document + "'")).toList();
        assertEquals(1, invocations.size(), "Expected exactly one create-document invocation writing " + document
                                            + ":\n" + pipeline);
        return invocations.get(0);
    }

    private static List<List<String>> extractDocumentInvocations(GeneratedPipeline pipeline) {
        return pipeline.mavenInvocations().stream().filter(lines -> lines.get(0).contains(CREATE_DOCUMENT_POM)).toList();
    }
}
