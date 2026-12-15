package org.metaeffekt.kontinuum.runtime.models.shared;

import lombok.Getter;
import lombok.Setter;
import org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.ProjectProperties.Asset;
import org.metaeffekt.kontinuum.runtime.models.shared.ProcessorDefinitions.Processor;
import org.metaeffekt.kontinuum.runtime.models.shared.ProcessorDefinitions.ProcessorParameter;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Execution context that utilized by stage handlers during pipeline generation.
 * Tracks the current asset, configuration and passes information such as output paths from previous stages.
 */
@Getter
public class AssetExecutionContext extends AbstractExecutionContext {

    private static final String PARAM_PREFIX = "param.";
    private static final String ENABLED_SUFFIX = ".enabled";

    private final Asset asset;
    private final PipelineConfiguration configuration;
    private final EnvironmentConfiguration environment;
    private final Workspace workspace;
    private final ProcessorCatalog processorCatalog;

    /**
     * Tracks the path to the artifact file produced by the most recent stage.
     * Each stage that produces an output artifact should update this field so downstream
     * stages can consume it.
     */
    @Setter
    private String currentInventoryFile;

    /**
     * Tracks the directory containing the last output artifact.
     * Used by stages that need to reference the directory rather than the file.
     */
    @Setter
    private String currentInventoryDir;

    /**
     * Tracks the path of the reference inventory pulled from the portfolio manager if active.
     */
    @Setter
    private String portfolioManagerReferenceInventoryDir;

    /**
     * The names of the asset's {@code params} which have been passed to at least one processor.
     */
    private final Set<String> appliedParams = new HashSet<>();

    /**
     * Creates an asset execution context backed by a new processor execution plan.
     *
     * @param asset            the asset this context belongs to
     * @param configuration    the pipeline configuration
     * @param environment      the environment configuration
     * @param workspace        the workspace used to resolve output directories
     * @param processorCatalog the catalog of available processor definitions
     */
    public AssetExecutionContext(Asset asset,
                                 PipelineConfiguration configuration,
                                 EnvironmentConfiguration environment,
                                 Workspace workspace,
                                 ProcessorCatalog processorCatalog) {
        this(new ProcessorExecutionPlan(), asset, configuration, environment, workspace, processorCatalog);
    }

    /**
     * Creates an asset execution context using the given processor execution plan.
     *
     * @param executionPlan    the processor execution plan that tracks prerequisites
     * @param asset            the asset this context belongs to
     * @param configuration    the pipeline configuration
     * @param environment      the environment configuration
     * @param workspace        the workspace used to resolve output directories
     * @param processorCatalog the catalog of available processor definitions
     */
    public AssetExecutionContext(ProcessorExecutionPlan executionPlan,
                                 Asset asset,
                                 PipelineConfiguration configuration,
                                 EnvironmentConfiguration environment,
                                 Workspace workspace,
                                 ProcessorCatalog processorCatalog) {
        super(executionPlan);
        this.asset = asset;
        this.configuration = configuration;
        this.environment = environment;
        this.workspace = workspace;
        this.processorCatalog = processorCatalog;
    }

    @Override
    public String getName() {
        return asset != null ? asset.toString() : "asset";
    }


    /**
     * Returns the stage output directory for the current asset.
     *
     * @param stage the pipeline stage
     * @return the stage directory for the asset
     */
    public Workspace.AssetPath getStageDirForAsset(Stage stage) {
        return workspace.getStageDirForAsset(asset, stage);
    }

    /**
     * Returns the grouped directory for the current asset and report.
     *
     * @param report     the pipeline report
     * @param reportType the kind of report
     * @param locale     the locale
     * @return the grouped directory for the asset
     */
    public Workspace.AssetPath getGroupedStage(PipelineConfiguration.Report report, ReportType reportType,
                                               SupportedLocale locale) {
        return workspace.getGroupedDir(report, asset, reportType, locale);
    }

    /**
     * Returns the root asset that the current asset belongs to.
     *
     * @return the root asset, or the current asset when none is configured
     */
    public Asset getRootAsset() {
        if (configuration == null || configuration.getProjectProperties() == null) {
            return asset;
        }
        return configuration.getProjectProperties().getRootAssetFor(asset);
    }

    /**
     * Returns the direct parent of the current asset.
     *
     * @return the parent asset, or null if the current asset is a top-level asset
     */
    public Asset getParentAsset() {
        if (configuration == null || configuration.getProjectProperties() == null) {
            return null;
        }
        return configuration.getProjectProperties().getParentFor(asset);
    }

