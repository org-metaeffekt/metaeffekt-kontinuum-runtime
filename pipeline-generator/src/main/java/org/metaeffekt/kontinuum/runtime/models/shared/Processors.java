package org.metaeffekt.kontinuum.runtime.models.shared;

import lombok.Getter;

/**
 * Enumerates the built-in Kontinuum processors. Each constant carries the group, the id and the display name of a
 * processor. The id is the artifactId of the processor in Kontinuum, {@code <group>_<fileName>}, so the processor
 * file is found at {@code <group>/<id>.xml}, or {@code <group>/<id>.sh} for a standalone script.
 */
public enum Processors {
    AGGREGATE_LICENSES("util", "aggregate-licenses", "Aggregate Licenses"),
    AGGREGATE_REFERENCE_LICENSES("util", "aggregate-reference-licenses", "Aggregate Reference Licenses"),
    AGGREGATE_SOURCES("util", "aggregate-sources", "Aggregate Sources"),
    APPLY_BUSINESS_CASE("util", "apply-business-case", "Apply Business Case"),
    ATTACH_METADATA("advise", "attach-metadata", "Attach Metadata"),
    CONVERT_ASSESSMENTS("util", "convert-assessments", "Convert Assessments"),
    COPY_DIRECTORY("util", "copy-directory", "Copy Directory", Kind.STANDALONE),
    COPY_INVENTORIES("util", "copy-inventories", "Copy Inventories"),
    COPY_INVENTORY("util", "copy-inventory", "Copy Inventory", Kind.STANDALONE),
    COPY_POM_DEPENDENCIES("extract", "copy-pom-dependencies", "Copy Pom Dependencies"),
    COPY_RESOURCES("portfolio", "copy-resources", "Copy Resources"),
    CREATE_ANNEX_ARCHIVE("report", "create-annex-archive", "Create Annex Archive"),
    CREATE_DASHBOARD("advise", "create-dashboard", "Create Dashboard"),
    CREATE_DIFF("util", "create-diff", "Create Diff"),
    CREATE_DOCUMENT("report", "create-document", "Create Document"),
    CREATE_OVERVIEW("portfolio", "create-overview", "Create Overview"),
    CYCLONEDX_TO_INVENTORY("convert", "cyclonedx-to-inventory", "Cyclonedx To Inventory"),
    DOWNLOAD_ASSET("fetch", "download-asset", "Download Asset"),
    DOWNLOAD_DATA_SOURCES("mirror", "download-data-sources", "Download Data Sources"),
    DOWNLOAD_INDEX("mirror", "download-index", "Download Index"),
    DOWNLOAD_MAVEN_ARTIFACT("fetch", "download-maven-artifact", "Download Maven Artifact"),
    ENRICH_ADVISORS("util", "enrich-advisors", "Enrich Advisors"),
    ENRICH_INVENTORY("advise", "enrich-inventory", "Enrich Inventory"),
    ENRICH_WITH_REFERENCE("util", "enrich-with-reference", "Enrich With Reference"),
    EXECUTE_KOTLIN_SCRIPT("util", "execute-kotlin-script", "Execute Kotlin Script"),
    EXTRACT_LINUX_ARCH_INVENTORY("extract", "linux-arch-inventory", "Extract Linux Arch Inventory"),
    EXTRACT_WINDOWS_INVENTORY("extract", "windows-inventory", "Extract Windows Inventory"),
    GENERATE_REPORT_SVG("util", "generate-report-svg", "Generate Report Svg"),
    INVENTORY_TO_CYCLONEDX("convert", "inventory-to-cyclonedx", "Inventory To Cyclonedx"),
    INVENTORY_TO_SPDX("convert", "inventory-to-spdx", "Inventory To Spdx"),
    MERGE_ADVISORS("util", "merge-advisors", "Merge Advisors"),
    MERGE_ASSESSMENTS("util", "merge-assessments", "Merge Assessments"),
    MERGE_INVENTORIES("util", "merge-inventories", "Merge Inventories"),
    PORTFOLIO_DOWNLOAD("aggregate", "portfolio-download", "Portfolio Download"),
    PORTFOLIO_DOWNLOAD_JARS("util", "portfolio-download-jars", "Portfolio Download Jars"),
    PORTFOLIO_UPLOAD("prepare", "portfolio-upload", "Portfolio Upload"),
    RESOLVE_INVENTORY("resolve", "resolve-inventory", "Resolve Inventory"),
    SAVE_INSPECT_IMAGE("fetch", "save-image", "Save Inspect Image"),
    SCAN_DIRECTORY("prepare", "scan-directory", "Scan Directory"),
    SCAN_INVENTORY("scan", "scan-inventory", "Scan Inventory"),
    TRANSFORM_INVENTORIES("util", "transform-inventories", "Transform Inventories"),
    UPDATE_INDEX("mirror", "update-index", "Update Index"),
    UPDATE_INDEX_EXTERNAL("mirror", "update-index_external", "Update Index_external"),
    VALIDATE_REFERENCE_INVENTORY("util", "validate-reference-inventory", "Validate Reference Inventory");

    private static final String ID_SEPARATOR = "_";

    /** The folder of the group in the processors directory of Kontinuum, e.g. {@code util}. */
    @Getter
    private final String group;

    /** The artifactId of the processor, e.g. {@code util_aggregate-sources}. */
    @Getter
    private final String id;

    /** The display name of the processor, e.g. {@code Aggregate Sources}. */
    @Getter
    private final String name;

    @Getter
    private final Kind kind;

    Processors(String group, String fileName, String name) {
        this(group, fileName, name, Kind.MAVEN);
    }

    /**
     * Creates a processor constant from its group, file name, display name and kind.
     *
     * @param group    the group of the processor
     * @param fileName the name of the processor file without the group prefix and the extension, e.g.
     *                 {@code aggregate-sources}
     * @param name     the display name of the processor
     * @param kind     how the processor is run
     */
    Processors(String group, String fileName, String name, Kind kind) {
        this.group = group;
        this.id = group + ID_SEPARATOR + fileName;
        this.name = name;
        this.kind = kind;
    }

    /**
     * Returns the processor file relative to the processors directory of Kontinuum, e.g.
     * {@code util/util_aggregate-sources.xml}.
     *
     * @return the path of the processor file
     */
    public String getPath() {
        return group + "/" + id + "." + kind.getFileExtension();
    }

    /**
     * How a processor is run: a Maven pom or a standalone shell script.
     */
    public enum Kind {
        MAVEN("xml"),
        STANDALONE("sh");

        @Getter
        private final String fileExtension;

        Kind(String fileExtension) {
            this.fileExtension = fileExtension;
        }
    }
}
