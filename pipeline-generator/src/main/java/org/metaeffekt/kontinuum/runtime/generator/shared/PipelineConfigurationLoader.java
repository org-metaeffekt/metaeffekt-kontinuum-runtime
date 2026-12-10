package org.metaeffekt.kontinuum.runtime.generator.shared;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.metaeffekt.kontinuum.runtime.models.shared.AssetType;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.Dashboard;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.ProjectProperties.Asset;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.ProjectProperties.Project;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.Report;
import org.metaeffekt.kontinuum.runtime.models.shared.ReportType;
import org.metaeffekt.kontinuum.runtime.models.shared.SupportedLocale;
import org.metaeffekt.kontinuum.runtime.placeholder.PipelinePlaceholderResolver;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.*;

/**
 * Loads and validates a pipeline configuration from a YAML file.
 */
@Slf4j
public class PipelineConfigurationLoader {

    private static final Set<ReportType> ASSESSMENT_REPORT_TYPES = Set.of(
            ReportType.CERT_REPORT, ReportType.VULNERABILITY_REPORT, ReportType.VULNERABILITY_SUMMARY_REPORT);

    private boolean isValid = true;
    private PipelineConfiguration pipelineConfiguration;

    /**
     * Reads and validates the pipeline configuration from the given file without any placeholder values.
     *
     * @param pipelineConfigFile the YAML pipeline configuration file
     * @return the validated pipeline configuration
     */
    public PipelineConfiguration readConfig(File pipelineConfigFile) {
        return readConfig(pipelineConfigFile, Collections.emptyMap(), false);
    }

    /**
     * Reads and validates the pipeline configuration from the given file, resolving its placeholders first.
     *
     * @param pipelineConfigFile         the YAML pipeline configuration file
     * @param placeholderValues          the explicitly provided placeholder values, may be empty
     * @param deferSensitivePlaceholders whether sensitive placeholders are replaced by deferred references instead
     *                                   of their values
     * @return the validated pipeline configuration
     */
    public PipelineConfiguration readConfig(File pipelineConfigFile, Map<String, String> placeholderValues,
                                           boolean deferSensitivePlaceholders) {
        ObjectMapper objectMapper = new ObjectMapper(new YAMLFactory());
        try {
            JsonNode root = objectMapper.readTree(pipelineConfigFile);

            if (root == null || root.isNull()) {
                validatePipelineConfigFile(null);
                return pipelineConfiguration;
            }

            new PipelinePlaceholderResolver(placeholderValues, deferSensitivePlaceholders).resolve(root);
            validatePipelineConfigFile(objectMapper.treeToValue(root, PipelineConfiguration.class));
            return pipelineConfiguration;
        } catch (IOException e) {
            throw new RuntimeException("Failed to read pipeline configuration file.", e);
        }
    }


    /**
     * Validates the given pipeline configuration.
     *
     * @param pipelineConfiguration the pipeline configuration to validate
     */
    public void validatePipelineConfigFile(PipelineConfiguration pipelineConfiguration) {
        this.pipelineConfiguration = pipelineConfiguration;

        if (pipelineConfiguration == null) {
            log.error("Pipeline configuration is missing.");
            isValid = false;
            return;
        }

        if (pipelineConfiguration.getProjectProperties() == null) {
            log.error("Project properties are missing.");
            isValid = false;
            return;
        }

        validateProject();
        inheritFromParentAssets();
        validateAssets();
        resolveReportGroupIds();
        validateReports();
        validateDashboards();
        validateOverviews();
        validatePortfolioManager();
        validateOptions();

        if (!isValid) {
            throw new IllegalStateException("Pipeline configuration contains errors.");
        }

        expandPerAssetReports();
    }

    /**
     * Replaces every report entry with {@code perAsset} by one entry for each of its assets, so all following
     * steps only deal with merged reports. The entries keep the title of the original entry and write into
     * {@code <id>/<assetId>/}.
     */
    private void expandPerAssetReports() {
        List<Report> reports = pipelineConfiguration.getReports();
        if (reports == null || reports.stream().noneMatch(Report::isPerAsset)) {
            return;
        }

        List<Report> expandedReports = new ArrayList<>();
        for (Report report : reports) {
            if (!report.isPerAsset()) {
                expandedReports.add(report);
                continue;
            }
            for (String assetId : report.getAssetIds().stream().distinct().toList()) {
                expandedReports.add(report.toBuilder()
                        .id(report.getGroupId() + "/" + assetId)
                        .name(report.getTitle())
                        .perAsset(false)
                        .assetIds(List.of(assetId))
                        .build());
            }
        }
        pipelineConfiguration.setReports(expandedReports);
    }