    /**
     * Passes the {@code params} of the asset, which are meant for the added processor, to the processor.
     *
     * @param processor the processor to add
     * @return the added processor
     */
    @Override
    public <T extends Processor> T addProcessor(T processor) {
        if (processor != null) {
            applyAssetParams(processor);
        }
        return super.addProcessor(processor);
    }

    // a param is named <namespace>_<parameterName>, e.g. cyclonedxToInventory_includeLicensesEnabled
    private void applyAssetParams(Processor processor) {
        if (asset == null || asset.getParams() == null) {
            return;
        }

        asset.getParams().forEach((name, value) -> {
            if (!isNamespaceOf(processor, getNamespace(name))) {
                return;
            }
            findUnsetOptionalKey(processor, toPropertyName(name)).ifPresent(key -> {
                processor.setProcessorParameter(key, validateSwitchValue(key, value, name));
                appliedParams.add(name);
            });
        });
    }

    /**
     * Fails if a {@code param} of the asset was not passed to any of its processors. Whether a param fits is only
     * known once all stages have added their processors, since a processor may run in several stages.
     *
     * @throws IllegalStateException if a param has no matching processor or parameter
     */
    public void validateAssetParamsApplied() {
        if (asset == null || asset.getParams() == null) {
            return;
        }

        List<String> namespaces = getProcessors().stream().map(AssetExecutionContext::getNamespaceOf).distinct().toList();
        asset.getParams().keySet().stream()
                .filter(name -> !appliedParams.contains(name))
                .forEach(name -> {
                    throw new IllegalStateException(String.format(
                            "Asset %s: parameter '%s' matches no optional parameter of its processors. "
                            + "Processors of the asset: %s. Settable parameters of '%s': %s.",
                            asset, name, namespaces, getNamespace(name), getSettableProperties(name)));
                });
    }

    private List<String> getSettableProperties(String name) {
        return getProcessors().stream()
                .filter(processor -> isNamespaceOf(processor, getNamespace(name)))
                .flatMap(processor -> findUnsetOptionalKeys(processor).stream())
                .map(ProcessorParameterKey::getKey)
                .distinct()
                .toList();
    }

    // the optional "param." keys of the processor which the stage handler has not set
    private static List<ProcessorParameterKey> findUnsetOptionalKeys(Processor processor) {
        if (processor.getParameters() == null) {
            return List.of();
        }
        return processor.getParameters().stream()
                .filter(parameter -> Boolean.FALSE.equals(parameter.getRequired()))
                .filter(parameter -> parameter.getValue() == null)
                .map(ProcessorParameter::getKey)
                .filter(key -> key.getKey().startsWith(PARAM_PREFIX))
                .toList();
    }

    // the suffix "Enabled" of a switch may be omitted: includeLicenses finds param.include.licenses.enabled
    private static Optional<ProcessorParameterKey> findUnsetOptionalKey(Processor processor, String property) {
        return findUnsetOptionalKeys(processor).stream()
                .filter(key -> key.getKey().equals(property) || key.getKey().equals(property + ENABLED_SUFFIX))
                .findFirst();
    }

    // Maven reads any other text than "true" as false, so a typo in a switch must fail here
    private static String validateSwitchValue(ProcessorParameterKey key, String value, String name) {
        boolean isSwitch = key.getKey().endsWith(ENABLED_SUFFIX);
        if (isSwitch && !value.equals("true") && !value.equals("false")) {
            throw new IllegalStateException(String.format(
                    "Parameter '%s' must be true or false, but is '%s'.", name, value));
        }
        return value;
    }

    // namespaces and parameter names are camelCase and have no underscore, so the first one separates them
    private static String getNamespace(String name) {
        int separator = name.indexOf('_');
        return separator < 0 ? name : name.substring(0, separator);
    }

    private static boolean isNamespaceOf(Processor processor, String namespace) {
        return getNamespaceOf(processor).equals(namespace);
    }

    // processors outside of the catalog have no namespace, so their id is shown and no param can match it
    private static String getNamespaceOf(Processor processor) {
        return ProcessorIds.findNamespace(processor.getId()).orElse(processor.getId());
    }

    // e.g. cyclonedxToInventory_includeLicensesEnabled -> param.include.licenses.enabled
    private static String toPropertyName(String name) {
        String parameterName = name.substring(name.indexOf('_') + 1);
        return PARAM_PREFIX + parameterName.replaceAll("([A-Z])", ".$1").toLowerCase(Locale.ROOT);
    }
}
