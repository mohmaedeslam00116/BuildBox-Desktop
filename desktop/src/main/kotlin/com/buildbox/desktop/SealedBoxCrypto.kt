package com.buildbox.desktop

import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.XECPublicKey
import java.security.spec.NamedParameterSpec
import java.security.spec.XECPublicKeySpec
import java.util.Base64
import javax.crypto.KeyAgreement

/**
 * Pure-Kotlin NaCl crypto_box_seal implementation using Java 21 X25519 + Blake2b + HSalsa20 + XSalsa20 + Poly1305.
 * Used for encrypting GitHub Actions Secrets before uploading to GitHub REST API.
 */
object SealedBoxCrypto {

    fun sealBase64(plainText: String, base64PublicKey: String): String {
        val recipientPk = Base64.getDecoder().decode(base64PublicKey.trim())
        require(recipientPk.size == 32) { "Invalid GitHub public key length: ${recipientPk.size}" }

        // 1. Generate ephemeral X25519 key pair using Java 21 SunEC
        val kpg = KeyPairGenerator.getInstance("X25519")
        kpg.initialize(NamedParameterSpec.X25519)
        val ephemeralKp = kpg.generateKeyPair()

        // Extract raw 32-byte little-endian u-coordinate from XECPublicKey
        val ephPubU = (ephemeralKp.public as XECPublicKey).u
        val ephemeralPk = bigIntToLittleEndian32(ephPubU)

        // Convert recipient little-endian 32-byte key to BigInteger (mask MSB per RFC 7748)
        val recipCopy = recipientPk.copyOf()
        recipCopy[31] = (recipCopy[31].toInt() and 0x7F).toByte()
        val recipU = littleEndian32ToBigInt(recipCopy)
        val kf = KeyFactory.getInstance("X25519")
        val recipPubKey = kf.generatePublic(XECPublicKeySpec(NamedParameterSpec.X25519, recipU))

        // 2. X25519 ECDH shared secret
        val ka = KeyAgreement.getInstance("X25519")
        ka.init(ephemeralKp.private)
        ka.doPhase(recipPubKey, true)
        val sharedSecret = ka.generateSecret() // 32 bytes little-endian

        // 3. Derive NaCl box symmetric key via HSalsa20(sharedSecret, 0..0)
        val boxKey = hsalsa20(sharedSecret, ByteArray(16))

        // 4. Seal nonce = Blake2b-24(ephemeralPk || recipientPk)
        val nonceInput = ByteArray(64)
        System.arraycopy(ephemeralPk, 0, nonceInput, 0, 32)
        System.arraycopy(recipientPk, 0, nonceInput, 32, 32)
        val nonce = blake2b(nonceInput, 24)

        // 5. crypto_secretbox_easy(plainText, nonce, boxKey)
        val messageBytes = plainText.toByteArray(Charsets.UTF_8)
        val subKey = hsalsa20(boxKey, nonce.copyOfRange(0, 16))
        val xsalsaNonce8 = nonce.copyOfRange(16, 24)

        // First 32 bytes of stream = Poly1305 one-time key; remaining = ciphertext stream
        val stream = xsalsa20Stream(subKey, xsalsaNonce8, 32 + messageBytes.size)
        val polyKey = stream.copyOfRange(0, 32)
        val cipherText = ByteArray(messageBytes.size)
        for (i in messageBytes.indices) {
            cipherText[i] = (messageBytes[i].toInt() xor stream[32 + i].toInt()).toByte()
        }
        val tag = poly1305(cipherText, polyKey)

        // Output: ephemeralPk (32) || tag (16) || cipherText
        val sealed = ByteArray(32 + 16 + cipherText.size)
        System.arraycopy(ephemeralPk, 0, sealed, 0, 32)
        System.arraycopy(tag, 0, sealed, 32, 16)
        System.arraycopy(cipherText, 0, sealed, 48, cipherText.size)
        return Base64.getEncoder().encodeToString(sealed)
    }

    private fun bigIntToLittleEndian32(v: BigInteger): ByteArray {
        val be = v.toByteArray()
        val out = ByteArray(32)
        var outIdx = 0
        for (i in be.indices.reversed()) {
            if (outIdx >= 32) break
            out[outIdx++] = be[i]
        }
        return out
    }

    private fun littleEndian32ToBigInt(le: ByteArray): BigInteger {
        val be = ByteArray(33) // leading 0 ensures unsigned positive
        for (i in 0 until 32) {
            be[32 - i] = le[i]
        }
        return BigInteger(be)
    }

    private fun le32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun putLe32(b: ByteArray, off: Int, v: Int) {
        b[off] = v.toByte()
        b[off + 1] = (v ushr 8).toByte()
        b[off + 2] = (v ushr 16).toByte()
        b[off + 3] = (v ushr 24).toByte()
    }

    private fun rotl32(v: Int, c: Int): Int = (v shl c) or (v ushr (32 - c))

