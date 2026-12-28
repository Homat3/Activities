package team.notefold.data

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.math.BigInteger
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import team.notefold.domain.Issue

data class ReleaseUpdate(val version:String,val url:String,val apkAvailable:Boolean)

interface UpdateChecker {
    suspend fun check(currentVersion:String):ReleaseUpdate?
}

private data class ReleaseVersion(val numbers:List<BigInteger>,val suffix:List<String>):Comparable<ReleaseVersion> {
    override fun compareTo(other:ReleaseVersion):Int {
        for(i in numbers.indices) {
            val comparison=numbers[i].compareTo(other.numbers[i])
            if(comparison!=0)return comparison
        }
        if(suffix.isEmpty() || other.suffix.isEmpty())
            return when { suffix.isEmpty() && other.suffix.isNotEmpty()->1
                suffix.isNotEmpty() && other.suffix.isEmpty()->-1;else->0 }
        for(i in 0 until minOf(suffix.size,other.suffix.size)) {
            val a=suffix[i];val b=other.suffix[i]
            val an=a.toBigIntegerOrNull();val bn=b.toBigIntegerOrNull()
            val comparison=when {
                an!=null && bn!=null -> an.compareTo(bn)
                an!=null -> -1
                bn!=null -> 1
                else -> a.compareTo(b)
            }
            if(comparison!=0)return comparison
        }
        return suffix.size.compareTo(other.suffix.size)
    }
    companion object {
        private val pattern=Regex("""[vV]?(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?""")
        fun parse(value:String):ReleaseVersion? {
            val match=pattern.matchEntire(value) ?: return null
            val suffix=match.groupValues[4].takeIf { it.isNotEmpty() }?.split('.') ?: emptyList()
            if(suffix.any { it.length>1 && it.all(Char::isDigit) && it.startsWith('0') })return null
            return ReleaseVersion((1..3).map { match.groupValues[it].toBigInteger() },suffix)
        }
    }
}

class ReleaseUpdates(private val http:OkHttpClient=OkHttpClient()):UpdateChecker {
    private val client=http.newBuilder().callTimeout(15,TimeUnit.SECONDS).followRedirects(false)
        .followSslRedirects(false).retryOnConnectionFailure(false).build()

    override suspend fun check(currentVersion:String):ReleaseUpdate?=withContext(Dispatchers.IO) {
        val current=ReleaseVersion.parse(currentVersion) ?: throw Issue("当前版本号无法比较，请检查应用版本")
        var best:Pair<ReleaseVersion,ReleaseUpdate>?=null
        try {
            for(page in 1..10) {
                val request=Request.Builder().url("https://api.github.com/repos/Homat3/Activities/releases?per_page=30&page=$page")
                    .header("Accept","application/vnd.github+json").header("User-Agent","NoteFold-Update-Check").build()
                client.newCall(request).execute().use { response->
                    if(!response.isSuccessful)throw Issue("检查更新失败（HTTP ${response.code}），请检查网络或仓库访问权限")
                    val body=response.body ?: throw Issue("检查更新失败：发布信息为空")
                    if(body.contentLength()>2_097_152 || body.source().request(2_097_153))
                        throw Issue("检查更新失败：发布信息过大")
                    val entries=JsonParser.parseString(body.string()).asJsonArray
                    for(entry in entries) {
                        val obj=entry.asJsonObject
                        if(obj.get("draft")?.asBoolean==true)continue
                        val tag=obj.get("tag_name")?.asString ?: throw Issue("检查更新失败：发布版本缺少标签")
                        val version=ReleaseVersion.parse(tag) ?: throw Issue("检查更新失败：发布版本号无法比较")
                        if(version<=current || (best!=null && version<=best!!.first))continue
                        val releaseUrl="https://github.com/Homat3/Activities/releases/tag/$tag"
                        val apk=obj.getAsJsonArray("assets")?.firstOrNull { asset->
                            val name=asset.asJsonObject.get("name")?.asString.orEmpty()
                            name.endsWith(".apk",ignoreCase=true) && !name.contains("unsigned",ignoreCase=true)
                        }?.asJsonObject?.get("browser_download_url")?.asString
                        val parsed=apk?.toHttpUrlOrNull()
                        val valid=parsed!=null && parsed.isHttps && parsed.host=="github.com" && parsed.port==443 &&
                            parsed.username.isEmpty() && parsed.password.isEmpty() && parsed.query==null && parsed.fragment==null &&
                            parsed.pathSegments.take(4)==listOf("Homat3","Activities","releases","download") &&
                            parsed.pathSegments.size==6 && parsed.pathSegments[4]==tag
                        best=version to ReleaseUpdate(tag,if(valid)parsed.toString() else releaseUrl,valid)
                    }
                    if(entries.size()<30)return@withContext best?.second
                }
            }
            throw Issue("发布版本过多，请稍后重试")
        } catch(e:IOException) {
            throw Issue("检查更新失败，请检查网络后重试")
        } catch(e:JsonParseException) {
            throw Issue("检查更新失败：发布信息格式有误")
        } catch(e:IllegalStateException) {
            throw Issue("检查更新失败：发布信息格式有误")
        } catch(e:UnsupportedOperationException) {
            throw Issue("检查更新失败：发布信息格式有误")
        }
    }
}
