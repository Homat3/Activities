package team.notefold

import com.google.gson.Gson
import com.google.gson.JsonParser
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import team.notefold.data.*
import team.notefold.domain.*

/** Only loopback traffic. The interceptor is exclusively in the JVM test source set. */
class NetworkTest {
    private lateinit var server:MockWebServer
    private val token=UUID.randomUUID().toString()
    private val success="""{"completed":true,"question":null,"activity":{"title":"晨读","time":"2027-01-07","place":"北馆","people":"会员","about_me":true}}"""
    private val question="""{"completed":false,"question":"请确认活动地点。","activity":null}"""
    private val change="""{"completed":true,"question":null,"activity":{"place":"北馆"}}"""
    private fun answer(s:String):MockResponse = MockResponse().setBody(
        Gson().toJson(mapOf("choices" to listOf(mapOf("finish_reason" to "stop","message" to mapOf("content" to s))))))
    @Before fun start(){
        server=MockWebServer()
        server.start(java.net.InetAddress.getLoopbackAddress(),0)
    }
    @After fun close(){server.shutdown()}
    private fun client(retries:Int=0,secret:String?=token):RemoteAIClient {
        val http=OkHttpClient.Builder().addInterceptor { chain->
            val req=chain.request()
            check(req.url.isHttps && req.url.host=="api.deepseek.com")
            chain.proceed(req.newBuilder().url(server.url("/chat/completions")).build())
        }.build()
        return RemoteAIClient(ClientConfig(retries=retries,timeout=5),{secret},"2026-12-27",http)
    }
    private suspend fun failure(c:AIClient):Issue {
        return runCatching { c.processSourceText("机构通知",emptyList()) }.exceptionOrNull() as Issue
    }
    @Test fun realRetrofitRoundTripTwoTurns()=runBlocking {
        server.enqueue(answer(question));server.enqueue(answer(success))
        val client=client()
        val q=client.processSourceText("晨读",emptyList())
        assertEquals("请确认活动地点。",q.question)
        val r=client.processSourceText("晨读",listOf(AIMessage("assistant",q.question!!),AIMessage("user","北馆")))
        assertEquals("北馆",r.values[Key.PLACE])
        val first=server.takeRequest()
        assertEquals("POST",first.method)
        assertTrue(first.getHeader("Authorization")=="Bearer $token")
        val payload=server.takeRequest().body.readUtf8()
        assertFalse(payload.contains(token))
        val req=JsonParser.parseString(payload).asJsonObject
        assertEquals("json_object",req.getAsJsonObject("response_format")["type"].asString)
        val contents=req.getAsJsonArray("messages")[1].asJsonObject["content"].asString
        assertTrue(contents.contains("北馆") && contents.contains(q.question))
    }
    @Test fun supplementHasOnlyPermittedSnapshot()=runBlocking {
        server.enqueue(answer(change))
        val r=client().processSupplementText(example(),"改为北馆",emptyList())
        assertEquals(setOf(Key.PLACE),r.values.keys)
        val payload=server.takeRequest().body.readUtf8()
        assertTrue("图书馆东厅" in payload && "改为北馆" in payload && "保密原文" !in payload)
    }
    @Test fun noRequestForMissingKey()=runBlocking {
        assertTrue(failure(client(secret=null)).userMessage.contains("密钥"))
        assertEquals(0,server.requestCount)
    }
    @Test fun malformedResponseIsNotRetried()=runBlocking {
        server.enqueue(answer("错误"))
        assertTrue(failure(client(2)).userMessage.contains("JSON"))
        assertEquals(1,server.requestCount)
    }
    @Test fun authFailureNotRetriedOrEchoed()=runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("Echo $token"))
        val e=failure(client(2))
        assertFalse(e.userMessage.contains(token))
        assertEquals(1,server.requestCount)
    }
    @Test fun tooLargeBodyIsClosed()=runBlocking {
        server.enqueue(MockResponse().setChunkedBody("字".repeat(60000),1024))
        val issue=failure(client())
        assertTrue(issue.userMessage,issue.userMessage.contains("128 KiB"))
    }
    @Test fun noAutomaticRedirect()=runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location",server.url("/second")))
        assertTrue(failure(client()).userMessage.contains("跳转"))
        assertEquals(1,server.requestCount)
    }
    @Test fun retryOnlyTransient()=runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(answer(success))
        assertTrue(client(1).processSourceText("晨读",emptyList()).completed)
        assertEquals(2,server.requestCount)
    }
    @Test fun retryBound()=runBlocking {
        repeat(3){server.enqueue(MockResponse().setResponseCode(429))}
        val error=failure(client(2))
        assertTrue(error.temporary)
        assertEquals(3,server.requestCount)
    }
    @Test fun actualTimeoutAndRetry()=runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.enqueue(answer(success))
        val c=client()
        val issue=failure(c)
        assertTrue(issue.userMessage,issue.userMessage.contains("超时"))
        assertTrue(c.processSourceText("晨读",emptyList()).completed)
        assertEquals(2,server.requestCount)
    }
    @Test fun cancellationStopsPendingCall()=runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val c=client(2)
        val call=async(Dispatchers.IO){c.processSourceText("晨读",emptyList())}
        assertNotNull(server.takeRequest(3,TimeUnit.SECONDS))
        call.cancelAndJoin()
        assertTrue(call.isCancelled)
        assertEquals(1,server.requestCount)
    }
    @Test fun cacheControlsAndExpiry()=runBlocking {
        repeat(4){server.enqueue(answer(success))}
        var now=100L
        val repo=AIRepository({_,_->client()},{now})
        val d=ConversationEngine().prepare(CreateActivityUseCase()("晨读"))
        repeat(2){repo.execute(d,ClientConfig(),true)}
        assertEquals(1,server.requestCount)
        now=121000L
        repo.execute(d,ClientConfig(),true)
        repo.execute(d,ClientConfig(),true,true)
        repo.clear()
        repo.execute(d,ClientConfig(),true)
        assertEquals(4,server.requestCount)
    }
}
