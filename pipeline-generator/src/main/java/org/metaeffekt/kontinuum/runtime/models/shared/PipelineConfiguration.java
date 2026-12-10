package org.metaeffekt.kontinuum.runtime.models.shared;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.metaeffekt.kontinuum.runtime.util.KontinuumUtils;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Jackson-mapped model of a Kontinuum pipeline YAML configuration, covering project
 * properties, reports, dashboards, overviews, portfolio manager settings, and options.
 */
@Data
public class PipelineConfiguration {

    private ProjectProperties projectProperties;
    private List<Report> reports;
    private List<Dashboard> dashboards;
    private List<Overview> overviews;
    private PortfolioManager portfolioManager;
    private Options options = new Options(); // Object needs to be created for default options.

    /**
     * Whether vulnerability enrichment is required by any dashboard or report type.
     *
     * @return true if the pipeline requires vulnerability enrichment
     */
    public boolean requiresVulnerabilityEnrichment() {
        boolean hasDashboard = dashboards != null && dashboards.stream()
                .filter(Objects::nonNull)
                .anyMatch(d -> d.getAssetIds() != null && !d.getAssetIds().isEmpty());
        if (hasDashboard) {
            return true;
        }
        if (reports == null) {
            return false;
        }
        return reports.stream()
                .map(Report::getTypes)
                .filter(Objects::nonNull)
                .flatMap(Collection::stream)
                .map(ReportType::fromKey)
                .anyMatch(ReportType::requiresVulnerabilityEnrichment);
    }

    /**
     * Whether vulnerability enrichment is required for the given asset.
     *
     * @param asset the asset to check
     * @return true if the pipeline requires vulnerability enrichment for the asset
     */
    public boolean requiresVulnerabilityEnrichment(ProjectProperties.Asset asset) {
        if (asset == null) {
            return false;
        }
        return requiresVulnerabilityEnrichment(asset.getId());
    }

    /**
     * Whether vulnerability enrichment is required for the given asset id.
     *
     * @param assetId the asset identifier to check
     * @return true if the pipeline requires vulnerability enrichment for the asset id
     */
    public boolean requiresVulnerabilityEnrichment(String assetId) {
        if (assetId == null) {
            return false;
        }
        boolean hasDashboard = dashboards != null && dashboards.stream()
                .filter(Objects::nonNull)
                .filter(d -> d.getAssetIds() != null)
                .anyMatch(d -> d.getAssetIds().contains(assetId));
        if (hasDashboard) {
            return true;
        }
        if (reports == null) {
            return false;
        }
        return reports.stream()
                .filter(Objects::nonNull)
                .filter(r -> r.getAssetIds() != null && r.getAssetIds().contains(assetId))
                .map(Report::getTypes)
                .filter(Objects::nonNull)
                .flatMap(Collection::stream)
                .map(ReportType::fromKey)
                .anyMatch(ReportType::requiresVulnerabilityEnrichment);
    }

    /**
     * The {@code projectProperties} section: the project descriptor and its asset tree.
     */
    @Data
    public static class ProjectProperties {

        private Project project;
        private List<Asset> assets;

        /**
         * Returns all assets in the project, flattened depth-first across the asset tree.
         *
         * @return the flattened list of assets, or an empty list if none are configured
         */
        public List<Asset> getAllAssets() {
            if (this.assets == null || this.assets.isEmpty()) {
                return Collections.emptyList();
            }
            return this.assets.stream()
                    .flatMap(Asset::flattenStream)
                    .collect(Collectors.toList());
        }

        /**
         * Finds the root asset in the configured asset tree that contains the target asset.
         *
         * @param targetAsset the asset to locate within the asset tree
         * @return the containing root asset, or the target asset if it is not nested
         */
        public Asset getRootAssetFor(Asset targetAsset) {
            if (this.assets == null || this.assets.isEmpty() || targetAsset == null) {
                return targetAsset;
            }
            for (Asset root : this.assets) {
                if (containsAsset(root, targetAsset)) {
                    return root;
                }
            }
            return targetAsset;
        }