    private fun salsa20Core(state: IntArray, hsalsa: Boolean): IntArray {
        val x = state.copyOf()
        for (i in 0 until 10) {
            x[4] = x[4] xor rotl32(x[0] + x[12], 7)
            x[8] = x[8] xor rotl32(x[4] + x[0], 9)
            x[12] = x[12] xor rotl32(x[8] + x[4], 13)
            x[0] = x[0] xor rotl32(x[12] + x[8], 18)

            x[9] = x[9] xor rotl32(x[5] + x[1], 7)
            x[13] = x[13] xor rotl32(x[9] + x[5], 9)
            x[1] = x[1] xor rotl32(x[13] + x[9], 13)
            x[5] = x[5] xor rotl32(x[1] + x[13], 18)

            x[14] = x[14] xor rotl32(x[10] + x[6], 7)
            x[2] = x[2] xor rotl32(x[14] + x[10], 9)
            x[6] = x[6] xor rotl32(x[2] + x[14], 13)
            x[10] = x[10] xor rotl32(x[6] + x[2], 18)

            x[3] = x[3] xor rotl32(x[15] + x[11], 7)
            x[7] = x[7] xor rotl32(x[3] + x[15], 9)
            x[11] = x[11] xor rotl32(x[7] + x[3], 13)
            x[15] = x[15] xor rotl32(x[11] + x[7], 18)

            x[1] = x[1] xor rotl32(x[0] + x[3], 7)
            x[2] = x[2] xor rotl32(x[1] + x[0], 9)
            x[3] = x[3] xor rotl32(x[2] + x[1], 13)
            x[0] = x[0] xor rotl32(x[3] + x[2], 18)

            x[6] = x[6] xor rotl32(x[5] + x[4], 7)
            x[7] = x[7] xor rotl32(x[6] + x[5], 9)
            x[4] = x[4] xor rotl32(x[7] + x[6], 13)
            x[5] = x[5] xor rotl32(x[4] + x[7], 18)

            x[11] = x[11] xor rotl32(x[10] + x[9], 7)
            x[8] = x[8] xor rotl32(x[11] + x[10], 9)
            x[9] = x[9] xor rotl32(x[8] + x[11], 13)
            x[10] = x[10] xor rotl32(x[9] + x[8], 18)

            x[12] = x[12] xor rotl32(x[15] + x[14], 7)
            x[13] = x[13] xor rotl32(x[12] + x[15], 9)
            x[14] = x[14] xor rotl32(x[13] + x[12], 13)
            x[15] = x[15] xor rotl32(x[14] + x[13], 18)
        }
        if (!hsalsa) {
            for (i in 0 until 16) x[i] += state[i]
        }
        return x
    }

    private fun hsalsa20(key: ByteArray, input16: ByteArray): ByteArray {
        val state = intArrayOf(
            0x61707865, le32(key, 0), le32(key, 4), le32(key, 8),
            le32(key, 12), 0x3320646e, le32(input16, 0), le32(input16, 4),
            le32(input16, 8), le32(input16, 12), 0x79622d32, le32(key, 16),
            le32(key, 20), le32(key, 24), le32(key, 28), 0x6b206574
        )
        val res = salsa20Core(state, hsalsa = true)
        val out = ByteArray(32)
        putLe32(out, 0, res[0])
        putLe32(out, 4, res[5])
        putLe32(out, 8, res[10])
        putLe32(out, 12, res[15])
        putLe32(out, 16, res[6])
        putLe32(out, 20, res[7])
        putLe32(out, 24, res[8])
        putLe32(out, 28, res[9])
        return out
    }

    private fun xsalsa20Stream(subKey: ByteArray, nonce8: ByteArray, length: Int): ByteArray {
        val out = ByteArray(length)
        var offset = 0
        var counter = 0L
        while (offset < length) {
            val state = intArrayOf(
                0x61707865, le32(subKey, 0), le32(subKey, 4), le32(subKey, 8),
                le32(subKey, 12), 0x3320646e, le32(nonce8, 0), le32(nonce8, 4),
                counter.toInt(), (counter ushr 32).toInt(), 0x79622d32, le32(subKey, 16),
                le32(subKey, 20), le32(subKey, 24), le32(subKey, 28), 0x6b206574
            )
            val blockInts = salsa20Core(state, hsalsa = false)
            val block = ByteArray(64)
            for (i in 0 until 16) putLe32(block, i * 4, blockInts[i])
            val take = minOf(64, length - offset)
            System.arraycopy(block, 0, out, offset, take)
            offset += take
            counter++
        }
        return out
    }

