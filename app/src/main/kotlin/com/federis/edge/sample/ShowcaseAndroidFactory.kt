package com.federis.edge.sample

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.federis.edge.*
import com.federis.edge.android.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

object ShowcaseAndroidFactory {
    suspend fun create(context: Context, registry: DeviceRuntimeRegistry, probe: RuntimeProbe): ShowcaseController {
        var created: ShowcaseController? = null
        try { return withContext(Dispatchers.IO) {
        val keystore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "federis-edge.showcase-signing"
        if (!keystore.containsAlias(alias)) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1")).setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKeyPair()
        }
        // Device signing and app-asserted identity are intentionally demo-only.
        val signer = ShowcaseSigner { policy ->
            PolicyAuthoring.signPolicy(policy, "showcase-key", PolicyPayloadSigner { payload ->
                Signature.getInstance("SHA256withECDSA").apply {
                    initSign(keystore.getKey(alias, null) as PrivateKey); update(payload)
                }.sign()
            })
        }
        val clock = AndroidClock()
        val policy = DeviceRuntimeRegistry.policy(clock.wallMillis(), clock.wallMillis())
        val bundle = signer.sign(policy)
        val stores = AndroidSecureStores(context.applicationContext, "device-models-v1")
        val audit = stores.auditStore()
        val gate = ShowcaseAuditGate(audit)
        try {
            val verifier = SignedPolicyVerifier(mapOf("showcase-key" to keystore.getCertificate(alias).publicKey), stores.encryptedState("policy"), clock)
            val sdk = FederisEdge.initialize(DeviceRuntimeRegistry.config(), bundle, verifier, registry.providers(),
                ShowcaseDefinition.guards(), ShowcaseDefinition.contexts(), AndroidResourceProbe(context.applicationContext), gate, clock)
            ShowcaseController(sdk, policy, bundle, signer, audit, gate, probe, clock, realDevices = true).also { created = it }
        } catch (e: Exception) { audit.close(); throw e }
        } } catch (cancelled: CancellationException) {
            withContext(NonCancellable + Dispatchers.IO) { created?.close() }
            throw cancelled
        }
    }
}
