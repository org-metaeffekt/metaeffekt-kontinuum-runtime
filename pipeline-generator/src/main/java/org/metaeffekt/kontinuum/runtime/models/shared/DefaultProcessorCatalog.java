package org.metaeffekt.kontinuum.runtime.models.shared;

import java.util.*;

import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.*;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.*;

/**
 * Java-native implementation of @link ProcessorCatalog providing all Kontinuum processor definitions.
 */
public class DefaultProcessorCatalog implements ProcessorCatalog {

    private final List<ProcessorDefinitions.Processor> catalog;
    private final Map<String, ProcessorDefinitions.Processor> catalogById;

    /**
     * Creates the catalog and initializes all built-in Kontinuum processor definitions.
     */
    public DefaultProcessorCatalog() {
        List<ProcessorDefinitions.Processor> list = initCatalog();
        list.sort(Comparator.comparing(ProcessorDefinitions.Processor::getId));
        this.catalog = Collections.unmodifiableList(list);

        Map<String, ProcessorDefinitions.Processor> map = new HashMap<>();
        for (ProcessorDefinitions.Processor processor : this.catalog) {
            map.put(processor.getId(), processor);
        }
        this.catalogById = Collections.unmodifiableMap(map);
    }

    @Override
    public List<ProcessorDefinitions.Processor> getProcessors() {
        List<ProcessorDefinitions.Processor> copies = new ArrayList<>(catalog.size());
        for (ProcessorDefinitions.Processor processor : catalog) {
            copies.add(processor != null ? processor.copy() : null);
        }
        return copies;
    }

    @Override
    public ProcessorDefinitions.Processor getProcessorById(String processorId) {
        if (processorId == null) {
            return null;
        }
        ProcessorDefinitions.Processor processor = catalogById.get(processorId);
        return processor != null ? processor.copy() : null;
    }

    @Override
    public ProcessorDefinitions.Processor getProcessorById(Processors processor) {
        if (processor == null) {
            return null;
        }
        return getProcessorById(processor.getId());
    }

    private static List<ProcessorDefinitions.Processor> initCatalog() {
        List<ProcessorDefinitions.Processor> list = new ArrayList<>();
        list.add(aggregateLicenses());
        list.add(aggregateReferenceLicenses());
        list.add(aggregateSources());
        list.add(applyBusinessCase());
        list.add(attachMetadata());
        list.add(convertAssessments());
        list.add(copyInventories());
        list.add(copyInventory());
        list.add(copyDirectory());
        list.add(copyPomDependencies());
        list.add(copyResources());
        list.add(createAnnexArchive());
        list.add(createDashboard());
        list.add(createDiff());
        list.add(createDocument());
        list.add(createOverview());
        list.add(cyclonedxToInventory());
        list.add(downloadAsset());
        list.add(downloadDataSources());
        list.add(downloadIndex());
        list.add(downloadMavenArtifact());
        list.add(enrichAdvisors());
        list.add(enrichInventory());
        list.add(enrichWithReference());
        list.add(executeKotlinScript());
        list.add(extractLinuxArchInventory());
        list.add(extractWindowsInventory());
        list.add(generateReportSvg());
        list.add(inventoryToCyclonedx());
        list.add(inventoryToSpdx());
        list.add(mergeAdvisors());
        list.add(mergeAssessments());
        list.add(mergeInventories());
        list.add(portfolioDownload());
        list.add(portfolioDownloadJars());
        list.add(portfolioUpload());
        list.add(resolveInventory());
        list.add(saveInspectImage());
        list.add(scanDirectory());
        list.add(scanInventory());
        list.add(transformInventories());
        list.add(updateIndex());
        list.add(updateIndexExternal());
        list.add(validateReferenceInventory());
        return list;
    }