    /**
     * Copies {@code version}, {@code reference} and {@code context} from each parent asset to its nested assets,
     * unless the nested asset defines its own value. Nested assets inherit from their direct parent, so values
     * cascade through all nesting levels.
     */
    private void inheritFromParentAssets() {
        List<Asset> topLevelAssets = pipelineConfiguration.getProjectProperties().getAssets();
        if (topLevelAssets == null) {
            return;
        }
        for (Asset topLevelAsset : topLevelAssets) {
            inheritIntoNestedAssets(topLevelAsset);
        }
    }

    private void inheritIntoNestedAssets(Asset parent) {
        if (parent == null || parent.getAssets() == null) {
            return;
        }
        for (Asset child : parent.getAssets()) {
            if (child == null) {
                continue;
            }
            if (StringUtils.isBlank(child.getVersion())) {
                child.setVersion(parent.getVersion());
            }
            if (StringUtils.isBlank(child.getReference())) {
                child.setReference(parent.getReference());
            }
            if (StringUtils.isBlank(child.getContext())) {
                child.setContext(parent.getContext());
            }
            inheritIntoNestedAssets(child);
        }
    }

    private void validateProject() {
        Project project = pipelineConfiguration.getProjectProperties().getProject();
        if (project == null) {
            log.error("Project is missing.");
            isValid = false;
            return;
        }

        if (StringUtils.isBlank(project.getId())) {
            log.error("Project id is missing.");
            isValid = false;
        }

        if (pipelineConfiguration.requiresVulnerabilityEnrichment() && project.getTenant() == null) {
            log.error("Project tenant must be set.");
            isValid = false;
        }
    }

    private void validateAssets() {
        List<Asset> topLevelAssets = pipelineConfiguration.getProjectProperties().getAssets();
        if (topLevelAssets == null || topLevelAssets.isEmpty()) {
            log.error("Assets are missing.");
            isValid = false;
        }

        List<Asset> allAssets = getAllAssets();
        Set<String> seenAssetIds = new HashSet<>();

        for (Asset asset : allAssets) {
            if (asset == null) {
                log.error("Asset entry is null.");
                isValid = false;
                continue;
            }
            if (StringUtils.isBlank(asset.getId())) {
                log.error("Asset {} requires an id to be set.", asset);
                isValid = false;
            }

            if (StringUtils.isNotBlank(asset.getId()) && !seenAssetIds.add(asset.getId())) {
                log.error("Asset id {} is used more than once. Asset ids must be unique across all nesting levels.",
                        asset.getId());
                isValid = false;
            }

            if (StringUtils.isBlank(asset.getAssessmentId()) && assessmentFieldsRequiredForAsset(asset)) {
                log.error("Asset {} requires 'assessmentId' to be set because either reports or dashboards require it.",
                        asset);
                isValid = false;
            }

            if (StringUtils.isBlank(asset.getContext()) && assessmentFieldsRequiredForAsset(asset)) {
                log.error("Asset {} requires 'context' to be set because either reports or dashboards require it.",
                        asset);
                isValid = false;
            }

            if (StringUtils.isBlank(asset.getReference())) {
                log.error("Asset {} requires 'reference' to be set.", asset);
                isValid = false;
            }

            validateAssetSource(asset, isTopLevelAsset(asset, topLevelAssets));
            validateMavenResolver(asset);
            validateUrlResolver(asset);
            validateContainerResolver(asset);
        }
    }

    private boolean isTopLevelAsset(Asset asset, List<Asset> topLevelAssets) {
        return topLevelAssets != null && topLevelAssets.stream().anyMatch(topLevel -> topLevel == asset);
    }

    private void validateAssetSource(Asset asset, boolean isTopLevelAsset) {
        int resolverCount = asset.resolverCount();

        if (resolverCount > 1) {
            log.error("Asset {} must define at most one resolver, but found {}.", asset, resolverCount);
            isValid = false;
        }

        if (isTopLevelAsset && resolverCount == 0) {
            log.error("Top-level asset {} requires a resolver, since it has no parent asset to fall back to.", asset);
            isValid = false;
        }

        if (asset.getType() != AssetType.DEFAULT && asset.getUrlResolver() == null) {
            log.error("Asset {} defines type {}, which is currently only supported with a 'urlResolver'.",
                    asset, asset.getType());
            isValid = false;
        }

        validateExtractionScript(asset);
    }

