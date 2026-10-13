# Local RAG with Federis Edge

Federis Edge's optional Android `rag` module lets apps index local text, retrieve similar passages using a host-supplied embedding model, and ask a host-supplied SLM through the governed SDK. No server, cloud fallback, inference engine, weights, telemetry or vector-database dependency is introduced.

## Install

Resolve `com.federis.edge:rag:0.1.0-dev` from the SDK bundle's local Maven repository. Core/coroutines dependencies are retained in metadata, not embedded. The module is Kotlin/JVM, usable from Android. See [SDK installation](ANDROID_SDK_BUNDLE.md) and [complete RAG integration](examples/LocalRagIntegration.kt).

## Host responsibilities

1. Obtain and license an exact local embedding model and its tokenizer/runtime separately. Implement `LocalEmbeddingRuntime.embed(text, limits)` with actual on-device inference. The output must be a nonzero finite float vector of the pinned dimension count. Use the same model/version/preprocessing for every indexed passage and question. This interface assumes a symmetric encoder; a task-specific query/document encoder needs a host adapter and matching route convention rather than silently mixing vector spaces.
2. Register `LocalEmbeddingProvider` and your real local SLM `ModelProvider` in `FederisEdge.initialize`. Sign policies allowing both LOCAL routes, the RAG purpose/classification and mandatory guards. Pin their exact provider/model identities. An embedding vector can require more output bytes than ordinary short text; policy byte budgets must accommodate it. Vector output remains buffered and output-guarded; corrupt/transformed non-vector output fails parsing.
3. Obtain user-selected documents through Android's file picker or another explicitly authorized app source. Extract bounded UTF-8 text using your approved parser. This module does not read the entire device filesystem, import files, parse PDF/Office files or grant storage permissions. Do not route document extraction through a hosted service implicitly.
4. Implement `DocumentAccess` using the current authenticated user/session and permitted document IDs. It is separate from—and does not replace—the SDK's trusted request context resolver. Use one collection per user/security domain and a fixed data classification. App-supplied labels/consent are assertions, not independently verified provenance.

## Methods

| Method | Behavior |
| --- | --- |
| `LocalRag.index(LocalDocument)` | Unicode-safe overlapping chunks, governed embedding of each chunk, finite normalized vectors, atomic document replacement |
| `LocalRag.answer(question)` | Governed query embedding, authorized cosine retrieval, bounded quoted context, governed SLM completion, source metadata only on approval |
| `LocalRag.remove(documentId)` | Authorized deletion of a document and vectors |
| `LocalRag.clear()` | Authorizes all deletions before clearing |
| `LocalRag.indexStats()` | Document/chunk counts and estimated payload bytes |
| `LocalRag.close()` | Cancels active indexing/query work and closes the storage handle (persistent data retained); subsequent operations fail; shared SDK/runtimes remain host-owned |

Collections are session-only. Re-index from the app's authorized source after process restart. There is no plaintext index file and no default persistence. Source IDs should be opaque; keep their filename mapping inside the app. The index retains original document text and vectors in memory; JVM reference clearing does not guarantee secure erasure. Exact linear scan favors small collections. Default limit: 32 documents, 2048 chunks, estimated 8 MiB payload. Runtime/vector allocations and JVM overhead are additional. Atomic replacement can temporarily retain both previous and staged chunks; select limits for the phone's available memory.

Default chunks use 512 Unicode code points with 64 overlap, not model tokens. Your tokenizer/runtime must respect its actual context limits. Each embedding request and the final assembled prompt is subject to signed SDK byte, token, deadline, resource and concurrency limits. RAG operations also have a bounded overall timeout, including waiting for the collection's serial lock. Cancellation/failure before commit does not publish a partially indexed document. A persistent transaction may commit fully before acknowledgement is cancelled; inspect its revision before retrying. Select smaller documents/chunks or larger explicitly approved budgets if many local embedding calls cannot finish within that timeout.

## Governance and failures

Every embedding/generation request passes through `FederisEdge`; a denied input never reaches its model adapter. Reassembled retrieved text is inspected under the current policy before SLM execution. Output/audit failures suppress answer delivery. Both requests set `authorizeCloud=false`; misrouting to cloud denies execution rather than falling back. Offline compliance of the host's native embedding/SLM runtime remains a host integration requirement.

`RagException` has sanitized `RagReason` codes and an optional `governanceReason`. Indexing/query embedding denials raise `GOVERNANCE_DENIED`; final SLM denials return `RagAnswer(Completion.Denied, emptyList())`. Invalid vectors, access denial, empty context and resource bounds have explicit errors. Exceptions do not include document/question/provider bodies. SDK audit records metadata only; no raw document text, vectors or question text is added.

Source metadata means those passages were supplied as context. It does not prove the SLM used every source or that the answer is factually correct. Treat imported passages as untrusted content, use application-specific guards, and require human review where appropriate.

## Evidence

Executable JVM checks cover relevant retrieval, input/output denial, classification and identity, document revocation, atomic replacement, invalid vectors, memory bounds, Unicode chunks, audit failure, cancellation, deletion and closure. Real model quality, hardware latency/memory/battery and device end-to-end RAG are unverified until exercised with separately licensed embedding/SLM runtimes and documents. This module does not add Swift RAG parity or a sample app RAG screen.
