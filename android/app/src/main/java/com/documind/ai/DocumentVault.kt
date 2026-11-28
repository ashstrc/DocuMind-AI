package com.documind.ai

import android.content.Context
import android.os.ParcelFileDescriptor
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object DocumentVault {
    private const val alias = "documind-documents-v56"
    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "Document encryption key unavailable" }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun encrypted(folder: File, name: String) = AtomicFile(File(folder, "$name.enc"))
    private fun aad(folder: File, name: String) = "documind-v56:${folder.name.removePrefix(".")}:$name".toByteArray(Charsets.UTF_8)
    @Synchronized fun read(folder: File, name: String): ByteArray {
        val bytes = encrypted(folder,name).readFully()
        require(bytes.size in 28..(21*1024*1024)) { "Invalid encrypted document" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(false),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        cipher.updateAAD(aad(folder,name))
        return cipher.doFinal(bytes,12,bytes.size-12)
    }
    @Synchronized fun write(folder: File, name: String, bytes: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key(true)); require(cipher.iv.size==12)
        cipher.updateAAD(aad(folder,name))
        val data = cipher.iv + cipher.doFinal(bytes)
        val atomic = encrypted(folder,name); val out = atomic.startWrite()
        try { out.write(data); atomic.finishWrite(out) } catch(e: Exception) { atomic.failWrite(out); throw e }
    }
    @Synchronized fun migrate(folder: File) {
        for(name in listOf("document.pdf","metadata.json")) {
            val plain = AtomicFile(File(folder,name)); val enc = encrypted(folder,name)
            if(plain.baseFile.exists() || File(folder,"$name.bak").exists()) {
                val bytes = plain.readFully()
                if(!enc.baseFile.exists()) write(folder,name,bytes)
                check(read(folder,name).contentEquals(bytes)) { "Migration verification failed; original retained" }
                plain.delete()
                check(!plain.baseFile.exists()) { "Could not remove plaintext original" }
            } else { check(enc.baseFile.exists()) { "Document file missing" } }
        }
    }
    @Synchronized fun migrateAll(context: Context) {
        WorkspaceStore.workspaces(context).forEach { w ->
            WorkspaceStore.library(context,w).listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") }.forEach { migrate(it) }
        }
    }
    fun descriptor(context: Context, folder: File): ParcelFileDescriptor {
        val bytes = read(folder,"document.pdf")
        val temp = File.createTempFile("vault-", ".pdf",context.cacheDir)
        try {
            temp.writeBytes(bytes)
            val fd = ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY)
            if(!temp.delete()) { fd.close(); error("Could not unlink preview file") }
            return fd
        } finally { bytes.fill(0); temp.delete() }
    }
}
