# ADR 0002: Evaluate local image generation before app delivery

Date: 2026-10-13
Status: Benchmark decision; app integration pending measured results.

## Decision

Evaluate Stable Diffusion 1.5 with a separately built stable-diffusion.cpp Android arm64 executable. Use the already installed Android NDK 28.2.13676358; CPU first, no server/network backend. The runtime is external, MIT-licensed, and pinned; its source and weights are not embedded in Federis Edge core. This executable is a developer benchmark tool, not an app model adapter or a governed production provider.

The current SDK buffers text completions. Before app integration, implement an explicit image-artifact contract with mandatory input inspection, pixel output inspection, terminal audit acknowledgement, cancellation, deadlines, resource admission, bounded private intermediate storage and deletion on denial. An approved image description or an `evaluate` decision alone does not authorize an ungoverned image call. Do not route around these boundaries to make a preview work.

## Model and license boundaries

SD 1.5 mirror: `stable-diffusion-v1-5/stable-diffusion-v1-5`, revision `451f4fe16113bff5a5d2269ed5ad43b0592e9a14`, file `v1-5-pruned-emaonly.safetensors`, 4,265,146,304 bytes, SHA-256 `6ce0161689b3853acaa03779ec93eafe75a02f4ced659bee03f50797806fa2fa`. Model weights use CreativeML OpenRAIL-M, separately from the MIT runtime. The repository identifies itself as a mirror, not RunwayML. Pinned metadata and checksum establish artifact identity, not complete provenance or release clearance. No redistribution/publication authorized.

SD-Turbo revision `b261bac6fd2cf515557d5d0707481eafa0485ec2` contains Stability AI Community License (July 5, 2024). Commercial use requires registration and aggregate annual revenue eligibility below US$1 million or an enterprise license. Eligibility/registration is unknown. Do not download or integrate SD-Turbo for this product until that uncertainty is resolved.

## Acceptance

On the named OnePlus CPH2573 (SM8650), record weight/runtime fingerprints, Android version, available memory, battery, thermal status, seed, resolution, steps and elapsed time. Begin with a synthetic non-personal prompt at 256x256, then 512x512 if admission and initial test succeed. Kill the isolated executable on timeout rather than relying on a native cooperative cancellation claim. Pull and inspect the generated PNG; a successful build or `--help` is not image-generation evidence. Unload Gemma before benchmarking diffusion to avoid concurrent model memory pressure.

References:
- https://github.com/leejet/stable-diffusion.cpp
- https://huggingface.co/stable-diffusion-v1-5/stable-diffusion-v1-5
- https://compvis-stable-diffusion-license.static.hf.space/index.html
- https://huggingface.co/stabilityai/sd-turbo/blob/b261bac6fd2cf515557d5d0707481eafa0485ec2/LICENSE.md