    private static ProcessorDefinitions.Processor aggregateLicenses() {
        return processor(AGGREGATE_LICENSES,
                         processorParameter(ENV_TMD_PASSWORD, true),
                         processorParameter(ENV_TMD_USERKEYS_FILE, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_REFERENCE_COMPONENTS_DIR, true),
                         processorParameter(PARAM_REFERENCE_LICENSES_DIR, true),
                         processorParameter(ENV_TMD_SOURCE, false),
                         processorParameter(PARAM_FAIL_ON_MISSING_COMPONENT_FILES, false),
                         processorParameter(PARAM_FAIL_ON_MISSING_LICENSE_FILE, false),
                         processorParameter(PARAM_REFERENCE_INVENTORY_DIR, false),
                         processorParameter(PARAM_REFERENCE_INVENTORY_INCLUDES, false),
                         processorParameter(PARAM_TARGET_COMPONENTS_DIR, false),
                         processorParameter(PARAM_TARGET_LICENSES_DIR, false)
        );
    }

    private static ProcessorDefinitions.Processor aggregateReferenceLicenses() {
        return processor(AGGREGATE_REFERENCE_LICENSES,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_REFERENCE_INVENTORY_DIR, true),
                         processorParameter(PARAM_FAIL_ON_MISSING_LICENSE_FILE, false),
                         processorParameter(PARAM_REFERENCE_COMPONENTS_DIR, false),
                         processorParameter(PARAM_REFERENCE_INVENTORY_INCLUDES, false),
                         processorParameter(PARAM_REFERENCE_LICENSES_DIR, false),
                         processorParameter(PARAM_TARGET_COMPONENTS_DIR, false),
                         processorParameter(PARAM_TARGET_LICENSES_DIR, false)
        );
    }

    private static ProcessorDefinitions.Processor aggregateSources() {
        return processor(AGGREGATE_SOURCES,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_TARGET_DIR, true),
                         processorParameter(PARAM_CONFIG_FILE, true),
                         processorParameter(PARAM_PROTOCOL_FILE, false),
                         processorParameter(PARAM_FAIL_ON_MISSING_SOURCES, false)
        );
    }

    private static ProcessorDefinitions.Processor applyBusinessCase() {
        return processor(APPLY_BUSINESS_CASE,
                         processorParameter(ENV_TMD_PASSWORD, true),
                         processorParameter(ENV_TMD_USERKEYS_FILE, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(ENV_TMD_SOURCE, false),
                         processorParameter(PARAM_LANGUAGE_MODE, false),
                         processorParameter(PARAM_NOTICE_MODE_OVERWRITE, false),
                         processorParameter(PARAM_REFERENCE_INVENTORY_DIR, false),
                         processorParameter(PARAM_REFERENCE_INVENTORY_INCLUDES, false),
                         processorParameter(PARAM_SOURCE_MODE, false)
        );
    }

    private static ProcessorDefinitions.Processor attachMetadata() {
        return processor(ATTACH_METADATA,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_METADATA_ASSET_ID, true),
                         processorParameter(PARAM_METADATA_ASSET_NAME, false),
                         processorParameter(PARAM_METADATA_ASSET_PATH, false),
                         processorParameter(PARAM_METADATA_ASSET_TYPE, false),
                         processorParameter(PARAM_METADATA_ASSET_VERSION, false)
        );
    }

    private static ProcessorDefinitions.Processor convertAssessments() {
        return processor(CONVERT_ASSESSMENTS,
                         processorParameter(INPUT_ASSESSMENT_DIR, true),
                         processorParameter(OUTPUT_ASSESSMENT_DIR, true),
                         processorParameter(PARAM_OUTPUT_FORMAT, true),
                         processorParameter(PARAM_OUTPUT_MODE, true)
        );
    }

    private static ProcessorDefinitions.Processor copyInventories() {
        return processor(COPY_INVENTORIES,
                         processorParameter(OUTPUT_INVENTORIES_DIR, true),
                         processorParameter(PARAM_INVENTORIES_LIST, true),
                         processorParameter(INPUT_BASE_DIR, true)
        );
    }

    private static ProcessorDefinitions.Processor copyInventory() {
        return processor(COPY_INVENTORY,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true)
        );
    }

    private static ProcessorDefinitions.Processor copyDirectory() {
        return processor(COPY_DIRECTORY,
                         processorParameter(INPUT_DIR, true),
                         processorParameter(OUTPUT_DIR, true)
        );
    }

    private static ProcessorDefinitions.Processor copyPomDependencies() {
        return processor(COPY_POM_DEPENDENCIES,
                         processorParameter(OUTPUT_DEPENDENCIES_DIR, true),
                         processorParameter(PARAM_ARTIFACT_ID, true),
                         processorParameter(PARAM_EXCLUDE_TRANSITIVE_ENABLED, true),
                         processorParameter(PARAM_GROUP_ID, true),
                         processorParameter(PARAM_VERSION, true)
        );
    }

    private static ProcessorDefinitions.Processor copyResources() {
        return processor(COPY_RESOURCES,
                         processorParameter(INPUT_ADVISOR_INVENTORIES_DIR, true),
                         processorParameter(INPUT_DASHBOARDS_DIR, true),
                         processorParameter(INPUT_INVENTORIES_DIR, true),
                         processorParameter(INPUT_REPORTS_DIR, true),
                         processorParameter(OUTPUT_RESOURCES_DIR, true)
        );
    }

    private static ProcessorDefinitions.Processor createAnnexArchive() {
        return processor(CREATE_ANNEX_ARCHIVE,
                         processorParameter(OUTPUT_ANNEX_ARCHIVE_FILE, true),
                         processorParameter(INPUT_DOCUMENT_DE_PDF_FILE, false),
                         processorParameter(INPUT_DOCUMENT_EN_PDF_FILE, false),
                         processorParameter(INPUT_INVENTORY_COMPONENTS_DIR, false),
                         processorParameter(INPUT_INVENTORY_LICENSES_DIR, false),
                         processorParameter(INPUT_INVENTORY_SOURCES_DIR, false)
        );
    }

    private static ProcessorDefinitions.Processor createDashboard() {
        return processor(CREATE_DASHBOARD,
                         processorParameter(ENV_VULNERABILITY_MIRROR_DIR, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_DASHBOARD_FILE, true),
                         processorParameter(PARAM_ASSESSMENT_CONTEXT, true),
                         processorParameter(PARAM_ASSET_ID, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(PARAM_TENANT_ID, true),
                         processorParameter(ENV_VULNERABILITY_ASSESSMENT_API, false),
                         processorParameter(PARAM_EVENTS_SINCE_TIMESTAMP_FOR_DASHBOARD, false),
                         processorParameter(PARAM_PUT_EVENT_FOR_DASHBOARD, false),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false),
                         processorParameter(PARAM_TIMELINE_CONF_ENABLED, false),
                         processorParameter(PARAM_TIMELINE_MAX_THREADS, false),
                         processorParameter(PARAM_TIMELINE_TIME_SPENT_MAX, false),
                         processorParameter(PARAM_TIMELINE_VULN_PROVIDERS_LIST, false)
        );
    }

    private static ProcessorDefinitions.Processor createDiff() {
        return processor(CREATE_DIFF,
                         processorParameter(INPUT_INVENTORY_COMPARE_FILE, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_DIR, true),
                         processorParameter(PARAM_INVENTORY_COMPARE_VERSION, true),
                         processorParameter(PARAM_INVENTORY_VERSION, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false)
        );
    }

    private static ProcessorDefinitions.Processor createDocument() {
        return processor(CREATE_DOCUMENT,
                         processorParameter(ENV_KONTINUUM_DIR, true),
                         processorParameter(ENV_WORKBENCH_DIR, true),
                         processorParameter(INPUT_INVENTORY_DIR, true),
                         processorParameter(OUTPUT_DOCUMENT_FILE, true),
                         processorParameter(PARAM_ASSET_DESCRIPTOR_FILE, true),
                         processorParameter(PARAM_ASSET_ID, true),
                         processorParameter(PARAM_ASSET_NAME, true),
                         processorParameter(PARAM_ASSET_VERSION, true),
                         processorParameter(PARAM_ASSET_BUILD, true),
                         processorParameter(PARAM_DOCUMENT_TYPE, true),
                         processorParameter(PARAM_PRODUCT_NAME, true),
                         processorParameter(PARAM_PRODUCT_VERSION, true),
                         processorParameter(PARAM_PRODUCT_WATERMARK, true),
                         processorParameter(PARAM_PROPERTY_SELECTOR_ORGANIZATION, true),
                         processorParameter(ENV_KONTINUUM_PROCESSORS_DIR, false),
                         processorParameter(ENV_VULNERABILITY_MIRROR_DIR, false),
                         processorParameter(ENV_WORKBENCH_PROCESSORS_DIR, false),
                         processorParameter(PARAM_COMPUTED_INVENTORY_DIR, false),
                         processorParameter(PARAM_DOCUMENT_LANGUAGE, false),
                         processorParameter(PARAM_OVERVIEW_ADVISORS, false),
                         processorParameter(PARAM_PROPERTY_SELECTOR_CLASSIFICATION, false),
                         processorParameter(PARAM_PROPERTY_SELECTOR_CONTROL, false),
                         processorParameter(PARAM_REFERENCE_COMPONENTS_DIR, false),
                         processorParameter(PARAM_REFERENCE_INVENTORY_DIR, false),
                         processorParameter(PARAM_REFERENCE_LICENSES_DIR, false),
                         processorParameter(PARAM_REPORT_PERIOD_SINCE, false),
                         processorParameter(PARAM_REPORT_PERIOD_UNTIL, false),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, false),
                         processorParameter(PARAM_TEMPLATE_DIR, false)
        );
    }

    private static ProcessorDefinitions.Processor createOverview() {
        return processor(CREATE_OVERVIEW,
                         processorParameter(INPUT_ADVISOR_INVENTORIES_DIR, true),
                         processorParameter(INPUT_DASHBOARDS_DIR, true),
                         processorParameter(INPUT_INVENTORY_DIR, true),
                         processorParameter(INPUT_INVENTORY_PATH, true),
                         processorParameter(INPUT_REPORTS_DIR, true),
                         processorParameter(OUTPUT_OVERVIEW_FILE, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(OUTPUT_NOTIFICATION_FILE, false),
                         processorParameter(PARAM_NOTIFICATION_CONFIG_FILE, false),
                         processorParameter(PARAM_NOTIFICATION_RULE_FILE, false),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false)
        );
    }

    private static ProcessorDefinitions.Processor cyclonedxToInventory() {
        return processor(CYCLONEDX_TO_INVENTORY,
                         processorParameter(INPUT_BOM_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_DERIVE_ATTRIBUTES_FROM_PURL_ENABLED, false),
                         processorParameter(PARAM_INCLUDE_ASSETS_ENABLED, false),
                         processorParameter(PARAM_INCLUDE_LICENSES_ENABLED, false),
                         processorParameter(PARAM_INCLUDE_METADATA_COMPONENT_ENABLED, false)
        );
    }

    private static ProcessorDefinitions.Processor downloadAsset() {
        return processor(DOWNLOAD_ASSET,
                         processorParameter(OUTPUT_ASSET_DIR, true),
                         processorParameter(PARAM_ASSET_URL, true),
                         processorParameter(PARAM_USERNAME, false),
                         processorParameter(PARAM_PASSWORD, false),
                         processorParameter(PARAM_TOKEN, false),
                         processorParameter(PARAM_HEADER_NAME, false),
                         processorParameter(PARAM_HEADER_VALUE, false)
        );
    }

    private static ProcessorDefinitions.Processor downloadDataSources() {
        return processor(DOWNLOAD_DATA_SOURCES,
                         processorParameter(ENV_MIRROR_DIR, true),
                         processorParameter(ENV_NVD_APIKEY, true),
                         processorParameter(PARAM_FAIL_ON_ERROR, false),
                         processorParameter(PARAM_FAIL_ON_ISSUE, false),
                         processorParameter(PARAM_PROXY_HOST, false),
                         processorParameter(PARAM_PROXY_PASS, false),
                         processorParameter(PARAM_PROXY_PORT, false),
                         processorParameter(PARAM_PROXY_SCHEME, false),
                         processorParameter(PARAM_PROXY_USER, false)
        );
    }

    private static ProcessorDefinitions.Processor downloadIndex() {
        return processor(DOWNLOAD_INDEX,
                         processorParameter(ENV_VULNERABILITY_MIRROR_DIR, true),
                         processorParameter(PARAM_MIRROR_ARCHIVE_URL, true),
                         processorParameter(PARAM_MIRROR_ARCHIVE_PASSWORD, false),
                         processorParameter(PARAM_MIRROR_ARCHIVE_USERNAME, false)
        );
    }

    private static ProcessorDefinitions.Processor downloadMavenArtifact() {
        return processor(DOWNLOAD_MAVEN_ARTIFACT,
                         processorParameter(OUTPUT_ASSET_DIR, true),
                         processorParameter(PARAM_ARTIFACT_ID, true),
                         processorParameter(PARAM_GROUP_ID, true),
                         processorParameter(PARAM_VERSION, true),
                         processorParameter(PARAM_CLASSIFIER, false),
                         processorParameter(PARAM_REPO_URL, false),
                         processorParameter(PARAM_TYPE, false)
        );
    }

    private static ProcessorDefinitions.Processor enrichAdvisors() {
        return processor(ENRICH_ADVISORS,
                         processorParameter(ENV_VULNERABILITY_MIRROR_DIR, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(PARAM_REPORT_PERIOD_SINCE, false),
                         processorParameter(PARAM_REPORT_PERIOD_UNTIL, false),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false)
        );
    }

    private static ProcessorDefinitions.Processor enrichInventory() {
        return processor(ENRICH_INVENTORY,
                         processorParameter(ENV_VULNERABILITY_MIRROR_DIR, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_TMP_DIR, true),
                         processorParameter(PARAM_ASSESSMENT_DIRS, true),
                         processorParameter(PARAM_CONTEXT_DIRS, true),
                         processorParameter(PARAM_CORRELATION_DIR, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(PARAM_ACTIVATE_CAPEC, false),
                         processorParameter(PARAM_ACTIVATE_CERTEU, false),
                         processorParameter(PARAM_ACTIVATE_CERTFR, false),
                         processorParameter(PARAM_ACTIVATE_CERTSEI, false),
                         processorParameter(PARAM_ACTIVATE_CORRELATION, false),
                         processorParameter(PARAM_ACTIVATE_CSAF, false),
                         processorParameter(PARAM_ACTIVATE_CWE, false),
                         processorParameter(PARAM_ACTIVATE_EOL, false),
                         processorParameter(PARAM_ACTIVATE_EPSS, false),
                         processorParameter(PARAM_ACTIVATE_KEV, false),
                         processorParameter(PARAM_ACTIVATE_KEYWORDS, false),
                         processorParameter(PARAM_ACTIVATE_MITRE_ATLAS, false),
                         processorParameter(PARAM_ACTIVATE_MITRE_ATTACK, false),
                         processorParameter(PARAM_ACTIVATE_MSRC, false),
                         processorParameter(PARAM_ACTIVATE_NVD, false),
                         processorParameter(PARAM_ACTIVATE_OSV, false),
                         processorParameter(PARAM_ACTIVATE_OSV_PROVIDERS, false),
                         processorParameter(PARAM_ACTIVATE_PURL_DERIVATION, false),
                         processorParameter(PARAM_ACTIVATE_STATUS, false),
                         processorParameter(PARAM_ACTIVATE_THREAT, false),
                         processorParameter(PARAM_ACTIVATE_VALIDATION, false),
                         processorParameter(PARAM_ACTIVATE_VULNERABILITIES_CUSTOM, false),
                         processorParameter(PARAM_ASSESSMENT_LABELS, false),
                         processorParameter(PARAM_DASHBOARD_FOOTER, false),
                         processorParameter(PARAM_DASHBOARD_SUBTITLE, false),
                         processorParameter(PARAM_DASHBOARD_TITLE, false),
                         processorParameter(PARAM_EXCLUDE_NVD_EQUIVALENT_MSRC, false),
                         processorParameter(PARAM_EXCLUDE_NVD_EQUIVALENT_OSV, false),
                         processorParameter(PARAM_REMOVE_GHSA_UNREVIEWED, false),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false),
                         processorParameter(PARAM_THREAT_CATALOG_FILE, false),
                         processorParameter(PARAM_VULNERABILITIES_CUSTOM_DIR, false)
        );
    }

    private static ProcessorDefinitions.Processor enrichWithReference() {
        return processor(ENRICH_WITH_REFERENCE,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_REFERENCE_INVENTORY_DIR, true)
        );
    }

    private static ProcessorDefinitions.Processor executeKotlinScript() {
        return processor(EXECUTE_KOTLIN_SCRIPT,
                         processorParameter(INPUT_KOTLIN_SCRIPT_FILE, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_ASSET_ID, false),
                         processorParameter(PARAM_SCRIPT_PARAMS, false)
        );
    }

    private static ProcessorDefinitions.Processor extractLinuxArchInventory() {
        return processor(EXTRACT_LINUX_ARCH_INVENTORY,
                         processorParameter(INPUT_ARCHIVE_FILE, true),
                         processorParameter(PARAM_ANALYSIS_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_EXCLUDE_PATTERN_FILE, true),
                         processorParameter(PARAM_ACTIVATE_FILE_PROCESSING, false)
        );
    }

    private static ProcessorDefinitions.Processor extractWindowsInventory() {
        return processor(EXTRACT_WINDOWS_INVENTORY,
                         processorParameter(INPUT_ARCHIVE_FILE, true),
                         processorParameter(PARAM_ANALYSIS_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_EXCLUDE_PATTERN_FILE, true),
                         processorParameter(PARAM_ACTIVATE_FILE_PROCESSING, false)
        );
    }

    private static ProcessorDefinitions.Processor generateReportSvg() {
        return processor(GENERATE_REPORT_SVG,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_SVG_DIR, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(PARAM_CVSS_ACTIVE, false),
                         processorParameter(PARAM_CVSS_VULNERABILITY_COUNT_LIMIT, false),
                         processorParameter(PARAM_OVERVIEW_ACTIVE, false),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false)
        );
    }

    private static ProcessorDefinitions.Processor inventoryToCyclonedx() {
        return processor(INVENTORY_TO_CYCLONEDX,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_BOM_FILE, true),
                         processorParameter(PARAM_DOCUMENT_NAME, true),
                         processorParameter(PARAM_DOCUMENT_ORGANIZATION, true),
                         processorParameter(PARAM_DOCUMENT_ORGANIZATION_URL, true),
                         processorParameter(PARAM_CUSTOM_LICENSE_MAPPINGS, false),
                         processorParameter(PARAM_DERIVE_ATTRIBUTES_FROM_PURL_ENABLED, false),
                         processorParameter(PARAM_DOCUMENT_COMMENT, false),
                         processorParameter(PARAM_DOCUMENT_DESCRIPTION, false),
                         processorParameter(PARAM_DOCUMENT_OUTPUT_FORMAT, false),
                         processorParameter(PARAM_DOCUMENT_PERSON, false),
                         processorParameter(PARAM_DOCUMENT_VERSION, false),
                         processorParameter(PARAM_INCLUDE_ASSETS_ENABLED, false),
                         processorParameter(PARAM_INCLUDE_LICENSE_TEXTS_ENABLED, false),
                         processorParameter(PARAM_LICENSE_EXPRESSIONS_ENABLED, false),
                         processorParameter(PARAM_MAP_RELATIONSHIPS_ENABLED, false),
                         processorParameter(PARAM_TECHNICAL_PROPERTIES_ENABLED, false)
        );
    }

    private static ProcessorDefinitions.Processor inventoryToSpdx() {
        return processor(INVENTORY_TO_SPDX,
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_BOM_FILE, true),
                         processorParameter(PARAM_DOCUMENT_NAME, true),
                         processorParameter(PARAM_DOCUMENT_ORGANIZATION, true),
                         processorParameter(PARAM_DOCUMENT_ORGANIZATION_URL, true),
                         processorParameter(PARAM_DERIVE_ATTRIBUTES_FROM_PURL_ENABLED, false),
                         processorParameter(PARAM_DOCUMENT_COMMENT, false),
                         processorParameter(PARAM_DOCUMENT_DESCRIPTION, false),
                         processorParameter(PARAM_DOCUMENT_ID_PREFIX, false),
                         processorParameter(PARAM_DOCUMENT_OUTPUT_FORMAT, false),
                         processorParameter(PARAM_DOCUMENT_PERSON, false),
                         processorParameter(PARAM_DOCUMENT_VERSION, false),
                         processorParameter(PARAM_INCLUDE_ASSETS_ENABLED, false),
                         processorParameter(PARAM_INCLUDE_LICENSE_TEXTS_ENABLED, false),
                         processorParameter(PARAM_LICENSE_EXPRESSIONS_ENABLED, false),
                         processorParameter(PARAM_MAP_RELATIONSHIPS_ENABLED, false),
                         processorParameter(PARAM_TECHNICAL_PROPERTIES_ENABLED, false)
        );
    }

    private static ProcessorDefinitions.Processor mergeAdvisors() {
        return processor(MERGE_ADVISORS,
                         processorParameter(INPUT_INVENTORY_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_SECURITY_POLICY_FILE, true),
                         processorParameter(PARAM_SECURITY_POLICY_ACTIVE_IDS, false)
        );
    }

    private static ProcessorDefinitions.Processor mergeAssessments() {
        return processor(MERGE_ASSESSMENTS,
                         processorParameter(INPUT_INVENTORY_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true)
        );
    }

    private static ProcessorDefinitions.Processor mergeInventories() {
        return processor(MERGE_INVENTORIES,
                         processorParameter(INPUT_INVENTORY_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_INVENTORY_INCLUDES, false)
        );
    }

    private static ProcessorDefinitions.Processor portfolioDownload() {
        return processor(PORTFOLIO_DOWNLOAD,
                         processorParameter(OUTPUT_INVENTORY_DIR, true),
                         processorParameter(PARAM_ASSET_GROUP_ID, true),
                         processorParameter(PARAM_ASSET_ID, true),
                         processorParameter(PARAM_INVENTORY_MODIFIER, true),
                         processorParameter(PARAM_KEYSTORE_CONFIG_FILE, true),
                         processorParameter(PARAM_KEYSTORE_PASSWORD, true),
                         processorParameter(PARAM_PORTFOLIO_MANAGER_TOKEN, true),
                         processorParameter(PARAM_PORTFOLIO_MANAGER_URL, true),
                         processorParameter(PARAM_PROJECT_NAME, true),
                         processorParameter(PARAM_TRUSTSTORE_CONFIG_FILE, true),
                         processorParameter(PARAM_TRUSTSTORE_PASSWORD, true)
        );
    }

    private static ProcessorDefinitions.Processor portfolioDownloadJars() {
        return processor(PORTFOLIO_DOWNLOAD_JARS,
                         processorParameter(INPUT_CLI_DIR, true)
        );
    }

    private static ProcessorDefinitions.Processor portfolioUpload() {
        return processor(PORTFOLIO_UPLOAD,
                         processorParameter(INPUT_FILE, true),
                         processorParameter(PARAM_ASSET_GROUP_ID, true),
                         processorParameter(PARAM_ASSET_NAME, true),
                         processorParameter(PARAM_ASSET_VERSION, true),
                         processorParameter(PARAM_KEYSTORE_CONFIG_FILE, true),
                         processorParameter(PARAM_KEYSTORE_PASSWORD, true),
                         processorParameter(PARAM_PORTFOLIO_MANAGER_TOKEN, true),
                         processorParameter(PARAM_PORTFOLIO_MANAGER_URL, true),
                         processorParameter(PARAM_PROJECT_NAME, true),
                         processorParameter(PARAM_TRUSTSTORE_CONFIG_FILE, true),
                         processorParameter(PARAM_TRUSTSTORE_PASSWORD, true)
        );
    }

    private static ProcessorDefinitions.Processor resolveInventory() {
        return processor(RESOLVE_INVENTORY,
                         processorParameter(ENV_MAVEN_INDEX_DIR, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_ARTIFACT_RESOLVER_CONFIG_FILE, true),
                         processorParameter(PARAM_ARTIFACT_RESOLVER_PROXY_FILE, true)
        );
    }

    private static ProcessorDefinitions.Processor saveInspectImage() {
        return processor(SAVE_INSPECT_IMAGE,
                         processorParameter(OUTPUT_DIR, true),
                         processorParameter(PARAM_IMAGE_ID, true),
                         processorParameter(PARAM_IMAGE_VERSION, true),
                         processorParameter(PARAM_REPO_URL, false)
        );
    }

    private static ProcessorDefinitions.Processor scanDirectory() {
        return processor(SCAN_DIRECTORY,
                         processorParameter(INPUT_EXTRACT_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(OUTPUT_SCAN_DIR, true),
                         processorParameter(PARAM_REFERENCE_INVENTORY_DIR, true)
        );
    }

    private static ProcessorDefinitions.Processor scanInventory() {
        return processor(SCAN_INVENTORY,
                         processorParameter(ENV_KOSMOS_PASSWORD, true),
                         processorParameter(ENV_KOSMOS_USERKEYS_FILE, true),
                         processorParameter(INPUT_INVENTORY_FILE, true),
                         processorParameter(INPUT_OUTPUT_ANALYSIS_BASE_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_FILE, true),
                         processorParameter(PARAM_PROPERTIES_FILE, true)
        );
    }

    private static ProcessorDefinitions.Processor transformInventories() {
        return processor(TRANSFORM_INVENTORIES,
                         processorParameter(INPUT_INVENTORY_DIR, true),
                         processorParameter(OUTPUT_INVENTORY_DIR, true),
                         processorParameter(PARAM_KOTLIN_SCRIPT_FILE, true),
                         processorParameter(PARAM_ASSET_NAME, false),
                         processorParameter(PARAM_FILTER_PRESET, false)
        );
    }

    private static ProcessorDefinitions.Processor updateIndex() {
        return processor(UPDATE_INDEX,
                         processorParameter(ENV_MIRROR_DIR, true),
                         processorParameter(PARAM_FAIL_ON_ERROR, false),
                         processorParameter(PARAM_FAIL_ON_ISSUE, false),
                         processorParameter(PARAM_PROXY_HOST, false),
                         processorParameter(PARAM_PROXY_PASS, false),
                         processorParameter(PARAM_PROXY_PORT, false),
                         processorParameter(PARAM_PROXY_SCHEME, false),
                         processorParameter(PARAM_PROXY_USER, false)
        );
    }

    private static ProcessorDefinitions.Processor updateIndexExternal() {
        return processor(UPDATE_INDEX_EXTERNAL,
                         processorParameter(ENV_MIRROR_DIR, true),
                         processorParameter(PARAM_FAIL_ON_ERROR, false),
                         processorParameter(PARAM_FAIL_ON_ISSUE, false),
                         processorParameter(PARAM_PROXY_HOST, false),
                         processorParameter(PARAM_PROXY_PASS, false),
                         processorParameter(PARAM_PROXY_PORT, false),
                         processorParameter(PARAM_PROXY_SCHEME, false),
                         processorParameter(PARAM_PROXY_USER, false)
        );
    }

    private static ProcessorDefinitions.Processor validateReferenceInventory() {
        return processor(VALIDATE_REFERENCE_INVENTORY,
                         processorParameter(INPUT_INVENTORY_DIR, true)
        );
    }

    /**
     * Creates the definition of a processor: a Maven processor or a standalone processor, depending on the kind of
     * the processor, with its id, display name and file taken from the processor.
     */
    private static ProcessorDefinitions.Processor processor(
            Processors processor, ProcessorDefinitions.ProcessorParameter... parameters) {
        ProcessorDefinitions.Processor definition = switch (processor.getKind()) {
            case MAVEN -> new ProcessorDefinitions.MavenProcessor(processor.getPath());
            case STANDALONE -> new ProcessorDefinitions.StandaloneProcessor(processor.getPath());
        };
        definition.setParameters(Arrays.asList(parameters));
        definition.setId(processor.getId());
        definition.setName(processor.getName());
        return definition;
    }

    private static ProcessorDefinitions.ProcessorParameter processorParameter(
            ProcessorParameterKey key, boolean required) {
        return new ProcessorDefinitions.ProcessorParameter(key, required, null);
    }
}
