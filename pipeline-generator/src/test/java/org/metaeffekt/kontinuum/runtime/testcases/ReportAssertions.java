package org.metaeffekt.kontinuum.runtime.testcases;

import lombok.NoArgsConstructor;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.file.Files.size;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.CREATE_DOCUMENT;
import static org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.parameter;

/**
 * Checks shared by the test cases of reports: the {@code create-document} invocations of a generated pipeline and the
 * created documents.
 */
@NoArgsConstructor
final class ReportAssertions {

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
        PipelineStep invocation = createDocumentInvocation(pipeline, document);
        invocation.assertParameter("param.document.type", type);
        invocation.assertParameter("param.document.language", language);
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
        return pipeline.mavenInvocation(CREATE_DOCUMENT, parameter("output.document.file", document));
    }

    /**
     * Checks the number of {@code create-document} invocations of the pipeline, to find documents that were not
     * expected.
     */
    static void assertCreateDocumentCount(GeneratedPipeline pipeline, int expected) {
        assertEquals(expected, pipeline.mavenInvocations(CREATE_DOCUMENT).size(), pipeline.toString());
    }

    static void assertDocumentCreated(Path document) throws java.io.IOException {
        assertTrue(Files.isRegularFile(document), "File was not created: " + document);
        assertTrue(size(document) > 0, "Document expected to be not empty: " + document);

    }
}
