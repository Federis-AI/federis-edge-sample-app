package com.federis.edge.examples

import com.federis.edge.*
import com.federis.edge.rag.*

/**
 * Call with an initialized SDK registering the actual embeddingProvider and SLM provider,
 * matching signed LOCAL routes and trusted host document authorization. No fake embeddings.
 */
suspend fun answerFromLocalText(
    sdk: FederisEdge,
    embeddingProvider: LocalEmbeddingProvider,
    localSlm: ModelProvider,
    access: DocumentAccess,
    documentId: String,
    documentText: String,
    question: String
): RagAnswer {
    require(localSlm.descriptor.kind == ProviderKind.LOCAL)
    val rag = LocalRag(
        edge = sdk,
        embeddingRoute = "local-embedding",
        embedding = embeddingProvider.descriptor,
        dimensions = embeddingProvider.dimensions,
        answerRoute = "local-slm",
        answerProvider = localSlm.descriptor,
        purpose = "local-document-qa",
        classification = "private",
        access = access
    )
    return try {
        rag.index(LocalDocument(documentId, documentText, "private"))
        rag.answer(question)
    } finally { rag.close() }
}