    private fun poly1305(msg: ByteArray, key32: ByteArray): ByteArray {
        val rBytes = key32.copyOfRange(0, 16)
        rBytes[3] = (rBytes[3].toInt() and 15).toByte()
        rBytes[7] = (rBytes[7].toInt() and 15).toByte()
        rBytes[11] = (rBytes[11].toInt() and 15).toByte()
        rBytes[15] = (rBytes[15].toInt() and 15).toByte()
        rBytes[4] = (rBytes[4].toInt() and 252).toByte()
        rBytes[8] = (rBytes[8].toInt() and 252).toByte()
        rBytes[12] = (rBytes[12].toInt() and 252).toByte()

        val r = littleEndianToBigInt(rBytes)
        val s = littleEndianToBigInt(key32.copyOfRange(16, 32))
        val p = BigInteger.ONE.shiftLeft(130).subtract(BigInteger.valueOf(5))

        var acc = BigInteger.ZERO
        var offset = 0
        while (offset < msg.size) {
            val len = minOf(16, msg.size - offset)
            val block = ByteArray(len + 1)
            System.arraycopy(msg, offset, block, 0, len)
            block[len] = 1
            val n = littleEndianToBigInt(block)
            acc = acc.add(n).multiply(r).mod(p)
            offset += len
        }
        acc = acc.add(s)
        val out = ByteArray(16)
        val be = acc.toByteArray()
        var outIdx = 0
        for (i in be.indices.reversed()) {
            if (outIdx >= 16) break
            out[outIdx++] = be[i]
        }
        return out
    }

    private fun littleEndianToBigInt(le: ByteArray): BigInteger {
        val be = ByteArray(le.size + 1)
        for (i in le.indices) {
            be[le.size - i] = le[i]
        }
        return BigInteger(be)
    }

    private fun blake2b(input: ByteArray, outLen: Int): ByteArray {
        val iv = longArrayOf(
            0x6a09e667f3bcc908L, -0x4498517a7b3558c5L, 0x3c6ef372fe94f82bL, -0x5ab00ac5a0e2c90fL,
            0x510e527fade682d1L, -0x64fa9773d4c193e1L, 0x1f83d9abfb41bd6bL, 0x5be0cd19137e2179L
        )
        val sigma = arrayOf(
            intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
            intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3),
            intArrayOf(11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4),
            intArrayOf(7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8),
            intArrayOf(9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13),
            intArrayOf(2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9),
            intArrayOf(12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11),
            intArrayOf(13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10),
            intArrayOf(6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5),
            intArrayOf(10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0),
            intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
            intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3)
        )
        val h = iv.copyOf()
        h[0] = h[0] xor (0x01010000L or outLen.toLong())

        fun g(v: LongArray, a: Int, b: Int, c: Int, d: Int, x: Long, y: Long) {
            v[a] = v[a] + v[b] + x
            v[d] = java.lang.Long.rotateRight(v[d] xor v[a], 32)
            v[c] = v[c] + v[d]
            v[b] = java.lang.Long.rotateRight(v[b] xor v[c], 24)
            v[a] = v[a] + v[b] + y
            v[d] = java.lang.Long.rotateRight(v[d] xor v[a], 16)
            v[c] = v[c] + v[d]
            v[b] = java.lang.Long.rotateRight(v[b] xor v[c], 63)
        }

        val blockCount = maxOf(1, (input.size + 127) / 128)
        var offset = 0
        for (blk in 0 until blockCount) {
            val isLast = blk == blockCount - 1
            val block = ByteArray(128)
            val take = minOf(128, input.size - offset)
            if (take > 0) System.arraycopy(input, offset, block, 0, take)
            val t = (offset + take).toLong()
            offset += take

            val m = LongArray(16) { idx ->
                val o = idx * 8
                (block[o].toLong() and 0xFF) or
                    ((block[o + 1].toLong() and 0xFF) shl 8) or
                    ((block[o + 2].toLong() and 0xFF) shl 16) or
                    ((block[o + 3].toLong() and 0xFF) shl 24) or
                    ((block[o + 4].toLong() and 0xFF) shl 32) or
                    ((block[o + 5].toLong() and 0xFF) shl 40) or
                    ((block[o + 6].toLong() and 0xFF) shl 48) or
                    ((block[o + 7].toLong() and 0xFF) shl 56)
            }
            val v = LongArray(16)
            System.arraycopy(h, 0, v, 0, 8)
            System.arraycopy(iv, 0, v, 8, 8)
            v[12] = v[12] xor t
            if (isLast) v[14] = v[14].inv()

            for (r in 0 until 12) {
                val s = sigma[r]
                g(v, 0, 4, 8, 12, m[s[0]], m[s[1]])
                g(v, 1, 5, 9, 13, m[s[2]], m[s[3]])
                g(v, 2, 6, 10, 14, m[s[4]], m[s[5]])
                g(v, 3, 7, 11, 15, m[s[6]], m[s[7]])
                g(v, 0, 5, 10, 15, m[s[8]], m[s[9]])
                g(v, 1, 6, 11, 12, m[s[10]], m[s[11]])
                g(v, 2, 7, 8, 13, m[s[12]], m[s[13]])
                g(v, 3, 4, 9, 14, m[s[14]], m[s[15]])
            }
            for (i in 0 until 8) h[i] = h[i] xor v[i] xor v[i + 8]
        }

        val out = ByteArray(outLen)
        for (i in 0 until outLen) {
            out[i] = ((h[i / 8] ushr ((i % 8) * 8)) and 0xFFL).toByte()
        }
        return out
    }
}
