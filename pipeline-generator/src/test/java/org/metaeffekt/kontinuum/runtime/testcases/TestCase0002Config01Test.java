package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_ASSET_ID;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_REPORT_PERIOD_SINCE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_REPORT_PERIOD_UNTIL;

/**
 * Test case 0002: the period of cert reports is passed to the report processor. The {@code create-document}
 * invocation of each report is checked in the local and the GitLab pipeline: an explicit period is passed as
 * configured, a missing period falls back to the default, and other report types get no period.
 */
class TestCase0002Config01Test extends AbstractTestCase {

    private static final String CREATE_DOCUMENT_POM = "report/report_create-document.xml";

    @Test
    void localPipeline_passesCertReportPeriod() throws IOException {
        assertPeriodParameters(generateLocalPipeline());
    }

    @Test
    void gitlabPipeline_passesCertReportPeriod() throws IOException {
        assertPeriodParameters(generateGitlabPipeline());
    }

    private static void assertPeriodParameters(GeneratedPipeline pipeline) {
        PipelineStep explicitPeriod = createDocument(pipeline, "cert-explicit-period");
        explicitPeriod.assertParameter(PARAM_REPORT_PERIOD_SINCE, "4 weeks");
        explicitPeriod.assertParameter(PARAM_REPORT_PERIOD_UNTIL, "1 week");

        PipelineStep defaultPeriod = createDocument(pipeline, "cert-default-period");
        defaultPeriod.assertParameter(PARAM_REPORT_PERIOD_SINCE, "1 week");
        defaultPeriod.assertParameter(PARAM_REPORT_PERIOD_UNTIL, "now");

        PipelineStep vulnerabilityReport = createDocument(pipeline, "vulnerability-report");
        assertFalse(vulnerabilityReport.hasProperty(PARAM_REPORT_PERIOD_SINCE), pipeline.toString());
        assertFalse(vulnerabilityReport.hasProperty(PARAM_REPORT_PERIOD_UNTIL), pipeline.toString());
    }

    /**
     * Returns the single {@code create-document} invocation of a report, identified by the asset id the report
     * processor receives.
     */
    private static PipelineStep createDocument(GeneratedPipeline pipeline, String reportId) {
        return pipeline.mavenInvocation(CREATE_DOCUMENT_POM, PARAM_ASSET_ID, reportId);
    }
}