    private void validateExtractionScript(Asset asset) {
        Asset.ExtractionScript extractionScript = asset.getExtractionScript();
        if (extractionScript == null) {
            return;
        }

        if (StringUtils.isBlank(extractionScript.getScript())) {
            log.error("Asset {} requires 'extractionScript.script' to be set.", asset);
            isValid = false;
        }

        if (extractionScript.getParams() != null) {
            extractionScript.getParams().forEach((key, value) -> {
                if (StringUtils.contains(key, '\'') || StringUtils.contains(value, '\'')) {
                    log.error("Asset {} must not use single quotes in 'extractionScript.params' ({}).", asset, key);
                    isValid = false;
                }
            });
        }
    }

    private void validateMavenResolver(Asset asset) {

        Asset.MavenResolver mavenResolver = asset.getMavenResolver();
        if (mavenResolver == null) {
            return;
        }

        if (StringUtils.isBlank(mavenResolver.getGroupId())) {
            log.error("Asset {} requires 'mavenResolver.groupId' to contain a group id.", asset);
            isValid = false;
        }

        if (StringUtils.isBlank(mavenResolver.getArtifactId())) {
            log.error("Asset {} requires 'mavenResolver.artifactId' to contain an artifact id.", asset);
            isValid = false;
        }

        if (StringUtils.isBlank(mavenResolver.getArtifactVersion())) {
            log.error("Asset {} requires 'mavenResolver.artifactVersion' to contain a version.", asset);
            isValid = false;
        }
    }

    private void validateUrlResolver(Asset asset) {
        Asset.UrlResolver urlResolver = asset.getUrlResolver();
        if (urlResolver == null) {
            return;
        }

        if (StringUtils.isNotBlank(urlResolver.getUrl())) {
            try {
                new URL(urlResolver.getUrl());
            } catch (MalformedURLException e) {
                isValid = false;
                log.error("Asset {} requires 'urlResolver.url' to contain a valid URL.", asset);
            }
        } else if (StringUtils.isNotBlank(urlResolver.getUrlPattern())) {
            String urlPattern = urlResolver.getUrlPattern();
            if ((urlPattern.contains("${name}") && StringUtils.isBlank(asset.getName()))
                    || (urlPattern.contains("${version}") && StringUtils.isBlank(asset.getVersion()))) {
                isValid = false;
                log.error("Asset {} requires 'urlResolver.urlPattern' to only contain placeholders which are set.",
                        asset);
            } else {
                if (urlPattern.contains("${name}")) {
                    urlPattern = urlPattern.replace("${name}", asset.getName());
                }
                if (urlPattern.contains("${version}")) {
                    urlPattern = urlPattern.replace("${version}", asset.getVersion());
                }
                urlResolver.setUrl(urlPattern);
            }
        } else {
            log.error("Asset {} requires 'urlResolver' to contain either a valid 'url' or 'urlPattern'.", asset);
            isValid = false;
        }
    }

    private void validateContainerResolver(Asset asset) {
        Asset.ContainerResolver containerResolver = asset.getContainerResolver();
        if (containerResolver == null) {
            return;
        }

        if (StringUtils.isBlank(containerResolver.getImage())) {
            log.error("Asset {} requires 'containerResolver.image' to be set.", asset);
            isValid = false;
        }

        if (StringUtils.isBlank(containerResolver.getTag())) {
            log.error("Asset {} requires 'containerResolver.tag' to be set.", asset);
            isValid = false;
        }
    }

    /**
     * Assigns a short, position-derived group name to every report entry that does not declare an
     * explicit id. The group id is the report entry's output folder and report file prefix; joining
     * all asset ids (the former fallback) grew unbounded for entries with many assets, so unnamed
     * entries are numbered {@code group-1}, {@code group-2}, ... in configuration order.
     */
    private void resolveReportGroupIds() {
        List<Report> reports = pipelineConfiguration.getReports();
        if (reports == null || reports.isEmpty()) {
            return;
        }

        for (int reportIndex = 0; reportIndex < reports.size(); reportIndex++) {
            Report report = reports.get(reportIndex);
            if (report != null && StringUtils.isBlank(report.getId()) && report.getResolvedGroupId() == null) {
                report.setResolvedGroupId("group-" + (reportIndex + 1));
            }
        }
    }

