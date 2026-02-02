package com.google.ai.edge.samples.rag

object AssetConfig {
    // TODO: Replace these with your actual Azure Blob Storage URLs
    private const val BASE_URL = "https://slmdatamodelfiles.blob.core.windows.net"
    
    // Model files
    const val GEMMA_MODEL_FILENAME = "gemma3-1b-it-int4.task"
    const val TOKENIZER_FILENAME = "sentencepiece.model"
    const val EMBEDDING_MODEL_FILENAME = "embeddinggemma-300M_seq256_mixed-precision.tflite"
    
    // Sample content
    const val KNOWLEDGE_BASE_FILENAME = "sample_context.txt"

    val REQUIRED_MODELS = listOf(
        AssetDefinition("$BASE_URL/models/$GEMMA_MODEL_FILENAME", GEMMA_MODEL_FILENAME, "Gemma 1B Model", 1024 * 1024 * 1300L),
        AssetDefinition("$BASE_URL/models/$TOKENIZER_FILENAME", TOKENIZER_FILENAME, "Tokenizer", 1024 * 1024 * 1L),
        AssetDefinition("$BASE_URL/models/$EMBEDDING_MODEL_FILENAME", EMBEDDING_MODEL_FILENAME, "Embedding Model", 1024 * 1024 * 50L)
    )

    val DATA_CATALOGUE = listOf(
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_corporate_deck.txt",
            filename = "hexaware_corporate_deck.txt",
            name = "Hexaware Corporate Deck",
            description = "Overview of Hexaware vision, offerings, and corporate strategy.",
            approxSize = 1024 * 10L,
            accessLevel = AccessLevel.ALL_ORGANIZATION
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_salesforce_capablity.txt",
            filename = "salesforce_capablity.txt",
            name = "Salesforce Capability",
            description = "Hexaware Salesforce platform capabilities and solutions.",
            approxSize = 1024 * 11L,
            accessLevel = AccessLevel.PARTICULAR_VERTICAL
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_sap_ecosystem.txt",
            filename = "hexaware_sap_ecosystem.txt",
            name = "Hexaware SAP Ecosystem",
            description = "SAP services, integrations, and ecosystem offerings.",
            approxSize = 1024 * 12L,
            accessLevel = AccessLevel.ALL_ORGANIZATION
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_nextgen_ADM_services.txt",
            filename = "hexaware_nextgen_adm_services.txt",
            name = "NextGen ADM Services",
            description = "Next-generation application development and maintenance services.",
            approxSize = 1024 * 13L,
            accessLevel = AccessLevel.PARTICULAR_VERTICAL
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/ipl_digital_engineering.txt",
            filename = "ipl_digital_engineering.txt",
            name = "IPL Digital Engineering",
            description = "Digital engineering solutions and IPL-based service models.",
            approxSize = 1024 * 14L,
            accessLevel = AccessLevel.ALL_ORGANIZATION
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_private_hybrid_cloud.txt",
            filename = "hexaware_private_hybrid_cloud.txt",
            name = "Private & Hybrid Cloud",
            description = "Hexaware private and hybrid cloud architecture offerings.",
            approxSize = 1024 * 15L,
            accessLevel = AccessLevel.PARTICULAR_VERTICAL
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_mdm_capablities.txt",
            filename = "hexaware_mdm_capabilities.txt",
            name = "MDM Capabilities",
            description = "Master Data Management capabilities and best practices.",
            approxSize = 1024 * 16L,
            accessLevel = AccessLevel.ALL_ORGANIZATION
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_salesforce_capablity.txt",
            filename = "hexaware_salesforce_capablity.txt",
            name = "Hexaware Salesforce Capability",
            description = "Advanced Salesforce solutions and implementation strategies.",
            approxSize = 1024 * 17L,
            accessLevel = AccessLevel.PARTICULAR_VERTICAL
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/hexaware_customer_experience.txt",
            filename = "hexaware_customer_experience.txt",
            name = "Customer Experience",
            description = "Customer experience transformation frameworks and tools.",
            approxSize = 1024 * 18L,
            accessLevel = AccessLevel.ALL_ORGANIZATION
        ),
        DataAssetDefinition(
            url = "$BASE_URL/data-files/ds_salesforce_compatiblity.txt",
            filename = "ds_salesforce_compatibility.txt",
            name = "DS Salesforce Compatibility",
            description = "Data services compatibility and integration with Salesforce.",
            approxSize = 1024 * 19L,
            accessLevel = AccessLevel.PARTICULAR_VERTICAL
        )
    )
}

open class AssetDefinition(
    open val url: String,
    open val filename: String,
    open val description: String,
    open val approxSize: Long
)

data class DataAssetDefinition(
    override val url: String,
    override val filename: String,
    val name: String,
    override val description: String,
    override val approxSize: Long,
    val accessLevel: AccessLevel
) : AssetDefinition(url, filename, description, approxSize)

enum class AccessLevel(val label: String) {
    ALL_ORGANIZATION("All Organization"),
    PARTICULAR_VERTICAL("Particular Vertical")
}