package com.documind.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

internal data class SavedTurn(val question:String,val answer:String,val sources:String)
internal object ChatVault {
    private const val alias="documind-chat-v56"
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun file(c:Context, workspace:String, chat:String)=AtomicFile(WorkspaceStore.chatFile(c,workspace,chat))
    @Synchronized fun read(c:Context,workspace:String,chat:String):List<SavedTurn>{
        val f=file(c,workspace,chat);if(!f.baseFile.exists())return emptyList()
        val b=f.readFully();require(b.size>28 && b.size<4000000){"Invalid chat archive"}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12)))
        val a=JSONArray(String(cipher.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8))
        return List(a.length()){i->a.getJSONObject(i).let{SavedTurn(it.getString("q"),it.getString("a"),it.getString("s"))}}
    }
    @Synchronized fun write(c:Context,turns:List<SavedTurn>,workspace:String,chat:String){
        val a=JSONArray();turns.takeLast(100).forEach{a.put(JSONObject().put("q",it.question.take(500)).put("a",it.answer.take(8000)).put("s",it.sources.take(4000)))}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());require(cipher.iv.size==12)
        val bytes=cipher.iv+cipher.doFinal(a.toString().toByteArray(Charsets.UTF_8));val f=file(c,workspace,chat);val out=f.startWrite()
        try{out.write(bytes);f.finishWrite(out)}catch(e:Exception){f.failWrite(out);throw e}
    }
    @Synchronized fun clear(c:Context,workspace:String,chat:String){file(c,workspace,chat).delete()}
}