    private void validateReports() {
        List<String> assetIds = getAllAssets()
                .stream()
                .map(Asset::getId)
                .toList();

        List<Report> reports = getReports();

        if (reports == null || reports.isEmpty()) {
            return;
        }

        for (PipelineConfiguration.Report report : getReports()) {
            if (report.getAssetIds().isEmpty()) {
                log.error("A report is missing 'assetIds'.");
                isValid = false;
                continue;
            }

            if (!new HashSet<>(assetIds).containsAll(report.getAssetIds())) {
                log.error("A report contains an invalid 'assetIds'.");
                isValid = false;
            }

            if (report.getTypes() == null || report.getTypes().isEmpty()) {
                log.error("A report with 'assetIds': {} contains an empty 'types' list.", report.getAssetIds());
                isValid = false;
                continue;
            }

            for (String type : report.getTypes()) {
                if (!ReportType.allKeys().contains(type)) {
                    log.error("A report with 'assetIds': {} contains an invalid type in 'types': {}.",
                            report.getAssetIds(), type);
                    isValid = false;
                }
            }

            validatePeriod(report);

            if (StringUtils.contains(report.getName(), '\'')) {
                log.error("A report with 'assetIds' {} must not use single quotes in 'name'.", report.getAssetIds());
                isValid = false;
            }

            if (report.getLocales() == null || report.getLocales().isEmpty()) {
                log.error("A report with 'assetIds': {} is missing or contains an empty 'locales' list.",
                        report.getAssetIds());
                isValid = false;
                continue;
            }

            for (SupportedLocale locale : report.getLocales()) {
                if (locale == null) {
                    log.error("A report with 'assetIds': {} contains a null locale in 'locales'.",
                            report.getAssetIds());
                    isValid = false;
                }
            }

            if (StringUtils.isBlank(report.getProductName())) {
                log.error("A report with 'assetIds': {} is missing a 'productName'.", report.getAssetIds());
                isValid = false;
            }

            if (StringUtils.isBlank(report.getProductVersion())) {
                log.error("A report with 'assetIds': {} is missing a 'productVersion'.", report.getAssetIds());
                isValid = false;
            }
        }
    }

    /**
     * Validates the optional {@code period} of a report. The values are passed as free text to the report processor,
     * so only empty values and single quotes, which break the generated shell commands, are rejected.
     */
    private void validatePeriod(Report report) {
        Report.Period period = report.getPeriod();
        if (period == null) {
            return;
        }

        if (StringUtils.isBlank(period.getSince()) || StringUtils.isBlank(period.getUntil())) {
            log.error("A report with 'assetIds' [{}] contains an empty 'period.since' or 'period.until'.",
                    report.getAssetIds());
            isValid = false;
        }

        if (StringUtils.contains(period.getSince(), '\'') || StringUtils.contains(period.getUntil(), '\'')) {
            log.error("A report with 'assetIds' [{}] must not use single quotes in 'period'.", report.getAssetIds());
            isValid = false;
        }

        if (!report.getTypes().contains(ReportType.CERT_REPORT.getKey())) {
            log.warn("A report with 'assetIds' [{}] defines a 'period', which is only used by report type '{}'.",
                    report.getAssetIds(), ReportType.CERT_REPORT.getKey());
        }
    }

    private void validateDashboards() {
        List<String> assetIds = getAllAssets()
                .stream()
                .map(Asset::getId)
                .toList();

        List<Dashboard> dashboards = getDashboards();

        if (dashboards == null || dashboards.isEmpty()) {
            return;
        }

        for (PipelineConfiguration.Dashboard dashboard : dashboards) {
            if (dashboard.getAssetIds() == null || dashboard.getAssetIds().isEmpty()) {
                log.error("A dashboard is missing 'assetIds'.");
                isValid = false;
                continue;
            }

            if (!new HashSet<>(assetIds).containsAll(dashboard.getAssetIds())) {
                log.error("A dashboard contains invalid 'assetIds'.");
                isValid = false;
            }
        }
    }

    private void validateOverviews() {
        List<String> assetIds = getAllAssets()
                .stream()
                .map(Asset::getId)
                .toList();

        List<PipelineConfiguration.Overview> overviews = getOverviews();

        if (overviews == null || overviews.isEmpty()) {
            return;
        }

        for (PipelineConfiguration.Overview overview : overviews) {
            if (overview.getAssetIds() == null || overview.getAssetIds().isEmpty()) {
                log.error("An overview is missing 'assetIds'.");
                isValid = false;
                continue;
            }

            if (!new HashSet<>(assetIds).containsAll(overview.getAssetIds())) {
                log.error("An overview contains invalid 'assetIds'.");
                isValid = false;
            }
        }

    }

