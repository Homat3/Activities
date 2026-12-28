package team.notefold.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import team.notefold.domain.Issue
import team.notefold.domain.requireValid

/** Only the ciphertext and IV leave the Keystore operation. Bind a secret to the exact request URL. */
class Settings(ctx:Context,namespace:String="private_settings") {
    private val prefs=ctx.getSharedPreferences(namespace,Context.MODE_PRIVATE)
    private val gson=Gson()
    private val alias="notefold.api.v1."+namespace
    fun read():ClientConfig=runCatching { gson.fromJson(prefs.getString("options",null),ClientConfig::class.java) }
        .getOrNull() ?: ClientConfig()
    fun hasToken()=prefs.contains("secret")
    fun cloudGuideDone()=prefs.getBoolean("cloud_guide_done",false)
    fun remindersEnabled()=prefs.getBoolean("reminders_enabled",true)
    @Synchronized fun setRemindersEnabled(enabled:Boolean) {
        requireValid(prefs.edit().putBoolean("reminders_enabled",enabled).commit(),"提醒设置保存失败，请检查设备空间")
    }
    fun skipCloudConfirmation()=prefs.getString("cloud_confirmation_address",null)==NetworkRules.url(read().endpoint).toString()
    @Synchronized fun setSkipCloudConfirmation(skip:Boolean) {
        val editor=prefs.edit()
        if(skip)editor.putString("cloud_confirmation_address",NetworkRules.url(read().endpoint).toString())
        else editor.remove("cloud_confirmation_address")
        requireValid(editor.commit(),"发送确认设置保存失败，请检查设备空间")
    }
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias,null) as? SecretKey)?.let { return it }
        val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return generator.generateKey()
    }
    @Synchronized fun token(endpoint:String):String? {
        val data=prefs.getString("secret",null) ?: return null
        val address=NetworkRules.url(endpoint).toString()
        if(address!=NetworkRules.url(read().endpoint).toString())return null
        try {
            val bytes=Base64.decode(data,Base64.NO_WRAP)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
            cipher.updateAAD(address.toByteArray())
            return String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8)
        } catch(_:Exception) {throw Issue("本机授权信息失效，请重新填写密钥")}
    }
    @Synchronized fun save(c:ClientConfig,token:String,forget:Boolean) {
        NetworkRules.validate(c)
        val address=NetworkRules.url(c.endpoint).toString()
        val sameAddress=address==NetworkRules.url(read().endpoint).toString()
        val usableToken=c.cloud && !forget &&
            (token.isNotEmpty() || (sameAddress && hasToken() && !this.token(c.endpoint).isNullOrBlank()))
        val editor=prefs.edit().putString("options",gson.toJson(c))
        if(!sameAddress)editor.remove("cloud_confirmation_address")
        if(forget || !sameAddress)editor.remove("secret")
        if(token.isNotEmpty() && !forget) {
            requireValid(token.length<=512 && token.all { it.code in 33..126 },"密钥包含无效字符或过长")
            try {
                val cipher=Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE,key())
                cipher.updateAAD(address.toByteArray())
                check(cipher.iv.size==12)
                val bytes=cipher.iv+cipher.doFinal(token.toByteArray())
                editor.putString("secret",Base64.encodeToString(bytes,Base64.NO_WRAP))
            } catch(_:Exception){throw Issue("安全存储不可用，密钥未保存")}
        }
        if(c.cloud && usableToken)editor.putBoolean("cloud_guide_done",true)
        requireValid(editor.commit(),"设置保存失败，请检查设备空间")
    }
}
