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
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.OUTPUT_DOCUMENT_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_DOCUMENT_LANGUAGE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_DOCUMENT_TYPE;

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
     * Checks that the pipeline has exactly one {@code create-document} invocation writing the document, and that the
     * invocation passes the type and the language of the document.
     *
     * @param pipeline the local or GitLab pipeline
     * @param document the document the invocation writes
     * @param type     the key of the report type, e.g. {@code VR}
     * @param language the language, e.g. {@code de}
     */
    static void assertCreateDocumentIncluded(GeneratedPipeline pipeline, Path document, String type, String language) {
        List<PipelineStep> invocations = pipeline.findMavenInvocationsOfPom(CREATE_DOCUMENT_POM).stream()
                .filter(invocation -> invocation.hasProperty(OUTPUT_DOCUMENT_FILE, document)).toList();
        assertEquals(1, invocations.size(), "Expected exactly one create-document invocation writing " + document
                                            + ":\n" + pipeline);
        PipelineStep invocation = invocations.get(0);
        invocation.assertParameter(PARAM_DOCUMENT_TYPE, type);
        invocation.assertParameter(PARAM_DOCUMENT_LANGUAGE, language);
    }

    /**
     * Checks the number of {@code create-document} invocations of the pipeline, to find documents that were not
     * expected.
     */
    static void assertCreateDocumentCount(GeneratedPipeline pipeline, int expected) {
        assertEquals(expected, pipeline.findMavenInvocationsOfPom(CREATE_DOCUMENT_POM).size(), pipeline.toString());
    }

    static void assertDocumentCreated(Path document) throws java.io.IOException {
        assertTrue(Files.isRegularFile(document), "File was not created: " + document);
        assertTrue(size(document) > 0, "Document expected to be not empty: " + document);

    }
}