        /**
         * Finds the direct parent of the target asset within the configured asset tree.
         *
         * @param targetAsset the asset whose parent to look up
         * @return the direct parent asset, or null if the target is a top-level asset or not part of the tree
         */
        public Asset getParentFor(Asset targetAsset) {
            if (this.assets == null || targetAsset == null) {
                return null;
            }
            for (Asset topLevelAsset : this.assets) {
                Asset parent = findParent(topLevelAsset, targetAsset);
                if (parent != null) {
                    return parent;
                }
            }
            return null;
        }

        private Asset findParent(Asset current, Asset target) {
            if (current == null || current.getAssets() == null) {
                return null;
            }
            for (Asset child : current.getAssets()) {
                if (child == target) {
                    return current;
                }
                Asset parent = findParent(child, target);
                if (parent != null) {
                    return parent;
                }
            }
            return null;
        }

        private boolean containsAsset(Asset current, Asset target) {
            if (current == target || (current.getId() != null && current.getId().equals(target.getId()))) {
                return true;
            }
            if (current.getAssets() != null) {
                for (Asset child : current.getAssets()) {
                    if (containsAsset(child, target)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /**
         * The {@code project} descriptor identifying a project by id, name, version, and tenant.
         */
        @Data
        public static class Project {
            private String id;
            private String name;
            private String version;
            private String tenant;

            @Override
            public String toString() {
                return id;
            }
        }

        /**
         * A single asset entry, optionally nesting further assets and resolver configuration.
         */
        @Data
        public static class Asset {

            private static final String FILE_URL_PREFIX = "file:";

            private String id;
            private String name;
            private String version;

            private List<Asset> assets;

            private String assessmentId;
            private String reference;
            private String context;

            private UrlResolver urlResolver;
            private MavenResolver mavenResolver;
            private ContainerResolver containerResolver;
            private AssetType type = AssetType.DEFAULT;
            private ExtractionScript extractionScript;
            private String inventory;

            /**
             * Resolver configuration for fetching an asset from a URL, including optional
             * credentials and a custom header.
             */
            @Data
            public static class UrlResolver {
                private String url;
                private String urlPattern;
                private String username;
                private String password;
                private String token;
                private String headerName;
                private String headerValue;
                private String excludePatternFile;

                /**
                 * Resolves the url against the workbench. A relative {@code file:} url ({@code file:path}) is
                 * interpreted relative to the workbench directory. Absolute file urls ({@code file:/path},
                 * {@code file:///path}, {@code file://host/path}) and all other schemes are returned unchanged.
                 *
                 * @param workbenchPath the workbench root path relative file urls are resolved against
                 * @return the resolved url, or the configured url if it is not a relative file url
                 */
                public String getResolvedUrl(String workbenchPath) {
                    if (!Strings.CI.startsWith(url, FILE_URL_PREFIX)) {
                        return url;
                    }
                    String path = url.substring(FILE_URL_PREFIX.length());
                    if (path.isEmpty() || path.startsWith("/")) {
                        return url;
                    }
                    return FILE_URL_PREFIX + KontinuumUtils.normalizeFilePath(workbenchPath, path);
                }
            }

            /**
             * Resolver configuration for fetching an asset as a Maven artifact.
             */
            @Data
            public static class MavenResolver {
                private String groupId;
                private String artifactId;
                private String artifactVersion;
                private String repoUrl = "https://repo1.maven.org/maven2";
            }

            /**
             * Resolver configuration for fetching an asset as a container image.
             */
            @Data
            public static class ContainerResolver {
                private String image;
                private String tag;
                private String repoUrl = "docker.io";
            }

            /**
             * Kotlin script applied to the inventory of this asset.
             */
            @Data
            public static class ExtractionScript {
                private String script;
                private Map<String, String> params = new LinkedHashMap<>();
            }

            /**
             * Resolves the reference directory for this asset relative to the workbench path. The reference may
             * point to the inventory directory or to an inventory file inside it; in the latter case the parent
             * directory is used. The decision is made by file suffix only, since the workbench may not be
             * available where the pipeline is generated.
             *
             * @param workbenchPath the workbench root path used to normalize the reference directory
             * @return the normalized reference directory
             */
            public String getReferenceDir(String workbenchPath) throws IllegalStateException {
                if (StringUtils.isBlank(reference)) {
                    throw new IllegalStateException(
                            "Tried to access reference inventory for asset " + this + " but is not set.");
                }

                if (KontinuumUtils.isInventoryFile(reference)) {
                    String parent = new File(reference).getParent();
                    return KontinuumUtils.normalizeDir(workbenchPath, parent);
                }
                return KontinuumUtils.normalizeDir(workbenchPath, reference);
            }

            /**
             * Resolves the assessment context directory for this asset.
             *
             * @param project       the project providing the tenant
             * @param workbenchPath the workbench root path used to normalize the context directory
             * @return the normalized context directory
             */
            public String getContextDir(ProjectProperties.Project project, String workbenchPath) {
                if (StringUtils.isBlank(project.getName())) {
                    throw new IllegalStateException(
                            "Tried to access tenant for project " + project + " but is not set.");
                }

                if (StringUtils.isBlank(assessmentId)) {
                    throw new IllegalStateException(
                            "Tried to access assessment id for asset " + this + " but is not set.");
                }

                if (StringUtils.isBlank(context)) {
                    throw new IllegalStateException("Tried to access context for asset " + this + " but is not set.");
                }

                return KontinuumUtils.normalizeDir(workbenchPath, "assessments", project.getTenant(), assessmentId,
                                                   context, "context");
            }

            /**
             * Resolves the assessment directory for this asset.
             *
             * @param project       the project providing the tenant
             * @param workbenchPath the workbench root path used to normalize the assessment directory
             * @return the normalized assessment directory
             */
            public String getAssessmentDir(ProjectProperties.Project project, String workbenchPath) {
                if (StringUtils.isBlank(project.getName())) {
                    throw new IllegalStateException(
                            "Tried to access tenant for project " + project + " but is not set.");
                }

                if (StringUtils.isBlank(assessmentId)) {
                    throw new IllegalStateException(
                            "Tried to access assessment id for asset " + this + " but is not set.");
                }

                if (StringUtils.isBlank(context)) {
                    throw new IllegalStateException("Tried to access context for asset " + this + " but is not set.");
                }

                return KontinuumUtils.normalizeDir(workbenchPath, "assessments", project.getTenant(),
                                                   assessmentId, context);
            }

            /**
             * Whether this asset is fetched from a local file URL that already points to an extracted
             * inventory (an {@code .xls} or {@code .xlsx} file). Such assets do not require the
             * extract stage, since the fetched file already is an inventory.
             *
             * @return true if the url resolver references a local {@code .xls}/{@code .xlsx} file
             */
            public boolean isPreExtractedInventory() {
                if (urlResolver == null || StringUtils.isBlank(urlResolver.getUrl())) {
                    return false;
                }
                String url = urlResolver.getUrl();
                if (!Strings.CI.startsWith(url, FILE_URL_PREFIX)) {
                    return false;
                }
                return Strings.CI.endsWith(url, ".xls") || Strings.CI.endsWith(url, ".xlsx");
            }

            /**
             * Derives the file name the url resolver asset is downloaded as, mirroring the naming
             * convention of the Ant {@code <get>} task used by the fetch processor.
             *
             * @return the file name of the resolved url or null if no url is configured
             */
            public String getUrlResolverFileName() {
                if (urlResolver == null || StringUtils.isBlank(urlResolver.getUrl())) {
                    return null;
                }
                String path = urlResolver.getUrl();
                try {
                    path = new URL(path).getPath();
                } catch (MalformedURLException e) {
                    // fall back to the raw url, which is still parsed below
                }
                if (path.endsWith("/")) {
                    path = path.substring(0, path.length() - 1);
                }
                int slash = path.lastIndexOf('/');
                if (slash > -1) {
                    path = path.substring(slash + 1);
                }
                return path;
            }

            /**
             * Whether an extraction script is configured for this asset.
             *
             * @return true if an extraction script is configured
             */
            public boolean isAssetExtractedViaScript() {
                return extractionScript != null;
            }

            /**
             * Returns the file name of the inventory of this asset in all stages.
             * Defaults to {@link #getDefaultInventoryFileName()} if no inventory is configured.
             *
             * @return the inventory file name, always ending with {@code .xlsx}
             */
            public String getInventoryFileName() {
                if (StringUtils.isBlank(inventory)) {
                    return getDefaultInventoryFileName();
                }
                return Strings.CI.endsWith(inventory, ".xlsx") ? inventory : inventory + ".xlsx";
            }

            /**
             * Returns the inventory file name derived from the asset id, used if no inventory is configured.
             *
             * @return {@code <id>-inventory.xlsx}
             */
            public String getDefaultInventoryFileName() {
                return id + "-inventory.xlsx";
            }

            /**
             * Counts the resolvers configured for this asset.
             *
             * @return the number of configured resolvers
             */
            public int resolverCount() {
                return (urlResolver != null ? 1 : 0)
                        + (mavenResolver != null ? 1 : 0)
                        + (containerResolver != null ? 1 : 0);
            }

            /**
             * Whether this asset defines its own source. Assets without a resolver use the inventory of their parent.
             *
             * @return true if any resolver is configured
             */
            public boolean hasResolver() {
                return resolverCount() > 0;
            }

            /**
             * Sets the asset type. Falls back to {@link AssetType#DEFAULT} if the type is empty in the configuration.
             *
             * @param type the asset type, may be null
             */
            public void setType(AssetType type) {
                this.type = type == null ? AssetType.DEFAULT : type;
            }

            /**
             * Streams this asset followed by all of its nested assets depth-first.
             *
             * @return a stream of this asset and its descendants
             */
            public Stream<Asset> flattenStream() {
                Stream<Asset> children = (this.assets == null)
                        ? Stream.empty()
                        : this.assets.stream().flatMap(Asset::flattenStream);

                return Stream.concat(Stream.of(this), children);
            }

            @Override
            public String toString() {
                return id;
            }
        }
    }

    /**
     * The {@code reports} section: report entries selecting assets and report types to generate.
     */
    @Data
    @Builder(toBuilder = true)
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Report {
        private String id;
        private String name;
        private boolean perAsset;
        private List<String> assetIds;
        private List<String> types;
        private List<String> overviewAdvisors;
        private String productName;
        private String productVersion;
        private String productWatermark;
        private String organization;
        private String classificationRating;
        private String controlRating;
        private List<SupportedLocale> locales;
        private String preReportFilterFile;
        private Period period;

        /**
         * Short, position-derived group name ({@code group-1}, {@code group-2}, ...) resolved by
         * {@link org.metaeffekt.kontinuum.runtime.generator.shared.PipelineConfigurationLoader} for
         * report entries that do not declare an explicit {@link #id}. Kept out of the YAML schema.
         */
        @JsonIgnore
        private String resolvedGroupId;

        /**
         * The name identifying this report entry's output folder and report files. Prefers the
         * configured {@link #id}; otherwise the loader-assigned {@link #resolvedGroupId}. Falls back
         * to joined asset ids only when the entry was never processed by the loader.
         *
         * @return the resolved group id used for the output folder and report files
         */
        public String getGroupId() {
            if (StringUtils.isNotBlank(id)) {
                return id;
            }
            if (StringUtils.isNotBlank(resolvedGroupId)) {
                return resolvedGroupId;
            }
            if (assetIds != null && !assetIds.isEmpty()) {
                return String.join("-", assetIds);
            }
            return "default";
        }

        /**
         * The title shown in the report documents: the configured {@link #name}, otherwise the group id.
         *
         * @return the report title
         */
        @JsonIgnore
        public String getTitle() {
            return StringUtils.isNotBlank(name) ? name : getGroupId();
        }

        /**
         * The group id as used in file and job names. The group id of a per asset report contains the folder of
         * the asset ({@code <id>/<assetId>}), which is not allowed there.
         *
         * @return the group id without path separators
         */
        @JsonIgnore
        public String getFilePrefix() {
            return getGroupId().replace('/', '-');
        }

        /**
         * Resolves the assessment context directory for this asset.
         *
         * @param workbenchPath the workbench root path used to normalize the context directory
         * @return the normalized context directory
         */
        public String getPreReportFilterFileNormalized(String workbenchPath) {
            return KontinuumUtils.normalizeDir(workbenchPath, preReportFilterFile);
        }

        /**
         * The query period of the report. Falls back to the default period if the configuration does not declare
         * one.
         *
         * @return the configured period or the default period
         */
        @JsonIgnore
        public Period getResolvedPeriod() {
            return period != null ? period : new Period();
        }

        /**
         * The {@code period} of a report: the query period of the advisories shown in a cert report. The values are
         * passed unchanged to the report processor; the defaults correspond to those of the cert report template.
         */
        @Data
        public static class Period {
            public static final String DEFAULT_SINCE = "1 week";
            public static final String DEFAULT_UNTIL = "now";

            private String since = DEFAULT_SINCE;
            private String until = DEFAULT_UNTIL;
        }
    }

    /**
     * The {@code dashboards} section: dashboard entries selecting the assets to display.
     */
    @Data
    public static class Dashboard {
        private List<String> assetIds;
        private String assessmentApi;
    }

    /**
     * The {@code overviews} section: overview entries selecting the assets to summarize.
     */
    @Data
    public static class Overview {
        private List<String> assetIds;
    }

    /**
     * The {@code portfolioManager} section: the portfolio manager project to publish to.
     */
    @Data
    public static class PortfolioManager {
        private String project;
    }

    /**
     * The {@code options} section grouping global execution and enrichment options.
     */
    @Data
    public static class Options {

        private GlobalOptions global = new GlobalOptions();
        private EnrichmentOptions enrichment = new EnrichmentOptions();

        /**
         * Global execution toggles for resolve, scan, and SBOM generation.
         */
        @Data
        public static class GlobalOptions {
            private Boolean enableSpdxBom = false;
            private Boolean enableCycloneDxBom = false;
            private String debugParam;
            private String bomOrganization;
            private String bomOrganizationUrl;
        }

        /**
         * Enrichment toggles and security policy configuration for advisory data sources.
         */
        @Data
        public static class EnrichmentOptions {
            private String securityPolicyFile;
            private List<String> securityPolicyActiveIds = new ArrayList<>();
            private Boolean activateMsrc = true;
            private Boolean activateNvd = true;
            private Boolean activateCertFr = true;
            private Boolean activateCertEu = true;
            private Boolean activateCertSei = true;
            private Boolean activateOsv = true;
            private Boolean activateKev = true;
            private Boolean activateEpss = true;
            private Boolean activateEol = true;
            private Boolean activateCsaf = true;
            private String osvProviders;


            /**
             * Resolves the configured security policy file relative to the workbench path.
             *
             * @param workbenchPath the workbench root path used to normalize the policy file path
             * @return the normalized security policy file path
             */
            public String getSecurityPolicyFile(String workbenchPath) throws IllegalStateException {
                if (StringUtils.isBlank(securityPolicyFile)) {
                    throw new IllegalStateException(
                            "Tried to access reference inventory for asset " + this + " but is not set.");
                }

                File file = new File(securityPolicyFile);
                return KontinuumUtils.normalizeDir(workbenchPath, file.getPath());
            }
        }

    }
}
