package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.metaeffekt.kontinuum.runtime.testcases.ReportAssertions.*;

/**
 * Test case 0017 (configuration 01): reports for several assets. The report entry {@code ab} covers the assets a (with
 * content) and b (headers only) and creates VR and CR in English and German. The report entry {@code b-only}
 * covers asset b only. Each report entry creates exactly one document per type and locale, no matter how many assets
 * it contains, and the documents of the entries are independent of each other.
 */
class TestCase0017Config01Test extends AbstractTestCase {

    private static final String[] TYPES = {"VR", "CR"};
    private static final String[][] LOCALES = {{"en_US", "en"}, {"de_DE", "de"}};

    @Test
    void localPipeline_createsOneDocumentPerReportEntryTypeAndLocale() throws IOException {
        assertCreateDocuments(generateLocalPipeline());
    }

    @Test
    void gitlabPipeline_createsOneDocumentPerReportEntryTypeAndLocale() throws IOException {
        assertCreateDocuments(generateGitlabPipeline());
    }

    @Test
    @Tag(SYSTEM)
    @Tag(SLOW)
    void execution_createsReportsForSeveralAssets() throws Exception {
        assertMirrorConfigured();
        runLocalPipeline();

        for (String type : TYPES) {
            for (String[] locale : LOCALES) {
                assertDocumentCreated(document("ab", type, locale[0]));
            }
        }
        assertDocumentCreated(document("b-only", "VR", "en_US"));
    }

    private void assertCreateDocuments(GeneratedPipeline pipeline) {
        for (String type : TYPES) {
            for (String[] locale : LOCALES) {
                assertCreateDocumentIncluded(pipeline, document("ab", type, locale[0]), type, locale[1]);
            }
        }
        assertCreateDocumentIncluded(pipeline, document("b-only", "VR", "en_US"), "VR", "en");
        // 2 types in 2 locales for both assets together and one for asset b: not one document per asset
        assertCreateDocumentCount(pipeline, 5);
    }

    private Path document(String reportId, String type, String locale) {
        return getReportFile(getResultProjectWorkspaceDir(), reportId, type, locale);
    }
}
