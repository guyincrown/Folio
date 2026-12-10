package com.folio.gallery.data.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Private album cryptography.
 *
 * - A non-exportable AES-256 master key lives in the Android Keystore (hardware-backed where the device supports it).
 * - Each file gets its own random 256-bit data key. The data key is wrapped (AES-GCM) by the master key and the
 *   wrapped blob is stored in the database. Plain data keys are never written anywhere.
 * - File contents use chunked AES-256-GCM (64 KiB chunks, unique nonce per chunk, authenticated "last chunk" flag)
 *   so large videos can be streamed and seeked without ever being decrypted to disk.
 *
 * File layout: [12-byte base nonce][chunk0 ciphertext+tag][chunk1 ciphertext+tag]...
 */
object VaultCrypto {
    private const val ALIAS = "folio_vault_master_v1"
    const val CHUNK = 64 * 1024
    private const val TAG = 16
    private const val NONCE = 12
    private val random = SecureRandom()

    private fun masterKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    /** Encrypts a small blob (a data key or a file name) with the Keystore master key. Output = iv + ciphertext. */
    fun wrap(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, masterKey())
        return c.iv + c.doFinal(plain)
    }

    fun unwrap(blob: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, blob.copyOfRange(0, NONCE)))
        return c.doFinal(blob, NONCE, blob.size - NONCE)
    }

    fun newDataKey(): ByteArray = ByteArray(32).also { random.nextBytes(it) }

    private fun nonceFor(base: ByteArray, index: Long): ByteArray {
        val n = base.copyOf()
        for (i in 0 until 8) n[NONCE - 1 - i] = (n[NONCE - 1 - i].toInt() xor ((index ushr (8 * i)) and 0xFF).toInt()).toByte()
        return n
    }

    private fun gcm(mode: Int, key: SecretKeySpec, nonce: ByteArray, last: Boolean): Cipher {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(mode, key, GCMParameterSpec(TAG * 8, nonce))
        c.updateAAD(byteArrayOf(if (last) 1 else 0))
        return c
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var n = 0
        while (n < buf.size) {
            val r = input.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    /** Streams [input] into [out] encrypted. Returns the plaintext byte count. */
    fun encrypt(input: InputStream, out: OutputStream, dataKey: ByteArray): Long {
        val key = SecretKeySpec(dataKey, "AES")
        val base = ByteArray(NONCE).also { random.nextBytes(it) }
        out.write(base)
        var cur = ByteArray(CHUNK)
        var nxt = ByteArray(CHUNK)
        var curN = readFully(input, cur)
        var index = 0L
        var total = 0L
        while (curN > 0) {
            val nxtN = readFully(input, nxt)
            val c = gcm(Cipher.ENCRYPT_MODE, key, nonceFor(base, index), last = nxtN <= 0)
            out.write(c.doFinal(cur, 0, curN))
            total += curN
            index++
            val t = cur; cur = nxt; nxt = t
            curN = nxtN
        }
        return total
    }

    /** Random-access decrypting reader. Decrypts one chunk at a time, in memory only. */
    class Reader(file: File, dataKey: ByteArray, val plainSize: Long) : Closeable {
        private val raf = RandomAccessFile(file, "r")
        private val key = SecretKeySpec(dataKey, "AES")
        private val base = ByteArray(NONCE).also { raf.readFully(it) }
        private val chunkCount = (plainSize + CHUNK - 1) / CHUNK
        private var cachedIndex = -1L
        private var cached: ByteArray = ByteArray(0)

        @Synchronized
        fun readAt(position: Long, dst: ByteArray, offset: Int, length: Int): Int {
            if (position >= plainSize) return -1
            var written = 0
            var p = position
            while (written < length && p < plainSize) {
                val chunk = chunk(p / CHUNK)
                val inChunk = (p % CHUNK).toInt()
                val n = minOf(length - written, chunk.size - inChunk)
                System.arraycopy(chunk, inChunk, dst, offset + written, n)
                written += n
                p += n
            }
            return written
        }

        private fun chunk(index: Long): ByteArray {
            if (index == cachedIndex) return cached
            val plainLen = minOf(CHUNK.toLong(), plainSize - index * CHUNK).toInt()
            val enc = ByteArray(plainLen + TAG)
            raf.seek(NONCE + index * (CHUNK + TAG))
            raf.readFully(enc)
            try {
                cached = gcm(Cipher.DECRYPT_MODE, key, nonceFor(base, index), index == chunkCount - 1).doFinal(enc)
            } catch (e: Exception) {
                throw IOException("Private file failed integrity check", e)
            }
            cachedIndex = index
            return cached
        }

        /** Sequential stream view over the decrypted content. */
        fun inputStream(): InputStream = object : InputStream() {
            private var pos = 0L
            override fun read(): Int {
                val b = ByteArray(1)
                return if (read(b, 0, 1) < 0) -1 else b[0].toInt() and 0xFF
            }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val n = readAt(pos, b, off, len)
                if (n > 0) pos += n
                return n
            }
        }

        override fun close() = raf.close()
    }
}
