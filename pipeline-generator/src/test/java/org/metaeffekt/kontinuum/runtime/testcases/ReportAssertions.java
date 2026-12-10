package org.metaeffekt.kontinuum.runtime.testcases;

import lombok.NoArgsConstructor;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.file.Files.size;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks shared by the test cases of reports: the {@code create-document} invocations of a generated pipeline and the
 * created documents.
 */
@NoArgsConstructor
final class ReportAssertions {

    static final String CREATE_DOCUMENT_POM = "report/report_create-document.xml";

    /** The parameter that passes the directory of the vulnerability mirror to a processor. */
    static final String MIRROR_DIR_PARAMETER = "env.vulnerability.mirror.dir";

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
     * Checks that the pipeline has exactly one {@code create-document} invocation writing the document, and that the
     * invocation passes the type and the language of the document.
     *
     * @param pipeline the local or GitLab pipeline
     * @param document the document the invocation writes
     * @param type     the key of the report type, e.g. {@code VR}
     * @param language the language, e.g. {@code de}
     */
    static void assertCreateDocumentIncluded(GeneratedPipeline pipeline, Path document, String type, String language) {
        List<List<String>> invocations = extractDocumentInvocations(pipeline).stream()
                .filter(lines -> lines.contains("-Doutput.document.file='" + document + "'")).toList();
        assertEquals(1, invocations.size(), "Expected exactly one create-document invocation writing " + document
                                            + ":\n" + pipeline);
        List<String> lines = invocations.get(0);
        assertTrue(lines.contains("-Dparam.document.type='" + type + "'"), lines.toString());
        assertTrue(lines.contains("-Dparam.document.language='" + language + "'"), lines.toString());
    }

    /**
     * Returns the {@code create-document} invocation writing the given document. Fails the test if there is no such
     * invocation or more than one.
     *
     * @param pipeline the local or GitLab pipeline
     * @param document the document the invocation writes
     *
     * @return the invocation
     */
    static PipelineStep createDocumentInvocation(GeneratedPipeline pipeline, Path document) {
        return pipeline.mavenInvocation(CREATE_DOCUMENT_POM, "-Doutput.document.file='" + document + "'");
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

    private static List<List<String>> extractDocumentInvocations(GeneratedPipeline pipeline) {
        return pipeline.mavenInvocations().stream().filter(lines -> lines.get(0).contains(CREATE_DOCUMENT_POM)).toList();
    }
}
