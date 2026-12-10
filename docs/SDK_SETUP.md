# Obtain the SDK separately

This repository contains sample-app code only. Obtain the SDK from [Federis Edge Community](https://github.com/Federis-AI/federis-edge-community), review its licenses and follow its integration guide. The supported pairing is sample 0.7.0-preview.1 with SDK 0.1.0-preview.5, commit 9f417bbd287338a9fcf87b5ec9a144e3542e37f4. Do not copy SDK source, binaries or release archives into the sample tree.

If using the published SDK source rather than independently provided Maven artifacts, build it in a separate directory:

```sh
git clone https://github.com/Federis-AI/federis-edge-community.git ../federis-edge-community
git -C ../federis-edge-community checkout --detach 9f417bbd287338a9fcf87b5ec9a144e3542e37f4
cd ../federis-edge-community/packages/android
./gradlew -PfederisDeveloperPreview=true verifyRuntimeDependencies \
  :core:publishSdkPublicationToSdkBundleRepository \
  :platform:publishSdkPublicationToSdkBundleRepository \
  :cloud:publishSdkPublicationToSdkBundleRepository \
  :catalog:publishSdkPublicationToSdkBundleRepository \
  :rag:publishSdkPublicationToSdkBundleRepository \
  :vector:publishSdkPublicationToSdkBundleRepository \
  :assistant:publishSdkPublicationToSdkBundleRepository
```

The upstream build writes `packages/android/build/developer-preview-5/sdk-bundle/maven`. Return to the sample checkout, set `FEDERIS_SDK_MAVEN_REPO` to that absolute external Maven path (or pass `-PfederisSdkMavenRepo=...` to Gradle), then run `python3 scripts/verify_sdk.py` and `./gradlew verifySample`. A relative path may be supplied to Gradle if it resolves outside the sample. The source archive URL/hash in the lock is upstream release provenance metadata only; the sample does not download or vendor that archive.

Gradle uses an exclusive Maven group for `com.federis.edge`, preventing fallback to unrelated development coordinates. Both the checked inventory and all declared SDK coordinates require preview.5. Validation checks metadata/notices, not cryptographic publisher attestation: obtain artifacts from the pinned public source or a trusted, independently authenticated distribution. Model engines/weights have separate licenses and are never provided by this setup.
