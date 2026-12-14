package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test case 0002: the period of cert reports is passed to the report processor. The {@code create-document}
 * invocation of each report is checked in the local and the GitLab pipeline: an explicit period is passed as
 * configured, a missing period falls back to the default, and other report types get no period.
 */
class TestCase0002Config01Test extends AbstractTestCase {

    private static final String CREATE_DOCUMENT_POM = "report/report_create-document.xml";
    private static final String PERIOD_PARAMETER_PREFIX = "-Dparam.report.period.";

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
        explicitPeriod.assertParameter("param.report.period.since", "4 weeks");
        explicitPeriod.assertParameter("param.report.period.until", "1 week");

        PipelineStep defaultPeriod = createDocument(pipeline, "cert-default-period");
        defaultPeriod.assertParameter("param.report.period.since", "1 week");
        defaultPeriod.assertParameter("param.report.period.until", "now");

        PipelineStep vulnerabilityReport = createDocument(pipeline, "vulnerability-report");
        assertTrue(vulnerabilityReport.lines().stream().noneMatch(line -> line.startsWith(PERIOD_PARAMETER_PREFIX)),
                pipeline.toString());
    }

    /**
     * Returns the single {@code create-document} invocation of a report, identified by the asset id the report
     * processor receives.
     */
    private static PipelineStep createDocument(GeneratedPipeline pipeline, String reportId) {
        return pipeline.mavenInvocation(CREATE_DOCUMENT_POM, "-Dparam.asset.id='" + reportId + "'");
    }
}
