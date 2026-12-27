package team.notefold.data

import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.http.*
import team.notefold.domain.*
import kotlin.time.Duration.Companion.milliseconds

object NetworkRules {
    fun url(value:String):HttpUrl {
        val u=value.trim().toHttpUrlOrNull() ?: throw Issue("请填写有效的 HTTPS 接口地址")
        requireValid(u.isHttps && u.username.isEmpty() && u.password.isEmpty() && u.query==null && u.fragment==null &&
            value.length<=360 && '@' !in value && !value.contains("sk-",true),
            "请使用不含账户、密钥、查询参数或片段的 HTTPS 地址")
        return when(u.encodedPath.trimEnd('/')){
            "", "/v1" -> (u.toString().trimEnd('/')+"/chat/completions").toHttpUrlOrNull()!!
            else -> u
        }
    }
    fun validate(c:ClientConfig){
        url(c.endpoint)
        requireValid(Regex("""[A-Za-z0-9:._/-]{1,90}""").matches(c.model) && !c.model.startsWith("sk-"),"请检查模型名称")
        requireValid(c.timeout in 5..120 && c.retries in 0..2,"超时应为 5 至 120 秒，最多重试 2 次")
        requireValid(c.temperature in 0.0..1.0,"温度范围为 0 至 1")
        for(s in listOf(c.sourceHint,c.patchHint))requireValid(s.length<=400 &&
            !Regex("""(?i)sk-[\w-]{12,}|bearer\s+\S+""").containsMatchIn(s),"模板最多 400 字，不能包含密钥")
    }
}
interface ChatEndpoint {
    @POST @Streaming
    suspend fun chat(@Url url:String,@Header("Authorization") auth:String,@Body json:RequestBody):retrofit2.Response<ResponseBody>
}

private class Oversize:IOException()
class BoundedResponse:Interceptor {
    override fun intercept(chain:Interceptor.Chain):Response {
        val response=chain.proceed(chain.request())
        try {
            val body=response.body ?: return response
            // The application interceptor sees decompressed bytes and runs before Retrofit buffers HTTP errors.
            if(body.contentLength()>MAX_RESPONSE || body.source().request(MAX_RESPONSE.toLong()+1))throw Oversize()
            return response
        } catch(e:Exception) {
            response.close()
            throw e
        }
    }
}

