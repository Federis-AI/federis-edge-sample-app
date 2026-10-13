# ADR 0007 — Optional governed local RAG

Date: 2026-10-13. Status: accepted for Android development slice.

The SDK remains a control plane. Add a separately packaged Kotlin/JVM `rag` module using existing core/coroutines dependencies only. A host-supplied local embedding adapter runs behind `ModelProvider`; both indexing and query embedding use `FederisEdge.generate`, so policy, context, input/output guards, limits and mandatory audit remain in force. Retrieved passages are assembled into a new request and rechecked through the local SLM route. Neither stage authorizes cloud execution.

Use an exact cosine scan over a bounded session-only index. Collections pin one embedding identity, dimension count, purpose and classification. App-owned document authorization is checked before indexing, at commit, before retrieval, and before delivering approved answers. Replacements commit only after all chunks succeed. Source metadata accompanies approved answers; raw retrieval text is not returned. Import/extraction, model licensing, host authentication and runtime implementation remain app responsibilities.

Do not add a vector database, server, PDF parser, embedding engine or model weights to core. Memory estimates bound payloads and numeric vectors, not total JVM overhead; replacement may temporarily keep both old and staged chunks. Document text/vector data remain sensitive in process memory. No persistent index is introduced; closing clears references without promising secure JVM erasure.

This slice supports text supplied by the app, including text extracted by an approved host parser from user-selected files. Android SAF import can be implemented by the app without broad storage access. PDF/Office/OCR extraction, encrypted persistent collections, hardware-specific embedding engines, iOS parity and physical-device real embedding/SLM RAG evidence are separate milestones. Test adapters demonstrate the pipeline, not semantic model quality. Prompt quoting/instructions reduce accidental mixing but do not establish universal prompt-injection prevention or answer faithfulness.
