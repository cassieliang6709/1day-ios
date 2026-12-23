package com.cassie.oneday.screens

import android.security.keystore.KeyGenParameterSpec
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

// Robolectric has no AndroidKeyStore, so SessionStore can't save a session in JVM tests. This
// in-memory stand-in lets the screenshot tests sign in a fake account without touching app code.
object FakeAndroidKeyStore {
    private const val NAME = "AndroidKeyStore"
    private val keys = ConcurrentHashMap<String, SecretKey>()

    fun install() {
        if (Security.getProvider(NAME) == null) Security.insertProviderAt(KeyProvider(), 1)
    }

    fun uninstall() {
        Security.removeProvider(NAME)
        keys.clear()
    }

    private class KeyProvider : Provider(NAME, 1.0, "in-memory keystore for tests") {
        init {
            putService(Made(this, "KeyStore", NAME) { Store() })
            putService(Made(this, "KeyGenerator", "AES") { AesGenerator() })
        }
    }

    private class Made(p: Provider, type: String, algorithm: String, val make: () -> Any) :
        Provider.Service(p, type, algorithm, Made::class.java.name, null, null) {
        override fun newInstance(constructorParameter: Any?): Any = make()
    }

    private class AesGenerator : KeyGeneratorSpi() {
        private var alias = ""
        private val random = SecureRandom()

        override fun engineInit(random: SecureRandom?) = Unit
        override fun engineInit(keysize: Int, random: SecureRandom?) = Unit
        override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
            alias = (params as? KeyGenParameterSpec)?.keystoreAlias.orEmpty()
        }

        override fun engineGenerateKey(): SecretKey {
            val bytes = ByteArray(32).also(random::nextBytes)
            return SecretKeySpec(bytes, "AES").also { keys[alias] = it }
        }
    }

    private class Store : KeyStoreSpi() {
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
        override fun engineLoad(param: KeyStore.LoadStoreParameter?) = Unit
        override fun engineGetKey(alias: String, password: CharArray?): Key? = keys[alias]
        override fun engineGetEntry(alias: String, protParam: KeyStore.ProtectionParameter?): KeyStore.Entry? =
            keys[alias]?.let { KeyStore.SecretKeyEntry(it) }
        override fun engineContainsAlias(alias: String) = keys.containsKey(alias)
        override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys)
        override fun engineSize() = keys.size
        override fun engineIsKeyEntry(alias: String) = keys.containsKey(alias)
        override fun engineIsCertificateEntry(alias: String) = false
        override fun engineDeleteEntry(alias: String) {
            keys.remove(alias)
        }
        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null
        override fun engineGetCertificate(alias: String): Certificate? = null
        override fun engineGetCreationDate(alias: String): Date? = null
        override fun engineGetCertificateAlias(cert: Certificate?): String? = null
        override fun engineSetKeyEntry(alias: String, key: Key?, password: CharArray?, chain: Array<out Certificate>?) {
            (key as? SecretKey)?.let { keys[alias] = it }
        }
        override fun engineSetKeyEntry(alias: String, key: ByteArray?, chain: Array<out Certificate>?) = Unit
        override fun engineSetCertificateEntry(alias: String, cert: Certificate?) = Unit
        override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
    }
}
