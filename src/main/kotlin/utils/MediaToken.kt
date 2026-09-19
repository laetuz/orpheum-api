package id.neotica.utils

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object MediaToken {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LENGTH = 12
    private const val TAG_LENGTH_BITS = 128

    private val random = SecureRandom()

    private val key: SecretKeySpec by lazy {
        val seed = Utils.EnvLoader["HMAC_256_SECRET"] ?: ""
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        SecretKeySpec(digest, "AES")
    }

    fun encrypt(path: String): String {
        val iv = ByteArray(IV_LENGTH).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
        val encrypted = cipher.doFinal(path.toByteArray(Charsets.UTF_8))
        return base64Url(iv) + "." + base64Url(encrypted)
    }

    fun decrypt(token: String): String {
        val parts = token.split(".")
        if (parts.size != 2) throw IllegalArgumentException("Invalid media token.")

        val iv = decodeBase64Url(parts[0])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
        return cipher.doFinal(decodeBase64Url(parts[1])).toString(Charsets.UTF_8)
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun decodeBase64Url(value: String): ByteArray =
        Base64.getUrlDecoder().decode(value)
}

private const val MEDIA_PATH = "/media/"

fun String.toMediaUrl(): String = MEDIA_PATH + MediaToken.encrypt(this)

fun String.toStoragePath(): String =
    if (startsWith(MEDIA_PATH)) MediaToken.decrypt(removePrefix(MEDIA_PATH)) else this