class RemoteAIClient(
    private val config:ClientConfig,private val key:()->String?,private val date:String,
    http:OkHttpClient=shared
):AIClient {
    companion object { private val shared by lazy { OkHttpClient() } }

    private val api:ChatEndpoint by lazy {
        val seconds=config.timeout.toLong()
        val client=http.newBuilder().callTimeout(seconds,TimeUnit.SECONDS)
            .readTimeout(seconds,TimeUnit.SECONDS).writeTimeout(seconds,TimeUnit.SECONDS)
            .connectTimeout(minOf(12,seconds),TimeUnit.SECONDS)
            .cache(null).followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .addInterceptor(BoundedResponse()).build()
        Retrofit.Builder().baseUrl("https://api.deepseek.com/").client(client)
            .build().create(ChatEndpoint::class.java)
    }
    private fun status(code:Int)=when(code) {
        401,403 -> Issue("平台拒绝授权，请到设置核对密钥和访问权限")
        402 -> Issue("平台余额不足，请核对账户或改用本机解析")
        404 -> Issue("未找到该接口，请检查请求地址或模型名")
        408,504 -> Issue("平台处理超时。可重试或改用本机解析",true)
        429 -> Issue("平台请求较多，请稍后重试",true)
        in 500..599 -> Issue("平台暂时不可用，可稍后重试",true)
        in 300..399 -> Issue("接口要求跳转。请核对完整地址，密钥未转发")
        else -> Issue("平台未接受请求（$code），请检查模型及格式设置")
    }

    override suspend fun processSourceText(sourceText:String,conversation:List<AIMessage>)=
        run(null,sourceText,conversation)
    override suspend fun processSupplementText(activity:Activity,supplementText:String,conversation:List<AIMessage>)=
        run(activity,supplementText,conversation)

    private suspend fun run(a:Activity?,text:String,messages:List<AIMessage>):ModelReply {
        NetworkRules.validate(config)
        requireValid(text.isNotBlank() && text.length<=MAX_INPUT && messages.size<=MAX_TURNS*2 &&
            messages.all { it.content.length<=MAX_ANSWER && it.role in setOf("user","assistant") },"通知或追问长度超限")
        val token=key().orEmpty()
        requireValid(token.isNotBlank() && token.length<=512 && token.all { it.code in 33..126 },
            "尚未设置有效密钥。请在设置中填写或改用本机解析")
        val url=NetworkRules.url(config.endpoint).toString()
        val json=Prompts.request(config,a,text,messages,date)
        val bytes=json.toRequestBody("application/json; charset=utf-8".toMediaType())
        var attempt=0
        while(true) {
            currentCoroutineContext().ensureActive()
            val failure=try {
                val raw=withTimeout((config.timeout*1000L).milliseconds) {
                    val r=api.chat(url,"Bearer $token",bytes)
                    if(!r.isSuccessful){r.errorBody()?.close();throw status(r.code())}
                    r.body()?.use { it.string() } ?: throw Issue("响应为空，请重试")
                }
                currentCoroutineContext().ensureActive()
                return Protocol.unwrap(raw,a!=null)
            } catch(_:TimeoutCancellationException){
                currentCoroutineContext().ensureActive()
                Issue("请求超时，草稿已保留。可重试或延长超时时间",true)
            } catch(e:CancellationException){throw e}
            catch(e:Issue){e}
            catch(_:Oversize){Issue("响应超过 128 KiB，已停止读取")}
            catch(_:SSLException){Issue("无法验证连接，请检查 HTTPS 地址和设备时间")}
            catch(_:SocketTimeoutException){Issue("请求超时，草稿已保留。可重试或延长超时时间",true)}
            catch(_:java.io.InterruptedIOException){Issue("请求超时，草稿已保留。可重试或延长超时时间",true)}
            catch(_:IOException){Issue("网络不可用，草稿已保留。请重试或改用本机解析",true)}
            catch(_:Exception){Issue("平台响应无法处理，请检查接口配置")}
            currentCoroutineContext().ensureActive()
            if(!failure.temporary || attempt>=config.retries) throw failure
            delay((400L shl attempt).milliseconds)
            attempt++
        }
    }
}

/** Only successful structured replies live in the process cache. No raw HTTP responses or credentials. */
class AIRepository(
    private val remote:(ClientConfig,String)->AIClient,
    private val now:()->Long={System.nanoTime()/1_000_000L}
) {
    private data class Cached(val t:Long,val result:ModelReply)
    private val cache=linkedMapOf<String,Cached>()
    @Synchronized fun clear()=cache.clear()
    suspend fun execute(d:Draft,c:ClientConfig,useCloud:Boolean,force:Boolean=false):ModelReply=withContext(Dispatchers.IO) {
        val date=dateOrNull(d.inputDate) ?: java.time.LocalDate.now()
        val id=digest(c.toString()+"|"+useCloud+"|"+Prompts.payload(d))
        synchronized(this@AIRepository) {
            val old=cache[id]
            if(!force && old!=null && now()-old.t in 0..120000L) return@withContext old.result
        }
        val client=if(useCloud)remote(c,d.inputDate) else LocalNotice(date)
        val result=if(d.updating)client.processSupplementText(requireNotNull(d.base),d.text,d.state.messages)
            else client.processSourceText(d.text,d.state.messages)
        ensureActive()
        synchronized(this@AIRepository){
            if(cache.size>=8)cache.remove(cache.keys.first())
            cache[id]=Cached(now(),result)
        }
        result
    }
}
