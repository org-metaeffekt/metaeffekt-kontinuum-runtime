package org.metaeffekt.kontinuum.runtime.generator.shared;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.TestUtils;
import org.metaeffekt.kontinuum.runtime.models.local.LocalConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.*;
import org.metaeffekt.kontinuum.runtime.models.shared.ProcessorDefinitions.Processor;
import org.metaeffekt.kontinuum.runtime.models.shared.ProcessorDefinitions.ProcessorParameter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ReportGroupingTest {

    private static PipelineConfiguration.ProjectProperties.Asset asset(String id) {
        PipelineConfiguration.ProjectProperties.Asset asset = new PipelineConfiguration.ProjectProperties.Asset();
        asset.setId(id);
        asset.setName(id);
        asset.setVersion("1.0.0");
        asset.setAssessmentId(id);
        asset.setContext("local");
        asset.setReference("inventories/reference");
        PipelineConfiguration.ProjectProperties.Asset.UrlResolver resolver =
                new PipelineConfiguration.ProjectProperties.Asset.UrlResolver();
        resolver.setUrl("https://example.com/" + id + ".zip");
        asset.setUrlResolver(resolver);
        return asset;
    }

    private static PipelineConfiguration.Report report(String id, List<String> assetIds, List<String> types,
                                                       List<SupportedLocale> locales) {
        PipelineConfiguration.Report report = new PipelineConfiguration.Report();
        report.setId(id);
        report.setName("report name");
        report.setAssetIds(assetIds);
        report.setTypes(types);
        report.setLocales(locales);
        report.setProductName("product");
        report.setProductVersion("1.0.0");
        report.setProductWatermark("watermark");
        report.setOrganization("metaeffekt");
        report.setClassificationRating("DEFAULT");
        report.setControlRating("DEFAULT");
        return report;
    }

    private static PipelineExecution generate(List<PipelineConfiguration.Report> reports) {
        PipelineConfiguration configuration = TestUtils.buildMinimalPipelineConfiguration();
        configuration.getProjectProperties().setAssets(List.of(asset("A"), asset("B"), asset("C")));
        configuration.setReports(reports);

        PipelineConfiguration.Options options = new PipelineConfiguration.Options();
        PipelineConfiguration.Options.EnrichmentOptions enrichment =
                new PipelineConfiguration.Options.EnrichmentOptions();
        enrichment.setSecurityPolicyFile("policies/security-policy.json");
        options.setEnrichment(enrichment);
        configuration.setOptions(options);

        LocalConfiguration environment = TestUtils.buildMinimalLocalConfiguration();
        return new Pipeline(configuration, environment).generatePipeline();
    }

    private static String parameter(Processor processor, ProcessorParameterKey key) {
        if (processor.getParameters() == null) {
            return null;
        }
        return processor.getParameters().stream()
                .filter(p -> p.getKey() == key)
                .map(ProcessorParameter::getValue)
                .findFirst()
                .orElse(null);
    }

    private static long count(ExecutionContext context, String processorId) {
        return context.getProcessors().stream().filter(p -> processorId.equals(p.getId())).count();
    }

    @Test
    public void generatesOneDocumentPerTypeAndLocaleNotPerAsset() {
        PipelineExecution execution = generate(List.of(
                report("r1", List.of("A", "B", "C"), List.of("SDA", "CR", "VR"),
                       List.of(SupportedLocale.EN_US, SupportedLocale.DE_DE))));

        long documents = execution.getContexts().stream().mapToLong(ctx -> count(ctx, "create-document")).sum();

        // 3 types x 2 locales = 6, independent of the 3 assets.
        assertEquals(6, documents);
        assertEquals(3, execution.getReportGroupContexts().size());
    }

    @Test
    public void groupStageOnlyCopiesAssetsBelongingToTheReport() {
        PipelineExecution execution = generate(List.of(
                report("r1", List.of("A", "B"), List.of("VR"), List.of(SupportedLocale.EN_US)),
                report("r2", List.of("B"), List.of("VR"), List.of(SupportedLocale.EN_US))));

        for (AssetExecutionContext context : execution.getAssetContexts().values()) {
            String assetId = context.getAsset().getId();
            for (Processor processor : context.getProcessors()) {
                if (!"copy-inventory".equals(processor.getId())) {
                    continue;
                }
                String target = parameter(processor, ProcessorParameterKey.OUTPUT_INVENTORY_FILE);
                if (target.contains("/r2/")) {
                    assertEquals("B", assetId, "only asset B may contribute to report group r2");
                }
            }
        }
    }

    @Test
    public void reportOutputsAreGroupKeyedAndUseReportIdentity() {
        PipelineExecution execution = generate(List.of(
                report("r1", List.of("A", "B"), List.of("VR"), List.of(SupportedLocale.EN_US))));

        ReportGroupExecutionContext group = execution.getReportGroupContexts().get(0);
        assertEquals("./workspace/project-id/08_reported/r1/", group.getReportDir().toString());

        Processor document = group.getProcessors().stream()
                .filter(p -> "create-document".equals(p.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals("./workspace/project-id/08_reported/r1/r1-VR-en_US.pdf",
                     parameter(document, ProcessorParameterKey.OUTPUT_DOCUMENT_FILE));
        assertEquals("r1", parameter(document, ProcessorParameterKey.PARAM_ASSET_ID));
        assertEquals("report name", parameter(document, ProcessorParameterKey.PARAM_ASSET_NAME));
        assertEquals("1.0.0", parameter(document, ProcessorParameterKey.PARAM_ASSET_VERSION));
    }

    @Test
    public void reportWithoutIdIsRejected() {
        List<PipelineConfiguration.Report> reports = List.of(
                report(null, List.of("A"), List.of("VR"), List.of(SupportedLocale.EN_US)));

        assertThrows(IllegalStateException.class, () -> generate(reports));
    }

    @Test
    public void reportWithoutNameIsRejected() {
        PipelineConfiguration.Report report = report("r1", List.of("A"), List.of("VR"),
                                                     List.of(SupportedLocale.EN_US));
        report.setName(null);

        assertThrows(IllegalStateException.class, () -> generate(List.of(report)));
    }

    @Test
    public void reportIdNamesTheOutputFolder() {
        PipelineExecution execution = generate(List.of(
                report("release-2026", List.of("A", "B", "C"), List.of("VR"), List.of(SupportedLocale.EN_US))));

        ReportGroupExecutionContext group = execution.getReportGroupContexts().get(0);
        assertEquals("./workspace/project-id/08_reported/release-2026/", group.getReportDir().toString());
    }

    @Test
    public void reportGenerationDependsOnAllMemberAssetContributions() {
        PipelineExecution execution = generate(List.of(
                report("r1", List.of("A", "B"), List.of("VR"), List.of(SupportedLocale.EN_US))));

        ReportGroupExecutionContext group = execution.getReportGroupContexts().get(0);
        Processor document = group.getProcessors().stream()
                .filter(p -> "create-document".equals(p.getId()))
                .findFirst()
                .orElseThrow();

        // One copy-inventory contribution per member asset.
        assertEquals(2, group.getDependencies(document).size());
    }

    @Test
    public void preReportFilterRunsOnEachMemberAssetInventory() {
        PipelineConfiguration.Report report = report("r1", List.of("A", "B"), List.of("VR"),
                                                     List.of(SupportedLocale.EN_US));
        report.setPreReportFilterFile("scripts/prepare.kts");

        PipelineExecution execution = generate(List.of(report));

        // One filter run per member asset (A and B), not for unrelated asset C.
        long filters = execution.getAssetContexts().values().stream()
                .mapToLong(context -> count(context, "transform-inventories"))
                .sum();
        assertEquals(2, filters);

        // The copies must consume the filtered inventory.
        for (AssetExecutionContext context : execution.getAssetContexts().values()) {
            if (!List.of("A", "B").contains(context.getAsset().getId())) {
                continue;
            }
            Processor copy = context.getProcessors().stream()
                    .filter(p -> "copy-inventory".equals(p.getId()))
                    .findFirst()
                    .orElseThrow();
            assertTrue(parameter(copy, ProcessorParameterKey.INPUT_INVENTORY_FILE).contains("/prepared/"),
                       "copy must read the pre-report-filtered inventory");
        }
    }

    @Test
    public void pipelineWideStageRunsOnce() {
        PipelineExecution execution = generate(List.of(
                report("r1", List.of("A", "B", "C"), List.of("VR"), List.of(SupportedLocale.EN_US))));

        long downloadIndex = execution.getContexts().stream().mapToLong(ctx -> count(ctx, "download-index")).sum();

        assertEquals(1, downloadIndex);
    }

    @Test
    public void perAssetReportsAreGeneratedForEveryAssetInItsOwnFolder() {
        PipelineConfiguration.Report report = report("r1", List.of("A", "B"), List.of("VR"),
                                                     List.of(SupportedLocale.EN_US));
        report.setPerAsset(true);

        PipelineExecution execution = generate(List.of(report));

        assertEquals(2, execution.getReportGroupContexts().size());
        for (String assetId : List.of("A", "B")) {
            ReportGroupExecutionContext group = execution.getReportGroupContexts().stream()
                    .filter(context -> context.getReport().getAssetIds().equals(List.of(assetId)))
                    .findFirst()
                    .orElseThrow();
            Processor document = group.getProcessors().stream()
                    .filter(p -> "create-document".equals(p.getId()))
                    .findFirst()
                    .orElseThrow();

            assertEquals("./workspace/project-id/08_reported/r1/" + assetId + "/r1-" + assetId + "-VR-en_US.pdf",
                         parameter(document, ProcessorParameterKey.OUTPUT_DOCUMENT_FILE));
            assertTrue(parameter(document, ProcessorParameterKey.INPUT_INVENTORY_DIR)
                               .contains("/07_grouped/r1/" + assetId + "/"));
            assertEquals("r1-" + assetId, parameter(document, ProcessorParameterKey.PARAM_ASSET_ID));
            assertEquals("report name", parameter(document, ProcessorParameterKey.PARAM_ASSET_NAME));
            // only the inventory of the own asset contributes
            assertEquals(1, group.getDependencies(document).size());
        }
    }

    @Test
    public void reportNameIsPassedAsAssetNameButNotUsedForFiles() {
        PipelineConfiguration.Report report = report("r1", List.of("A"), List.of("VR"),
                                                     List.of(SupportedLocale.EN_US));
        report.setName("My Product");

        ReportGroupExecutionContext group = generate(List.of(report)).getReportGroupContexts().get(0);
        Processor document = group.getProcessors().stream()
                .filter(p -> "create-document".equals(p.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals("My Product", parameter(document, ProcessorParameterKey.PARAM_ASSET_NAME));
        assertEquals("./workspace/project-id/08_reported/r1/r1-VR-en_US.pdf",
                     parameter(document, ProcessorParameterKey.OUTPUT_DOCUMENT_FILE));
    }

    @Test
    public void perAssetReportsSurviveRepeatedValidation() {
        PipelineConfiguration.Report first = report("r1", List.of("A", "B"), List.of("VR"),
                                                    List.of(SupportedLocale.EN_US));
        first.setPerAsset(true);
        PipelineConfiguration.Report second = report("r2", List.of("C"), List.of("VR"),
                                                     List.of(SupportedLocale.EN_US));
        PipelineConfiguration configuration = TestUtils.buildMinimalPipelineConfiguration();
        configuration.getProjectProperties().setAssets(List.of(asset("A"), asset("B"), asset("C")));
        configuration.setReports(List.of(first, second));
        configuration.getOptions().getEnrichment().setSecurityPolicyFile("policies/security-policy.json");

        // the configuration is validated when it is read and again by the pipeline
        new PipelineConfigurationLoader().validateAndExtendPipelineConfiguration(configuration);
        new PipelineConfigurationLoader().validateAndExtendPipelineConfiguration(configuration);

        assertEquals(List.of("r1-A", "r1-B", "r2"),
                     configuration.getReports().stream().map(PipelineConfiguration.Report::getGroupId).toList());
    }
}
