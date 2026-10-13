package com.federis.edge.examples

import android.content.Context
import com.federis.edge.*
import com.federis.edge.rag.*
import com.federis.edge.vector.*

/** Actual embedding/SLM providers must already be registered in sdk with signed matching routes. */
suspend fun answerWithPersistentLocalData(
    context: Context,
    sdk: FederisEdge,
    embedding: LocalEmbeddingProvider,
    slm: ModelProvider,
    databaseAccess: VectorDatabaseAccess,
    documentAccess: DocumentAccess,
    documentId: String,
    text: String,
    question: String
): RagAnswer {
    require(slm.descriptor.kind == ProviderKind.LOCAL)
    val database = AndroidVectorDatabase.install(context, "document_qa", databaseAccess)
    var collection: LocalVectorCollection? = null
    var rag: LocalRag? = null
    return try {
        val identity = RagIndexIdentity(embedding.descriptor.id, embedding.descriptor.modelId, embedding.dimensions,
            "local-document-qa", "private", 512, 64)
        val opened = if ("documents" in database.listCollections()) database.openCollection("documents", identity)
            else database.createCollection("documents", identity, RagStorageLimits(maxBytes = 1_048_576))
        collection = opened
        val engine = LocalRag(sdk, "local-embedding", embedding.descriptor, embedding.dimensions,
            "local-slm", slm.descriptor, "local-document-qa", "private", documentAccess,
            limits = RagLimits(maxIndexBytes = 1_048_576), indexStore = opened)
        rag = engine
        engine.index(LocalDocument(documentId, text, "private"))
        engine.answer(question)
    } finally {
        try { if (rag != null) rag.close() else collection?.close() } finally { database.close() }
    }
}
