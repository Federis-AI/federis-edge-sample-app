# Managed local vector database on Android

Federis Edge's optional `vector` AAR provides a persistent, encrypted local database for mobile RAG. It uses Android's platform SQLite engine. **Install** creates the database file, schema and Android Keystore key inside the app; it does not download a database program, extension or server. No Internet or broad storage permission is needed.

Add `implementation("com.federis.edge:vector:0.1.0-dev")` from the local SDK bundle. It retains core, RAG and platform dependencies in Maven metadata. No third-party runtime dependency, SQLite binary, vector extension, model or embedding engine is embedded.

## Install and manage

Supply `VectorDatabaseAccess` using authenticated app ownership/admin rules. Its action and database/collection IDs must be checked for the current user. The sample uses explicitly labelled app-owned demo authorization, not production identity verification.

| API | Behavior |
| --- | --- |
| `AndroidVectorDatabase.install(context, id, access, limits)` | Create schema/key or reopen an existing compatible database; never reset data |
| `AndroidVectorDatabase.open(context, id, access)` | Open existing schema/key; missing database/key or unknown schema denies |
| `createCollection(id, identity, storageLimits)` | Create an empty encrypted collection pinned to model/vector-space/security-domain/chunking identity |
| `openCollection(id, identity)` | Open compatible collection as a `RagIndexStore` |
| `listCollections()` / `inspect()` / `inspectCollection(id)` | Read authorized IDs, counters, revisions, model identity and storage information |
| `checkIntegrity()` | Check SQLite structure plus decrypted, authenticated collection contents |
| `compact()` | Reclaim unused pages; may require temporary additional disk space |
| `deleteCollection(id)` | Explicitly delete a collection and invalidate its old handles |
| `close()` | Release database lease/resources while preserving persistent contents |
| `uninstall()` | Explicitly delete database files and its encryption key |
| `AndroidVectorDatabase.uninstall(context, id, access)` | Authorized removal even if corruption or a missing key prevents opening |

Use opaque IDs of 1–32 letters, digits, underscores or hyphens. Database files live under `noBackupFilesDir/federis-vector/`. Collection IDs/metadata, source passages and vectors are AES-GCM encrypted; SQLite structure, encrypted payload sizes and opaque database filenames remain observable. Platform Keystore keys are not exported. No plaintext index file, prompt/vector logging, audit upload or remote dependency is added.

One cooperating SDK manager holds an OS lease for each database. Close it before opening another manager for the same ID. Collection handles share that manager. Closing `LocalRag` closes its collection handle but preserves a persistent collection; closing the database invalidates remaining handles. Open a new collection handle for another RAG session.

## Use with governed RAG

See the [complete persistent RAG example](examples/PersistentLocalRagIntegration.kt). Register actual local embedding/SLM providers and signed LOCAL routes in `FederisEdge` first. Create a `RagIndexIdentity` matching the embedding provider/model, vector dimensions, purpose, classification and chunking settings. Pass the opened collection through `LocalRag(..., indexStore = collection)`.

`LocalRag.index` still obtains embeddings exclusively through `FederisEdge.generate`. Each input/output, trusted request context, resource limit and mandatory audit stage is enforced. A complete document replacement commits atomically after all chunks succeed. Query embedding and the final assembled retrieved prompt are independently governed. No cloud authorization is enabled by the storage adapter.

The storage port contains sensitive document text for use inside the trusted SDK/host. Use `LocalRag.answer` for app-facing answers; it returns sources only alongside an approved completion. `LocalVectorCollection.search(vector, topK, minimumSimilarity, documentAccess)` also offers bounded exact cosine search returning source IDs/scores only, with document authorization before search and again before delivery. Feed it vectors from a properly governed embedding call; it does not run a model itself.

Mutations compare expected revisions. A stale writer gets `STORAGE_CONFLICT` rather than overwriting newer data. RAG checks the collection revision/liveness again before SLM execution and before approved answer delivery; changed or closed collections suppress stale answers. `RagIndexStore.replace/remove/clear` are low-level storage APIs intended for trusted adapters and governed RAG; they do not independently authenticate arbitrary app-provided vectors or document classifications. Host code controls both collection ownership and document authorization. Administrative collection deletion is a separate privilege from individual-document access.

## Budgets and rebuilds

Defaults: 8 collections; maximum 4 MiB encoded payload per collection; 64 MiB SQLite main-file ceiling; 30 s database operation deadline. Default collection payload estimate is 1 MiB, 32 documents and 2048 chunks. RAG limits can narrow these budgets. Files grow as needed, not by preallocating the ceiling. Serialization/encryption/decryption, record objects and embedding/SLM runtime memory are additional to the payload estimate. SQLite pages split ciphertext into at most 64 KiB BLOBs to avoid giant cursor rows.

This implementation performs exact cosine scans over bounded decrypted collections. It is suitable for small corpora; no million-vector ANN performance is claimed. Transactions, journals and compaction can temporarily require storage beyond the main-file ceiling. Apps should cap how many databases they create and select budgets appropriate to phone memory/free storage.

Keep model version, tokenizer/preprocessing and chunking stable for a collection. An incompatible identity fails instead of mixing embeddings. To refresh documents with the same identity, call governed RAG `index` to replace them atomically. To rebuild all entries, use authorized `clear` followed by governed re-indexing. A model/security-domain/chunking change requires an explicitly created new collection. Retain the old collection until the new governed rebuild succeeds, then explicitly delete it; no implicit destructive migration is performed.

Unknown versions, corrupt ciphertext and lost keys fail closed. They are not silently repaired or re-created. Administrative uninstall is irreversible and should be confirmed by the app. Deleting a collection removes live records; flash media erasure and protection against hostile host/root access or whole-database replay are not established. AES-GCM authenticates contents; it does not create an external anti-rollback anchor. If cancellation/storage failure occurs during commit acknowledgement, inspect the stored revision before retrying; the transaction may have committed completely. No partially serialized replacement is published.

Management authorization protects API operations; the signed inference policy, document authorizer and metadata-only SDK audit remain the controls for actual model execution. Production apps can add their own metadata-only administrative audit, retention, user logout/collection closure and key lifecycle rules. No storage-management event includes raw document text by default.

## Sample and evidence

In the sample app, open **Models → Manage local vector database**. Explicit actions install/open storage, create empty pinned collections, inspect counters, verify integrity, compact, close, delete collections or uninstall the database/key. Creating a collection does not install embedding weights or enable document inference. Full RAG document import/QA UI remains a separate feature.

JVM checks use a real AES-GCM atomic filesystem backing to verify collection persistence, compatible reopen, revision conflicts, wrong-key/namespace/ciphertext failures, immutable snapshots, bounds, failed writes, lifecycle and governed persistent RAG. Android SQLite/Keystore lifecycle checks compile as a dedicated native test APK, including >2 MiB encrypted collections, deletion/recreate generations, corruption, compaction and key removal. All 15 native database checks passed on a Samsung SM-M366B (RZGL42GA4ML) on 2026-10-13, including actual SQLite/Keystore persistence and multi-megabyte paging. End-to-end real-model device RAG remains unverified. iOS persistent storage remains a separate adapter.

Platform references: [Android SQLiteDatabase](https://developer.android.com/reference/android/database/sqlite/SQLiteDatabase), [Android Keystore AES-GCM key configuration](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec).