    private void validatePortfolioManager() {
        PipelineConfiguration.PortfolioManager portfolioManager = pipelineConfiguration.getPortfolioManager();

        if (portfolioManager == null) {
            return;
        }

        if (StringUtils.isBlank(portfolioManager.getProject())) {
            log.error("Portfolio Manager entry exists, but 'project' is not defined.");
            isValid = false;
        }
    }

    private void validateOptions() {
        if (pipelineConfiguration.getOptions() == null) {
            if (assessmentFieldsRequired()) {
                log.error(
                        "Pipeline configuration requires 'options' and 'enrichment' to be set because either reports " +
                                "or dashboards require it.");
                isValid = false;
                return;
            }
            return;
        }

        validateGlobalOptions();
        validateEnrichmentOptions();
    }

    private void validateGlobalOptions() {
        assert pipelineConfiguration.getOptions() != null;
        PipelineConfiguration.Options.GlobalOptions globalOptions = pipelineConfiguration.getOptions().getGlobal();
        if (globalOptions == null) {
            return;
        }

        if (globalOptions.getEnableCycloneDxBom() || globalOptions.getEnableSpdxBom()) {
            if (globalOptions.getBomOrganization() == null) {
                log.error("Global Options 'bomOrganization' is not set " +
                          "even though spdx or cyclonedx generation is enabled.");
                isValid = false;
            }

            if (globalOptions.getBomOrganizationUrl() == null) {
                log.error("Global Options 'bomOrganizationUrl' is not set " +
                          "even though spdx or cyclonedx generation is enabled.");
                isValid = false;
            }
        }
    }

    private void validateEnrichmentOptions() {
        assert pipelineConfiguration.getOptions() != null;
        PipelineConfiguration.Options.EnrichmentOptions enrichmentOptions =
                pipelineConfiguration.getOptions().getEnrichment();
        if (enrichmentOptions == null) {
            return;
        }

        if (StringUtils.isBlank(enrichmentOptions.getSecurityPolicyFile()) && assessmentFieldsRequired()) {
            log.error(
                    "Enrichment Options requires 'securityPolicyFile' to be set because either reports or dashboards " +
                            "require it.");
            isValid = false;
        }
    }

    private boolean assessmentFieldsRequired() {
        for (Asset asset : getAllAssets()) {
            if (assessmentFieldsRequiredForAsset(asset)) {
                return true;
            }
        }
        return false;
    }


    private boolean assessmentFieldsRequiredForAsset(Asset asset) {
        List<Report> reportsRequiringAssessmentFields;
        List<Dashboard> dashboardsRequiringAssessmentFields = new ArrayList<>();

        if (asset == null) {
            reportsRequiringAssessmentFields = getReports()
                    .stream()
                    .filter(r -> hasAssessmentType(r, null))
                    .toList();
            dashboardsRequiringAssessmentFields.addAll(getDashboards());
        } else {
            reportsRequiringAssessmentFields = getReports()
                    .stream()
                    .filter(r -> r.getAssetIds().contains(asset.getId()))
                    .filter(r -> hasAssessmentType(r, asset.getId()))
                    .toList();
            dashboardsRequiringAssessmentFields.addAll(getDashboards()
                    .stream()
                    .filter(d -> d.getAssetIds().contains(asset.getId()))
                    .toList());
        }

        return !reportsRequiringAssessmentFields.isEmpty() || !dashboardsRequiringAssessmentFields.isEmpty();
    }

    private boolean hasAssessmentType(PipelineConfiguration.Report report, String assetId) {
        if (report.getTypes() == null) {
            return false;
        }
        for (String type : report.getTypes()) {
            if (type == null || !ReportType.allKeys().contains(type)) {
                continue;
            }
            if (ASSESSMENT_REPORT_TYPES.contains(ReportType.fromKey(type))) {
                if (assetId == null || report.getAssetIds().contains(assetId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<Asset> getAllAssets() {
        assert pipelineConfiguration != null && pipelineConfiguration.getProjectProperties() != null;
        return pipelineConfiguration.getProjectProperties().getAllAssets();

    }

    private List<Report> getReports() {
        if (pipelineConfiguration.getReports() == null) {
            return Collections.emptyList();
        }
        return pipelineConfiguration.getReports();
    }

    private List<Dashboard> getDashboards() {
        if (pipelineConfiguration.getDashboards() == null) {
            return Collections.emptyList();
        }
        return pipelineConfiguration.getDashboards();
    }

    private List<PipelineConfiguration.Overview> getOverviews() {
        if (pipelineConfiguration.getOverviews() == null) {
            return Collections.emptyList();
        }
        return pipelineConfiguration.getOverviews();
    }

}
